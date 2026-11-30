package org.carddemo.users.programs;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.carddemo.sharedcore.file.FileResult;
import org.carddemo.sharedcore.program.OnlineProgram;
import org.carddemo.sharedcore.program.Reply;
import org.carddemo.sharedcore.program.Responses;
import org.carddemo.sharedcore.program.Task;
import org.carddemo.users.data.SecUserData;
import org.carddemo.users.data.UserSecurityFile;

/**
 * COSGN00C, the sign-on screen of CardDemo ({@code legacy/app/cbl/COSGN00C.cbl}), transaction CC00, map COSGN0A of
 * map set COSGN00. One task of the pseudo-conversation: paragraphs and working-storage names are those of the source.
 */
public final class Cosgn00c implements OnlineProgram {

    @Override
    public String name() {
        return "COSGN00C";
    }

    @Override
    public Reply handle(Task task) {
        Run run = new Run(task);
        try {
            run.mainPara();
        } catch (TaskEnd end) {
            // EXEC CICS RETURN or XCTL: control does not come back to the program
        }
        return new Reply(List.copyOf(run.sends), Optional.of(run.transfer), run.transferCommarea, List.of(), 0);
    }

    /** RETURN and XCTL end the task where they are issued. */
    private static final class TaskEnd extends RuntimeException {
        TaskEnd() {
            super(null, null, false, false);
        }
    }

    /** The fields of COSGN0AI / COSGN0AO in the order of {@code legacy/app/cpy-bms/COSGN00.CPY:17-152}. */
    private static final Map<String, Integer> COSGN0A_FIELDS = cosgn0a();

    private static Map<String, Integer> cosgn0a() {
        Map<String, Integer> f = new LinkedHashMap<>();
        f.put("TRNNAME", 4);
        f.put("TITLE01", 40);
        f.put("CURDATE", 8);
        f.put("PGMNAME", 8);
        f.put("TITLE02", 40);
        f.put("CURTIME", 9);
        f.put("APPLID", 8);
        f.put("SYSID", 8);
        f.put("USERID", 8);
        f.put("PASSWD", 8);
        f.put("ERRMSG", 78);
        return java.util.Collections.unmodifiableMap(f);
    }

    /** DFHMSD CTRL=(ALARM,FREEKB) of map set COSGN00 ({@code legacy/app/bms/COSGN00.bms:19}): on every SEND MAP of it. */
    private static final Set<String> MAPSET_CTRL = Set.of("ALARM", "FREEKB");

    // COTTL01Y.cpy:18-22, CSMSG01Y.cpy:18-21
    private static final String CCDA_TITLE01 = "      AWS Mainframe Modernization       ";
    private static final String CCDA_TITLE02 = "              CardDemo                  ";
    private static final String CCDA_MSG_THANK_YOU = Cobol.move("Thank you for using CardDemo application...", 50);
    private static final String CCDA_MSG_INVALID_KEY = Cobol.move("Invalid key pressed. Please see below...", 50);

    /** The working storage of one task (COSGN00C.cbl:35-58) and what the task sends. */
    private static final class Run {
        // WS-VARIABLES, COSGN00C.cbl:35-46
        static final String WS_PGMNAME = "COSGN00C";
        static final String WS_TRANID = "CC00";
        static final String WS_USRSEC_FILE = "USRSEC  ";
        String wsMessage = Cobol.spaces(80);
        String wsErrFlg = "N";
        int wsRespCd;
        int wsReasCd;
        String wsUserId = Cobol.lowValues(8);
        String wsUserPwd = Cobol.lowValues(8);

        final CardDemoCommarea carddemoCommarea = new CardDemoCommarea();                     // COPY COCOM01Y
        final SymbolicMap cosgn0a = new SymbolicMap("COSGN00", "COSGN0A", COSGN0A_FIELDS);    // COPY COSGN00
        SecUserData secUserData = new SecUserData(Cobol.lowValues(8), Cobol.lowValues(20), Cobol.lowValues(20),
                Cobol.lowValues(8), Cobol.lowValues(1), Cobol.lowValues(23));               // COPY CSUSR01Y

        final Task task;
        final List<Reply.Send> sends = new ArrayList<>();
        Reply.Transfer transfer;
        Map<String, String> transferCommarea = Map.of();

        Run(Task task) {
            this.task = task;
        }

        boolean errFlgOn() {
            return wsErrFlg.equals("Y");
        }

        // ------------------------------------------------------------ MAIN-PARA, COSGN00C.cbl:73-102
        void mainPara() {
            wsErrFlg = "N";                                         // SET ERR-FLG-OFF TO TRUE
            wsMessage = Cobol.spaces(80);                           // MOVE SPACES TO WS-MESSAGE
            cosgn0a.move("ERRMSG", "");                             //                ERRMSGO OF COSGN0AO

            if (task.commarea().isEmpty()) {                        // IF EIBCALEN = 0
                cosgn0a.lowValues();                                // MOVE LOW-VALUES TO COSGN0AO
                cosgn0a.setLength("USERID", -1);                    // MOVE -1 TO USERIDL OF COSGN0AI
                sendSignonScreen();
            } else {
                switch (aid()) {
                    case "ENTER" -> processEnterKey();
                    case "PF3" -> {
                        wsMessage = Cobol.move(CCDA_MSG_THANK_YOU, 80);
                        sendPlainText();
                    }
                    default -> {
                        wsErrFlg = "Y";
                        wsMessage = Cobol.move(CCDA_MSG_INVALID_KEY, 80);
                        sendSignonScreen();
                    }
                }
            }

            // EXEC CICS RETURN TRANSID (WS-TRANID) COMMAREA (CARDDEMO-COMMAREA) LENGTH(160)
            transfer = new Reply.Transfer(Reply.Transfer.Kind.RETURN, Optional.empty(), Optional.of(WS_TRANID));
            transferCommarea = carddemoCommarea.asMap();
            throw new TaskEnd();
        }

        /** EIBAID; a task started with no key (not possible for CC00 with a commarea) matches no WHEN but OTHER. */
        private String aid() {
            return task.stimulus() instanceof Task.KeyPressed k ? k.aid().name() : "";
        }

        // ------------------------------------------------------------ PROCESS-ENTER-KEY, COSGN00C.cbl:108-140
        void processEnterKey() {
            // EXEC CICS RECEIVE MAP('COSGN0A') MAPSET('COSGN00') RESP(WS-RESP-CD) RESP2(WS-REAS-CD)
            Optional<Responses.Forced> forced = task.responses().at("RECEIVE", "COSGN0A");
            if (forced.isEmpty() || Cics.resp(forced.get()) == Cics.NORMAL) {
                cosgn0a.receive(task.stimulus() instanceof Task.KeyPressed k ? k.fields() : Map.of());
                wsRespCd = Cics.NORMAL;
            } else {
                // a failed RECEIVE moves nothing into the map, except what the test states the area holds after it
                cosgn0a.setInput(Cics.area(forced, "COSGN0AI"));
                wsRespCd = Cics.resp(forced.get());
            }
            wsReasCd = Cics.resp2(forced);

            String useridi = cosgn0a.get("USERID");
            String passwdi = cosgn0a.get("PASSWD");
            if (Cobol.isSpaces(useridi) || Cobol.isLowValues(useridi)) {
                wsErrFlg = "Y";
                wsMessage = Cobol.move("Please enter User ID ...", 80);
                cosgn0a.setLength("USERID", -1);
                sendSignonScreen();
            } else if (Cobol.isSpaces(passwdi) || Cobol.isLowValues(passwdi)) {
                wsErrFlg = "Y";
                wsMessage = Cobol.move("Please enter Password ...", 80);
                cosgn0a.setLength("PASSWD", -1);
                sendSignonScreen();
            }

            // MOVE FUNCTION UPPER-CASE(USERIDI OF COSGN0AI) TO WS-USER-ID CDEMO-USER-ID
            String upper = Cobol.upperCase(cosgn0a.get("USERID"));
            wsUserId = Cobol.move(upper, 8);
            carddemoCommarea.move(CardDemoCommarea.CDEMO_USER_ID, upper);
            // MOVE FUNCTION UPPER-CASE(PASSWDI OF COSGN0AI) TO WS-USER-PWD
            wsUserPwd = Cobol.move(Cobol.upperCase(cosgn0a.get("PASSWD")), 8);

            if (!errFlgOn()) {
                readUserSecFile();
            }
        }

        // ------------------------------------------------------------ SEND-SIGNON-SCREEN, COSGN00C.cbl:145-157
        void sendSignonScreen() {
            populateHeaderInfo();
            cosgn0a.move("ERRMSG", wsMessage);                      // MOVE WS-MESSAGE TO ERRMSGO OF COSGN0AO
            // EXEC CICS SEND MAP('COSGN0A') MAPSET('COSGN00') FROM(COSGN0AO) ERASE CURSOR
            java.util.Set<String> options = new java.util.LinkedHashSet<>(List.of("ERASE", "CURSOR"));
            options.addAll(MAPSET_CTRL);
            sends.add(new Reply.Screen(cosgn0a.mapset(), cosgn0a.map(), cosgn0a.output(), cosgn0a.cursor(), Set.copyOf(options)));
        }

        // ------------------------------------------------------------ SEND-PLAIN-TEXT, COSGN00C.cbl:162-172
        void sendPlainText() {
            // EXEC CICS SEND TEXT FROM(WS-MESSAGE) LENGTH(LENGTH OF WS-MESSAGE) ERASE FREEKB
            sends.add(new Reply.Text(wsMessage, Set.of("ERASE", "FREEKB")));
            // EXEC CICS RETURN: no transaction, no commarea
            transfer = new Reply.Transfer(Reply.Transfer.Kind.RETURN, Optional.empty(), Optional.empty());
            transferCommarea = Map.of();
            throw new TaskEnd();
        }

        // ------------------------------------------------------------ POPULATE-HEADER-INFO, COSGN00C.cbl:177-204
        void populateHeaderInfo() {
            LocalDateTime now = LocalDateTime.now(task.clock());   // MOVE FUNCTION CURRENT-DATE TO WS-CURDATE-DATA

            cosgn0a.move("TITLE01", CCDA_TITLE01);
            cosgn0a.move("TITLE02", CCDA_TITLE02);
            cosgn0a.move("TRNNAME", WS_TRANID);
            cosgn0a.move("PGMNAME", WS_PGMNAME);

            // WS-CURDATE-MM-DD-YY: MM / DD / last two digits of the year (WS-CURDATE-YEAR(3:2))
            String curdateMmDdYy = two(now.getMonthValue()) + "/" + two(now.getDayOfMonth()) + "/" + two(now.getYear() % 100);
            cosgn0a.move("CURDATE", curdateMmDdYy);
            String curtimeHhMmSs = two(now.getHour()) + ":" + two(now.getMinute()) + ":" + two(now.getSecond());
            cosgn0a.move("CURTIME", curtimeHhMmSs);

            // EXEC CICS ASSIGN APPLID(APPLIDO OF COSGN0AO): 8 characters
            cosgn0a.move("APPLID", Cics.APPLID);
            // EXEC CICS ASSIGN SYSID(SYSIDO OF COSGN0AO): CICS writes 4 characters, the other 4 of SYSIDO stay as they were
            cosgn0a.overlay("SYSID", Cics.SYSID);
        }

        private static String two(int n) {
            return n < 10 ? "0" + n : Integer.toString(n);
        }

        // ------------------------------------------------------------ READ-USER-SEC-FILE, COSGN00C.cbl:209-257
        void readUserSecFile() {
            // EXEC CICS READ DATASET(WS-USRSEC-FILE) INTO(SEC-USER-DATA) RIDFLD(WS-USER-ID) KEYLENGTH(8) RESP RESP2
            Optional<Responses.Forced> forced = task.responses().at("READ", WS_USRSEC_FILE);
            if (forced.isEmpty() || Cics.resp(forced.get()) == Cics.NORMAL) {
                FileResult<SecUserData> r = new UserSecurityFile(task.database()).read(wsUserId);
                r.record().ifPresent(rec -> secUserData = rec);
                wsRespCd = forced.isPresent() ? Cics.NORMAL : Cics.resp(r.condition());
            } else {
                wsRespCd = Cics.resp(forced.get());
            }
            wsReasCd = forced.isPresent() ? Cics.resp2(forced) : 0;

            if (wsRespCd == Cics.NORMAL) {
                if (secUserData.secUsrPwd().equals(wsUserPwd)) {
                    carddemoCommarea.move(CardDemoCommarea.CDEMO_FROM_TRANID, WS_TRANID);
                    carddemoCommarea.move(CardDemoCommarea.CDEMO_FROM_PROGRAM, WS_PGMNAME);
                    carddemoCommarea.move(CardDemoCommarea.CDEMO_USER_ID, wsUserId);
                    carddemoCommarea.move(CardDemoCommarea.CDEMO_USER_TYPE, secUserData.secUsrType());
                    carddemoCommarea.move(CardDemoCommarea.CDEMO_PGM_CONTEXT, "0");   // MOVE ZEROS, PIC 9(01)

                    String program = carddemoCommarea.get(CardDemoCommarea.CDEMO_USER_TYPE).equals(CardDemoCommarea.USRTYP_ADMIN)
                            ? "COADM01C" : "COMEN01C";
                    // EXEC CICS XCTL PROGRAM(...) COMMAREA(CARDDEMO-COMMAREA)
                    transfer = new Reply.Transfer(Reply.Transfer.Kind.XCTL, Optional.of(program), Optional.empty());
                    transferCommarea = carddemoCommarea.asMap();
                    throw new TaskEnd();
                } else {
                    wsMessage = Cobol.move("Wrong Password. Try again ...", 80);
                    cosgn0a.setLength("PASSWD", -1);
                    sendSignonScreen();
                }
            } else if (wsRespCd == Cics.NOTFND) {
                wsErrFlg = "Y";
                wsMessage = Cobol.move("User not found. Try again ...", 80);
                cosgn0a.setLength("USERID", -1);
                sendSignonScreen();
            } else {
                wsErrFlg = "Y";
                wsMessage = Cobol.move("Unable to verify the User ...", 80);
                cosgn0a.setLength("USERID", -1);
                sendSignonScreen();
            }
        }
    }
}
