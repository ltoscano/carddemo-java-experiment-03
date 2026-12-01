package org.carddemo.noshareddata.mq;

import java.util.LinkedHashMap;
import java.util.Map;
import org.carddemo.sharedcore.codec.Text;

/**
 * MQMD, the message descriptor ({@code COPY CMQMDV}, {@code legacy/app/app-vsam-mq/cbl/CODATE01.cbl:78-79}): the fields
 * the program reads or sets, with the initial values CMQMDV gives them (IBM MQ constants reference; CMQMDV is not under
 * {@code legacy/}). The other fields of the descriptor (report, message type, expiry, feedback, encoding, priority,
 * persistence, ...) are neither read nor set by CODATE01 and are not here; COPAUA0C sets type, persistence and expiry
 * ({@code COPAUA0C.cbl:744-751}), so the shared unit after this pathfinder adds them.
 *
 * <p>Names are the legacy names ({@link #descriptor()}); the same names travel in {@code Task.MessageArrived} and
 * {@code Reply.Message} (decision M64). Pathfinder piece of issue #10.
 */
public final class Mqmd {

    public static final String MQMD_MSGID = "MQMD-MSGID";
    public static final String MQMD_CORRELID = "MQMD-CORRELID";
    public static final String MQMD_REPLYTOQ = "MQMD-REPLYTOQ";
    public static final String MQMD_FORMAT = "MQMD-FORMAT";
    public static final String MQMD_CODEDCHARSETID = "MQMD-CODEDCHARSETID";

    /** MQMD-MSGID PIC X(24), VALUE MQMI-NONE. */
    public String msgId = MqConstants.MQMI_NONE;
    /** MQMD-CORRELID PIC X(24), VALUE MQCI-NONE. */
    public String correlId = MqConstants.MQCI_NONE;
    /** MQMD-REPLYTOQ PIC X(48), VALUE SPACES. */
    public String replyToQ = Text.spaces(48);
    /** MQMD-FORMAT PIC X(8), VALUE MQFMT-NONE. */
    public String format = MqConstants.MQFMT_NONE;
    /** MQMD-CODEDCHARSETID PIC S9(9) BINARY, VALUE MQCCSI-Q-MGR. */
    public int codedCharSetId = MqConstants.MQCCSI_Q_MGR;

    /** The descriptor as it stands, by legacy name: what an MQPUT hands over with its message. */
    public Map<String, String> descriptor() {
        Map<String, String> out = new LinkedHashMap<>();
        out.put(MQMD_MSGID, msgId);
        out.put(MQMD_CORRELID, correlId);
        out.put(MQMD_REPLYTOQ, replyToQ);
        out.put(MQMD_FORMAT, format);
        out.put(MQMD_CODEDCHARSETID, Integer.toString(codedCharSetId));
        return out;
    }

    /**
     * Sets the fields of this descriptor named in {@code values} (a message descriptor received, or what a test says
     * a call left in it); other names are ignored. Character fields are moved as a MOVE to their PIC X.
     */
    public void set(Map<String, String> values) {
        values.forEach((k, v) -> {
            if (v == null) {
                return;
            }
            switch (k) {
                case MQMD_MSGID -> msgId = Text.move(v, 24);
                case MQMD_CORRELID -> correlId = Text.move(v, 24);
                case MQMD_REPLYTOQ -> replyToQ = Text.move(v, 48);
                case MQMD_FORMAT -> format = Text.move(v, 8);
                case MQMD_CODEDCHARSETID -> codedCharSetId = Integer.parseInt(v.strip().replaceFirst("^\\+", ""));
                default -> { }
            }
        });
    }
}
