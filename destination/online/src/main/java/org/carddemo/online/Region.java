package org.carddemo.online;

import java.time.Clock;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import javax.sql.DataSource;
import org.carddemo.sharedcore.file.FileBarrier;
import org.carddemo.sharedcore.online.Cics;
import org.carddemo.sharedcore.program.Abend;
import org.carddemo.sharedcore.program.OnlineProgram;
import org.carddemo.sharedcore.program.Reply;
import org.carddemo.sharedcore.program.Responses;
import org.carddemo.sharedcore.program.Task;
import org.carddemo.sharedcore.uow.TaskUnitOfWork;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * What the CICS region did around one task (decision I5): the transaction routed to its program by the CSD, the
 * XCTL of each reply carried out in the same task, one unit of work for the task (S13: a {@link TaskUnitOfWork} that
 * every program of the task receives, so that its SYNCPOINT commits and its SYNCPOINT ROLLBACK undoes; committed when
 * the task ends normally, rolled back to the last SYNCPOINT on an abend), the file states of the region given to every
 * program (S5: a file closed by the operator answers NOTOPEN at the command), and the messages the task put handed to
 * their queues only after the final commit (if the broker refuses them then, they are lost and the failure logged,
 * G8, and the task still ends as committed, GR3). The region keeps nothing between tasks: the pseudo-conversation of a
 * terminal is kept by {@link Terminals}.
 *
 * <p>What the region answers where the program has no say, as CICS does (IBM documentation, not verified by
 * execution: no CICS runs here):
 * <ul>
 *   <li>a transaction the CSD does not define: message DFHAC2001, no task;</li>
 *   <li>a transaction whose program is not installed (CDV1, whose COCRDSEC is not in the legacy, S7): abend APCT;</li>
 *   <li>an XCTL to a program that is not installed: PGMIDERR, which none of the XCTLs of CardDemo handles (no RESP,
 *       {@code COSGN00C.cbl:231-239}), so the task abends AEI0;</li>
 *   <li>a Java failure of a program (the analogue of a program check): abend ASRA, the cause in the log of the
 *       region, not on the terminal;</li>
 *   <li>an XCTL chain longer than {@value #MAX_PROGRAMS} programs: abend AICA (a runaway task).</li>
 * </ul>
 * LINK is not carried out here: a program that links resumes after the call, so the call happens inside its task
 * (P2, {@code COPAUS1C.cbl:248}); a reply that ends with LINK is a defect of the program, and so is START, which no
 * program of the legacy issues: both abend ASRA.
 */
public final class Region {

    private static final Logger LOG = LoggerFactory.getLogger(Region.class);

    /** The longest XCTL chain of one task before it is taken for a runaway (no program of CardDemo XCTLs more than twice). */
    static final int MAX_PROGRAMS = 16;

    /** Where the messages of a committed task go (their queues on the broker). */
    @FunctionalInterface
    public interface Queues {
        void put(List<Reply.Message> messages);
    }

    /** One program that ran in the task, and how it left (empty when it abended or was not installed). */
    public record ProgramRun(String program, boolean installed, Optional<Reply.Transfer> transfer) {
    }

    /** How the task ended. */
    public enum EndKind { RETURN, ABEND, NOT_RECOGNIZED }

    /**
     * The end of a task: for RETURN, the transaction the next key runs (empty: the conversation ended) and the commarea
     * it receives (empty: none, EIBCALEN = 0); for ABEND, the code and the message of the region.
     */
    public record End(EndKind kind, Optional<String> nextTransactionId, Optional<Map<String, String>> nextCommarea,
            Optional<String> abendCode, Optional<String> message) {

        static End returned(Optional<String> next, Map<String, String> commarea) {
            return new End(EndKind.RETURN, next, next.isPresent() && !commarea.isEmpty() ? Optional.of(Map.copyOf(commarea)) : Optional.empty(),
                    Optional.empty(), Optional.empty());
        }
    }

    /** What a task did: the programs that ran, everything sent to the terminal in order, and its end. */
    public record Outcome(String transactionId, List<ProgramRun> programs, List<Reply.Send> sends, End end) {
    }

    private final Csd csd;
    private final Function<String, Optional<OnlineProgram>> programs;
    private final DataSource database;
    private final FileBarrier files;
    private final PlatformTransactionManager transactions;
    private final Queues queues;
    private final Clock clock;

    /**
     * @param programs the installed programs by name: {@link org.carddemo.sharedcore.program.Programs#online} in the
     *                 application
     * @param files    the file states of the region ({@link FileStates} in the application)
     */
    public Region(Csd csd, Function<String, Optional<OnlineProgram>> programs, DataSource database, FileBarrier files,
            Queues queues, Clock clock) {
        this.csd = csd;
        this.programs = programs;
        this.database = database;
        this.files = files;
        this.transactions = new DataSourceTransactionManager(database);
        this.queues = queues;
        this.clock = clock;
    }

    /** Whether a program of that name is installed. */
    public boolean installed(String program) {
        return programs.apply(program).isPresent();
    }

    /**
     * One task of a terminal: the transaction, the commarea the terminal kept for it (empty on first entry), and the
     * key pressed with the fields of the map.
     */
    public Outcome run(String transactionId, Optional<Map<String, String>> commarea, Task.KeyPressed key) {
        Optional<Csd.TransactionDefinition> definition = csd.transaction(transactionId);
        if (definition.isEmpty()) {
            return new Outcome(transactionId, List.of(), List.of(), new End(EndKind.NOT_RECOGNIZED, Optional.empty(), Optional.empty(),
                    Optional.empty(), Optional.of("DFHAC2001 " + time() + " " + Cics.APPLID + " Transaction '" + transactionId
                            + "' is not recognized. Check that the transaction name is correct.")));
        }
        List<ProgramRun> runs = new ArrayList<>();
        List<Reply.Send> sends = new ArrayList<>();
        List<Reply.Message> messages = new ArrayList<>();
        TaskUnitOfWork unitOfWork = new TaskUnitOfWork(transactions);   // begins the unit of work of the task
        End end;
        try {
            end = programs(transactionId, definition.get().program(), commarea, key, unitOfWork, runs, sends, messages);
        } catch (RuntimeException | Error failure) {
            unitOfWork.abandon();
            throw failure;
        }
        if (end.kind() == EndKind.RETURN) {
            unitOfWork.end();
        } else {
            unitOfWork.abandon();                // back to the last SYNCPOINT of the task
        }
        if (end.kind() == EndKind.RETURN && !messages.isEmpty()) {
            try {
                queues.put(List.copyOf(messages));   // after the commit only (S13)
            } catch (RuntimeException refused) {
                // The task has committed: it ends as committed (GR3). Its messages are lost, with no retry and no
                // outbox (G8: no XA manager between the database and the broker).
                LOG.error("transaction {}: committed, but the broker refused its {} message(s) to queue(s) {}: they are lost",
                        transactionId, messages.size(), messages.stream().map(Reply.Message::queue).distinct().toList(), refused);
            }
        }
        return new Outcome(transactionId, List.copyOf(runs), List.copyOf(sends), end);
    }

    private End programs(String transactionId, String first, Optional<Map<String, String>> commarea, Task.KeyPressed key,
            TaskUnitOfWork unitOfWork, List<ProgramRun> runs, List<Reply.Send> sends, List<Reply.Message> messages) {
        String name = first;
        Optional<Map<String, String>> received = commarea;
        while (true) {
            if (runs.size() == MAX_PROGRAMS) {
                return abend(transactionId, "AICA");
            }
            Optional<OnlineProgram> program = programs.apply(name);
            if (program.isEmpty()) {
                runs.add(new ProgramRun(name, false, Optional.empty()));
                return abend(transactionId, runs.size() == 1 ? "APCT" : "AEI0");
            }
            Reply reply;
            try {
                reply = program.get().handle(new Task(transactionId, received, key, clock, database, files, unitOfWork,
                        Responses.NONE, Map.of()));
            } catch (Abend a) {
                runs.add(new ProgramRun(name, true, Optional.empty()));
                a.before().ifPresent(b -> sends.addAll(b.sends()));   // what it sent before EXEC CICS ABEND (PC8)
                return abend(transactionId, a.code());
            } catch (RuntimeException failure) {
                LOG.error("transaction {}: program {} failed", transactionId, name, failure);
                runs.add(new ProgramRun(name, true, Optional.empty()));
                return abend(transactionId, "ASRA");
            }
            runs.add(new ProgramRun(name, true, reply.transfer()));
            sends.addAll(reply.sends());
            messages.addAll(reply.messages());
            Reply.Transfer transfer = reply.transfer()
                    .orElse(new Reply.Transfer(Reply.Transfer.Kind.RETURN, Optional.empty(), Optional.empty()));
            switch (transfer.kind()) {
                case RETURN -> {
                    return End.returned(transfer.transactionId(), reply.commarea());
                }
                case XCTL -> {
                    name = transfer.program().orElseThrow(() -> new IllegalStateException(runs.getLast().program() + ": XCTL without a program"));
                    received = reply.commarea().isEmpty() ? Optional.empty() : Optional.of(new LinkedHashMap<>(reply.commarea()));
                }
                case LINK, START -> {
                    LOG.error("transaction {}: program {} ended with {}, which the region does not carry out", transactionId,
                            runs.getLast().program(), transfer.kind());
                    return abend(transactionId, "ASRA");
                }
            }
        }
    }

    private End abend(String transactionId, String code) {
        return new End(EndKind.ABEND, Optional.empty(), Optional.empty(), Optional.of(code), Optional.of("DFHAC2206 " + time() + " "
                + Cics.APPLID + " Transaction " + transactionId + " failed with abend " + code + ". Updates to local recoverable resources backed out."));
    }

    private String time() {
        return LocalTime.now(clock).format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }
}
