package org.carddemo.sharedcore.uow;

import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;

/**
 * The unit of work of one online task ({@link UnitOfWorkPolicy#ONLINE_INTERACTION}, decision S13), over the
 * transaction manager of the database the task writes to. Whoever runs the task (the region, the parity harness)
 * creates it before the program is called, which begins the unit of work, gives it to the program in its
 * {@link org.carddemo.sharedcore.program.Task}, and ends it: {@link #end()} when the program returned (RETURN, XCTL:
 * the work becomes durable), {@link #abandon()} when it abended (the work since the last commit is undone). The
 * program calls {@link #commit()} where its COBOL issues EXEC CICS SYNCPOINT and {@link #rollback()} where it issues
 * SYNCPOINT ROLLBACK ({@code legacy/app/cbl/COACTUPC.cbl:953,4100}); after either a new unit of work is open, as in CICS.
 *
 * <p>Everything the program does through {@code JdbcTemplate} on the same {@code DataSource}, on the thread of the
 * task, takes part. One instance serves one task and one thread.
 */
public final class TaskUnitOfWork implements UnitOfWork {

    private final PlatformTransactionManager transactions;
    private TransactionStatus current;

    public TaskUnitOfWork(PlatformTransactionManager transactions) {
        this.transactions = transactions;
        this.current = begin();
    }

    /** A unit of work over a database that has no transaction manager of its own (the parity harness, a test). */
    public static TaskUnitOfWork over(DataSource database) {
        return new TaskUnitOfWork(new DataSourceTransactionManager(database));
    }

    private TransactionStatus begin() {
        return transactions.getTransaction(new DefaultTransactionDefinition());
    }

    private TransactionStatus open() {
        if (current == null) {
            throw new IllegalStateException("the task has ended: its unit of work is closed");
        }
        return current;
    }

    @Override
    public UnitOfWorkPolicy policy() {
        return UnitOfWorkPolicy.ONLINE_INTERACTION;
    }

    /** EXEC CICS SYNCPOINT: what was done so far is durable; the task goes on in a new unit of work. */
    @Override
    public void commit() {
        transactions.commit(open());
        current = begin();
    }

    /** EXEC CICS SYNCPOINT ROLLBACK: what was done since the last commit is undone; the task goes on. */
    @Override
    public void rollback() {
        transactions.rollback(open());
        current = begin();
    }

    /** The task ended normally: commit. Called once, by whoever runs the task. */
    public void end() {
        TransactionStatus last = open();
        current = null;
        transactions.commit(last);
    }

    /** The task abended or failed: undo the work since the last commit. Does nothing if the task has ended. */
    public void abandon() {
        if (current != null) {
            TransactionStatus last = current;
            current = null;
            transactions.rollback(last);
        }
    }
}
