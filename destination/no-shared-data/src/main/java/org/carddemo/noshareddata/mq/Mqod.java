package org.carddemo.noshareddata.mq;

import org.carddemo.sharedcore.codec.Text;

/**
 * MQOD, the object descriptor ({@code COPY CMQODV}, {@code legacy/app/app-vsam-mq/cbl/CODATE01.cbl:82-83}): the two fields
 * the program sets before MQOPEN. The others (object type, dynamic queue name, alternate user id, ...) keep the
 * defaults of CMQODV (a local queue) and are not read by any of the three programs that copy it. Pathfinder piece of
 * issue #10.
 */
public final class Mqod {

    /** MQOD-OBJECTNAME PIC X(48). */
    public String objectName = Text.spaces(48);
    /** MQOD-OBJECTQMGRNAME PIC X(48). */
    public String objectQMgrName = Text.spaces(48);
}
