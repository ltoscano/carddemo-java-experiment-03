package org.carddemo.noshareddata.mq;

import java.util.Optional;
import org.carddemo.sharedcore.codec.Text;
import org.carddemo.sharedcore.online.Cics;
import org.carddemo.sharedcore.online.Dfhresp;
import org.carddemo.sharedcore.program.Responses;
import org.carddemo.sharedcore.program.Task;

/**
 * MQTM, the trigger message ({@code COPY CMQTML}, {@code legacy/app/app-vsam-mq/cbl/CODATE01.cbl:89-90}), and the
 * {@code EXEC CICS RETRIEVE INTO(MQTM)} by which a program started by the trigger monitor gets it
 * ({@code CODATE01.cbl:140-144}). Only MQTM-QNAME is here: it is the only field of the trigger message CODATE01 and
 * COACCT01 read. Pathfinder piece of issue #10.
 *
 * <p>In the destination a queue-started task receives the message itself ({@link Task.MessageArrived}, decision M64), so
 * the trigger message it retrieves names the queue of that message.
 */
public final class Mqtm {

    /** MQTM-QNAME PIC X(48): the queue whose trigger started the task. */
    public String qName = Text.spaces(48);

    /** What RETRIEVE answered: the EIBRESP, the forced answer of a test if any (its RESP2 and areas). */
    public record Retrieved(int resp, Optional<Responses.Forced> forced) {
    }

    /**
     * EXEC CICS RETRIEVE INTO(MQTM), announced as {@code RETRIEVE} on {@code MQTM}. A task started by a message
     * retrieves the trigger of its queue: NORMAL, MQTM-QNAME set. A task started otherwise was not started with data:
     * INVREQ (IBM CICS reference as recalled, not verified by execution). A forced NORMAL is performed, then the
     * {@code MQTM-QNAME} the test gives, if any, replaces the one retrieved; any other forced answer leaves the area as
     * it was.
     */
    public Retrieved retrieve(Task task) {
        Optional<Responses.Forced> forced = task.responses().at("RETRIEVE", "MQTM");
        int resp = forced.map(Cics::resp).orElse(task.stimulus() instanceof Task.MessageArrived ? Dfhresp.NORMAL : Dfhresp.INVREQ);
        if (resp == Dfhresp.NORMAL) {
            if (task.stimulus() instanceof Task.MessageArrived m) {
                qName = Text.move(m.queue(), 48);
            }
            String given = forced.map(f -> f.detail().get("MQTM-QNAME")).orElse(null);
            if (given != null) {
                qName = Text.move(given, 48);
            }
        }
        return new Retrieved(resp, forced);
    }
}
