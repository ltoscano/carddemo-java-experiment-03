package org.carddemo.cards.batch;

import java.util.Locale;
import java.util.Optional;
import org.carddemo.cards.api.Card;
import org.carddemo.cards.data.CardFiles;
import org.carddemo.sharedcore.codec.CodePage;
import org.carddemo.sharedcore.codec.FieldType;
import org.carddemo.sharedcore.codec.Text;
import org.carddemo.sharedcore.file.Browse;
import org.carddemo.sharedcore.file.FileCondition;
import org.carddemo.sharedcore.file.FileResult;
import org.carddemo.sharedcore.program.BatchProgram;
import org.carddemo.sharedcore.program.Dataset;
import org.carddemo.sharedcore.program.JobStep;
import org.carddemo.sharedcore.program.Responses.Forced;

/**
 * CBACT02C, "Read and print card data file" ({@code legacy/app/cbl/CBACT02C.cbl}): reads the card master CARDFILE in
 * key order from the first record (ACCESS SEQUENTIAL, no START, {@code CBACT02C.cbl:29-33}) and DISPLAYs every
 * record, 150 characters of {@code CVACT02Y:CARD-RECORD}. An OPEN, READ or CLOSE that does not answer as expected
 * displays the FILE STATUS and calls CEE3ABD with code 999. Started by job READCARD, step STEP05.
 *
 * <p>Paragraph names are the COBOL ones. The FILE STATUS is kept as the two characters the program tests
 * ({@code CARDFILE-STATUS}, {@code CBACT02C.cbl:47-49}); each OPEN, READ and CLOSE is announced to
 * {@link JobStep#responses()} before it takes effect, and a forced answer is taken as that status.
 */
public final class CBACT02C implements BatchProgram {

    private static final String DD = "CARDFILE";

    /** CVACT02Y FILLER X(59): the record type of the data access does not carry it (see {@link #cardRecord}). */
    private static final String FILLER_59 = " ".repeat(59);

    @Override
    public String name() {
        return "CBACT02C";
    }

    @Override
    public int run(JobStep step) {
        return new Run(step).procedure();
    }

    /** The WORKING-STORAGE of one execution. */
    private static final class Run {

        private final JobStep step;
        private Browse<Card> cardfileFile;          // CARDFILE-FILE, open while not null
        private String cardfileStatus = "  ";      // CARDFILE-STATUS X(2)
        private String ioStatus = "  ";            // IO-STATUS X(2)
        private String cardRecord;                  // CARD-RECORD (CVACT02Y), 150 characters
        private int applResult;                     // APPL-RESULT S9(9) COMP
        private String endOfFile = "N";             // END-OF-FILE X(01) VALUE 'N'

        Run(JobStep step) {
            this.step = step;
        }

        private boolean applAok() {                 // 88 APPL-AOK VALUE 0
            return applResult == 0;
        }

        private boolean applEof() {                 // 88 APPL-EOF VALUE 16
            return applResult == 16;
        }

        /** PROCEDURE DIVISION, {@code CBACT02C.cbl:70-87}. */
        int procedure() {
            display("START OF EXECUTION OF PROGRAM CBACT02C");
            cardfileOpen0000();

            while (!endOfFile.equals("Y")) {
                if (endOfFile.equals("N")) {
                    cardfileGetNext1000();
                    if (endOfFile.equals("N")) {
                        display(cardRecord);
                    }
                }
            }

            cardfileClose9000();

            display("END OF EXECUTION OF PROGRAM CBACT02C");

            return 0;                               // GOBACK; RETURN-CODE is never set
        }

        /** 1000-CARDFILE-GET-NEXT, {@code CBACT02C.cbl:92-116}. */
        private void cardfileGetNext1000() {
            read();                                 // READ CARDFILE-FILE INTO CARD-RECORD
            if (cardfileStatus.equals("00")) {
                applResult = 0;
            } else {
                if (cardfileStatus.equals("10")) {
                    applResult = 16;
                } else {
                    applResult = 12;
                }
            }
            if (applAok()) {
                // CONTINUE
            } else {
                if (applEof()) {
                    endOfFile = "Y";
                } else {
                    display("ERROR READING CARDFILE");
                    ioStatus = cardfileStatus;
                    displayIoStatus9910();
                    abendProgram9999();
                }
            }
        }

        /** 0000-CARDFILE-OPEN, {@code CBACT02C.cbl:118-134}. */
        private void cardfileOpen0000() {
            applResult = 8;
            open();                                 // OPEN INPUT CARDFILE-FILE
            if (cardfileStatus.equals("00")) {
                applResult = 0;
            } else {
                applResult = 12;
            }
            if (applAok()) {
                // CONTINUE
            } else {
                display("ERROR OPENING CARDFILE");
                ioStatus = cardfileStatus;
                displayIoStatus9910();
                abendProgram9999();
            }
        }

        /** 9000-CARDFILE-CLOSE, {@code CBACT02C.cbl:136-152}. */
        private void cardfileClose9000() {
            applResult = 8;                         // ADD 8 TO ZERO GIVING APPL-RESULT
            close();                                // CLOSE CARDFILE-FILE
            if (cardfileStatus.equals("00")) {
                applResult = applResult - applResult;   // SUBTRACT APPL-RESULT FROM APPL-RESULT
            } else {
                applResult = 12;                    // ADD 12 TO ZERO GIVING APPL-RESULT
            }
            if (applAok()) {
                // CONTINUE
            } else {
                display("ERROR CLOSING CARDFILE");
                ioStatus = cardfileStatus;
                displayIoStatus9910();
                abendProgram9999();
            }
        }

        /** 9999-ABEND-PROGRAM, {@code CBACT02C.cbl:154-158}: CALL 'CEE3ABD' USING ABCODE (999), TIMING (0). */
        private void abendProgram9999() {
            display("ABENDING PROGRAM");
            throw step.platform().abend(999, 0);
        }

        /**
         * 9910-DISPLAY-IO-STATUS, {@code CBACT02C.cbl:161-174}. A status that is not two digits, or that starts with
         * '9', is shown as its first character and the binary value of its second byte in three digits
         * (TWO-BYTES-BINARY, a halfword whose right byte is IO-STAT2); the byte is the one of code page 037, as on
         * z/OS. Any other status is shown as '00' and its two digits.
         */
        private void displayIoStatus9910() {
            String ioStat1 = ioStatus.substring(0, 1);
            if (!isNumeric(ioStatus) || ioStat1.equals("9")) {
                int twoBytesBinary = CodePage.CP037.encode(ioStatus.substring(1, 2))[0] & 0xFF;
                String ioStatus04 = ioStat1 + String.format(Locale.ROOT, "%03d", twoBytesBinary);
                display("FILE STATUS IS: NNNN" + ioStatus04);
            } else {
                display("FILE STATUS IS: NNNN" + "00" + ioStatus);
            }
        }

        /** A forced answer as the FILE STATUS X(2) holds it (MOVE: padded or cut to two characters). */
        private static String status(Forced forced) {
            return Text.move(forced.response(), FieldType.alphanumeric(2, false));
        }

        private static boolean isNumeric(String s) {
            for (int i = 0; i < s.length(); i++) {
                if (s.charAt(i) < '0' || s.charAt(i) > '9') {
                    return false;
                }
            }
            return true;
        }

        // ---- the file CARDFILE-FILE (SELECT ... ORGANIZATION INDEXED, ACCESS SEQUENTIAL, CBACT02C.cbl:29-33)

        /** OPEN INPUT: status 35 when the dataset does not exist, 00 otherwise; the file is positioned on the first record. */
        private void open() {
            Optional<Forced> forced = step.responses().at("OPEN", DD);
            Dataset dataset = step.dataset(DD);
            if (forced.isPresent()) {
                cardfileStatus = status(forced.get());
                if (cardfileStatus.equals("00")) {
                    cardfileFile = CardFiles.fromTheFirst(CardFiles.cardData(step.database(), DD));
                }
                return;
            }
            if (!dataset.allocated()) {
                cardfileStatus = "35";
                return;
            }
            cardfileFile = CardFiles.fromTheFirst(CardFiles.cardData(step.database(), DD));
            cardfileStatus = "00";
        }

        /** READ ... INTO CARD-RECORD (next record): 00 with the record moved, 10 at the end. */
        private void read() {
            Optional<Forced> forced = step.responses().at("READ", DD);
            if (forced.isPresent() && !forced.get().response().equals("00")) {
                cardfileStatus = status(forced.get());
                return;                             // a forced failure is not performed
            }
            FileResult<Card> r = cardfileFile.next();
            if (r.condition() == FileCondition.NORMAL) {
                cardRecord = cardRecord(r.record().orElseThrow());
                cardfileStatus = "00";
            } else if (r.condition() == FileCondition.END_OF_FILE) {
                cardfileStatus = "10";
            } else {
                throw new IllegalStateException(DD + ": a sequential READ of a batch step answered " + r.condition());
            }
            if (forced.isPresent()) {
                cardfileStatus = "00";
            }
        }

        /** CLOSE: 00. */
        private void close() {
            Optional<Forced> forced = step.responses().at("CLOSE", DD);
            if (forced.isPresent() && !forced.get().response().equals("00")) {
                cardfileStatus = status(forced.get());
                return;
            }
            if (cardfileFile != null) {
                cardfileFile.close();
                cardfileFile = null;
            }
            cardfileStatus = "00";
        }

        private void display(String line) {
            step.log().line(line);
        }
    }

    /**
     * CARD-RECORD as DISPLAY shows it, 150 characters ({@code legacy/app/cpy/CVACT02Y.cpy:4-11}): CARD-NUM X(16),
     * CARD-ACCT-ID 9(11), CARD-CVV-CD 9(03), CARD-EMBOSSED-NAME X(50), CARD-EXPIRAION-DATE X(10),
     * CARD-ACTIVE-STATUS X(01), FILLER X(59). The FILLER is shown as spaces: {@link Card} does not carry it, and
     * every record of the legacy data and every record the destination writes has spaces there (see the pull
     * request of this program).
     */
    static String cardRecord(Card c) {
        return Text.move(c.cardNumber(), FieldType.alphanumeric(16, false))
                + unsigned(c.accountId(), 11)
                + unsigned(c.cvvCode(), 3)
                + Text.move(c.embossedName(), FieldType.alphanumeric(50, false))
                + Text.move(c.expirationDate(), FieldType.alphanumeric(10, false))
                + Text.move(c.activeStatus(), FieldType.alphanumeric(1, false))
                + FILLER_59;
    }

    /** An unsigned zoned field PIC 9(n) as DISPLAY shows it: n digits. */
    private static String unsigned(long value, int digits) {
        if (value < 0) {
            throw new IllegalArgumentException("a negative value " + value + " for an unsigned field 9(" + digits + ")");
        }
        String s = Long.toString(value);
        if (s.length() > digits) {
            throw new IllegalArgumentException(value + " does not fit a field 9(" + digits + ")");
        }
        return "0".repeat(digits - s.length()) + s;
    }
}
