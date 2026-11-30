package org.carddemo.users.programs;

/** The few COBOL operations on character data the online programs of this module use. */
final class Cobol {

    private Cobol() {
    }

    /** LOW-VALUES in a field of {@code length} characters (X'00', U+0000 as the codec decodes it). */
    static String lowValues(int length) {
        return "\u0000".repeat(length);
    }

    /** SPACES in a field of {@code length} characters. */
    static String spaces(int length) {
        return " ".repeat(length);
    }

    /** MOVE to a PIC X field: left-justified, padded with spaces or truncated on the right. */
    static String move(String value, int length) {
        return value.length() >= length ? value.substring(0, length) : value + spaces(length - value.length());
    }

    /** {@code field = SPACES}: every character a space (a field of length 0 too, as a figurative constant compares). */
    static boolean isSpaces(String field) {
        return field.chars().allMatch(c -> c == ' ');
    }

    /** {@code field = LOW-VALUES}: every character X'00'. */
    static boolean isLowValues(String field) {
        return field.chars().allMatch(c -> c == 0);
    }

    /**
     * FUNCTION UPPER-CASE on single-byte character data: the lowercase letters a to z become A to Z, every other
     * character (digits, blanks, X'00', national characters) is returned unchanged, and the length never changes.
     * Not {@link String#toUpperCase}, which also changes letters outside a-z and can change the length ("ß").
     */
    static String upperCase(String value) {
        char[] c = value.toCharArray();
        for (int i = 0; i < c.length; i++) {
            if (c[i] >= 'a' && c[i] <= 'z') {
                c[i] = (char) (c[i] - 'a' + 'A');
            }
        }
        return new String(c);
    }
}
