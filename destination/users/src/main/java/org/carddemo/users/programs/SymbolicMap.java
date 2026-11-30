package org.carddemo.users.programs;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A symbolic map of BMS ({@code COPY <mapset>}): the input structure {@code <map>I} and the output structure
 * {@code <map>O} that REDEFINES it, so one value per named field serves both, as in the legacy. A value received
 * stays in the field and is sent back unless the program moves something else into it. Each field also has its
 * length subfield (L), which the program sets to -1 to put the cursor on the field (symbolic cursor positioning,
 * SEND MAP ... CURSOR). Attribute bytes are not modelled: COSGN00C never sets them.
 */
final class SymbolicMap {

    private final String mapset;
    private final String map;
    private final Map<String, Integer> lengths;
    private final Map<String, String> values = new LinkedHashMap<>();
    private final Map<String, Integer> lengthFields = new LinkedHashMap<>();

    /**
     * @param lengths the named fields of the map in the order of the copybook, with their lengths; every field starts
     *                at LOW-VALUES and its L at 0, the model of working storage without VALUE of this module
     */
    SymbolicMap(String mapset, String map, Map<String, Integer> lengths) {
        this.mapset = mapset;
        this.map = map;
        this.lengths = lengths;
        lowValues();
    }

    String mapset() {
        return mapset;
    }

    String map() {
        return map;
    }

    /** MOVE LOW-VALUES TO {@code <map>O}: every field and every L (binary zero). */
    void lowValues() {
        lengths.forEach((f, n) -> {
            values.put(f, Cobol.lowValues(n));
            lengthFields.put(f, 0);
        });
    }

    /** MOVE value TO {@code <field>O} (or {@code I}): alphanumeric MOVE to the length of the field. */
    void move(String field, String value) {
        values.put(field, Cobol.move(value, length(field)));
    }

    /** The first {@code n} characters of the field replaced, the rest kept: what a command writing a shorter area leaves. */
    void overlay(String field, String value) {
        String old = values.get(field);
        values.put(field, value + old.substring(Math.min(value.length(), length(field))));
    }

    String get(String field) {
        return values.get(field);
    }

    /** MOVE n TO {@code <field>L}. */
    void setLength(String field, int n) {
        length(field);
        lengthFields.put(field, n);
    }

    /**
     * RECEIVE MAP: each named field takes what the terminal sent for it, left-justified and padded with blanks
     * (DFHMDF JUSTIFY default (LEFT,BLANK)), its L the length received; a field the terminal did not send is set to
     * LOW-VALUES and its L to 0.
     */
    void receive(Map<String, String> sent) {
        lengths.forEach((f, n) -> {
            String v = sent.get(f);
            if (v == null) {
                values.put(f, Cobol.lowValues(n));
                lengthFields.put(f, 0);
            } else {
                values.put(f, Cobol.move(v, n));
                lengthFields.put(f, Math.min(v.length(), n));
            }
        });
    }

    /**
     * Fields of the input structure set by name as a test states them after a command ({@code USERID} or
     * {@code USERIDI}); a name that is not a field of the map is refused.
     */
    void setInput(Map<String, String> fields) {
        fields.forEach((name, v) -> {
            String f = lengths.containsKey(name) ? name
                    : name.endsWith("I") && lengths.containsKey(name.substring(0, name.length() - 1)) ? name.substring(0, name.length() - 1) : null;
            if (f == null) {
                throw new IllegalArgumentException(name + " is not a field of map " + map);
            }
            move(f, v == null ? Cobol.lowValues(length(f)) : v);
        });
    }

    /** The output fields as SEND MAP sends them, by name. */
    Map<String, String> output() {
        return new LinkedHashMap<>(values);
    }

    /** Symbolic cursor positioning: the first field, in the order of the map, whose L is -1. */
    Optional<String> cursor() {
        return lengthFields.entrySet().stream().filter(e -> e.getValue() == -1).map(Map.Entry::getKey).findFirst();
    }

    private int length(String field) {
        Integer n = lengths.get(field);
        if (n == null) {
            throw new IllegalArgumentException(field + " is not a field of map " + map);
        }
        return n;
    }
}
