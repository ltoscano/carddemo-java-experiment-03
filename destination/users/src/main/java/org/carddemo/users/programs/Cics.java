package org.carddemo.users.programs;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.carddemo.sharedcore.file.FileCondition;
import org.carddemo.sharedcore.program.Responses;

/**
 * What the online programs of this module need of CICS besides the contracts: the EIBRESP number of a condition (the
 * programs test {@code WS-RESP-CD} as a number, {@code legacy/app/cbl/COSGN00C.cbl:222-252}), the answer a test forces
 * through {@link Responses}, and the identity of the region (ASSIGN APPLID, SYSID).
 */
final class Cics {

    private Cics() {
    }

    /** DFHRESP values (CICS Application Programming Reference, EIBRESP) of the conditions the programs can meet. */
    static final int NORMAL = 0;
    static final int NOTFND = 13;
    private static final Map<String, Integer> RESP = Map.ofEntries(
            Map.entry("NORMAL", NORMAL), Map.entry("ERROR", 1), Map.entry("NOTFND", NOTFND), Map.entry("DUPREC", 14),
            Map.entry("DUPKEY", 15), Map.entry("INVREQ", 16), Map.entry("IOERR", 17), Map.entry("NOSPACE", 18),
            Map.entry("NOTOPEN", 19), Map.entry("ENDFILE", 20), Map.entry("ILLOGIC", 21), Map.entry("LENGERR", 22),
            Map.entry("PGMIDERR", 27), Map.entry("MAPFAIL", 36), Map.entry("NOTAUTH", 70), Map.entry("DISABLED", 84));

    /**
     * The identity of the region, ASSIGN APPLID (8 characters) and ASSIGN SYSID (4 characters). The legacy names none
     * (no SIT or CSD value in {@code legacy/}); the destination runs one region with these names.
     */
    static final String APPLID = "CARDDEMO";
    static final String SYSID = "CDEM";

    /** The EIBRESP a file adapter's condition stands for. */
    static int resp(FileCondition c) {
        return switch (c) {
            case NORMAL -> NORMAL;
            case NOT_FOUND -> NOTFND;
            case DUPLICATE_KEY -> 14;
            case DUPLICATE_ALTERNATE_KEY -> 15;
            case INVALID_REQUEST -> 16;
            case NOT_OPEN -> 19;
            case END_OF_FILE -> 20;
        };
    }

    /** The EIBRESP of a forced answer: its number, or a condition by name. */
    static int resp(Responses.Forced forced) {
        String r = forced.response().strip();
        if (r.matches("[+-]?\\d+")) {
            return Integer.parseInt(r.startsWith("+") ? r.substring(1) : r);
        }
        String name = r.toUpperCase(java.util.Locale.ROOT).replaceFirst("^DFHRESP\\((.*)\\)$", "$1");
        Integer n = RESP.get(name);
        if (n == null) {
            throw new IllegalArgumentException("forced response " + forced.response() + " is not a CICS condition");
        }
        return n;
    }

    /** RESP2 of a forced answer ({@code detail.RESP2}), 0 when it names none. */
    static int resp2(Optional<Responses.Forced> forced) {
        String v = forced.map(f -> f.detail().get("RESP2")).orElse(null);
        return v != null && v.strip().matches("[+-]?\\d+") ? Integer.parseInt(v.strip().replaceFirst("^\\+", "")) : 0;
    }

    /**
     * A detail of a forced answer that is an area by fields (the INTO area of a RECEIVE, by field name), as
     * {@link Responses.Forced#detail()} carries it: a JSON object of text values. Empty when the detail does not name
     * the area.
     */
    static Map<String, String> area(Optional<Responses.Forced> forced, String areaName) {
        String v = forced.map(f -> f.detail().get(areaName)).orElse(null);
        return v == null ? Map.of() : new FlatObject(v).parse();
    }

    /** A JSON object whose values are text, numbers, booleans or null; nothing nested. */
    private static final class FlatObject {
        private final String s;
        private int i;

        FlatObject(String s) {
            this.s = s;
        }

        Map<String, String> parse() {
            Map<String, String> out = new LinkedHashMap<>();
            expect('{');
            if (peek() == '}') {
                i++;
                return out;
            }
            while (true) {
                String key = string();
                expect(':');
                out.put(key, value());
                char c = next();
                if (c == '}') {
                    return out;
                }
                if (c != ',') {
                    throw error("',' or '}'");
                }
            }
        }

        private String value() {
            char c = peek();
            if (c == '"') {
                return string();
            }
            int start = i;
            while (i < s.length() && ",}".indexOf(s.charAt(i)) < 0) {
                i++;
            }
            String v = s.substring(start, i).strip();
            if (v.isEmpty() || v.startsWith("{") || v.startsWith("[")) {
                throw error("a text, number, boolean or null value");
            }
            return v.equals("null") ? null : v;
        }

        private String string() {
            expect('"');
            StringBuilder b = new StringBuilder();
            while (true) {
                if (i >= s.length()) {
                    throw error("the end of a string");
                }
                char c = s.charAt(i++);
                if (c == '"') {
                    return b.toString();
                }
                if (c != '\\') {
                    b.append(c);
                    continue;
                }
                char e = s.charAt(i++);
                switch (e) {
                    case 'u' -> {
                        b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4;
                    }
                    case 'b' -> b.append('\b');
                    case 'f' -> b.append('\f');
                    case 'n' -> b.append('\n');
                    case 'r' -> b.append('\r');
                    case 't' -> b.append('\t');
                    default -> b.append(e);
                }
            }
        }

        private void expect(char c) {
            if (next() != c) {
                throw error("'" + c + "'");
            }
        }

        private char next() {
            char c = peek();
            i++;
            return c;
        }

        private char peek() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
            if (i >= s.length()) {
                throw error("more text");
            }
            return s.charAt(i);
        }

        private IllegalArgumentException error(String expected) {
            return new IllegalArgumentException("detail is not a flat JSON object: expected " + expected + " at " + i + " in " + s);
        }
    }
}
