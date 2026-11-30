package org.carddemo.cards.online.pathfinder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.carddemo.sharedcore.codec.Text;
import org.carddemo.sharedcore.online.Cics;
import org.carddemo.sharedcore.online.Dfhresp;
import org.carddemo.sharedcore.program.Abend;
import org.carddemo.sharedcore.program.Reply;
import org.carddemo.sharedcore.program.Responses;

/**
 * {@code EXEC CICS HANDLE ABEND LABEL(ABEND-ROUTINE)} and the paragraph {@code ABEND-ROUTINE} of the programs that copy
 * {@code CSMSG02Y} ({@code legacy/app/cbl/COCRDSLC.cbl:250-252} and {@code :857-878}; the same paragraph, with ERASE on
 * the SEND, in {@code COCRDUPC.cbl:1531-1551} and {@code COACTUPC.cbl:4203-4223}).
 *
 * <p><b>Pathfinder piece</b> (issue #4, decision M59), to be moved to the shared core by a shared unit; see
 * {@link AbendData} for the programs that need it.
 *
 * <p>How a translation uses it: the program announces each command through {@link #at}; when a test forces the answer
 * {@code ABEND} (the platform abends the task at that command: the form of every scenario of the seven programs that
 * states one), {@link #at} throws {@link Raised}. The program catches it where its task starts, as HANDLE ABEND gives
 * control to the label, and throws what {@link #run} returns. Only an abend of the platform is handled so: a defect of
 * the Java code is not turned into the legacy's abend screen (decision recorded in the pull request of issue #4).
 */
public final class AbendRoutine {

    private AbendRoutine() {
    }

    /** The task abended at a command while HANDLE ABEND LABEL is active: control goes to ABEND-ROUTINE. */
    public static final class Raised extends RuntimeException {
        private final String command;

        public Raised(String command) {
            super("abend at " + command, null, false, false);
            this.command = command;
        }

        /** The command, and its resource, at which the task abended. */
        public String command() {
            return command;
        }
    }

    /** The test forces the answer ABEND: the platform abends the task at this command. */
    public static boolean abends(Optional<Responses.Forced> forced) {
        return forced.map(f -> f.response() != null && f.response().strip().toUpperCase(Locale.ROOT).equals("ABEND")).orElse(false);
    }

    /**
     * Announces a command ({@link Responses#at}) and returns the answer a test forces, if any; throws {@link Raised} when
     * that answer is an abend of the task.
     */
    public static Optional<Responses.Forced> at(Responses responses, String command, String resource) {
        Optional<Responses.Forced> forced = responses.at(command, resource);
        if (abends(forced)) {
            throw new Raised(command + " " + resource.strip());
        }
        return forced;
    }

    /**
     * ABEND-ROUTINE: ABEND-MSG gets 'UNEXPECTED ABEND OCCURRED.' if it holds LOW-VALUES (it starts at SPACES, so only a
     * program that moved LOW-VALUES to it sees the text), ABEND-CULPRIT gets the program's name, ABEND-DATA is sent to the
     * terminal ({@code SEND FROM(ABEND-DATA) LENGTH(134) NOHANDLE}, with the options the program writes: ERASE in some),
     * HANDLE ABEND CANCEL, then {@code ABEND ABCODE('9999')}. Returns that abend, carrying what the task sent before it
     * and the ABEND-DATA (decision PC8); the caller throws it.
     *
     * @param sentBefore  what the task had sent to the terminal before it abended, in order
     * @param sendOptions the options written on the SEND of ABEND-DATA ({@code "ERASE"} or none)
     */
    public static Abend run(AbendData abendData, String litThisPgm, Responses responses, List<Reply.Send> sentBefore,
            String... sendOptions) {
        if (Text.isLowValues(abendData.abendMsg)) {
            abendData.moveAbendMsg("UNEXPECTED ABEND OCCURRED.");
        }
        abendData.moveAbendCulprit(litThisPgm);

        List<Reply.Send> sends = new ArrayList<>(sentBefore);
        // EXEC CICS SEND FROM(ABEND-DATA) LENGTH(LENGTH OF ABEND-DATA) NOHANDLE: whatever it answers, the routine goes on;
        // a forced failure is not performed (decision PC1)
        Optional<Responses.Forced> forced = responses.at("SEND", "ABEND-DATA");
        if (forced.isEmpty() || normal(forced.get())) {
            sends.add(new Reply.Text(abendData.asText(), Set.of(sendOptions)));
        }
        // EXEC CICS HANDLE ABEND CANCEL: the abend that follows is not given to the label again
        // EXEC CICS ABEND ABCODE('9999')
        return new Abend("9999", 0, new Reply(List.copyOf(sends), Optional.empty(), Map.of(), List.of(), 0));
    }

    private static boolean normal(Responses.Forced forced) {
        return !abends(Optional.of(forced)) && Cics.resp(forced) == Dfhresp.NORMAL;
    }
}
