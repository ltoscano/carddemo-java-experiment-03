package org.carddemo.sharedcore.file.table;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileCondition;
import org.carddemo.sharedcore.file.FileResult;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * A browse over a table in the order of a key: STARTBR then READNEXT, READPREV and ENDBR (online), START or OPEN
 * then READ NEXT (batch). It keeps only its position (the key of the last record returned, or alternate key and
 * insertion sequence), never a cursor or a copy, and runs one query per read: a record written or deleted between
 * two reads is seen as a VSAM browse sees it, and no connection is held between the interactions of a
 * pseudo-conversation (decision K11).
 *
 * <ul>
 *   <li>STARTBR answers at once ({@link #started()}): NORMAL when a record qualifies (GTEQ or EQUAL), NOT_FOUND
 *       when none does, NOT_OPEN when the file is closed (decision S5). {@code legacy/app/cbl/COUSR00C.cbl:596-605}
 *       tests that answer before any READNEXT. When it is not NORMAL, every read answers the same.</li>
 *   <li>The first read, in either direction, returns the first record that qualifies for the start: READPREV
 *       right after STARTBR returns the record STARTBR found ({@code COUSR00C.cbl:336-360} pages back so). If none
 *       qualifies any more it is NOT_FOUND, and so is every read after it; for a browse from the first record
 *       (a sequential READ, no STARTBR) it is END_OF_FILE, as on an empty file (decision K6).</li>
 *   <li>A read in the direction of the previous one returns the record after the last one returned; past the end it
 *       is END_OF_FILE and the position stays.</li>
 *   <li>A read that changes direction returns the record last returned again
 *       ({@code legacy/app/cbl/COCRDLIC.cbl:1294-1322} relies on it when paging back).</li>
 *   <li>On an alternate index, DUPLICATE_ALTERNATE_KEY says that the record after this one, in the direction of
 *       reading, has the same alternate key (CICS DUPKEY, FILE STATUS 02; decision K7).</li>
 *   <li>After ENDBR ({@link #close()}) every read is INVALID_REQUEST, as CICS answers a READNEXT without a browse.</li>
 * </ul>
 */
public final class TableBrowse<R> implements Browse<R> {

    /** What a row of the select list gives: a position, or the alternate key of a duplicate. */
    @FunctionalInterface
    interface RowValues {
        List<Object> of(ResultSet rs) throws SQLException;
    }

    /**
     * The order of a browse.
     *
     * @param ofColumns     the sort key of a row (the key parts, or alternate key parts and insertion sequence)
     * @param ofParameters  the same sort key for the values of a position, with {@code ?} for each value
     * @param position      the position of a row, the values {@code ofParameters} takes
     * @param alternateKey  on an alternate index the alternate key of a row, to see duplicates; null otherwise
     */
    record Order(List<String> ofColumns, List<String> ofParameters, RowValues position, RowValues alternateKey) {
    }

    private record Row<R>(R record, List<Object> position, List<Object> alternateKey) {
    }

    private final JdbcTemplate jdbc;
    private final TableLayout<?, R> t;
    private final BooleanSupplier open;
    private final Order order;
    private final String start;
    private final Object[] startArgs;
    private final boolean fromTheFirst;
    private final FileCondition started;

    private List<Object> last;
    private boolean forward = true;
    private boolean nothingQualifies;
    private boolean closed;

    /**
     * @param start     the condition of the first record (GTEQ or EQUAL), with {@code startArgs}
     * @param fromTheFirst a sequential READ from the first record, with no STARTBR: nothing qualifying is
     *                  END_OF_FILE, and nothing is asked of the database before the first read
     */
    TableBrowse(JdbcTemplate jdbc, TableLayout<?, R> layout, BooleanSupplier open, Order order, String start,
            Object[] startArgs, boolean fromTheFirst) {
        this.jdbc = jdbc;
        this.t = layout;
        this.open = open;
        this.order = order;
        this.start = start;
        this.startArgs = startArgs.clone();
        this.fromTheFirst = fromTheFirst;
        if (fromTheFirst) {
            this.started = FileCondition.NORMAL;
        } else if (!open.getAsBoolean()) {
            this.started = FileCondition.NOT_OPEN;
        } else {
            boolean any = !jdbc.queryForList("SELECT 1 FROM " + t.table() + " WHERE " + start + " LIMIT 1", startArgs).isEmpty();
            this.started = any ? FileCondition.NORMAL : FileCondition.NOT_FOUND;
        }
    }

    /** The answer of STARTBR itself: NORMAL, NOT_FOUND (nothing qualifies), NOT_OPEN. NORMAL for a browse from the first record. */
    public FileCondition started() {
        return started;
    }

    @Override
    public FileResult<R> next() {
        return step(true);
    }

    @Override
    public FileResult<R> previous() {
        return step(false);
    }

    private FileResult<R> step(boolean next) {
        if (closed) {
            return FileResult.none(FileCondition.INVALID_REQUEST);
        }
        if (!open.getAsBoolean()) {
            return FileResult.none(FileCondition.NOT_OPEN);
        }
        if (started != FileCondition.NORMAL) {
            return FileResult.none(started);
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
            String where = "(" + String.join(", ", order.ofColumns()) + ") " + op + " (" + String.join(", ", order.ofParameters()) + ")";
            rows = query(where, last.toArray(), next);
        }
        forward = next;
        if (rows.isEmpty()) {
            return FileResult.none(FileCondition.END_OF_FILE);
        }
        Row<R> r = rows.get(0);
        last = r.position();
        boolean duplicateFollows = order.alternateKey() != null && rows.size() > 1 && rows.get(1).alternateKey().equals(r.alternateKey());
        return FileResult.of(duplicateFollows ? FileCondition.DUPLICATE_ALTERNATE_KEY : FileCondition.NORMAL, r.record());
    }

    /**
     * The first rows (two on an alternate index, to see whether the next one has the same key) that satisfy the
     * condition, in the order of reading. The first read of a browse goes forward from the start even when it is a
     * READPREV: it returns the record the start found.
     */
    private List<Row<R>> query(String where, Object[] args, boolean next) {
        boolean ascending = last == null || next;
        List<String> sort = new ArrayList<>();
        for (String e : order.ofColumns()) {
            sort.add(e + (ascending ? " ASC" : " DESC"));
        }
        String sql = "SELECT " + t.selectList() + " FROM " + t.table() + " WHERE " + where + " ORDER BY " + String.join(", ", sort)
                + " LIMIT " + (order.alternateKey() != null ? 2 : 1);
        return jdbc.query(sql, (rs, i) -> new Row<>(t.mapper().mapRow(rs, i), order.position().of(rs),
                order.alternateKey() == null ? null : order.alternateKey().of(rs)), args);
    }

    /** ENDBR: nothing is held between reads; later reads are INVALID_REQUEST. */
    @Override
    public void close() {
        closed = true;
    }
}
