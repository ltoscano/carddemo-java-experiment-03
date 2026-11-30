package org.carddemo.cards.data;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.sql.DataSource;
import org.carddemo.sharedcore.codec.ColumnText;
import org.carddemo.sharedcore.compare.Comparators;
import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileBarrier;
import org.carddemo.sharedcore.file.FileCondition;
import org.carddemo.sharedcore.file.FileResult;
import org.carddemo.sharedcore.file.KeyedFile;
import org.carddemo.sharedcore.file.StartMode;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * A keyed file (VSAM KSDS) of context cards kept in a table of the loader, with the semantics of
 * {@link KeyedFile}: the conditions the programs test, key order in EBCDIC (decision S3), duplicates of the
 * non-unique alternate index in insertion order since the last rebuild (S11), the online barrier of the batch
 * window (S5), the FILLER bytes kept (D16).
 *
 * <p>Every statement goes through {@link JdbcTemplate}, so it takes part in the transaction the runtime has opened
 * for the unit of work (online interaction, S13) and is durable at once when there is none (batch step on former
 * VSAM files, F9). A READ UPDATE is {@code SELECT ... FOR UPDATE}: the row stays locked until the end of the
 * transaction. A browse keeps only its position (the last key returned), never a cursor: each READNEXT or READPREV
 * is one query, so changes made between two reads are seen, as they are by a VSAM browse.
 */
final class KeyedTable<R> implements KeyedFile<String, R> {

    private final JdbcTemplate jdbc;
    private final TableLayout<R> t;
    private final String name;
    private final FileBarrier barrier;
    private String held;

    /** {@code barrier} null: a batch step, where the batch window does not apply. */
    KeyedTable(DataSource database, TableLayout<R> layout, String name, FileBarrier barrier) {
        this.jdbc = new JdbcTemplate(database);
        this.t = layout;
        this.name = name;
        this.barrier = barrier;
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

    private String keyExpression() {
        return EbcdicOrder.of(t.keyColumn(), t.keyLength());
    }

    private static String column(String text) {
        return ColumnText.toColumn(text);
    }

    @Override
    public FileResult<R> read(String key) {
        return read(key, "");
    }

    @Override
    public FileResult<R> readForUpdate(String key) {
        FileResult<R> r = read(key, " FOR UPDATE");
        held = r.condition() == FileCondition.NORMAL ? key : null;
        return r;
    }

    private FileResult<R> read(String key, String lock) {
        if (!open()) {
            return FileResult.none(FileCondition.NOT_OPEN);
        }
        List<R> rows = jdbc.query("SELECT " + t.selectList() + " FROM " + t.table() + " WHERE " + t.keyColumn() + " = ?" + lock,
                t.mapper(), column(key));
        return rows.isEmpty() ? FileResult.none(FileCondition.NOT_FOUND) : FileResult.of(FileCondition.NORMAL, rows.get(0));
    }

    /**
     * REWRITE of the record held. The FILLER bytes stay as stored (the record type carries none). When the alternate
     * key changes, the record goes to the end of the duplicates of its new alternate key, as VSAM upgrades a
     * non-unique alternate index (the entry is removed from the old key and added to the new one).
     */
    @Override
    public FileCondition rewrite(R record) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        if (held == null || Comparators.characters().compare(held, t.keyOf().apply(record)) != 0) {
            return FileCondition.INVALID_REQUEST;
        }
        List<String> cols = t.columns().subList(1, t.columns().size());
        Object[] all = values(record);
        List<Object> args = new ArrayList<>(List.of(all).subList(1, all.length));
        args.add(t.alternateKeyOf().apply(record));
        args.add(column(held));
        String sql = "UPDATE " + t.table() + " SET " + String.join(" = ?, ", cols) + " = ?, "
                + TableLayout.SEQUENCE + " = CASE WHEN " + t.alternateColumn() + " = ? THEN " + TableLayout.SEQUENCE
                + " ELSE nextval(pg_get_serial_sequence('" + t.table() + "', '" + TableLayout.SEQUENCE + "')) END"
                + " WHERE " + t.keyColumn() + " = ?";
        held = null;
        return jdbc.update(sql, args.toArray()) == 1 ? FileCondition.NORMAL : FileCondition.NOT_FOUND;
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
        return delete(key);
    }

    @Override
    public FileCondition delete(String key) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        int n = jdbc.update("DELETE FROM " + t.table() + " WHERE " + t.keyColumn() + " = ?", column(key));
        return n == 1 ? FileCondition.NORMAL : FileCondition.NOT_FOUND;
    }

    /** WRITE: a new record goes to the end of the duplicates of its alternate key (the identity of {@code ins_seq}). */
    @Override
    public FileCondition write(R record) {
        if (!open()) {
            return FileCondition.NOT_OPEN;
        }
        List<Object> args = new ArrayList<>(List.of(values(record)));
        args.add(t.fillerOnWrite());
        String marks = String.join(", ", java.util.Collections.nCopies(args.size(), "?"));
        int n = jdbc.update("INSERT INTO " + t.table() + " (" + String.join(", ", t.columns()) + ", " + TableLayout.FILLER
                + ") VALUES (" + marks + ") ON CONFLICT (" + t.keyColumn() + ") DO NOTHING", args.toArray());
        return n == 1 ? FileCondition.NORMAL : FileCondition.DUPLICATE_KEY;
    }

    private Object[] values(R record) {
        Object[] v = t.values().apply(record).clone();
        for (int i = 0; i < v.length; i++) {
            if (v[i] instanceof String s) {
                v[i] = column(s);
            }
        }
        return v;
    }

    @Override
    public Browse<R> startBrowse(String key, StartMode mode) {
        String start = mode == StartMode.EQUAL ? t.keyColumn() + " = ?" : keyExpression() + " >= " + EbcdicOrder.of("?", t.keyLength());
        return new TableBrowse<>(jdbc, t, openness(name), false, List.of(keyExpression()),
                List.of(EbcdicOrder.of("?", t.keyLength())), start, new Object[] {column(key)}, false);
    }

    /** Every record in key order from the first; nothing qualifying is END_OF_FILE, as a sequential READ of an empty file. */
    Browse<R> browseFromTheFirst() {
        return new TableBrowse<>(jdbc, t, openness(name), false, List.of(keyExpression()),
                List.of(EbcdicOrder.of("?", t.keyLength())), "TRUE", new Object[0], true);
    }

    /**
     * The non-unique alternate index of the table, under the name the program uses for it (the CICS path, CARDAIX or
     * CXACAIX, whose barrier is its own: CLOSEFIL closes CXACAIX and CCXREF separately,
     * {@code legacy/app/jcl/CLOSEFIL.jcl:27-29}; or the DD name of a batch program that reads by its alternate key).
     */
    @Override
    @SuppressWarnings("unchecked")
    public <A> KeyedFile<A, R> alternatePath(String pathName, Class<A> keyType) {
        if (keyType != Long.class) {
            throw new IllegalArgumentException(t.table() + ": the alternate key " + t.alternateColumn() + " is a Long, not " + keyType.getName());
        }
        return (KeyedFile<A, R>) new AlternatePath(pathName);
    }

    /** Reads through the alternate index, in the order (alternate key, insertion sequence) of decision S11. */
    private final class AlternatePath implements KeyedFile<Long, R> {

        private final String pathName;

        AlternatePath(String pathName) {
            this.pathName = pathName;
        }

        @Override
        public String name() {
            return pathName;
        }

        /** The first record of the key; DUPLICATE_ALTERNATE_KEY when more records have the same key. */
        @Override
        public FileResult<R> read(Long key) {
            if (!openness(pathName).getAsBoolean()) {
                return FileResult.none(FileCondition.NOT_OPEN);
            }
            List<R> rows = jdbc.query("SELECT " + t.selectList() + " FROM " + t.table() + " WHERE " + t.alternateColumn()
                    + " = ? ORDER BY " + TableLayout.SEQUENCE + " LIMIT 2", t.mapper(), key);
            if (rows.isEmpty()) {
                return FileResult.none(FileCondition.NOT_FOUND);
            }
            return FileResult.of(rows.size() > 1 ? FileCondition.DUPLICATE_ALTERNATE_KEY : FileCondition.NORMAL, rows.get(0));
        }

        @Override
        public Browse<R> startBrowse(Long key, StartMode mode) {
            String start = t.alternateColumn() + (mode == StartMode.EQUAL ? " = ?" : " >= ?");
            return new TableBrowse<>(jdbc, t, openness(pathName), true, List.of(t.alternateColumn(), TableLayout.SEQUENCE),
                    List.of("?", "?"), start, new Object[] {key}, false);
        }

        private UnsupportedOperationException notUsed() {
            return new UnsupportedOperationException(pathName + ": no program of the legacy updates " + t.table()
                    + " through its alternate index; update through the primary key");
        }

        @Override
        public FileResult<R> readForUpdate(Long key) {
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
        public FileCondition delete(Long key) {
            throw notUsed();
        }

        @Override
        public FileCondition write(R record) {
            throw notUsed();
        }

        @Override
        public <B> KeyedFile<B, R> alternatePath(String name, Class<B> keyType) {
            throw new UnsupportedOperationException(pathName + " is already an alternate path");
        }
    }
}
