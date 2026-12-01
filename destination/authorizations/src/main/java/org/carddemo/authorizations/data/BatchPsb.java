package org.carddemo.authorizations.data;

import org.carddemo.sharedcore.uow.UnitOfWork;

/**
 * The PSB of a batch step on DBPAUTP0 ({@link Dbpautp0#batch}): scheduled by the region controller for the whole
 * step, with its database PCB and the checkpoint call.
 */
public final class BatchPsb {

    private final DliPcb pcb;
    private final UnitOfWork unitOfWork;

    BatchPsb(DliPcb pcb, UnitOfWork unitOfWork) {
        this.pcb = pcb;
        this.unitOfWork = unitOfWork;
    }

    /** The database PCB, PAUTBPCB (PCB 1: {@code PAUT-PCB-NUM VALUE +1}, {@code cbl/CBPAUP0C.cbl:80-82}). */
    public DliPcb pcb() {
        return pcb;
    }

    /**
     * {@code EXEC DLI CHKP ID(...)} ({@code cbl/CBPAUP0C.cbl:355-356}), a basic checkpoint: the work so far becomes
     * durable (commit of the step's unit of work, F9), and, as IMS documents for a full-function database at a
     * commit point, the position of the PCB is lost: the next GN starts from the first root, and a GNP has no
     * parentage until a GU or GN. Decision A3 of the pull request; not verified by execution. Answers
     * {@link DliStatus#OK}; the checkpoint id is only logged by IMS, so it is not taken here.
     */
    public String checkpoint() {
        unitOfWork.commit();
        pcb.positionLost();
        pcb.answered(DliStatus.OK);
        return DliStatus.OK;
    }
}
