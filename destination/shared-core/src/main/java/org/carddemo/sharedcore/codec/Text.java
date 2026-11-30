package org.carddemo.sharedcore.codec;

/**
 * Alphanumeric fields: what a MOVE leaves in the field, and the bytes in the code page of the data ({@link CodePage}:
 * every byte maps to one character and back, so a record decoded and encoded again is byte-identical).
 */
public final class Text {

    private Text() {
    }

    /**
     * MOVE to an alphanumeric field: padded with spaces on the right and truncated on the right; with
     * {@code JUST RIGHT} ({@code legacy/app/cbl/COMEN01C.cbl:45}) padded on the left and truncated on the left.
     */
    public static String move(String value, FieldType target) {
        int n = target.picture().length();
        if (value.length() >= n) {
            return target.justifiedRight() ? value.substring(value.length() - n) : value.substring(0, n);
        }
        String pad = " ".repeat(n - value.length());
        return target.justifiedRight() ? pad + value : value + pad;
    }

    public static byte[] encode(String value, FieldType target, CodePage codePage) {
        if (value.length() != target.picture().length()) {
            throw new IllegalArgumentException("length " + value.length() + " for a field of " + target.picture().length() + ": use move first");
        }
        return codePage.encode(value);
    }

    public static String decode(byte[] bytes, CodePage codePage) {
        return codePage.decode(bytes);
    }
}
