package org.carddemo.noshareddata.mq;

/**
 * MQPMO, the put-message options ({@code COPY CMQPMOV}, {@code legacy/app/app-vsam-mq/cbl/CODATE01.cbl:74-75}): the one
 * field the program sets before MQPUT. Pathfinder piece of issue #10.
 */
public final class Mqpmo {

    /** MQPMO-OPTIONS PIC S9(9) BINARY. */
    public int options;
}
