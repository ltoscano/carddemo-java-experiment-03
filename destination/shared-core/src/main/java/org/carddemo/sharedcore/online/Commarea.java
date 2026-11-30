package org.carddemo.sharedcore.online;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.carddemo.sharedcore.codec.FieldType;
import org.carddemo.sharedcore.codec.Text;
import org.carddemo.sharedcore.codec.Usage;

/**
 * A communication area held by elementary field name, as {@link org.carddemo.sharedcore.program.Task#commarea()} gives
 * it and {@link org.carddemo.sharedcore.program.Reply#commarea()} carries it (decision P2). Its {@link Layout} is the
 * list of elementary fields in the order of the copybook: {@link CardDemoCommarea#LAYOUT} for {@code CARDDEMO-COMMAREA}
 * ({@code legacy/app/cpy/COCOM01Y.cpy:19-44}), extended by a program with the fields it writes after the {@code COPY}
 * ({@code legacy/app/cbl/COTRN00C.cbl:60-70}, {@code COPAUS1C.cbl:109-121}) or with an area of its own sent after it
 * ({@code COCRDUPC.cbl:396-400}).
 *
 * <p>Values are text as the legacy field holds it: a PIC X field padded with spaces to its length; an unsigned DISPLAY
 * numeric field its digits with leading zeros ({@code CDEMO-ACCT-ID}, 11 digits); a signed or binary numeric field
 * ({@code CDEMO-CPVD-PAGE-NUM PIC S9(04) COMP}) the plain decimal value ({@code 1}, {@code -3}), the form in which the
 * scenarios state it. An element of an OCCURS is named {@code NAME(i)}, from 1, as the scenarios name it.
 *
 * <p>A new area holds each field's VALUE clause, or LOW-VALUES where it has none (working storage without VALUE,
 * the model taken by the translations). {@link #receive} is {@code MOVE DFHCOMMAREA(1:EIBCALEN) TO ...}: the fields the
 * task received take their value, the others keep theirs (a commarea given by field cannot be shorter than its copybook).
 * {@link #initialize} is {@code INITIALIZE}: PIC X to spaces, numeric to zero, VALUE clauses not applied.
 */
public final class Commarea {

    /** One elementary field: name, type, VALUE clause (null when none). */
    public record Field(String name, FieldType type, String value) {

        /** {@code PIC X(length)}, no VALUE. */
        public static Field alphanumeric(String name, int length) {
            return new Field(name, FieldType.alphanumeric(length, false), null);
        }

        /** A field of any picture and usage ({@code "9(08)"}, {@code "S9(04)"} with {@link Usage#COMP}), no VALUE. */
        public static Field of(String name, String picture, Usage usage) {
            return new Field(name, FieldType.of(picture, usage), null);
        }

        /** The same field with a VALUE clause, as the field holds it. */
        public Field withValue(String v) {
            return new Field(name, type, v);
        }

        /** {@code OCCURS n TIMES}: the elements {@code NAME(1)} to {@code NAME(n)}. */
        public List<Field> occurs(int n) {
            List<Field> out = new ArrayList<>();
            for (int i = 1; i <= n; i++) {
                out.add(new Field(name + "(" + i + ")", type, value));
            }
            return out;
        }
    }

    /** The elementary fields of an area, in order. */
    public record Layout(List<Field> fields) {

        public Layout {
            fields = List.copyOf(fields);
            Map<String, Boolean> seen = new LinkedHashMap<>();
            for (Field f : fields) {
                if (seen.put(f.name(), true) != null) {
                    throw new IllegalArgumentException("field " + f.name() + " twice in a commarea layout");
                }
            }
        }

        /** This layout followed by more fields (the program's own, after the copybook). */
        public Layout with(List<Field> more) {
            List<Field> all = new ArrayList<>(fields);
            all.addAll(more);
            return new Layout(all);
        }

        /** {@link #with(List)} for single fields. */
        public Layout with(Field... more) {
            return with(List.of(more));
        }

        /** LENGTH OF the area: the bytes of its fields. */
        public int byteLength() {
            return fields.stream().mapToInt(f -> f.type().byteLength()).sum();
        }

        /** A new area of this layout (VALUE clauses, LOW-VALUES elsewhere). */
        public Commarea newArea() {
            return new Commarea(this);
        }
    }

    private final Layout layout;
    private final Map<String, Field> byName = new LinkedHashMap<>();
    private final Map<String, String> values = new LinkedHashMap<>();

    private Commarea(Layout layout) {
        this.layout = layout;
        for (Field f : layout.fields()) {
            byName.put(f.name(), f);
            values.put(f.name(), f.value() != null ? f.value() : Text.lowValues(textLength(f)));
        }
    }

    public Layout layout() {
        return layout;
    }

    /** The value of a field as the area holds it. */
    public String get(String field) {
        field(field);
        return values.get(field);
    }

    /** A condition name (88): the field holds {@code value}, compared after padding a PIC X value to the field. */
    public boolean is(String field, String value) {
        Field f = field(field);
        return values.get(field).equals(f.type().picture().alphanumeric() ? Text.move(value, f.type()) : value);
    }

    /**
     * MOVE text TO field. A PIC X field takes it padded or truncated (alphanumeric MOVE); a numeric field takes it as the
     * field holds it, unchanged (use {@link #setNumber} for a numeric MOVE).
     */
    public void move(String field, String value) {
        Field f = field(field);
        values.put(field, f.type().picture().alphanumeric() ? Text.move(value, f.type()) : value);
    }

    /**
     * MOVE number TO a numeric field: truncated to the digits of the picture on the left and to its scale on the right,
     * as a numeric MOVE does; the sign is lost in an unsigned field. Written in the text form of the class description.
     */
    public void setNumber(String field, BigDecimal value) {
        Field f = field(field);
        var p = f.type().picture();
        if (p.alphanumeric()) {
            throw new IllegalArgumentException(field + " is not numeric");
        }
        BigInteger unscaled = value.setScale(p.scale(), java.math.RoundingMode.DOWN).unscaledValue();
        BigInteger mod = BigInteger.TEN.pow(p.digits());
        BigInteger kept = unscaled.abs().mod(mod);
        boolean negative = p.signed() && unscaled.signum() < 0 && kept.signum() != 0;
        if (f.type().usage() == Usage.DISPLAY && !p.signed()) {
            String digits = kept.toString();
            values.put(field, "0".repeat(p.digits() - digits.length()) + digits);
        } else {
            values.put(field, new BigDecimal(negative ? kept.negate() : kept, p.scale()).toPlainString());
        }
    }

    /** The numeric value of a field; refused when it does not hold a number (test {@link #isNumeric} first, as COBOL does). */
    public BigDecimal number(String field) {
        Field f = field(field);
        if (!isNumeric(field)) {
            throw new IllegalStateException(field + " does not hold a number: \"" + values.get(field) + "\"");
        }
        var p = f.type().picture();
        String v = values.get(field);
        if (f.type().usage() == Usage.DISPLAY && !p.signed()) {
            return new BigDecimal(new BigInteger(v), p.scale());
        }
        return new BigDecimal(v).setScale(p.scale());
    }

    /** {@code field IS NUMERIC}, for the text forms of the class description. */
    public boolean isNumeric(String field) {
        Field f = field(field);
        String v = values.get(field);
        if (f.type().picture().alphanumeric()) {
            return !v.isEmpty() && v.chars().allMatch(c -> c >= '0' && c <= '9');
        }
        if (f.type().usage() == Usage.DISPLAY && !f.type().picture().signed()) {
            return v.length() == f.type().picture().digits() && v.chars().allMatch(c -> c >= '0' && c <= '9');
        }
        return v.matches("[+-]?\\d+(\\.\\d+)?");
    }

    /** INITIALIZE the whole area: PIC X fields to spaces, numeric fields to zero. */
    public void initialize() {
        for (Field f : layout.fields()) {
            initialize(f);
        }
    }

    /** INITIALIZE the fields named (the elements of an OCCURS by their names). */
    public void initialize(String... fields) {
        for (String name : fields) {
            initialize(field(name));
        }
    }

    private void initialize(Field f) {
        if (f.type().picture().alphanumeric()) {
            values.put(f.name(), Text.spaces(f.type().picture().length()));
        } else {
            setNumber(f.name(), BigDecimal.ZERO);
        }
    }

    /**
     * {@code MOVE DFHCOMMAREA(1:EIBCALEN) TO} the area: each field the task received takes its value (a PIC X field
     * padded to its length, a numeric field as received); fields it did not receive keep theirs. A received field that is
     * not in the layout is ignored: it belongs to an area this program does not describe.
     */
    public void receive(Map<String, String> received) {
        received.forEach((name, v) -> {
            if (byName.containsKey(name) && v != null) {
                move(name, v);
            }
        });
    }

    /** The fields as a reply carries them, in the order of the layout. */
    public Map<String, String> asMap() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    private Field field(String name) {
        Field f = byName.get(name);
        if (f == null) {
            throw new IllegalArgumentException(name + " is not a field of this commarea");
        }
        return f;
    }

    /** Characters of the text form of a field before anything is moved to it: the length of a DISPLAY field. */
    private static int textLength(Field f) {
        return f.type().picture().length();
    }
}
