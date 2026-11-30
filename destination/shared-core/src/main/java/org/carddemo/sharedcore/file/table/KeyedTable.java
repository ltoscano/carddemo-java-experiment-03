package org.carddemo.sharedcore.file.table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.sql.DataSource;
import org.carddemo.sharedcore.codec.ColumnText;
import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileBarrier;
import org.carddemo.sharedcore.file.FileCondition;
import org.carddemo.sharedcore.file.FileResult;
import org.carddemo.sharedcore.file.KeyedFile;
import org.carddemo.sharedcore.file.StartMode;
import org.carddemo.sharedcore.file.table.TableLayout.AlternateIndex;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * A keyed file (VSAM KSDS) kept in a table of the loader, with the semantics of {@link KeyedFile}: the conditions
 * the programs test, key order in EBCDIC for character fields and by value for unsigned numeric ones (decision S3,
 * {@link TableKey}), duplicates of the non-unique alternate index in insertion order since the last rebuild (S11),
 * the online barrier of the batch window (S5), the FILLER bytes kept (D16, K4). The one implementation of
 * {@link KeyedFile} on PostgreSQL for every context (decision M44): a context describes its table in a
 * {@link TableLayout} and builds one of these under the name its program uses for the file.
 *
 * <p>Every statement goes through {@link JdbcTemplate}, so it takes part in the transaction the runtime has opened
 * for the unit of work ({@link org.carddemo.sharedcore.uow.UnitOfWorkPolicy#ONLINE_INTERACTION}, S13) and is
 * durable at once when there is none ({@link org.carddemo.sharedcore.uow.UnitOfWorkPolicy#BATCH_STEP_FILES}, F9).
 * A READ UPDATE is {@code SELECT ... FOR UPDATE}: the row stays locked until the end of the transaction. A WRITE of
 * an existing key is {@code ON CONFLICT DO NOTHING}, so that it does not abort the unit of work the program goes on
 * with ({@code legacy/app/cbl/COUSR01C.cbl:260-268} sends a message after DUPREC and goes on; decision U5). A
 * browse keeps only its position ({@link TableBrowse}, K11).
 *
 * <p>READ UPDATE holds one record: a second READ UPDATE replaces the hold, and REWRITE or DELETE of another key than
 * the one held is INVALID_REQUEST (decision U6). Through an alternate path a program reads and browses only: no
 * program of the legacy updates through one (decision K8), and such an update is refused.
 */
public final class KeyedTable<K, R> implements KeyedFile<K, R> {

    private final JdbcTemplate jdbc;
    private final TableLayout<K, R> t;
    private final String name;
    private final FileBarrier barrier;
    private List<Object> held;

    /**
     * @param name    the name the program uses for the file: the DD name of a batch step (CARDFILE), the CICS file
     *                name of an online task (CARDDAT); the barrier of S5 closes files by this name
     * @param barrier the barrier of the batch window for an online task; null for a batch step, where it does not
     *                apply
     */
    public KeyedTable(DataSource database, TableLayout<K, R> layout, String name, FileBarrier barrier) {
        this.jdbc = new JdbcTemplate(database);
        this.t = layout;
        this.name = name;
        this.barrier = barrier;
    }

    /**
     * Every record of a file in key order from the first, as a sequential READ (ACCESS SEQUENTIAL, no START) reads
     * it: END_OF_FILE at the end, and at once on an empty file (decision K6).
     */
    public static <K, R> TableBrowse<R> fromTheFirst(KeyedFile<K, R> file) {
        if (!(file instanceof KeyedTable<K, R> table)) {
            throw new IllegalArgumentException(file.name() + " is not a keyed file on a table");
        }
        return table.browseFromTheFirst();
    }

    @Override
    public String name() {
        return name;
    }

    private BooleanSupplier openness(String fileName) {
        return barrier == null ? () -> true : () -> barrier.isOpenForOnline(fileName);
    }

    private boolean open() {
        return openness(name).getAsBoolean();
    }

    @Override
    public FileResult<R> read(K key) {
        return read(key, "");
    }

    @Override
    public FileResult<R> readForUpdate(K key) {
        FileResult<R> r = read(key, " FOR UPDATE");
        held = r.condition() == FileCondition.NORMAL ? t.key().normalize(key) : null;
        return r;
    }

    private FileResult<R> read(K key, String lock) {
        if (!open()) {
            return FileResult.none(FileCondition.NOT_OPEN);
        }
        List<R> rows = jdbc.query("SELECT " + t.selectList() + " FROM " + t.table() + " WHERE " + t.key().equalToParameters() + lock,
                t.mapper(), t.key().toColumns(key).toArray());
        return rows.isEmpty() ? FileResult.none(FileCondition.NOT_FOUND) : FileResult.of(FileCondition.NORMAL, rows.get(0));
    }

    /**
     * REWRITE of the record held. The FILLER bytes stay as stored (the record type carries none). When the alternate
     * key changes, the record goes to the end of the duplicates of its new alternate key, as VSAM upgrades a
     * non-unique alternate index (the entry is removed from the old key and added to the new one; decision K5).
     */
    @Override
    public FileCondition rewrite(R record) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        if (held == null || t.key().layout().compare(held, t.key().normalize(t.keyOf().apply(record))) != 0) {
            return FileCondition.INVALID_REQUEST;
        }
        Object[] all = values(record);
        List<String> set = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        for (int i : t.nonKeyColumns()) {
            set.add(t.columns().get(i) + " = ?");
            args.add(all[i]);
        }
        if (t.alternate() != null) {
            set.add(TableLayout.SEQUENCE + " = CASE WHEN " + t.alternate().key().equalToParameters() + " THEN " + TableLayout.SEQUENCE
                    + " ELSE nextval(pg_get_serial_sequence('" + t.table() + "', '" + TableLayout.SEQUENCE + "')) END");
            args.addAll(alternateColumns(t.alternate(), record));
        }
        args.addAll(columnsOf(held));
        held = null;
        int n = jdbc.update("UPDATE " + t.table() + " SET " + String.join(", ", set) + " WHERE " + t.key().equalToParameters(), args.toArray());
        return n == 1 ? FileCondition.NORMAL : FileCondition.NOT_FOUND;
    }

    private static <A, R> List<Object> alternateColumns(AlternateIndex<A, R> index, R record) {
        return index.key().toColumns(index.keyOf().apply(record));
    }

    private List<Object> columnsOf(List<Object> normalized) {
        List<Object> out = new ArrayList<>();
        for (int i = 0; i < normalized.size(); i++) {
            out.add(t.key().parts().get(i).toColumn(normalized.get(i)));
        }
        return out;
    }

    @Override
    public FileCondition deleteHeld() {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        if (held == null) {
            return FileCondition.INVALID_REQUEST;
        }
        List<Object> key = held;
        held = null;
        return deleteRow(columnsOf(key));
    }

    @Override
    public FileCondition delete(K key) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        return deleteRow(t.key().toColumns(key));
    }

    private FileCondition deleteRow(List<Object> keyColumns) {
        int n = jdbc.update("DELETE FROM " + t.table() + " WHERE " + t.key().equalToParameters(), keyColumns.toArray());
        return n == 1 ? FileCondition.NORMAL : FileCondition.NOT_FOUND;
    }

    /** WRITE: NORMAL, or DUPLICATE_KEY without changing anything; a new record goes to the end of the duplicates of its alternate key. */
    @Override
    public FileCondition write(R record) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        t.key().normalize(t.keyOf().apply(record));
        List<String> columns = new ArrayList<>(t.columns());
        List<Object> args = new ArrayList<>(List.of(values(record)));
        if (t.fillerOnWrite() != null) {
            columns.add(TableLayout.FILLER);
            args.add(t.fillerOnWrite());
        }
        String marks = String.join(", ", Collections.nCopies(args.size(), "?"));
        int n = jdbc.update("INSERT INTO " + t.table() + " (" + String.join(", ", columns) + ") VALUES (" + marks + ")"
                + " ON CONFLICT (" + String.join(", ", t.key().columns()) + ") DO NOTHING", args.toArray());
        return n == 1 ? FileCondition.NORMAL : FileCondition.DUPLICATE_KEY;
    }

    private Object[] values(R record) {
        Object[] v = t.values().apply(record).clone();
        if (v.length != t.columns().size()) {
            throw new IllegalArgumentException(t.table() + ": " + v.length + " values for " + t.columns().size() + " columns");
        }
        for (int i = 0; i < v.length; i++) {
            if (v[i] instanceof String s) {
                v[i] = ColumnText.toColumn(s);
            }
        }
        return v;
    }

    /** STARTBR / START on the primary key; the answer of STARTBR is {@link TableBrowse#started()}. */
    @Override
    public TableBrowse<R> startBrowse(K key, StartMode mode) {
        List<Object> values = t.key().toColumns(key);
        String start = mode == StartMode.EQUAL ? t.key().equalToParameters()
                : "(" + String.join(", ", t.key().orderOfColumns()) + ") >= (" + String.join(", ", t.key().orderOfParameters()) + ")";
        return new TableBrowse<>(jdbc, t, openness(name), primaryOrder(), start, values.toArray(), false);
    }

    /** Every record in key order from the first; nothing qualifying is END_OF_FILE, as a sequential READ of an empty file. */
    @Override
    public TableBrowse<R> browseFromTheFirst() {
        return new TableBrowse<>(jdbc, t, openness(name), primaryOrder(), "TRUE", new Object[0], true);
    }

    private TableBrowse.Order primaryOrder() {
        return new TableBrowse.Order(t.key().orderOfColumns(), t.key().orderOfParameters(), t.key()::fromRow, null);
    }

    /**
     * The non-unique alternate index of the table, under the name the program uses for it (the CICS path, CARDAIX or
     * CXACAIX, whose barrier is its own: CLOSEFIL closes CXACAIX and CCXREF separately,
     * {@code legacy/app/jcl/CLOSEFIL.jcl:27-29}, decision K10; or the DD name of a batch program that reads by its
     * alternate key). {@code keyType} must be the class of the alternate key of the layout.
     */
    @Override
    public <A> KeyedFile<A, R> alternatePath(String pathName, Class<A> keyType) {
        if (t.alternate() == null) {
            throw new IllegalArgumentException(name + " (" + t.table() + ") has no alternate index path " + pathName);
        }
        return path(t.alternate(), pathName, keyType);
    }

    private <B, A> KeyedFile<A, R> path(AlternateIndex<B, R> index, String pathName, Class<A> keyType) {
        if (keyType != index.key().type()) {
            throw new IllegalArgumentException(t.table() + ": the alternate key " + index.key().columns() + " is a "
                    + index.key().type().getName() + ", not " + keyType.getName());
        }
        @SuppressWarnings("unchecked")
        KeyedFile<A, R> path = (KeyedFile<A, R>) new AlternatePath<>(index, pathName);
        return path;
    }

    /** Reads through the alternate index, in the order (alternate key, insertion sequence) of decision S11. */
    private final class AlternatePath<A> implements KeyedFile<A, R> {

        private final AlternateIndex<A, R> index;
        private final String pathName;

        AlternatePath(AlternateIndex<A, R> index, String pathName) {
            this.index = index;
            this.pathName = pathName;
        }

        @Override
        public String name() {
            return pathName;
        }

        /** The first record of the key; DUPLICATE_ALTERNATE_KEY when more records have the same key. */
        @Override
        public FileResult<R> read(A key) {
            if (!openness(pathName).getAsBoolean()) {
                return FileResult.none(FileCondition.NOT_OPEN);
            }
            List<R> rows = jdbc.query("SELECT " + t.selectList() + " FROM " + t.table() + " WHERE " + index.key().equalToParameters()
                    + " ORDER BY " + TableLayout.SEQUENCE + " LIMIT 2", t.mapper(), index.key().toColumns(key).toArray());
            if (rows.isEmpty()) {
                return FileResult.none(FileCondition.NOT_FOUND);
            }
            return FileResult.of(rows.size() > 1 ? FileCondition.DUPLICATE_ALTERNATE_KEY : FileCondition.NORMAL, rows.get(0));
        }

        @Override
        public TableBrowse<R> startBrowse(A key, StartMode mode) {
            List<Object> values = index.key().toColumns(key);
            String start = mode == StartMode.EQUAL ? index.key().equalToParameters()
                    : "(" + String.join(", ", index.key().orderOfColumns()) + ") >= (" + String.join(", ", index.key().orderOfParameters()) + ")";
            List<String> ofColumns = new ArrayList<>(index.key().orderOfColumns());
            ofColumns.add(TableLayout.SEQUENCE);
            List<String> ofParameters = new ArrayList<>(index.key().orderOfParameters());
            ofParameters.add("?");
            TableBrowse.Order order = new TableBrowse.Order(ofColumns, ofParameters, rs -> {
                List<Object> position = index.key().fromRow(rs);
                position.add(rs.getLong(TableLayout.SEQUENCE));
                return position;
            }, index.key()::fromRow);
            return new TableBrowse<>(jdbc, t, openness(pathName), order, start, values.toArray(), false);
        }

        private UnsupportedOperationException notUsed() {
            return new UnsupportedOperationException(pathName + ": no program of the legacy updates " + t.table()
                    + " through its alternate index; update through the primary key");
        }

        @Override
        public FileResult<R> readForUpdate(A key) {
            throw notUsed();
        }

        @Override
        public FileCondition rewrite(R record) {
            throw notUsed();
        }

        @Override
        public FileCondition deleteHeld() {
            throw notUsed();
        }

        @Override
        public FileCondition delete(A key) {
            throw notUsed();
        }

        @Override
        public FileCondition write(R record) {
            throw notUsed();
        }

        @Override
        public <B> KeyedFile<B, R> alternatePath(String other, Class<B> keyType) {
            throw new UnsupportedOperationException(pathName + " is already an alternate path");
        }
    }
}
