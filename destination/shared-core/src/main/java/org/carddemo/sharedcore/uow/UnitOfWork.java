package org.carddemo.sharedcore.uow;

/**
 * The unit of work a translated program runs in, given to it by the runtime. A program calls these where its COBOL
 * issued EXEC CICS SYNCPOINT [ROLLBACK], an IMS checkpoint or a DB2 COMMIT/ROLLBACK, and nowhere else.
 */
public interface UnitOfWork {

    UnitOfWorkPolicy policy();

    /** SYNCPOINT, CHKP, COMMIT: make the work so far durable. */
    void commit();

    /** SYNCPOINT ROLLBACK, ROLLBACK: undo the work since the last commit, as far as the policy says. */
    void rollback();
}
