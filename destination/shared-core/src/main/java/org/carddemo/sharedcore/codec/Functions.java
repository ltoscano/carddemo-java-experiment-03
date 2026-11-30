package org.carddemo.sharedcore.codec;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Clock;
import java.time.ZonedDateTime;

/**
 * The intrinsic functions of COBOL that the programs apply to character data and to the clock, with the semantics of
 * the legacy rather than of Java.
 *
 * <ul>
 *   <li>{@code FUNCTION UPPER-CASE} on single-byte character data ({@code legacy/app/cbl/COSGN00C.cbl:132-135},
 *       {@code COCRDUPC.cbl:680-681}): the lowercase letters a to z become A to Z and nothing else changes, the length
 *       never changes. {@link String#toUpperCase} is not that: it also changes letters outside a-z and can change the
 *       length ("ß" becomes "SS").</li>
 *   <li>{@code FUNCTION CURRENT-DATE}: 21 characters, {@code YYYYMMDDhhmmsshh} then the offset from UTC as
 *       {@code +hhmm} or {@code -hhmm} (COBOL 2002, 15.12; Enterprise COBOL Language Reference, CURRENT-DATE). The
 *       programs move it to {@code WS-CURDATE-DATA} of {@code legacy/app/cpy/CSDAT01Y.cpy:18-29}, which keeps the
 *       first 16.</li>
 *   <li>{@code FUNCTION TRIM}, {@code FUNCTION LENGTH}, {@code FUNCTION NUMVAL}, {@code FUNCTION NUMVAL-C} (issue #85):
 *       see each method. Their expected values come from executing COBOL: the program
 *       {@code src/test/resources/functions/FUNCS.cbl}, run in the reference image with the options of the reference
 *       runs, and its output {@code functions/output.txt}, read by {@code FunctionsReferenceTest}.</li>
 * </ul>
 */
public final class Functions {

    private Functions() {
    }

    /** FUNCTION UPPER-CASE: a-z to A-Z, every other character unchanged. */
    public static String upperCase(String value) {
        char[] c = value.toCharArray();
        for (int i = 0; i < c.length; i++) {
            if (c[i] >= 'a' && c[i] <= 'z') {
                c[i] = (char) (c[i] - 'a' + 'A');
            }
        }
        return new String(c);
    }

    /** FUNCTION CURRENT-DATE at the instant of {@code clock}, in its zone: {@code YYYYMMDDhhmmsshh+hhmm}. */
    public static String currentDate(Clock clock) {
        ZonedDateTime t = ZonedDateTime.now(clock);
        int offsetMinutes = t.getOffset().getTotalSeconds() / 60;
        int abs = Math.abs(offsetMinutes);
        return pad(t.getYear(), 4) + pad(t.getMonthValue(), 2) + pad(t.getDayOfMonth(), 2)
                + pad(t.getHour(), 2) + pad(t.getMinute(), 2) + pad(t.getSecond(), 2) + pad(t.getNano() / 10_000_000, 2)
                + (offsetMinutes < 0 ? "-" : "+") + pad(abs / 60, 2) + pad(abs % 60, 2);
    }

    /**
     * FUNCTION TRIM(argument), without LEADING or TRAILING: the argument without its leading and trailing spaces. Only
     * the space is removed (LOW-VALUES stay); an argument of spaces only gives a value of length 0, so that
     * {@code FUNCTION LENGTH(FUNCTION TRIM(x)) = 0} holds for a blank x, as the programs test it
     * ({@code legacy/app/cbl/COACTUPC.cbl:1833-1834}, {@code COCRDUPC.cbl:828}, {@code COTRTUPC.cbl:858-859}). The
     * argument is the field as the program passes it: whole ({@code COTRTUPC.cbl:671}) or reference-modified
     * ({@code WS-EDIT-ALPHANUM-ONLY(1:WS-EDIT-ALPHANUM-LENGTH)}, {@code COACTUPC.cbl:1834}), the caller cuts it.
     * TRIM LEADING and TRIM TRAILING are not here: no program of the legacy uses them.
     */
    public static String trim(String argument) {
        int from = 0;
        int to = argument.length();
        while (from < to && argument.charAt(from) == ' ') {
            from++;
        }
        while (to > from && argument.charAt(to - 1) == ' ') {
            to--;
        }
        return argument.substring(from, to);
    }

    /**
     * FUNCTION LENGTH(argument) of an alphanumeric argument: its number of characters; of a field, the length of its
     * picture ({@code FUNCTION LENGTH(WS-INFO-MSG)}, {@code COTRTLIC.cbl:1567}), of FUNCTION TRIM, the length of what
     * TRIM left ({@link #trim}). Pass the field as the translation holds it, at its full length.
     */
    public static int length(String argument) {
        return argument.length();
    }

    /**
     * FUNCTION NUMVAL(argument): the numeric value of a number written as text, as the reference runtime (GnuCOBOL 3.2)
     * computes it. For an argument in the form the standard allows (spaces, a sign {@code +} or {@code -} before or
     * after the digits, or {@code CR} / {@code DB} after them, digits with at most one decimal point) that is its value:
     * {@code "  -12.50 "} is -12.5, {@code "12.5 CR"} is -12.5, spaces only is 0. For any other argument the standard
     * and z/OS leave the result undefined; the reference runtime reads it so, and so does this method:
     * <ul>
     *   <li>characters are read from the left; {@code CR} or {@code DB} (in either case) makes the value negative and
     *       ends the reading;</li>
     *   <li>every {@code -} makes the value negative; the first {@code .} starts the decimals, a later one is
     *       ignored;</li>
     *   <li>the digits are the digits of the value, wherever they are; every other character (spaces, {@code +},
     *       commas, letters, LOW-VALUES, {@code $}) is ignored: {@code "12a"} is 12, {@code "1 2"} is 12,
     *       {@code "abc"} is 0, {@code "1.2.3"} is 1.23.</li>
     * </ul>
     * The scale of the result is the number of decimals read; a COMPUTE into a field stores it with the picture of the
     * field. Used by COACTUPC ({@code :2156}), COTRTUPC ({@code :836}, {@code :954}), COPAUA0C ({@code :377}), COTRN02C
     * ({@code :204}, {@code :218}).
     */
    public static BigDecimal numval(String argument) {
        return numericValue(argument);
    }

    /**
     * FUNCTION NUMVAL-C(argument), with the default currency sign {@code $} and comma as the group separator: on the
     * reference runtime the same reading as {@link #numval} (the currency sign and the commas are among the characters
     * it ignores): {@code "$1,234.56"} is 1234.56, {@code "-$12.00"} and {@code "12.00 DB"} are -12. Used by COACTUPC
     * ({@code :1080-1136}, after TEST-NUMVAL-C), COTRN02C ({@code :383}, {@code :456}), CORPT00C ({@code :305-326}).
     */
    public static BigDecimal numvalC(String argument) {
        return numericValue(argument);
    }

    private static BigDecimal numericValue(String argument) {
        boolean negative = false;
        boolean decimalSeen = false;
        int scale = 0;
        StringBuilder digits = new StringBuilder("0");
        int n = argument.length();
        for (int i = 0; i < n; i++) {
            char c = argument.charAt(i);
            if (i < n - 1) {
                char u = Character.toUpperCase(c);
                char next = Character.toUpperCase(argument.charAt(i + 1));
                if ((u == 'C' && next == 'R') || (u == 'D' && next == 'B')) {
                    negative = true;
                    break;
                }
            }
            if (c == '-') {
                negative = true;
            } else if (c == '.') {
                decimalSeen = true;
            } else if (c >= '0' && c <= '9') {
                digits.append(c);
                if (decimalSeen) {
                    scale++;
                }
            }
        }
        BigDecimal value = new BigDecimal(new BigInteger(digits.toString()), scale);
        return negative ? value.negate() : value;
    }

    private static String pad(int n, int width) {
        String s = Integer.toString(n);
        return "0".repeat(Math.max(0, width - s.length())) + s;
    }
}
