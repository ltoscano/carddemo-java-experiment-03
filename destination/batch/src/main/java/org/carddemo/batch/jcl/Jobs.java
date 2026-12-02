package org.carddemo.batch.jcl;

import static org.carddemo.batch.jcl.Dd.concatenation;
import static org.carddemo.batch.jcl.Dd.create;
import static org.carddemo.batch.jcl.Dd.createGeneration;
import static org.carddemo.batch.jcl.Dd.dataset;
import static org.carddemo.batch.jcl.Dd.inStream;
import static org.carddemo.batch.jcl.Dd.shr;
import static org.carddemo.batch.jcl.Dd.shrGeneration;
import static org.carddemo.batch.jcl.Dd.sysout;
import static org.carddemo.batch.jcl.Step.exec;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.carddemo.batch.jcl.Dd.Disp;
import org.carddemo.batch.jcl.Step.Cond.Op;

/**
 * The jobs of the legacy that run programs or copy and sort ({@code legacy/app/jcl/}), read once from their JCL and
 * written here (decision JR1): every step, every DD statement, PARM, COND and in-stream data as the JCL has them,
 * with the lines they come from. What is left out, everywhere: the JOB statement's accounting and output classes,
 * {@code JOBLIB JCLLIB} and {@code STEPLIB} (the load library: a program is found by its name, {@code Programs}),
 * UNIT, SPACE and BLKSIZE (where a dataset is kept is the {@code Catalog}'s business). Procedure REPROC
 * ({@code legacy/app/proc/REPROC.prc:21-28}) is expanded where a job calls it, its SYSIN {@code &CNTLLIB(REPROCT)}
 * being the one statement of {@code legacy/app/ctl/REPROCT.ctl:15} (the member of
 * {@code app-transaction-type-db2/ctl/REPROCT.ctl} is the same). {@code legacy/app/proc/TRANREPT.prc} is a copy of
 * the steps of {@code TRANREPT.jcl} that no job calls.
 */
public final class Jobs {

    private static final String HLQ = "AWS.M2.CARDDEMO.";
    private static final String ACCTDATA = HLQ + "ACCTDATA.VSAM.KSDS";
    private static final String CARDDATA = HLQ + "CARDDATA.VSAM.KSDS";
    private static final String CUSTDATA = HLQ + "CUSTDATA.VSAM.KSDS";
    private static final String CARDXREF = HLQ + "CARDXREF.VSAM.KSDS";
    private static final String TRANSACT = HLQ + "TRANSACT.VSAM.KSDS";
    private static final String TCATBALF = HLQ + "TCATBALF.VSAM.KSDS";

    /** {@code legacy/app/ctl/REPROCT.ctl:15}, the SYSIN of procedure REPROC. */
    private static final String REPROCT = "    REPRO INFILE(FILEIN) OUTFILE(FILEOUT)";

    private Jobs() {
    }

    /**
     * The dataset FTPJCLS sends ({@code legacy/app/jcl/FTPJCL.JCL:40}; {@code CARDEMO}, with one D, as the job writes
     * it). No job of the legacy creates it, so nothing in the tree gives its record format: FB 80 is an assumption
     * (decision EE3), the record of a card image.
     */
    static final Dd.DataSet FTP_TEST = new Dd.DataSet("AWS.M2.CARDEMO.FTP.TEST", Optional.empty(), Disp.SHR, "FB", 80);

    /** Every job, CBTRN01C's included. */
    public static List<JobDefinition> all() {
        return List.of(readacct(), readcard(), readcust(), readxref(), posttran(), intcalc(), tranrept(), cbexport(),
                cbimport(), waitstep(), combtran(), prtcatbl(), tranbkp(), creastmt(), cbtrn01c(), ftpjcls(), txt2pdf1());
    }

    /**
     * The record format and length of a sequential dataset, as the catalog of z/OS keeps them for a dataset a program
     * opens by its name rather than through a DD (the PUT of FTP): from a DD of these jobs that gives them, else the
     * assumptions written here ({@link #FTP_TEST}); empty when nothing gives them.
     */
    public static Optional<Dd.DataSet> attributes(String dsn) {
        return java.util.stream.Stream.concat(
                        all().stream().flatMap(j -> j.steps().stream()).flatMap(s -> s.dds().stream())
                                .flatMap(d -> d.parts().stream()),
                        java.util.stream.Stream.of(FTP_TEST))
                .filter(p -> p instanceof Dd.DataSet d && d.dsn().equals(dsn) && d.generation().isEmpty() && d.lrecl() > 0)
                .map(p -> (Dd.DataSet) p).findFirst();
    }

    public static Optional<JobDefinition> named(String name) {
        return all().stream().filter(j -> j.name().equals(name.toUpperCase(Locale.ROOT))).findFirst();
    }

    /**
     * Step PRC001 of procedure REPROC called by step {@code step}: IDCAMS REPRO of FILEIN to FILEOUT
     * ({@code REPROC.prc:21-28}, the job overriding FILEIN and FILEOUT).
     */
    private static Step reproc(String step, String source, Dd filein, Dd fileout) {
        return exec(step, "IDCAMS", source + "; legacy/app/proc/REPROC.prc:21-28", sysout("SYSPRINT"), filein, fileout,
                inStream("SYSIN", REPROCT)).inProcedure("PRC001");
    }

    static JobDefinition readacct() {
        String j = "legacy/app/jcl/READACCT.jcl";
        return JobDefinition.of("READACCT", j,
                exec("PREDEL", "IEFBR14", j + ":22-28",
                        dataset("DD01", HLQ + "ACCTDATA.PSCOMP", Disp.MOD_DELETE_DELETE),
                        dataset("DD02", HLQ + "ACCTDATA.ARRYPS", Disp.MOD_DELETE_DELETE),
                        dataset("DD03", HLQ + "ACCTDATA.VBPS", Disp.MOD_DELETE_DELETE)),
                exec("STEP05", "CBACT01C", j + ":32-50",
                        shr("ACCTFILE", ACCTDATA),
                        create("OUTFILE", HLQ + "ACCTDATA.PSCOMP", "FB", 107),
                        create("ARRYFILE", HLQ + "ACCTDATA.ARRYPS", "FB", 110),
                        create("VBRCFILE", HLQ + "ACCTDATA.VBPS", "VB", 84),
                        sysout("SYSOUT"), sysout("SYSPRINT")));
    }

    static JobDefinition readcard() {
        String j = "legacy/app/jcl/READCARD.jcl";
        return JobDefinition.of("READCARD", j,
                exec("STEP05", "CBACT02C", j + ":22-28", shr("CARDFILE", CARDDATA), sysout("SYSOUT"), sysout("SYSPRINT")));
    }

    static JobDefinition readcust() {
        String j = "legacy/app/jcl/READCUST.jcl";
        return JobDefinition.of("READCUST", j,
                exec("STEP05", "CBCUS01C", j + ":21-27", shr("CUSTFILE", CUSTDATA), sysout("SYSOUT"), sysout("SYSPRINT")));
    }

    static JobDefinition readxref() {
        String j = "legacy/app/jcl/READXREF.jcl";
        return JobDefinition.of("READXREF", j,
                exec("STEP05", "CBACT03C", j + ":22-28", shr("XREFFILE", CARDXREF), sysout("SYSOUT"), sysout("SYSPRINT")));
    }

    static JobDefinition posttran() {
        String j = "legacy/app/jcl/POSTTRAN.jcl";
        return JobDefinition.of("POSTTRAN", j,
                exec("STEP15", "CBTRN02C", j + ":23-42",
                        sysout("SYSPRINT"), sysout("SYSOUT"),
                        shr("TRANFILE", TRANSACT),
                        shr("DALYTRAN", HLQ + "DALYTRAN.PS"),
                        shr("XREFFILE", CARDXREF),
                        createGeneration("DALYREJS", HLQ + "DALYREJS", 1, "F", 430),
                        shr("ACCTFILE", ACCTDATA),
                        shr("TCATBALF", TCATBALF)));
    }

    static JobDefinition intcalc() {
        String j = "legacy/app/jcl/INTCALC.jcl";
        return JobDefinition.of("INTCALC", j,
                exec("STEP15", "CBACT04C", j + ":22-41",
                        sysout("SYSPRINT"), sysout("SYSOUT"),
                        shr("TCATBALF", TCATBALF),
                        shr("XREFFILE", CARDXREF),
                        shr("XREFFIL1", HLQ + "CARDXREF.VSAM.AIX.PATH"),
                        shr("ACCTFILE", ACCTDATA),
                        shr("DISCGRP", HLQ + "DISCGRP.VSAM.KSDS"),
                        createGeneration("TRANSACT", HLQ + "SYSTRAN", 1, "F", 350)).parm("2022071800"));
    }

    static JobDefinition tranrept() {
        String j = "legacy/app/jcl/TRANREPT.jcl";
        return JobDefinition.of("TRANREPT", j,
                reproc("STEP05R", j + ":23-33",
                        shr("FILEIN", TRANSACT),
                        createGeneration("FILEOUT", HLQ + "TRANSACT.BKUP", 1, "FB", 350)),
                exec("STEP05R", "SORT", j + ":37-55",
                        shrGeneration("SORTIN", HLQ + "TRANSACT.BKUP", 1, "FB", 350),       // created at :29-33
                        inStream("SYMNAMES",
                                "TRAN-CARD-NUM,263,16,ZD",
                                "TRAN-PROC-DT,305,10,CH",
                                "PARM-START-DATE,C'2022-01-01'                                      //Date",
                                "PARM-END-DATE,C'2022-07-06'                                        //Date"),
                        inStream("SYSIN",
                                " SORT FIELDS=(TRAN-CARD-NUM,A)",
                                " INCLUDE COND=(TRAN-PROC-DT,GE,PARM-START-DATE,AND,",
                                "         TRAN-PROC-DT,LE,PARM-END-DATE)"),
                        sysout("SYSOUT"),
                        createGeneration("SORTOUT", HLQ + "TRANSACT.DALY", 1, "FB", 350)),  // DCB=(*.SORTIN)
                exec("STEP10R", "CBTRN03C", j + ":59-80",
                        sysout("SYSOUT"), sysout("SYSPRINT"),
                        shrGeneration("TRANFILE", HLQ + "TRANSACT.DALY", 1, "FB", 350),
                        shr("CARDXREF", CARDXREF),
                        shr("TRANTYPE", HLQ + "TRANTYPE.VSAM.KSDS"),
                        shr("TRANCATG", HLQ + "TRANCATG.VSAM.KSDS"),
                        shr("DATEPARM", HLQ + "DATEPARM"),
                        createGeneration("TRANREPT", HLQ + "TRANREPT", 1, "FB", 133)));
    }

    static JobDefinition cbexport() {
        String j = "legacy/app/jcl/CBEXPORT.jcl";
        return JobDefinition.of("CBEXPORT", j,
                exec("STEP01", "IDCAMS", j + ":24-39",
                        sysout("SYSPRINT"),
                        inStream("SYSIN",
                                "  DELETE AWS.M2.CARDDEMO.EXPORT.DATA CLUSTER PURGE",
                                "  SET MAXCC = 0",
                                "",
                                "  DEFINE CLUSTER (NAME(AWS.M2.CARDDEMO.EXPORT.DATA) -",
                                "                  INDEXED -",
                                "                  KEYS(4 28) -",
                                "                  RECORDSIZE(500 500) -",
                                "                  CYLINDERS(10 5) -",
                                "                  FREESPACE(10 10) -",
                                "                  SHAREOPTIONS(2 3)) -",
                                "         DATA (NAME(AWS.M2.CARDDEMO.EXPORT.DATA.DATA)) -",
                                "         INDEX (NAME(AWS.M2.CARDDEMO.EXPORT.DATA.INDEX))")),
                exec("STEP02", "CBEXPORT", j + ":43-68",
                        shr("CUSTFILE", CUSTDATA),
                        shr("ACCTFILE", ACCTDATA),
                        shr("XREFFILE", CARDXREF),
                        shr("TRANSACT", TRANSACT),
                        shr("CARDFILE", CARDDATA),
                        shr("EXPFILE", HLQ + "EXPORT.DATA"),
                        sysout("SYSOUT"), sysout("SYSPRINT")));
    }

    static JobDefinition cbimport() {
        String j = "legacy/app/jcl/CBIMPORT.jcl";
        return JobDefinition.of("CBIMPORT", j,
                exec("STEP01", "CBIMPORT", j + ":22-65",
                        shr("EXPFILE", HLQ + "EXPORT.DATA"),
                        create("CUSTOUT", HLQ + "CUSTDATA.IMPORT", "FB", 500),
                        create("ACCTOUT", HLQ + "ACCTDATA.IMPORT", "FB", 300),
                        create("XREFOUT", HLQ + "CARDXREF.IMPORT", "FB", 50),
                        create("TRNXOUT", HLQ + "TRANSACT.IMPORT", "FB", 350),
                        create("ERROUT", HLQ + "IMPORT.ERRORS", "FB", 132),
                        sysout("SYSOUT"), sysout("SYSPRINT")));
    }

    static JobDefinition waitstep() {
        String j = "legacy/app/jcl/WAITSTEP.jcl";
        return JobDefinition.of("WAITSTEP", j,
                exec("WAIT", "COBSWAIT", j + ":22-27",
                        sysout("SYSOUT"),
                        inStream("SYSIN", "00003600      VALUE IN CENTISECONDS                                     00080000")));
    }

    static JobDefinition combtran() {
        String j = "legacy/app/jcl/COMBTRAN.jcl";
        return JobDefinition.of("COMBTRAN", j,
                exec("STEP05R", "SORT", j + ":22-37",
                        concatenation("SORTIN",
                                shrGeneration("SORTIN", HLQ + "TRANSACT.BKUP", 0, "FB", 350),      // TRANBKP.jcl:29-33
                                shrGeneration("SORTIN", HLQ + "SYSTRAN", 0, "F", 350)),            // INTCALC.jcl:37-41
                        inStream("SYMNAMES", "TRAN-ID,1,16,CH"),
                        inStream("SYSIN", " SORT FIELDS=(TRAN-ID,A)"),
                        sysout("SYSOUT"),
                        createGeneration("SORTOUT", HLQ + "TRANSACT.COMBINED", 1, "FB", 350)),  // DCB=(*.SORTIN)
                exec("STEP10", "IDCAMS", j + ":41-49",
                        sysout("SYSPRINT"),
                        shrGeneration("TRANSACT", HLQ + "TRANSACT.COMBINED", 1, "FB", 350),
                        shr("TRANVSAM", TRANSACT),
                        inStream("SYSIN", "   REPRO INFILE(TRANSACT) OUTFILE(TRANVSAM)")));
    }

    static JobDefinition prtcatbl() {
        String j = "legacy/app/jcl/PRTCATBL.jcl";
        return JobDefinition.of("PRTCATBL", j,
                exec("DELDEF", "IEFBR14", j + ":21-25",
                        dataset("THEFILE", HLQ + "TCATBALF.REPT", Disp.MOD_DELETE)),
                reproc("STEP05R", j + ":29-39",
                        shr("FILEIN", TCATBALF),
                        createGeneration("FILEOUT", HLQ + "TCATBALF.BKUP", 1, "FB", 50)),
                exec("STEP10R", "SORT", j + ":43-63",
                        shrGeneration("SORTIN", HLQ + "TCATBALF.BKUP", 1, "FB", 50),         // created at :35-39
                        inStream("SYMNAMES",
                                "TRANCAT-ACCT-ID,1,11,ZD",
                                "TRANCAT-TYPE-CD,12,2,CH",
                                "TRANCAT-CD,14,4,ZD",
                                "TRAN-CAT-BAL,18,11,ZD"),
                        inStream("SYSIN",
                                " SORT FIELDS=(TRANCAT-ACCT-ID,A,TRANCAT-TYPE-CD,A,TRANCAT-CD,A)",
                                " OUTREC FIELDS=(TRANCAT-ACCT-ID,X,",
                                "     TRANCAT-TYPE-CD,X,",
                                "     TRANCAT-CD,X,",
                                "     TRAN-CAT-BAL,EDIT=(TTTTTTTTT.TT),9X)"),
                        sysout("SYSOUT"),
                        create("SORTOUT", HLQ + "TCATBALF.REPT", "FB", 40)));
    }

    static JobDefinition tranbkp() {
        String j = "legacy/app/jcl/TRANBKP.jcl";
        return JobDefinition.of("TRANBKP", j,
                reproc("STEP05R", j + ":23-33",
                        shr("FILEIN", TRANSACT),
                        createGeneration("FILEOUT", HLQ + "TRANSACT.BKUP", 1, "FB", 350)),
                exec("STEP05", "IDCAMS", j + ":37-46",
                        sysout("SYSPRINT"),
                        inStream("SYSIN",
                                "   DELETE AWS.M2.CARDDEMO.TRANSACT.VSAM.KSDS -",
                                "          CLUSTER",
                                "   IF MAXCC LE 08 THEN SET MAXCC = 0",
                                "   DELETE AWS.M2.CARDDEMO.TRANSACT.VSAM.AIX -",
                                "          ALTERNATEINDEX",
                                "   IF MAXCC LE 08 THEN SET MAXCC = 0")),
                exec("STEP10", "IDCAMS", j + ":51-68",
                        sysout("SYSPRINT"),
                        inStream("SYSIN",
                                "   DEFINE CLUSTER (NAME(AWS.M2.CARDDEMO.TRANSACT.VSAM.KSDS) -",
                                "          CYLINDERS(1 5) -",
                                "          VOLUMES(AWSHJ1 -",
                                "          ) -",
                                "          KEYS(16 0) -",
                                "          RECORDSIZE(350 350) -",
                                "          SHAREOPTIONS(2 3) -",
                                "          ERASE -",
                                "          INDEXED -",
                                "          ) -",
                                "          DATA (NAME(AWS.M2.CARDDEMO.TRANSACT.VSAM.KSDS.DATA) -",
                                "          ) -",
                                "          INDEX (NAME(AWS.M2.CARDDEMO.TRANSACT.VSAM.KSDS.INDEX) -",
                                "          )")).cond(4, Op.LT));
    }

    static JobDefinition creastmt() {
        String j = "legacy/app/jcl/CREASTMT.JCL";
        return JobDefinition.of("CREASTMT", j,
                exec("DELDEF01", "IDCAMS", j + ":22-40",
                        sysout("SYSPRINT"),
                        inStream("SYSIN",
                                "  DELETE    AWS.M2.CARDDEMO.TRXFL.SEQ",
                                "  DELETE    AWS.M2.CARDDEMO.TRXFL.VSAM.KSDS                     -",
                                "            CLUSTER",
                                "  SET       MAXCC = 0",
                                "  DEFINE    CLUSTER  (NAME(AWS.M2.CARDDEMO.TRXFL.VSAM.KSDS)     -",
                                "                      KEYS(32 0)                                -",
                                "                      VOLUMES(TSU023)                           -",
                                "                      RECORDSIZE(350 350)                       -",
                                "                      SHAREOPTIONS(2 3)                         -",
                                "                      ERASE                                     -",
                                "                      INDEXED                                   -",
                                "                      CYL(1 5))                                 -",
                                "            DATA      (NAME(AWS.M2.CARDDEMO.TRXFL.DATA)         -",
                                "                      CISZ(4096))                               -",
                                "            INDEX     (NAME(AWS.M2.CARDDEMO.TRXFL.INDEX))")),
                exec("STEP010", "SORT", j + ":44-55",
                        shr("SORTIN", TRANSACT),
                        sysout("SYSPRINT"), sysout("SYSOUT"),
                        create("SORTOUT", HLQ + "TRXFL.SEQ", "FB", 350),
                        inStream("SYSIN",
                                "  SORT FIELDS=(263,16,CH,A,1,16,CH,A)",
                                "  OUTREC FIELDS=(1:263,16,17:1,262,279:279,50)")),
                exec("STEP020", "IDCAMS", j + ":56-62",
                        sysout("SYSPRINT"),
                        shr("INFILE", HLQ + "TRXFL.SEQ", "FB", 350),                          // created at :48-51
                        shr("OUTFILE", HLQ + "TRXFL.VSAM.KSDS"),
                        inStream("SYSIN", "  REPRO INFILE(INFILE) OUTFILE(OUTFILE)")).cond(0, Op.NE),
                exec("STEP030", "IEFBR14", j + ":66-75",
                        dataset("HTMLFILE", HLQ + "STATEMNT.HTML", Disp.MOD_DELETE_DELETE),
                        dataset("STMTFILE", HLQ + "STATEMNT.PS", Disp.MOD_DELETE_DELETE)).cond(0, Op.NE),
                exec("STEP040", "CBSTM03A", j + ":79-96",
                        sysout("SYSPRINT"), sysout("SYSOUT"),
                        shr("TRNXFILE", HLQ + "TRXFL.VSAM.KSDS"),
                        shr("XREFFILE", CARDXREF),
                        shr("ACCTFILE", ACCTDATA),
                        shr("CUSTFILE", CUSTDATA),
                        create("STMTFILE", HLQ + "STATEMNT.PS", "FB", 80),
                        create("HTMLFILE", HLQ + "STATEMNT.HTML", "FB", 100)).cond(0, Op.NE));
    }

    /**
     * CBTRN01C, which no job runs: a job without schedule under its launch contract (decision S6), the bindings of
     * {@code bounded-contexts/decisions.json} (aliases of CBTRN01C): DALYTRAN, TRANFILE, XREFFILE and ACCTFILE as
     * POSTTRAN binds them for CBTRN02C ({@code POSTTRAN.jcl:28-42}), CUSTFILE and CARDFILE the customer and card
     * masters. The binding is an assumption, proven by no job. The job and its step are named after the program
     * (decision JR2).
     */
    static JobDefinition cbtrn01c() {
        return JobDefinition.of("CBTRN01C", "decision S6; bounded-contexts/decisions.json",
                exec("STEP01", "CBTRN01C", "decision S6",
                        shr("DALYTRAN", HLQ + "DALYTRAN.PS"),
                        shr("CUSTFILE", CUSTDATA),
                        shr("XREFFILE", CARDXREF),
                        shr("CARDFILE", CARDDATA),
                        shr("ACCTFILE", ACCTDATA),
                        shr("TRANFILE", TRANSACT),
                        sysout("SYSOUT"), sysout("SYSPRINT")));
    }

    /**
     * FTPJCLS, member FTPJCL ({@code legacy/app/jcl/FTPJCL.JCL:1}: the JOB statement names it FTPJCLS, decision EE1):
     * one FTP step whose input is the server, the user, the password, then the subcommands. The PARM of the step is
     * commented out in the job ({@code :31}); REGION is left out as everywhere.
     */
    static JobDefinition ftpjcls() {
        String j = "legacy/app/jcl/FTPJCL.JCL";
        return JobDefinition.of("FTPJCLS", j,
                exec("STEP1", "FTP", j + ":30-41",
                        inStream("SYSIN",
                                " 172.31.21.124",
                                " carddemousr",
                                " ftpdemo1",
                                " ASCII",
                                " pwd",
                                " dir",
                                " cd /ftpfolder",
                                " PUT 'AWS.M2.CARDEMO.FTP.TEST' welcome.txt",
                                " QUIT")));
    }

    /**
     * TXT2PDF1 ({@code legacy/app/jcl/TXT2PDF1.JCL}): TSO in batch (IKJEFT1B) runs the exec TXT2PDF on the statements
     * CBSTM03A writes (INDD, FB 80 as created at {@code CREASTMT.JCL:79-96}) into
     * {@code AWS.M2.CARDDEMO.STATEMNT.PS.PDF}. STEPLIB and SYSEXEC (the load and exec libraries of TXT2PDF, {@code :28-31})
     * are left out: the converter is {@code org.carddemo.batch.utility.Tso} (decision S15). COND=(0,NE) on the first
     * step of the job tests nothing.
     */
    static JobDefinition txt2pdf1() {
        String j = "legacy/app/jcl/TXT2PDF1.JCL";
        return JobDefinition.of("TXT2PDF1", j,
                exec("TXT2PDF", "IKJEFT1B", j + ":24-40",
                        shr("INDD", HLQ + "STATEMNT.PS", "FB", 80),                         // created at CREASTMT.JCL:79-96
                        sysout("SYSPRINT"), sysout("SYSTSPRT"),
                        inStream("SYSTSIN",
                                " %TXT2PDF BROWSE Y IN DD:INDD +",
                                " OUT 'AWS.M2.CARDDEMO.STATEMNT.PS.PDF'")).cond(0, Op.NE));
    }
}
