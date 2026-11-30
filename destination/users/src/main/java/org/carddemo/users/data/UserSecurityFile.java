package org.carddemo.users.data;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import org.carddemo.sharedcore.codec.ColumnText;
import org.carddemo.sharedcore.compare.Comparators;
import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileBarrier;
import org.carddemo.sharedcore.file.FileCondition;
import org.carddemo.sharedcore.file.FileResult;
import org.carddemo.sharedcore.file.KeyedFile;
import org.carddemo.sharedcore.file.StartMode;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The user security file USRSEC ({@code AWS.M2.CARDDEMO.USRSEC.VSAM.KSDS}, {@code legacy/app/csd/CARDDEMO.CSD:88-89})
 * on the table {@code users.usrsec} of the loader (migration V2), with the semantics of {@link KeyedFile}.
 *
 * <ul>
 *   <li>Text is stored as the loader stores it: {@link ColumnText} (X'00' as U+2400, decision D15), {@code char(n)}
 *       padded with spaces. Keys are padded to 8 characters, as RIDFLD with KEYLENGTH 8 is
 *       ({@code legacy/app/cbl/COUSR00C.cbl:588-591}).</li>
 *   <li>A browse is in EBCDIC key order through {@link Comparators#characters()} (decision S3), not in the order of the
 *       column ({@code COLLATE "C"} puts digits before letters). The rows are read once, at STARTBR, and sorted in
 *       memory: USRSEC holds a few records.</li>
 *   <li>The connection is the one of the unit of work the runtime runs the task in, when there is one (Spring's
 *       {@code DataSourceUtils}, through {@link JdbcClient}); READ UPDATE locks the row ({@code FOR UPDATE}) until
 *       that unit of work ends (S13). A duplicate WRITE does not raise an error in the database
 *       ({@code ON CONFLICT DO NOTHING}), so that it does not abort the unit of work the program goes on with
 *       ({@code legacy/app/cbl/COUSR01C.cbl:260-268} sends a message and goes on).</li>
 *   <li>Every operation first asks the {@link FileBarrier} (decision S5: {@code legacy/app/jcl/CLOSEFIL.jcl:30}
 *       closes USRSEC) and answers NOT_OPEN while the file is closed.</li>
 * </ul>
 *
 * <p>No alternate index is defined on USRSEC ({@code data/tables.json}: no alternate keys), so
 * {@link #alternatePath} refuses every path. The program announces its commands to
 * {@link org.carddemo.sharedcore.program.Responses} itself: this class does not.
 */
public final class UserSecurityFile implements KeyedFile<String, SecUserData> {

    /** The CICS file name, {@code WS-USRSEC-FILE} ({@code legacy/app/cbl/COSGN00C.cbl}, {@code COUSR00C.cbl}). */
    public static final String NAME = "USRSEC";

    /** A barrier that never closes: for a task the runtime gives no barrier ({@link org.carddemo.sharedcore.program.Task} has none yet). */
    public static final FileBarrier NO_BARRIER = new FileBarrier() {
        @Override
        public boolean isOpenForOnline(String fileName) {
            return true;
        }

        @Override
        public void close(String fileName) {
            throw new UnsupportedOperationException("no barrier");
        }

        @Override
        public void open(String fileName) {
            throw new UnsupportedOperationException("no barrier");
        }
    };

    private static final String COLUMNS =
            "sec_usr_id, sec_usr_fname, sec_usr_lname, sec_usr_pwd, sec_usr_type, sec_usr_filler";
    private static final Comparator<SecUserData> KEY_ORDER =
            Comparator.comparing(SecUserData::secUsrId, Comparators.characters());

    private final JdbcClient jdbc;
    private final FileBarrier barrier;
    private String held;

    public UserSecurityFile(DataSource database, FileBarrier barrier) {
        this.jdbc = JdbcClient.create(database);
        this.barrier = barrier;
    }

    /** Without a barrier: the file is always open (see {@link #NO_BARRIER}). */
    public UserSecurityFile(DataSource database) {
        this(database, NO_BARRIER);
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public FileResult<SecUserData> read(String key) {
        if (!open()) {
            return FileResult.none(FileCondition.NOT_OPEN);
        }
        return found(select(key, ""));
    }

    @Override
    public FileResult<SecUserData> readForUpdate(String key) {
        if (!open()) {
            held = null;
            return FileResult.none(FileCondition.NOT_OPEN);
        }
        Optional<SecUserData> r = select(key, " FOR UPDATE");
        held = r.map(SecUserData::secUsrId).orElse(null);
        return found(r);
    }

    @Override
    public FileCondition rewrite(SecUserData record) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        if (held == null || Comparators.characters().compare(held, record.secUsrId()) != 0) {
            return FileCondition.INVALID_REQUEST;
        }
        int n = jdbc.sql("UPDATE users.usrsec SET sec_usr_fname = :fname, sec_usr_lname = :lname, sec_usr_pwd = :pwd,"
                        + " sec_usr_type = :type, sec_usr_filler = :filler WHERE sec_usr_id = CAST(:id AS char(8))")
                .param("fname", column(record.secUsrFname()))
                .param("lname", column(record.secUsrLname()))
                .param("pwd", column(record.secUsrPwd()))
                .param("type", column(record.secUsrType()))
                .param("filler", column(record.secUsrFiller()))
                .param("id", column(held))
                .update();
        held = null;
        return n == 1 ? FileCondition.NORMAL : FileCondition.NOT_FOUND;
    }

    @Override
    public FileCondition deleteHeld() {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        if (held == null) {
            return FileCondition.INVALID_REQUEST;
        }
        String key = held;
        held = null;
        return deleteRow(key);
    }

    @Override
    public FileCondition delete(String key) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        return deleteRow(SecUserData.key(key));
    }

    @Override
    public FileCondition write(SecUserData record) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        int n = jdbc.sql("INSERT INTO users.usrsec (" + COLUMNS + ") VALUES (:id, :fname, :lname, :pwd, :type, :filler)"
                        + " ON CONFLICT (sec_usr_id) DO NOTHING")
                .param("id", column(record.secUsrId()))
                .param("fname", column(record.secUsrFname()))
                .param("lname", column(record.secUsrLname()))
                .param("pwd", column(record.secUsrPwd()))
                .param("type", column(record.secUsrType()))
                .param("filler", column(record.secUsrFiller()))
                .update();
        return n == 1 ? FileCondition.NORMAL : FileCondition.DUPLICATE_KEY;
    }

    /** STARTBR. The answer STARTBR itself gives is {@link UserBrowse#started()}. */
    @Override
    public UserBrowse startBrowse(String key, StartMode mode) {
        String start = SecUserData.key(key);
        if (!open()) {
            return new UserBrowse(List.of(), -1, FileCondition.NOT_OPEN);
        }
        List<SecUserData> rows = new ArrayList<>(jdbc.sql("SELECT " + COLUMNS + " FROM users.usrsec ORDER BY sec_usr_id")
                .query(UserSecurityFile::row).list());
        rows.sort(KEY_ORDER);
        int i = 0;
        while (i < rows.size() && Comparators.characters().compare(rows.get(i).secUsrId(), start) < 0) {
            i++;
        }
        boolean found = i < rows.size()
                && (mode == StartMode.GREATER_OR_EQUAL || Comparators.characters().compare(rows.get(i).secUsrId(), start) == 0);
        return found ? new UserBrowse(rows, i, FileCondition.NORMAL) : new UserBrowse(List.of(), -1, FileCondition.NOT_FOUND);
    }

    @Override
    public <A> KeyedFile<A, SecUserData> alternatePath(String pathName, Class<A> keyType) {
        throw new IllegalArgumentException(NAME + " has no alternate index path " + pathName);
    }

    /**
     * A browse of USRSEC (STARTBR, READNEXT, READPREV, ENDBR). Besides {@link Browse}, it gives the answer of STARTBR
     * itself, which {@code legacy/app/cbl/COUSR00C.cbl:596-605} tests before any READNEXT; {@link Browse} gives it only
     * at the first {@code next()}. When STARTBR did not answer NORMAL, every READNEXT and READPREV answers what STARTBR
     * answered, as the double of the shared core does.
     */
    public final class UserBrowse implements Browse<SecUserData> {

        private final List<SecUserData> rows;
        private final int start;
        private final FileCondition started;
        private int last = -1;
        private boolean forward = true;
        private boolean closed;

        private UserBrowse(List<SecUserData> rows, int start, FileCondition started) {
            this.rows = rows;
            this.start = start;
            this.started = started;
        }

        /** The answer of STARTBR: NORMAL, NOT_FOUND (nothing qualifies), NOT_OPEN. */
        public FileCondition started() {
            return started;
        }

        @Override
        public FileResult<SecUserData> next() {
            return step(true);
        }

        @Override
        public FileResult<SecUserData> previous() {
            return step(false);
        }

        /** CICS: a READPREV after a READNEXT (or the reverse) returns the record last returned again. */
        private FileResult<SecUserData> step(boolean next) {
            if (closed) {
                return FileResult.none(FileCondition.INVALID_REQUEST);
            }
            if (!open()) {
                return FileResult.none(FileCondition.NOT_OPEN);
            }
            if (started != FileCondition.NORMAL) {
                return FileResult.none(started);
            }
            int i;
            if (last < 0) {
                i = start;
            } else if (next != forward) {
                i = last;
            } else {
                i = next ? last + 1 : last - 1;
            }
            forward = next;
            if (i < 0 || i >= rows.size()) {
                return FileResult.none(FileCondition.END_OF_FILE);
            }
            last = i;
            return FileResult.of(FileCondition.NORMAL, rows.get(i));
        }

        /** ENDBR. */
        @Override
        public void close() {
            closed = true;
        }
    }

    private boolean open() {
        return barrier.isOpenForOnline(NAME);
    }

    private Optional<SecUserData> select(String key, String lock) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM users.usrsec WHERE sec_usr_id = CAST(:id AS char(8))" + lock)
                .param("id", column(SecUserData.key(key)))
                .query(UserSecurityFile::row).optional();
    }

    private FileCondition deleteRow(String key) {
        int n = jdbc.sql("DELETE FROM users.usrsec WHERE sec_usr_id = CAST(:id AS char(8))")
                .param("id", column(key)).update();
        return n == 1 ? FileCondition.NORMAL : FileCondition.NOT_FOUND;
    }

    private static FileResult<SecUserData> found(Optional<SecUserData> r) {
        return r.map(x -> FileResult.of(FileCondition.NORMAL, x)).orElseGet(() -> FileResult.none(FileCondition.NOT_FOUND));
    }

    private static String column(String text) {
        return ColumnText.toColumn(text);
    }

    private static SecUserData row(ResultSet rs, int rowNum) throws SQLException {
        return new SecUserData(text(rs, "sec_usr_id"), text(rs, "sec_usr_fname"), text(rs, "sec_usr_lname"),
                text(rs, "sec_usr_pwd"), text(rs, "sec_usr_type"), text(rs, "sec_usr_filler"));
    }

    private static String text(ResultSet rs, String column) throws SQLException {
        return ColumnText.fromColumn(rs.getString(column));
    }
}
