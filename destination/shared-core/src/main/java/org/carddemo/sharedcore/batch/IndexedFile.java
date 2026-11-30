package org.carddemo.sharedcore.batch;

import java.util.Optional;
import java.util.function.Function;
import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileCondition;
import org.carddemo.sharedcore.file.FileResult;
import org.carddemo.sharedcore.file.KeyedFile;
import org.carddemo.sharedcore.file.StartMode;
import org.carddemo.sharedcore.program.JobStep;

/**
 * A {@code SELECT ... ORGANIZATION IS INDEXED} of a batch program (a VSAM KSDS, kept as a table: {@link KeyedFile}),
 * with the statements the programs use and the FILE STATUS each answers. Fourteen files of nine programs are
 * declared so ({@code legacy/app/cbl/CBACT01C.cbl:29-33}, {@code CBACT04C.cbl:28-51}, {@code CBTRN02C.cbl},
 * {@code CBSTM03B.CBL:31-53}, {@code CBEXPORT.cbl:35-69}, ...). Every statement is announced to the test hook
 * ({@link BatchFile}) with the verb of the source: OPEN, READ, START, WRITE, REWRITE, DELETE, CLOSE.
 *
 * <ul>
 *   <li>OPEN INPUT or I-O of a dataset that is not there: 35 ({@code references/cases/CBACT02C/no-cardfile});
 *       OUTPUT allocates it (it does not empty the table: the job step that defined the cluster gives it empty).
 *       In SEQUENTIAL and DYNAMIC access the file is positioned before its first record.</li>
 *   <li>READ in SEQUENTIAL access, or READ NEXT in DYNAMIC: the next record in key order, 00, or 10 at the end
 *       ({@code CBACT02C.cbl:93-98}); 46 after the end or after a READ or START that failed.</li>
 *   <li>READ by key (RANDOM, DYNAMIC): 00 or 23 ({@code CBACT04C.cbl:373-378}), 02 on an alternate path with more
 *       records of the key. In DYNAMIC access it positions the file after the record read, so that READ NEXT goes
 *       on from there (observed on the reference runtime).</li>
 *   <li>START (key, EQUAL or GREATER_OR_EQUAL): 00, or 23 when no record qualifies.</li>
 *   <li>WRITE: 00, or 22 for a key that exists. In SEQUENTIAL access the standard asks 21 for a key not above the
 *       last one written; this class does not check it (no program of the legacy writes keys out of order: CBEXPORT
 *       writes EXPORT-SEQUENCE-NUM ascending, {@code CBEXPORT.cbl:301-542}).</li>
 *   <li>REWRITE: in SEQUENTIAL access of the record last read, 43 if none, 21 if the key changed (IBM; the
 *       reference runtime answers 22); in RANDOM and DYNAMIC access by the key of the record, 23 if it is not there
 *       (IBM; the reference runtime answers 21). DELETE: in SEQUENTIAL access of the record last read (43 if none),
 *       otherwise by key (23 if not there). A REWRITE or DELETE ends the "record last read".</li>
 *   <li>A statement the mode of the OPEN does not allow: 41, 42, 47, 48, 49 ({@link FileStatus}).</li>
 * </ul>
 *
 * What a READ returned, for its {@code INTO}, is {@link #recordRead()}.
 *
 * @param <K> the key of the file (of the path, for an alternate path)
 * @param <R> the record
 */
public final class IndexedFile<K, R> extends BatchFile {

    private final KeyedFile<K, R> file;
    private final AccessMode access;
    private final Function<R, K> keyOf;
    private OpenMode mode;                 // null while closed
    private Browse<R> browse;              // the position of READ NEXT; null when there is none
    private FileResult<R> pending;         // the record START found, returned by the next READ NEXT
    private K lastRead;                    // the key of the record last read (sequential access)
    private R record;                      // what the last READ returned; null if none

    private IndexedFile(JobStep step, KeyedFile<K, R> file, AccessMode access, Function<R, K> keyOf) {
        super(step, file.name());
        this.file = file;
        this.access = access;
        this.keyOf = keyOf;
    }

    /**
     * The file a program declares: {@code file} is the keyed file of its context built under the DD name
     * ({@code CardFiles.cardData(step.database(), "CARDFILE")}), {@code access} the ACCESS MODE of the SELECT,
     * {@code keyOf} the RECORD KEY of a record (for REWRITE by key).
     */
    public static <K, R> IndexedFile<K, R> of(JobStep step, KeyedFile<K, R> file, AccessMode access, Function<R, K> keyOf) {
        return new IndexedFile<>(step, file, access, keyOf);
    }

    /**
     * The record the last READ returned, for its {@code INTO}: empty when that READ returned none (end of file, not
     * found, not performed, or a forced success with nothing to read), and after any other statement.
     */
    public Optional<R> recordRead() {
        return Optional.ofNullable(record);
    }

    public boolean isOpen() {
        return mode != null;
    }

    /** OPEN INPUT, OUTPUT, I-O or EXTEND. */
    public String open(OpenMode openMode) {
        record = null;
        return statement("OPEN", forced -> {
            if (mode != null) {
                return FileStatus.ALREADY_OPEN;
            }
            if (openMode == OpenMode.OUTPUT) {
                dataset().allocate();
            } else if (!dataset().allocated() && !forced) {
                return FileStatus.NOT_THERE;
            }
            mode = openMode;
            pending = null;
            lastRead = null;
            browse = access != AccessMode.RANDOM && (openMode == OpenMode.INPUT || openMode == OpenMode.I_O)
                    ? file.browseFromTheFirst() : null;
            return FileStatus.OK;
        });
    }

    /** READ (SEQUENTIAL access) or READ NEXT (DYNAMIC access): the next record in key order. */
    public String read() {
        requireAccess(AccessMode.RANDOM, "READ NEXT");
        record = null;
        return statement("READ", forced -> {
            if (mode != OpenMode.INPUT && mode != OpenMode.I_O) {
                return FileStatus.NOT_OPEN_FOR_INPUT;
            }
            if (browse == null) {
                return FileStatus.NO_NEXT_RECORD;
            }
            FileResult<R> r = pending != null ? pending : browse.next();
            pending = null;
            return switch (r.condition()) {
                case NORMAL -> found(r.record().orElseThrow());
                case END_OF_FILE, NOT_FOUND -> {
                    endPosition();
                    yield FileStatus.END_OF_FILE;
                }
                default -> throw new IllegalStateException(ddName() + ": a sequential READ of a batch step answered " + r.condition());
            };
        });
    }

    /** READ by key (RANDOM or DYNAMIC access): the record whose key is {@code key}. */
    public String read(K key) {
        requireAccess(AccessMode.SEQUENTIAL, "READ by key");
        record = null;
        return statement("READ", forced -> {
            if (mode != OpenMode.INPUT && mode != OpenMode.I_O) {
                return FileStatus.NOT_OPEN_FOR_INPUT;
            }
            FileResult<R> r = file.read(key);
            if (r.condition() != FileCondition.NORMAL && r.condition() != FileCondition.DUPLICATE_ALTERNATE_KEY) {
                if (access == AccessMode.DYNAMIC) {
                    endPosition();
                }
                return FileStatus.of(r.condition());
            }
            found(r.record().orElseThrow());
            if (access == AccessMode.DYNAMIC) {
                endPosition();
                browse = file.startBrowse(key, StartMode.GREATER_OR_EQUAL);
                browse.next();                  // the record just read: READ NEXT goes on after it
            }
            return FileStatus.of(r.condition());
        });
    }

    /** START KEY IS = / >= {@code key} (SEQUENTIAL or DYNAMIC access): positions READ NEXT on the first record that qualifies. */
    public String start(K key, StartMode startMode) {
        requireAccess(AccessMode.RANDOM, "START");
        record = null;
        return statement("START", forced -> {
            if (mode != OpenMode.INPUT && mode != OpenMode.I_O) {
                return FileStatus.NOT_OPEN_FOR_INPUT;
            }
            endPosition();
            Browse<R> b = file.startBrowse(key, startMode);
            FileResult<R> first = b.next();
            if (first.condition() != FileCondition.NORMAL) {
                b.close();
                return FileStatus.NOT_FOUND;
            }
            browse = b;
            pending = first;
            return FileStatus.OK;
        });
    }

    /** WRITE of a record. */
    public String write(R rec) {
        record = null;
        return statement("WRITE", forced -> {
            boolean allowed = mode == OpenMode.OUTPUT || mode == OpenMode.EXTEND
                    || mode == OpenMode.I_O && access != AccessMode.SEQUENTIAL;
            if (!allowed) {
                return FileStatus.NOT_OPEN_FOR_OUTPUT;
            }
            return FileStatus.of(file.write(rec));
        });
    }

    /** REWRITE of a record: the one last read (SEQUENTIAL access) or the one of its key (RANDOM, DYNAMIC). */
    public String rewrite(R rec) {
        record = null;
        return statement("REWRITE", forced -> {
            if (mode != OpenMode.I_O) {
                return FileStatus.NOT_OPEN_FOR_I_O;
            }
            K key;
            if (access == AccessMode.SEQUENTIAL) {
                if (lastRead == null) {
                    return FileStatus.NO_READ_BEFORE;
                }
                key = lastRead;
                lastRead = null;
            } else {
                key = keyOf.apply(rec);
            }
            if (file.readForUpdate(key).condition() != FileCondition.NORMAL) {
                return FileStatus.NOT_FOUND;
            }
            FileCondition c = file.rewrite(rec);
            if (c == FileCondition.INVALID_REQUEST) {
                return FileStatus.SEQUENCE_ERROR;   // the key of the record is not the key held
            }
            return FileStatus.of(c);
        });
    }

    /** DELETE (SEQUENTIAL access): the record last read. */
    public String delete() {
        if (access != AccessMode.SEQUENTIAL) {
            throw new IllegalStateException(ddName() + ": DELETE without a key is for SEQUENTIAL access; use delete(key)");
        }
        record = null;
        return statement("DELETE", forced -> {
            if (mode != OpenMode.I_O) {
                return FileStatus.NOT_OPEN_FOR_I_O;
            }
            if (lastRead == null) {
                return FileStatus.NO_READ_BEFORE;
            }
            K key = lastRead;
            lastRead = null;
            return FileStatus.of(file.delete(key));
        });
    }

    /** DELETE by key (RANDOM or DYNAMIC access). */
    public String delete(K key) {
        requireAccess(AccessMode.SEQUENTIAL, "DELETE by key");
        record = null;
        return statement("DELETE", forced -> {
            if (mode != OpenMode.I_O) {
                return FileStatus.NOT_OPEN_FOR_I_O;
            }
            return FileStatus.of(file.delete(key));
        });
    }

    /** CLOSE. */
    public String close() {
        record = null;
        return statement("CLOSE", forced -> {
            if (mode == null) {
                return FileStatus.NOT_OPEN_ON_CLOSE;
            }
            endPosition();
            mode = null;
            lastRead = null;
            return FileStatus.OK;
        });
    }

    private String found(R r) {
        record = r;
        lastRead = keyOf.apply(r);
        return FileStatus.OK;
    }

    private void endPosition() {
        if (browse != null) {
            browse.close();
        }
        browse = null;
        pending = null;
    }

    private void requireAccess(AccessMode not, String statement) {
        if (access == not) {
            throw new IllegalStateException(ddName() + ": " + statement + " is not a statement of ACCESS MODE " + access);
        }
    }
}
