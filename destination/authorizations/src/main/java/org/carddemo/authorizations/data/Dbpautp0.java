package org.carddemo.authorizations.data;

import java.util.Arrays;
import java.util.Optional;
import javax.sql.DataSource;
import org.carddemo.sharedcore.uow.UnitOfWork;

/**
 * The hierarchical (IMS) database DBPAUTP0 of context authorizations, the pending authorizations, as the eight
 * programs of the context call it, on the segment tables of the loader (migration
 * {@code V6__ims_database_dbpautp0.sql}, {@code destination/loader/IMS.md}; decisions S2, I2). Sources under
 * {@code legacy/app/app-authorization-ims-db2-mq/}.
 *
 * <ul>
 *   <li>Root PAUTSUM0, 100 bytes, sequence field ACCNTID (bytes 1-6, packed, unique), layout CIPAUSMY, table
 *       {@code authorizations.pautsum0} ({@code ims/DBPAUTP0.dbd:28-32}).</li>
 *   <li>PAUTDTL1, child of PAUTSUM0, 200 bytes, sequence field PAUT9CTS (bytes 1-8, unique under its root), layout
 *       CIPAUDTY, table {@code authorizations.pautdtl1} ({@code ims/DBPAUTP0.dbd:36-37}).</li>
 * </ul>
 *
 * A batch step gets its PSB scheduled by the region controller ({@code DFSRRC00 PARM='BMP,CBPAUP0C,PSBPAUTB'},
 * {@code jcl/CBPAUP0J.jcl:3-4}): {@link #batch}. An online task schedules it itself with EXEC DLI SCHD
 * ({@code cbl/COPAUS0C.cbl:1002-1014}): {@link #online}. Either way the program calls the PCB of the PSB
 * ({@link DliPcb}); the PSBs here have one database PCB on DBPAUTP0, PAUTBPCB, which sees both segments
 * ({@code ims/PSBPAUTB.psb:17-20}, {@code ims/PAUTBUNL.PSB:18-21}, {@code ims/DLIGSAMP.PSB:18-23}). The two GSAM
 * PCBs of DLIGSAMP belong to unit {@code batch-jobs-ims-db2} (decision I2), not here.
 */
public final class Dbpautp0 {

    /** DBDNAME of the PCB ({@code ims/DBPAUTP0.dbd}). */
    public static final String DBD_NAME = "DBPAUTP0";

    private Dbpautp0() {
    }

    /** The two segment types, as the programs name them in SEGMENT(...) or in their SSAs. */
    public enum Segment {
        PAUTSUM0(1, "authorizations.pautsum0", "CIPAUSMY:CIPAUSMY", 6),
        PAUTDTL1(2, "authorizations.pautdtl1", "CIPAUDTY:CIPAUDTY", 8);

        private final int level;
        private final int keyLength;
        private final SegmentTable table;

        Segment(int level, String table, String layout, int keyLength) {
            this.level = level;
            this.keyLength = keyLength;
            this.table = new SegmentTable(table, layout);
        }

        /** The level in the hierarchy: 1 for the root, 2 for its child. */
        public int level() {
            return level;
        }

        /** The length of the sequence field: ACCNTID 6, PAUT9CTS 8. */
        public int keyLength() {
            return keyLength;
        }

        /** The length of the segment: 100, 200. */
        public int length() {
            return table.length();
        }

        /** The sequence field of a segment: its first {@link #keyLength()} bytes ({@code START=1}). */
        public byte[] keyOf(byte[] segment) {
            table.requireLength(segment);
            return Arrays.copyOf(segment, keyLength);
        }

        SegmentTable table() {
            return table;
        }
    }

    /**
     * The PSBs that name DBPAUTP0, with the processing option of their database PCB (destination/loader/IMS.md, PSBs).
     * PSBPAUTL (PROCOPT L, initial load) is left out: no program or job names it.
     */
    public enum Psb {
        /** PROCOPT AP: PAUDBLOD, CBPAUP0C, COPAUA0C, COPAUS0C, COPAUS1C ({@code ims/PSBPAUTB.psb:17-20}). */
        PSBPAUTB("AP"),
        /** PROCOPT GOTP: PAUDBUNL ({@code ims/PAUTBUNL.PSB:18-21}). */
        PAUTBUNL("GOTP"),
        /** PROCOPT GOTP on its database PCB: DBUNLDGS ({@code ims/DLIGSAMP.PSB:18-23}). */
        DLIGSAMP("GOTP");

        private final String procopt;

        Psb(String procopt) {
            this.procopt = procopt;
        }

        /** The PROCOPT of the database PCB, PAUTBPCB. */
        public String procopt() {
            return procopt;
        }

        /** The PSB of this name, if DBPAUTP0 has one. */
        public static Optional<Psb> named(String name) {
            return Arrays.stream(values()).filter(p -> p.name().equals(name == null ? null : name.strip())).findFirst();
        }
    }

    /**
     * The PSB of a batch step (BMP or DLI region), scheduled for the whole step.
     *
     * @param unitOfWork the unit of work of the step ({@code StepUnitOfWork}, policy BATCH_STEP_RECOVERABLE, F9):
     *                   {@link BatchPsb#checkpoint()} commits it
     */
    public static BatchPsb batch(DataSource database, Psb psb, UnitOfWork unitOfWork) {
        return new BatchPsb(new DliPcb(database, psb), unitOfWork);
    }

    /** The scheduling of PSBs by one online task (EXEC DLI SCHD and TERM), in the unit of work of the task (S13). */
    public static PsbScheduler online(DataSource database, UnitOfWork unitOfWork) {
        return new PsbScheduler(database, unitOfWork);
    }
}
