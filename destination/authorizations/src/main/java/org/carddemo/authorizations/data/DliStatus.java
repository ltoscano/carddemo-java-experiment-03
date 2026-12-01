package org.carddemo.authorizations.data;

/**
 * The DL/I status codes the data access of DBPAUTP0 answers (the PCB status of a CALL 'CBLTDLI', DIBSTAT of an
 * EXEC DLI), as the programs test them ({@code legacy/app/app-authorization-ims-db2-mq/cbl/COPAUS0C.cbl:80-91},
 * {@code CBPAUP0C.cbl:227-237}, {@code PAUDBLOD.CBL:253-262}, {@code DBUNLDGS.CBL:232-256}). Meanings from IBM's IMS
 * documentation (DL/I status codes); not verified by execution: there is no IMS here.
 */
public final class DliStatus {

    private DliStatus() {
    }

    /** Two blanks: the call succeeded. */
    public static final String OK = "  ";
    /** GE: the segment asked for was not found (GU, GNP, or the parent of an ISRT). */
    public static final String NOT_FOUND = "GE";
    /** GB: a GN reached the end of the database. */
    public static final String END_OF_DATABASE = "GB";
    /** GP: a GNP with no parentage established (no successful GU or GN before it). */
    public static final String NO_PARENTAGE = "GP";
    /** II: an ISRT of a segment whose sequence field exists already under the same parent. */
    public static final String DUPLICATE = "II";
    /** DJ: a REPL or DLET not immediately preceded by a successful get of that segment on the PCB. */
    public static final String NO_PRECEDING_GET = "DJ";
    /** DA: a REPL or DLET whose I/O area has a sequence field other than the one of the segment got. */
    public static final String KEY_CHANGED = "DA";
    /** AM: a call the processing option of the PCB does not allow (ISRT, REPL, DLET with PROCOPT G). */
    public static final String NOT_ALLOWED_BY_PROCOPT = "AM";
    /** TC: EXEC DLI SCHD while a PSB is scheduled already in the task. */
    public static final String ALREADY_SCHEDULED = "TC";
    /** TE: EXEC DLI SCHD of a PSB that cannot be scheduled (here: one the database does not define). */
    public static final String CANNOT_SCHEDULE = "TE";
    /** TH: a DL/I call while no PSB is scheduled (after TERM or a syncpoint). */
    public static final String NOT_SCHEDULED = "TH";
}
