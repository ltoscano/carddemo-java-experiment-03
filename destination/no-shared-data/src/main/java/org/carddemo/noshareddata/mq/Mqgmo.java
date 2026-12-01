package org.carddemo.noshareddata.mq;

/**
 * MQGMO, the get-message options ({@code COPY CMQGMOV}, {@code legacy/app/app-vsam-mq/cbl/CODATE01.cbl:70-71}): the two
 * fields the program sets before MQGET. Syncpoint, wait and conversion are carried out by whoever delivers the messages
 * (the unit {@code online-queue-edges}, decision I7), not inside the task. Pathfinder piece of issue #10.
 */
public final class Mqgmo {

    /** MQGMO-OPTIONS PIC S9(9) BINARY. */
    public int options;
    /** MQGMO-WAITINTERVAL PIC S9(9) BINARY, in milliseconds. */
    public int waitInterval;
}
