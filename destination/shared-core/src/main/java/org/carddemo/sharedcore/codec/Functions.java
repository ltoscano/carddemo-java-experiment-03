package org.carddemo.sharedcore.codec;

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

    private static String pad(int n, int width) {
        String s = Integer.toString(n);
        return "0".repeat(Math.max(0, width - s.length())) + s;
    }
}
