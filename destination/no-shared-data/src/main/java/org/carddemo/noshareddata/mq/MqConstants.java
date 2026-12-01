package org.carddemo.noshareddata.mq;

/**
 * The constants of IBM MQ that CODATE01 names, from the copybook {@code CMQV} ({@code COPY CMQV} at
 * {@code legacy/app/app-vsam-mq/cbl/CODATE01.cbl:87}). CMQV is supplied by IBM MQ and is not under {@code legacy/}: the
 * values are those of the IBM MQ constants reference (the same values in CMQV, cmqc.h and the Java classes of MQ), not
 * verified by execution. Only the constants the program uses are here; COACCT01 uses the same set, COPAUA0C more
 * ({@code issues/common.json}). Pathfinder piece of issue #10, to be moved to the shared core by the shared unit that
 * follows it.
 */
public final class MqConstants {

    private MqConstants() {
    }

    // completion codes
    public static final int MQCC_OK = 0;
    public static final int MQCC_WARNING = 1;
    public static final int MQCC_FAILED = 2;

    // reason codes
    public static final int MQRC_NONE = 0;
    public static final int MQRC_HOBJ_ERROR = 2019;
    public static final int MQRC_NO_MSG_AVAILABLE = 2033;
    public static final int MQRC_TRUNCATED_MSG_FAILED = 2080;

    // MQOPEN options
    public static final int MQOO_INPUT_SHARED = 2;
    public static final int MQOO_OUTPUT = 16;
    public static final int MQOO_SAVE_ALL_CONTEXT = 128;
    public static final int MQOO_PASS_ALL_CONTEXT = 512;
    public static final int MQOO_FAIL_IF_QUIESCING = 8192;

    // MQGET options
    public static final int MQGMO_WAIT = 1;
    public static final int MQGMO_SYNCPOINT = 2;
    public static final int MQGMO_FAIL_IF_QUIESCING = 8192;
    public static final int MQGMO_CONVERT = 16384;

    // MQPUT options
    public static final int MQPMO_SYNCPOINT = 2;
    public static final int MQPMO_DEFAULT_CONTEXT = 32;
    public static final int MQPMO_FAIL_IF_QUIESCING = 8192;

    // MQCLOSE options
    public static final int MQCO_NONE = 0;

    /** The handle MQ leaves after a successful MQCLOSE or a failed MQOPEN: not a valid handle. */
    public static final int MQHO_UNUSABLE_HOBJ = -1;

    /** MQMI-NONE, MQCI-NONE: 24 binary zeros (X'00'). */
    public static final String MQMI_NONE = "\u0000".repeat(24);
    public static final String MQCI_NONE = "\u0000".repeat(24);

    /** MQFMT-NONE: 8 blanks; MQFMT-STRING: {@code MQSTR} padded to 8. */
    public static final String MQFMT_NONE = "        ";
    public static final String MQFMT_STRING = "MQSTR   ";

    /** MQCCSI-Q-MGR: the coded character set of the queue manager. */
    public static final int MQCCSI_Q_MGR = 0;
}
