package org.carddemo.users.programs;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * CARDDEMO-COMMAREA, the 160-byte commarea the online programs pass to each other ({@code legacy/app/cpy/COCOM01Y.cpy:19-44}),
 * held by elementary field name as {@link org.carddemo.sharedcore.program.Reply#commarea()} carries it. Each value has the
 * length of its picture.
 *
 * <p>A program that never initialises it (COSGN00C has no VALUE on it and never copies DFHCOMMAREA into it) starts from
 * LOW-VALUES in every field: the model of working storage without VALUE taken in this module (see the pull request of
 * COSGN00C).
 */
final class CardDemoCommarea {

    /** The elementary fields in the order of the copybook, with their lengths (sum 160, LENGTH OF CARDDEMO-COMMAREA). */
    static final Map<String, Integer> FIELDS = fields();

    static final String CDEMO_FROM_TRANID = "CDEMO-FROM-TRANID";
    static final String CDEMO_FROM_PROGRAM = "CDEMO-FROM-PROGRAM";
    static final String CDEMO_USER_ID = "CDEMO-USER-ID";
    static final String CDEMO_USER_TYPE = "CDEMO-USER-TYPE";
    static final String CDEMO_PGM_CONTEXT = "CDEMO-PGM-CONTEXT";

    /** 88 CDEMO-USRTYP-ADMIN VALUE 'A' ({@code COCOM01Y.cpy:27}). */
    static final String USRTYP_ADMIN = "A";

    private final Map<String, String> values = new LinkedHashMap<>();

    CardDemoCommarea() {
        FIELDS.forEach((name, length) -> values.put(name, Cobol.lowValues(length)));
    }

    /** MOVE value TO field: alphanumeric MOVE, padded with spaces or truncated to the length of the field. */
    void move(String field, String value) {
        values.put(field, Cobol.move(value, length(field)));
    }

    String get(String field) {
        return values.get(field);
    }

    /** The fields as the reply carries them. */
    Map<String, String> asMap() {
        return new LinkedHashMap<>(values);
    }

    private static int length(String field) {
        Integer n = FIELDS.get(field);
        if (n == null) {
            throw new IllegalArgumentException(field + " is not a field of CARDDEMO-COMMAREA");
        }
        return n;
    }

    private static Map<String, Integer> fields() {
        Map<String, Integer> f = new LinkedHashMap<>();
        f.put(CDEMO_FROM_TRANID, 4);        // COCOM01Y.cpy:21
        f.put(CDEMO_FROM_PROGRAM, 8);       // :22
        f.put("CDEMO-TO-TRANID", 4);        // :23
        f.put("CDEMO-TO-PROGRAM", 8);       // :24
        f.put(CDEMO_USER_ID, 8);            // :25
        f.put(CDEMO_USER_TYPE, 1);          // :26
        f.put(CDEMO_PGM_CONTEXT, 1);        // :29 PIC 9(01)
        f.put("CDEMO-CUST-ID", 9);          // :33 PIC 9(09)
        f.put("CDEMO-CUST-FNAME", 25);      // :34
        f.put("CDEMO-CUST-MNAME", 25);      // :35
        f.put("CDEMO-CUST-LNAME", 25);      // :36
        f.put("CDEMO-ACCT-ID", 11);         // :38 PIC 9(11)
        f.put("CDEMO-ACCT-STATUS", 1);      // :39
        f.put("CDEMO-CARD-NUM", 16);        // :41 PIC 9(16)
        f.put("CDEMO-LAST-MAP", 7);         // :43
        f.put("CDEMO-LAST-MAPSET", 7);      // :44
        return java.util.Collections.unmodifiableMap(f);
    }
}
