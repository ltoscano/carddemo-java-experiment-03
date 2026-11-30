package org.carddemo.cards.data;

import java.util.List;
import java.util.function.Function;
import org.springframework.jdbc.core.RowMapper;

/**
 * How one table of the loader ({@code data/tables.json}, migrations V2 and V4) holds the records of one keyed file:
 * the primary key (a character field), the one non-unique alternate key (a numeric field, ordered with the
 * insertion sequence {@code ins_seq}, decision S11), the columns of the record and how a record maps to them.
 *
 * @param table           {@code schema.table}
 * @param keyColumn       the column of the primary key, {@code char(keyLength) COLLATE "C"}
 * @param keyLength       the length of the key field
 * @param alternateColumn the column of the alternate key, numeric
 * @param columns         the columns of the record, in record order, the key first
 * @param mapper          a row of {@code columns} (selected in that order) to a record
 * @param keyOf           the key of a record
 * @param alternateKeyOf  the alternate key of a record
 * @param values          the values of a record for {@code columns}, in that order, text as the column holds it
 * @param fillerOnWrite   the bytes without a column (decision D16) of a record written by {@code write}
 */
record TableLayout<R>(String table, String keyColumn, int keyLength, String alternateColumn, List<String> columns,
        RowMapper<R> mapper, Function<R, String> keyOf, Function<R, Long> alternateKeyOf,
        Function<R, Object[]> values, byte[] fillerOnWrite) {

    /** The column of the bytes without a column (decision D16, migration V4). */
    static final String FILLER = "filler_bytes";

    /** The insertion sequence of the alternate index (decision S11, migration V2). */
    static final String SEQUENCE = "ins_seq";

    TableLayout {
        columns = List.copyOf(columns);
        fillerOnWrite = fillerOnWrite.clone();
    }

    String selectList() {
        return String.join(", ", columns) + ", " + SEQUENCE;
    }
}
