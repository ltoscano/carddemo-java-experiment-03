package org.carddemo.cards.data;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileCondition;
import org.carddemo.sharedcore.file.FileResult;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * A browse over a table in the order of a key: STARTBR then READNEXT and READPREV (online), START or OPEN then READ
 * NEXT (batch). It keeps the position (the sort key of the last record returned) and runs one query per read.
 *
 * <ul>
 *   <li>The first read, in either direction, returns the first record that qualifies for the start (GTEQ or
 *       EQUAL); if none qualifies it is NOT_FOUND, and so is every read after it (for a browse from the first
 *       record: END_OF_FILE, as a sequential read of an empty file).</li>
 *   <li>A read in the direction of the previous one returns the record after the last one returned in that
 *       direction; past the end it is END_OF_FILE and the position stays.</li>
 *   <li>A read that changes direction returns the record last returned again
 *       ({@code legacy/app/cbl/COCRDLIC.cbl:1294-1322} relies on it when paging back).</li>
 *   <li>On an alternate index, DUPLICATE_ALTERNATE_KEY says that the record after this one, in the direction of
 *       reading, has the same alternate key (CICS DUPKEY, FILE STATUS 02).</li>
 * </ul>
 */
final class TableBrowse<R> implements Browse<R> {

    private final JdbcTemplate jdbc;
    private final TableLayout<R> t;
    private final BooleanSupplier open;
    private final boolean alternate;
    private final List<String> sortExpressions;
    private final List<String> sortParameters;
    private final String start;
    private final Object[] startArgs;
    private final boolean fromTheFirst;

    private Object[] last;
    private boolean forward = true;
    private boolean nothingQualifies;

    /**
     * @param sortExpressions the sort key of a row (one expression, or alternate key and insertion sequence)
     * @param sortParameters  the same sort key for the values of a position, with {@code ?} for each value
     * @param start           the condition of the first record (GTEQ or EQUAL), with {@code startArgs}
     */
    TableBrowse(JdbcTemplate jdbc, TableLayout<R> layout, BooleanSupplier open, boolean alternate,
            List<String> sortExpressions, List<String> sortParameters, String start, Object[] startArgs, boolean fromTheFirst) {
        this.jdbc = jdbc;
        this.t = layout;
        this.open = open;
        this.alternate = alternate;
        this.sortExpressions = sortExpressions;
        this.sortParameters = sortParameters;
        this.start = start;
        this.startArgs = startArgs;
        this.fromTheFirst = fromTheFirst;
    }

    @Override
    public FileResult<R> next() {
        return step(true);
    }

    @Override
    public FileResult<R> previous() {
        return step(false);
    }

    private record Row<R>(R record, Object[] position, long alternateKey) {
    }

    private FileResult<R> step(boolean next) {
        if (!open.getAsBoolean()) {
            return FileResult.none(FileCondition.NOT_OPEN);
        }
        if (nothingQualifies) {
            return FileResult.none(fromTheFirst ? FileCondition.END_OF_FILE : FileCondition.NOT_FOUND);
        }
        List<Row<R>> rows;
        if (last == null) {
            rows = query(start, startArgs, next);
            if (rows.isEmpty()) {
                nothingQualifies = true;
                return FileResult.none(fromTheFirst ? FileCondition.END_OF_FILE : FileCondition.NOT_FOUND);
            }
        } else {
            String op = next == forward ? (next ? ">" : "<") : (next ? ">=" : "<=");
            String where = "(" + String.join(", ", sortExpressions) + ") " + op + " (" + String.join(", ", sortParameters) + ")";
            rows = query(where, last, next);
        }
        forward = next;
        if (rows.isEmpty()) {
            return FileResult.none(FileCondition.END_OF_FILE);
        }
        Row<R> r = rows.get(0);
        last = r.position();
        boolean duplicateFollows = alternate && rows.size() > 1 && rows.get(1).alternateKey() == r.alternateKey();
        return FileResult.of(duplicateFollows ? FileCondition.DUPLICATE_ALTERNATE_KEY : FileCondition.NORMAL, r.record());
    }

    /**
     * The first rows (two on an alternate index, to see whether the next one has the same key) that satisfy the
     * condition, in the order of reading. The first read of a browse goes forward from the start even when it is a
     * READPREV: it returns the record the start found.
     */
    private List<Row<R>> query(String where, Object[] args, boolean next) {
        boolean ascending = last == null || next;
        List<String> order = new ArrayList<>();
        for (String e : sortExpressions) {
            order.add(e + (ascending ? " ASC" : " DESC"));
        }
        String sql = "SELECT " + t.selectList() + ", " + t.keyColumn() + " FROM " + t.table()
                + " WHERE " + where + " ORDER BY " + String.join(", ", order) + " LIMIT " + (alternate ? 2 : 1);
        int rawKey = t.columns().size() + 2; // after the columns and ins_seq: the key as the column holds it
        return jdbc.query(sql, (rs, i) -> {
            R record = t.mapper().mapRow(rs, i);
            Object[] position = alternate
                    ? new Object[] {rs.getLong(t.alternateColumn()), rs.getLong(TableLayout.SEQUENCE)}
                    : new Object[] {rs.getString(rawKey)};
            return new Row<>(record, position, rs.getLong(t.alternateColumn()));
        }, args);
    }

    @Override
    public void close() {
        // ENDBR: nothing is held between reads.
    }
}
