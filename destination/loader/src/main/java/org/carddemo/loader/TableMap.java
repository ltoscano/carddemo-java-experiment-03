package org.carddemo.loader;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The map of the tables of the keyed files: for every column the field it comes from, with offset, length and storage.
 * It is {@code data/tables.json}, written by schema.py together with the migration that creates the tables, and
 * packaged unchanged as the resource {@code /tables.json}: table and record cannot drift apart.
 */
public record TableMap(List<Table> tables) {

    /** A table and the record it holds. */
    public record Table(String entity, String schema, String table, String layout, int recordLength, String sample,
            List<String> keyColumns, List<Column> columns, List<Range> noColumn) {

        public String qualifiedName() {
            return schema + "." + table;
        }

        public Column column(String name) {
            return columns.stream().filter(c -> c.column().equals(name)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(qualifiedName() + " has no column " + name));
        }
    }

    /** A column: the field, where it is in the record, how it is stored ({@code kind}), and its SQL type. */
    public record Column(String column, String field, String type, int offset, int length, String kind, int digits,
            int scale, boolean signed, String sign) {

        public boolean bytes() {
            return type.startsWith("bytea");
        }

        public boolean numeric() {
            return type.startsWith("numeric");
        }
    }

    /** Bytes of the record that have no column (FILLER). */
    public record Range(int offset, int length, String field) {
    }

    public static TableMap fromResource() {
        try (InputStream in = TableMap.class.getResourceAsStream("/tables.json")) {
            if (in == null) {
                throw new IllegalStateException("resource /tables.json not found");
            }
            return parse(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static TableMap parse(InputStream in) {
        JsonNode root = JsonMapper.shared().readTree(in);
        List<Table> tables = new ArrayList<>();
        for (JsonNode t : root.get("tables").values()) {
            List<String> keys = t.get("key_columns").values().stream().map(JsonNode::asString).toList();
            List<Column> columns = t.get("columns").values().stream().map(c -> new Column(c.get("column").asString(),
                    c.get("field").asString(), c.get("type").asString(), c.get("offset").asInt(), c.get("length").asInt(),
                    c.get("kind").asString(), c.path("digits").asInt(0), c.path("scale").asInt(0),
                    c.path("signed").asBoolean(false), c.path("sign").isMissingNode() ? null : c.get("sign").asString()))
                    .toList();
            List<Range> fillers = t.get("no_column").values().stream()
                    .map(r -> new Range(r.get("offset").asInt(), r.get("length").asInt(), r.get("field").asString())).toList();
            JsonNode sample = t.get("sample");
            tables.add(new Table(t.get("entity").asString(), t.get("schema").asString(), t.get("table").asString(),
                    t.get("layout").asString(), t.get("record_length").asInt(),
                    sample == null || sample.isNull() ? null : sample.asString(), keys, columns, fillers));
        }
        return new TableMap(List.copyOf(tables));
    }

    public Table table(String qualifiedName) {
        return tables.stream().filter(t -> t.qualifiedName().equals(qualifiedName)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no table " + qualifiedName + " in tables.json"));
    }
}
