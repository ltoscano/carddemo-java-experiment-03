package org.carddemo.sharedcore.batch;

import java.util.Locale;
import org.carddemo.sharedcore.codec.CodePage;
import org.carddemo.sharedcore.codec.FieldType;
import org.carddemo.sharedcore.codec.Text;
import org.carddemo.sharedcore.program.Abend;
import org.carddemo.sharedcore.program.JobStep;

/**
 * Two paragraphs whose text is the same, statement for statement, in the batch programs that have them (compared
 * after removing sequence numbers and comments; {@code issues/common.json} counts them):
 *
 * <ul>
 *   <li>9910-DISPLAY-IO-STATUS, in CBACT01C, CBACT02C, CBACT03C, CBACT04C, CBTRN02C, CBTRN03C
 *       ({@code legacy/app/cbl/CBACT02C.cbl:161-174}), and under the name Z-DISPLAY-IO-STATUS in CBCUS01C and
 *       CBTRN01C ({@code CBCUS01C.cbl:161-174}): {@link #displayIoStatus}.</li>
 *   <li>9999-ABEND-PROGRAM, in the same six programs ({@code CBACT02C.cbl:154-158}), and as Z-ABEND-PROGRAM in
 *       CBCUS01C and CBTRN01C ({@code CBCUS01C.cbl:154-158}): {@link #abendProgram}.</li>
 * </ul>
 *
 * Paragraphs of the same name that differ are not here and stay in their programs: 9999-ABEND-PROGRAM of CBEXPORT
 * ({@code CBEXPORT.cbl:576-579}: DISPLAY 'CBEXPORT: ABENDING PROGRAM', CALL 'CEE3ABD' without arguments), of
 * CBIMPORT ({@code CBIMPORT.cbl:481-484}, its own message) and of CBSTM03A ({@code CBSTM03A.CBL:921-923}, no
 * arguments); 9999-ABEND of CBPAUP0C, COBTUPDT, DBUNLDGS, PAUDBLOD and PAUDBUNL (each its own text).
 * A program calls these where the COBOL PERFORMs the paragraph, after moving its file status to IO-STATUS.
 */
public final class BatchParagraphs {

    private static final FieldType IO_STATUS = FieldType.alphanumeric(2, false);

    private BatchParagraphs() {
    }

    /**
     * 9910-DISPLAY-IO-STATUS ({@code CBACT02C.cbl:161-174}) on IO-STATUS X(2). A status that is not numeric, or that
     * starts with '9', is shown as its first character and the binary value of its second byte in three digits
     * (TWO-BYTES-BINARY PIC 9(4) BINARY, whose right byte is IO-STAT2, moved to IO-STATUS-0403 PIC 999); the byte is
     * the one of code page 037, as on z/OS: '93' shows {@code FILE STATUS IS: NNNN9243}. Any other status is shown
     * after '00': '35' shows {@code FILE STATUS IS: NNNN0035}.
     */
    public static void displayIoStatus(JobStep step, String ioStatus) {
        String s = Text.move(ioStatus, IO_STATUS);
        String ioStat1 = s.substring(0, 1);
        if (!numeric(s) || ioStat1.equals("9")) {
            int twoBytesBinary = CodePage.CP037.encode(s.substring(1, 2))[0] & 0xFF;
            step.log().line("FILE STATUS IS: NNNN" + ioStat1 + String.format(Locale.ROOT, "%03d", twoBytesBinary));
        } else {
            step.log().line("FILE STATUS IS: NNNN" + "00" + s);
        }
    }

    /**
     * 9999-ABEND-PROGRAM ({@code CBACT02C.cbl:154-158}): DISPLAY 'ABENDING PROGRAM', then CALL 'CEE3ABD' USING
     * ABCODE (999), TIMING (0). The platform ends the step; the program writes {@code throw
     * BatchParagraphs.abendProgram(step);} where the COBOL PERFORMs the paragraph.
     */
    public static Abend abendProgram(JobStep step) {
        step.log().line("ABENDING PROGRAM");
        return step.platform().abend(999, 0);
    }

    /** IF ... NUMERIC of an alphanumeric field: every character a digit. */
    private static boolean numeric(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < '0' || s.charAt(i) > '9') {
                return false;
            }
        }
        return true;
    }
}
