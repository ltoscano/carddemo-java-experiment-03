package org.carddemo.cards.online.pathfinder;

import org.carddemo.sharedcore.codec.Text;

/**
 * {@code ABEND-DATA} of {@code legacy/app/cpy/CSMSG02Y.cpy:21-29}: the work area of the abend routine, 134 bytes, every
 * field with {@code VALUE SPACES}. A new area is working storage before any statement.
 *
 * <p><b>Pathfinder piece</b> (issue #4, decision M59): written in the module of COCRDSLC, to be moved to the shared core
 * by a shared unit. The seven programs that copy CSMSG02Y ({@code issues/common.json}): COACTUPC, COACTVWC, COCRDSLC,
 * COCRDUPC, COPAUS0C, COPAUS1C, COTRTUPC. The paragraph that uses it is {@link AbendRoutine}.
 */
public final class AbendData {

    public static final int ABEND_CODE_LENGTH = 4;
    public static final int ABEND_CULPRIT_LENGTH = 8;
    public static final int ABEND_REASON_LENGTH = 50;
    public static final int ABEND_MSG_LENGTH = 72;
    /** LENGTH OF ABEND-DATA. */
    public static final int LENGTH = ABEND_CODE_LENGTH + ABEND_CULPRIT_LENGTH + ABEND_REASON_LENGTH + ABEND_MSG_LENGTH;

    /** ABEND-CODE X(4) VALUE SPACES ({@code CSMSG02Y.cpy:22-23}). */
    public String abendCode = Text.spaces(ABEND_CODE_LENGTH);
    /** ABEND-CULPRIT X(8) VALUE SPACES ({@code :24-25}). */
    public String abendCulprit = Text.spaces(ABEND_CULPRIT_LENGTH);
    /** ABEND-REASON X(50) VALUE SPACES ({@code :26-27}). */
    public String abendReason = Text.spaces(ABEND_REASON_LENGTH);
    /** ABEND-MSG X(72) VALUE SPACES ({@code :28-29}). */
    public String abendMsg = Text.spaces(ABEND_MSG_LENGTH);

    /** MOVE ... TO ABEND-CODE (alphanumeric MOVE). */
    public void moveAbendCode(String value) {
        abendCode = Text.move(value, ABEND_CODE_LENGTH);
    }

    /** MOVE ... TO ABEND-CULPRIT. */
    public void moveAbendCulprit(String value) {
        abendCulprit = Text.move(value, ABEND_CULPRIT_LENGTH);
    }

    /** MOVE ... TO ABEND-REASON. */
    public void moveAbendReason(String value) {
        abendReason = Text.move(value, ABEND_REASON_LENGTH);
    }

    /** MOVE ... TO ABEND-MSG. */
    public void moveAbendMsg(String value) {
        abendMsg = Text.move(value, ABEND_MSG_LENGTH);
    }

    /** The group ABEND-DATA as it is sent: its four fields one after the other, {@link #LENGTH} characters. */
    public String asText() {
        return abendCode + abendCulprit + abendReason + abendMsg;
    }
}
