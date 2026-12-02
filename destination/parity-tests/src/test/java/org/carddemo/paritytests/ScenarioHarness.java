package org.carddemo.paritytests;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.carddemo.sharedcore.file.FileBarrier;
import org.carddemo.sharedcore.uow.TaskUnitOfWork;
import org.carddemo.paritytests.ScenarioData.KeyedTable;
import org.carddemo.paritytests.ScenarioData.Place;
import org.carddemo.paritytests.ScenarioData.Segments;
import org.carddemo.paritytests.ScenarioData.SeqFile;
import org.carddemo.paritytests.ScenarioData.SetUpException;
import org.carddemo.paritytests.ScenarioData.SqlTable;
import org.carddemo.sharedcore.program.Abend;
import org.carddemo.sharedcore.program.Aid;
import org.carddemo.sharedcore.program.BatchProgram;
import org.carddemo.sharedcore.program.Dataset;
import org.carddemo.sharedcore.program.JobStep;
import org.carddemo.sharedcore.program.OnlineProgram;
import org.carddemo.sharedcore.program.Platform;
import org.carddemo.sharedcore.program.Reply;
import org.carddemo.sharedcore.program.Responses;
import org.carddemo.sharedcore.program.Task;
import tools.jackson.databind.JsonNode;

/**
 * The harness of the scenarios (step 7, section 7 of the skill): {@code given} is set up (data through the codec,
 * from the legacy sample where the scenario names an existing key), {@code when} is applied through the interaction
 * contract (or the launch contract for a batch program), and everything {@code then} states in the format of the
 * scenarios is compared, nothing it does not state. Field values are compared as the legacy holds them: padded to
 * the length of the map field or of the copybook field. Decision P9 says what is done with keys outside the format.
 */
final class ScenarioHarness {

    /**
     * The keys of {@code given} the harness sets up (P9, extended by PC1 to PC4); {@code platform} is in the format but
     * names a condition no test can create; any other key is outside the format.
     */
    static final Set<String> GIVEN = Set.of("commarea", "data", "clock", "after", "screen", "state", "responses");
    /**
     * The keys of a data row the harness reads: those of the format, and two the other model added that have one exact
     * meaning (PC6): {@code dataset}, accepted when it is the dataset of the store named (or an alternate index path
     * over it), and {@code records}, the records of a sequential file in order ({@code []}: present and empty). A row
     * of the hierarchical database reads two more, {@code segment} and {@code parent} ({@link ScenarioSegments#ROW}).
     */
    static final Set<String> ROW = Set.of("store", "key", "fields", "absent", "dataset", "records");

    private ScenarioHarness() {
    }

    /**
     * What the harness sets up, all of it in a real run; the proofs switch one part off to show that a stand-in which
     * needs it then fails (completion of step 7).
     */
    enum Setup { FULL, WITHOUT_AFTER, WITHOUT_SCREEN, WITHOUT_STATE }

    /** The outcome of a run: what the program answered, or the abend, and the forced responses it never asked for. */
    record Outcome(Integer exit, Abend abend, List<String> log, Reply reply, Map<String, Dataset> datasets, Map<String, Place> places,
            List<String> unusedResponses, Path work) {
    }

    /**
     * What the scenario gives that the harness cannot create (P9): a key of {@code given} outside the format, a
     * condition of the platform ({@code given.platform}), a scenario it follows that cannot be set up, a data row with
     * keys outside the format, a store with no place in the destination, a stimulus outside the format. Empty: the
     * scenario can be run.
     */
    static List<String> cannotSetUp(Scenario s) {
        return cannotSetUp(s, new java.util.HashSet<>());
    }

    private static List<String> cannotSetUp(Scenario s, Set<String> chain) {
        List<String> why = new ArrayList<>();
        Json.fields(s.given()).keySet().stream().filter(k -> !GIVEN.contains(k) && !k.equals("platform")).sorted()
                .forEach(k -> why.add("given." + k + " (outside the format of the scenarios)"));
        if (s.given().has("platform")) {
            JsonNode pf = s.given().get("platform");
            why.add("given.platform: a condition of the platform that no test can create (" + (pf.isString() ? pf.asString() : pf.toString()) + ")");
        }
        JsonNode afterNode = s.given().get("after");
        String after = afterNode != null && afterNode.isString() ? afterNode.asString() : null;
        if (afterNode != null && !afterNode.isNull() && after == null) {
            why.add("given.after: not the id of a scenario (" + afterNode + ")");
        }
        if (after != null) {
            chain.add(s.id());
            Optional<Scenario> pred = Scenario.find(s.program(), after);
            if (pred.isEmpty() || chain.contains(after)) {
                why.add("given.after: " + after + (pred.isEmpty() ? " is not a scenario of " + s.program() : " closes a cycle of scenarios"));
            } else if (pred.get().batch() != s.batch()) {
                why.add("given.after: " + after + " is not started the same way (batch and online)");
            } else if (!cannotSetUp(pred.get(), chain).isEmpty()) {
                why.add("given.after: " + after + " cannot be set up");
            }
        }
        JsonNode screen = s.given().get("screen");
        if (screen != null && !screen.isNull()) {
            String map = Json.text(screen.get("map"));
            Json.fields(screen).keySet().stream().filter(k -> !k.equals("map") && !k.equals("fields")).sorted()
                    .forEach(k -> why.add("given.screen." + k + " (a screen has only map and fields)"));
            if (!screen.isObject() || (screen.has("fields") && !screen.get("fields").isObject())) {
                why.add("given.screen: not an object with map and fields");
            } else if (!s.when().has("aid")) {
                why.add("given.screen: the scenario is not started by a key pressed on a map");
            } else if (map != null && s.when().has("map") && !map.equals(Json.text(s.when().get("map")))) {
                why.add("given.screen: map " + map + " is not the map of the key pressed (" + Json.text(s.when().get("map")) + ")");
            }
        }
        JsonNode st = s.given().get("state");
        if (st != null && !st.isNull() && (!st.isObject() || !s.when().has("link"))) {
            why.add("given.state: " + (st.isObject() ? "only a called program (when: link) keeps working storage between calls" : "not an object of fields"));
        }
        JsonNode rs = s.given().get("responses");
        if (rs != null && !rs.isNull() && !rs.isArray()) {
            why.add("given.responses: not a list");
        }
        for (JsonNode r : Json.items(rs)) {
            if (Json.text(r.get("command")) == null || !r.has("response")) {
                why.add("given.responses: an entry without command or response");
            }
        }
        Optional<List<ReferenceCase.DdFile>> files = s.batch() ? MethodData.batchFiles(s.program()) : Optional.empty();
        if (s.batch() && files.isEmpty()) {
            why.add(s.program() + " is not in references/plan.json: its files are not known");
        }
        List<JsonNode> segmentRows = new ArrayList<>();
        boolean segmentRowsRead = true;
        for (JsonNode row : Json.items(s.given().get("data"))) {
            Object p = ScenarioData.place(Json.text(row.get("store")), s.program(), files);
            Json.fields(row).keySet().stream().filter(k -> !ROW.contains(k) && !(p instanceof Segments && ScenarioSegments.ROW.contains(k))).sorted()
                    .forEach(k -> why.add("given.data[]." + k + " (outside the format)"));
            if (row.path("key").isNull() && !row.path("absent").asBoolean(false) && row.path("fields").isEmpty() && !row.has("records")) {
                why.add("given.data[] of " + Json.text(row.get("store")) + " gives neither a key nor fields");
            }
            String ds = Json.value(row.get("dataset"));
            if (ds != null && p instanceof ScenarioData.Place pl) {
                String entity = switch (pl) {
                    case KeyedTable t -> t.store().entity();
                    case SeqFile f -> f.store().entity();
                    case SqlTable q -> q.store().entity();
                    case Segments g -> g.store().entity();
                };
                if (!ds.equals(entity) && !ds.startsWith(entity.replaceFirst("\\.KSDS$", "") + ".AIX")) {
                    why.add("given.data[] of " + Json.text(row.get("store")) + ": dataset " + ds + " is not the dataset of that store (" + entity + ")");
                }
            }
            if (row.has("records") && (!(p instanceof SeqFile) || !row.get("records").isArray())) {
                why.add("given.data[] of " + Json.text(row.get("store")) + ": records is accepted only as a list for a sequential file");
            }
            if (p instanceof KeyedTable && row.has("key") && row.get("key").isContainer()) {
                why.add("given.data[] of " + Json.text(row.get("store")) + ": the key of a keyed file is not a value");
            }
            if (p instanceof String r) {
                why.add("given: " + r);
            } else {
                unknownFields("given", p, row, why);
                if (p instanceof Segments) {
                    try {
                        ScenarioSegments.of(row, s.program(), true);
                        segmentRows.add(row);
                    } catch (SetUpException e) {
                        why.add("given: " + e.getMessage());
                        segmentRowsRead = false;
                    }
                }
                if (p instanceof SeqFile f) {
                    Json.items(row.get("records")).forEach(r -> Json.fields(r).keySet().stream().filter(x -> f.layout().field(x).isEmpty())
                            .forEach(x -> why.add("given: field " + x + " is not in layout " + f.layout().name() + " of " + Json.text(row.get("store")))));
                }
            }
        }
        if (segmentRowsRead && !segmentRows.isEmpty()) {
            try {
                ScenarioSegments.given(s, segmentRows);
            } catch (SetUpException e) {
                why.add("given: " + e.getMessage());
            }
        }
        List<JsonNode> segmentChanges = new ArrayList<>();
        boolean segmentChangesRead = true;
        for (JsonNode ch : Json.items(s.then().get("data_changes"))) {
            Object p = ScenarioData.place(Json.text(ch.get("store")), s.program(), files);
            if (p instanceof Segments) {
                try {
                    ScenarioSegments.of(ch, s.program(), false);
                    segmentChanges.add(ch);
                } catch (SetUpException e) {
                    why.add("then: " + e.getMessage());
                    segmentChangesRead = false;
                }
            }
            if (p instanceof KeyedTable && ch.has("key") && ch.get("key").isContainer()) {
                why.add("then.data_changes[] of " + Json.text(ch.get("store")) + ": the key of a keyed file is not a value");
            }
            if (p instanceof String r) {
                why.add("then: " + r);
            } else {
                unknownFields("then", p, ch, why);
            }
        }
        if (segmentRowsRead && segmentChangesRead && !segmentChanges.isEmpty()) {
            try {
                ScenarioSegments.expected(s, segmentRows, segmentChanges);
            } catch (SetUpException e) {
                why.add("then: " + e.getMessage());
            }
        }
        JsonNode w = s.when();
        if (w.has("aid")) {
            try {
                Aid.valueOf(w.get("aid").asString());
            } catch (IllegalArgumentException e) {
                why.add("when.aid " + w.get("aid") + " is not a key");
            }
        } else if (!w.has("run") && !w.has("message") && !w.has("link")) {
            why.add("when has none of aid, run, message, link");
        } else if (w.has("message") && (w.path("message").path("body").isObject() || w.path("message").path("body").isArray())) {
            // text, or null when no message is there to get (a trigger on an empty queue); an object is not defined (PC9)
            why.add("when.message.body: not text (" + w.path("message").get("body") + "), a form the format does not define");
        }
        if (w.has("sysin") && (!w.has("run") || !w.get("sysin").isString())) {
            why.add("when.sysin: " + (w.has("run") ? "not text (the cards, one per line)" : "only a batch program (when.run) reads SYSIN"));
        }
        return why.stream().distinct().toList();
    }

    /** Fields of a row that are not in the layout of its store (a SQL table is checked when the row is inserted). */
    private static void unknownFields(String where, Object place, JsonNode row, List<String> why) {
        Records.Layout l = place instanceof KeyedTable kt ? kt.layout() : place instanceof SeqFile sf ? sf.layout() : null;
        if (l != null) {
            Json.fields(row.get("fields")).keySet().stream().filter(f -> l.field(f).isEmpty())
                    .forEach(f -> why.add(where + ": field " + f + " is not in layout " + l.name() + " of " + Json.text(row.get("store"))));
        }
    }

    static List<String> check(Scenario s, Object program) {
        return check(s, x -> program, Setup.FULL);
    }

    /** The check with a program per scenario (a stand-in answers one scenario; a translation answers all of them). */
    static List<String> check(Scenario s, Function<Scenario, Object> programs, Setup setup) {
        Outcome o = run(s, programs, setup);
        return compare(s, o);
    }

    static Outcome run(Scenario s, Function<Scenario, Object> programs, Setup setup) {
        String after = setup == Setup.WITHOUT_AFTER ? null : Json.text(s.given().get("after"));
        // a scenario that follows another starts from what that one leaves (PC2): its data, its files, its reply
        Outcome before = after == null ? null : run(Scenario.find(s.program(), after).orElseThrow(), programs, setup);
        if (before == null) {
            Database.emptyAllTables();
            Database.emptySqlTables();
        }
        Optional<List<ReferenceCase.DdFile>> files = s.batch() ? MethodData.batchFiles(s.program()) : Optional.empty();
        Path work;
        try {
            work = before != null && before.work() != null ? before.work() : Files.createTempDirectory("scenario-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, Place> places = new LinkedHashMap<>();
        Map<KeyedTable, List<byte[]>> tableRows = new LinkedHashMap<>();
        Map<String, List<byte[]>> fileRows = new LinkedHashMap<>();
        List<JsonNode> segmentRows = new ArrayList<>();
        for (JsonNode row : Json.items(s.given().get("data"))) {
            Place p = (Place) ScenarioData.place(Json.text(row.get("store")), s.program(), files);
            places.put(Json.text(row.get("store")), p);
            if (p instanceof Segments) {
                segmentRows.add(row);
                continue;
            }
            if (row.path("absent").asBoolean(false)) {
                if (before != null && p instanceof KeyedTable t && Json.value(row.get("key")) != null) {
                    ScenarioData.remove(t, Json.value(row.get("key")));
                }
                continue;
            }
            Map<String, JsonNode> fields = Json.fields(row.get("fields"));
            switch (p) {
                case KeyedTable t -> tableRows.computeIfAbsent(t, x -> new ArrayList<>()).add(ScenarioData.record(t.layout(), t.store(), Json.text(row.get("key")), fields));
                case SeqFile f -> {
                    List<byte[]> rows = fileRows.computeIfAbsent(f.dd(), x -> new ArrayList<>());
                    if (row.has("records")) {
                        Json.items(row.get("records")).forEach(r -> rows.add(ScenarioData.record(f.layout(), f.store(), null, Json.fields(r))));
                    }
                    if (!fields.isEmpty() || !row.has("records")) {
                        rows.add(ScenarioData.record(f.layout(), f.store(), null, fields));
                    }
                }
                case SqlTable q -> {
                    if (before != null) {
                        ScenarioData.upsert(q, ScenarioData.withKey(q, row.get("key"), fields));
                    } else {
                        ScenarioData.insert(q, ScenarioData.withKey(q, row.get("key"), fields));
                    }
                }
                case Segments g -> throw new IllegalStateException("set up below");
            }
        }
        if (before == null) {
            tableRows.forEach(ScenarioData::load);
        } else {
            tableRows.forEach(ScenarioData::replace);
        }
        ScenarioSegments.setUp(s, segmentRows, before != null);
        Clock clock = clock(Json.text(s.given().get("clock")));
        List<String> log = new ArrayList<>();
        Platform platform = new ScenarioPlatform();
        ScriptedResponses responses = new ScriptedResponses(Json.items(s.given().get("responses")));
        Object program = programs.apply(s);
        Map<String, Dataset> datasets = new LinkedHashMap<>();
        if (s.batch()) {
            for (ReferenceCase.DdFile f : files.orElseThrow()) {
                Optional<org.carddemo.loader.TableMap.Table> t = ReferenceHarness.tableOf(f);
                if (t.isPresent()) {
                    datasets.put(f.dd(), Dataset.table(f.dd(), t.get().qualifiedName(), true));
                } else {
                    Path p = work.resolve(f.dd());
                    try {
                        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                        if (before != null && Files.exists(p)) {
                            b.writeBytes(Files.readAllBytes(p));
                        }
                        fileRows.getOrDefault(f.dd(), List.of()).forEach(b::writeBytes);
                        Files.write(p, b.toByteArray());
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    datasets.put(f.dd(), Dataset.file(f.dd(), p));
                }
            }
            // when.parm is the PARM of the step, when.sysin its in-stream SYSIN, one card per line (PUR2)
            JobStep step = new JobStep(s.program(), Optional.ofNullable(Json.text(s.when().get("parm"))), clock,
                    new BufferedReader(new StringReader(Optional.ofNullable(Json.text(s.when().get("sysin"))).orElse(""))),
                    datasets, log::add, platform, Database.dataSource(), responses);
            try {
                return new Outcome(((BatchProgram) program).run(step), null, log, null, datasets, places, responses.unused(), work);
            } catch (Abend a) {
                return new Outcome(null, a, log, null, datasets, places, responses.unused(), work);
            }
        }
        JsonNode w = s.when();
        Map<String, String> commarea = new LinkedHashMap<>();
        Optional<Reply> previous = Optional.ofNullable(before).map(Outcome::reply);
        previous.ifPresent(r -> commarea.putAll(r.commarea()));
        commarea.putAll(strings(s.given().get("commarea")));
        Task.Stimulus stimulus;
        if (w.has("aid")) {
            String map = Optional.ofNullable(Json.text(w.get("map"))).orElse(Json.text(s.given().path("screen").get("map")));
            stimulus = new Task.KeyPressed(Aid.valueOf(w.get("aid").asString()), Optional.ofNullable(map), terminal(s, map, previous, setup));
        } else if (w.has("message")) {
            stimulus = new Task.MessageArrived(Json.text(w.get("message").get("queue")), Json.text(w.get("message").get("body")),
                    descriptor(w.get("message")));
        } else {
            commarea.putAll(strings(w.path("link").get("commarea")));
            stimulus = new Task.Called();
        }
        boolean firstEntry = previous.map(r -> r.commarea().isEmpty()).orElse(true)
                && (s.given().path("commarea").isNull() || s.given().path("commarea").isMissingNode());
        // working storage a called program kept (PC4): the instance of the scenario it follows keeps it; given.state sets fields
        Map<String, String> state = setup == Setup.WITHOUT_STATE ? Map.of() : strings(s.given().get("state"));
        String transid = Optional.ofNullable(Json.text(w.get("transid"))).or(() -> MethodData.transactionOf(s.program())).orElse(s.program());
        // EIBCALEN = 0: nothing given, nothing left by an earlier task, and a link that carries no commarea (found by the agent of #17)
        boolean linkCarriesNone = w.path("link").path("commarea").isNull() || w.path("link").path("commarea").isMissingNode();
        // no region runs the task here: its files are always open (S5), and its unit of work is a real one over the
        // database of the scenario, so that a SYNCPOINT ROLLBACK and an abend undo what S13 says they undo (M62)
        TaskUnitOfWork unitOfWork = TaskUnitOfWork.over(Database.dataSource());
        Task task = new Task(transid, firstEntry && (!w.has("link") || linkCarriesNone) ? Optional.empty() : Optional.of(commarea), stimulus, clock, Database.dataSource(),
                FileBarrier.ALWAYS_OPEN, unitOfWork, responses, state);
        try {
            Reply reply = ((OnlineProgram) program).handle(task);
            unitOfWork.end();
            return new Outcome(null, null, log, reply, datasets, places, responses.unused(), work);
        } catch (Abend a) {
            unitOfWork.abandon();
            // what the task sent before it abended is compared as its reply (PC8)
            return new Outcome(null, a, log, a.before().orElse(null), datasets, places, responses.unused(), work);
        } finally {
            unitOfWork.abandon();       // anything else the program threw: nothing of the task stays
        }
    }

    /**
     * What the terminal sends with the key (PC2, PC3, after the council): the screen the scenario it follows left, built
     * by applying its sends in order (a SEND with ERASE or MAPONLY clears the screen, a field left at LOW-VALUES keeps
     * what the screen shows), reduced to the fields that are sent back (input fields, and protected fields the map marks
     * FSET); then what {@code given.screen} says the terminal holds; then the fields typed. Tags set at run time are not
     * modelled: every input field the terminal holds is received.
     */
    static Map<String, String> terminal(Scenario s, String map, Optional<Reply> previous, Setup setup) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (map != null && previous.isPresent()) {
            Map<String, MethodData.MapField> inventory = MethodData.map(map);
            Map<String, String> screen = new LinkedHashMap<>();
            for (Reply.Send send : previous.get().sends()) {
                if (send instanceof Reply.Text) {
                    screen.clear();
                } else if (send instanceof Reply.Screen sc) {
                    if (!map.equals(sc.map()) || sc.options().contains("ERASE") || sc.options().contains("MAPONLY")) {
                        screen.clear();
                    }
                    if (map.equals(sc.map())) {
                        sc.fields().forEach((k, v) -> {
                            if (v != null && !v.chars().allMatch(c -> c == 0)) {
                                screen.put(k, v);
                            }
                        });
                    }
                }
            }
            screen.forEach((k, v) -> {
                MethodData.MapField mf = inventory.get(k);
                if (mf != null && (mf.input() || mf.fset())) {
                    fields.put(k, v);
                }
            });
        }
        if (setup != Setup.WITHOUT_SCREEN) {
            fields.putAll(strings(s.given().path("screen").get("fields")));
        }
        fields.putAll(strings(s.when().get("fields")));
        return fields;
    }

    /**
     * The forced responses of a scenario ({@code given.responses}, PC1): an entry answers the n-th execution of its
     * command on its resource (command and resource compared without regard to case and trailing blanks; an entry with
     * no resource matches any). An entry the program never reached is reported: the scenario's condition was not
     * created, so its outcome cannot be judged.
     */
    static final class ScriptedResponses implements Responses {
        private final List<JsonNode> entries;
        private final boolean[] used;
        private final Map<String, Integer> count = new LinkedHashMap<>();

        ScriptedResponses(List<JsonNode> entries) {
            this.entries = entries;
            this.used = new boolean[entries.size()];
        }

        private static String norm(String x) {
            return x == null ? null : x.strip().toUpperCase(java.util.Locale.ROOT);
        }

        @Override
        public Optional<Forced> at(String command, String resource) {
            String c = norm(command);
            String r = norm(resource);
            int n = count.merge(c + " " + r, 1, Integer::sum);
            for (int i = 0; i < entries.size(); i++) {
                JsonNode e = entries.get(i);
                String er = norm(Json.text(e.get("resource")));
                if (!used[i] && c.equals(norm(Json.text(e.get("command")))) && (er == null || er.equals(r))
                        && n == e.path("occurrence").asInt(1)) {
                    used[i] = true;
                    return Optional.of(new Forced(Json.text(e.get("response")), strings(e.get("detail"))));
                }
            }
            return Optional.empty();
        }

        List<String> unused() {
            List<String> out = new ArrayList<>();
            for (int i = 0; i < entries.size(); i++) {
                if (!used[i]) {
                    JsonNode e = entries.get(i);
                    out.add("given.responses: the program never issued " + Json.text(e.get("command"))
                            + Optional.ofNullable(Json.text(e.get("resource"))).map(x -> " " + x).orElse("")
                            + " (occurrence " + e.path("occurrence").asInt(1) + "), so the forced response " + Json.text(e.get("response")) + " was not used");
                }
            }
            return out;
        }
    }

    /** The platform of a scenario: no stub lines (they belong to the reference runs); an abend is an abend. */
    static final class ScenarioPlatform implements Platform {
        @Override
        public Abend abend(int code, int timing) {
            throw new Abend(Integer.toString(code), timing);
        }

        @Override
        public void waitCentiseconds(long centiseconds) {
        }
    }

    private static final Pattern CLOCK = Pattern.compile("(\\d{4})[-/](\\d{2})[-/](\\d{2})(?:[ T-](\\d{2})[:.](\\d{2})(?:[:.](\\d{2})(?:[.,](\\d{1,9}))?)?)?");

    static Clock clock(String text) {
        if (text == null) {
            return Clock.systemUTC();
        }
        Matcher m = CLOCK.matcher(text.strip());
        if (!m.lookingAt()) {
            throw new SetUpException("clock " + text + " is not a date and time");
        }
        int nanos = m.group(7) == null ? 0 : Integer.parseInt((m.group(7) + "000000000").substring(0, 9));
        LocalDateTime t = LocalDateTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)),
                m.group(4) == null ? 0 : Integer.parseInt(m.group(4)), m.group(5) == null ? 0 : Integer.parseInt(m.group(5)),
                m.group(6) == null ? 0 : Integer.parseInt(m.group(6)), nanos);
        return Clock.fixed(t.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    static Map<String, String> strings(JsonNode object) {
        Map<String, String> out = new LinkedHashMap<>();
        Json.fields(object).forEach((k, v) -> out.put(k, v.isNull() ? null : v.isValueNode() ? v.asString() : v.toString()));
        return out;
    }

    // ---------------------------------------------------------------- comparison

    static List<String> compare(Scenario s, Outcome o) {
        List<String> d = new ArrayList<>(o.unusedResponses());
        JsonNode t = s.then();
        compareEnd(t.get("exit"), o, d);
        if (o.reply() != null || !s.batch()) {
            compareScreen(t, o, d);
            compareTransfer(t, o, d);
            compareCommarea(s, t, o, d);
        }
        compareMessages(s, t, o, d);
        compareOutputContains(s, t, o, d);
        compareDataChanges(s, t, o, d);
        return d;
    }

    /** exit: a number is the RETURN-CODE; GOBACK (with or without a RETURN-CODE) a normal end; ABEND, CEE3ABD, abend: an abend. */
    private static void compareEnd(JsonNode exit, Outcome o, List<String> d) {
        if (exit == null || exit.isNull()) {
            if (o.abend() != null) {
                d.add("the program abended (" + o.abend().getMessage() + "); the scenario states no abend");
            }
            return;
        }
        String text = exit.toString().toUpperCase();
        boolean abendExpected = text.contains("ABEND") || text.contains("CEE3ABD");
        if (abendExpected) {
            if (o.abend() == null) {
                d.add("exit: the scenario expects an abend, the program ended normally");
            } else {
                String code = abendCode(exit);
                if (code != null && !code.equals(o.abend().code())) {
                    d.add("exit: abend " + code + " expected, got " + o.abend().code());
                }
            }
            return;
        }
        if (o.abend() != null) {
            d.add("the program abended (" + o.abend().getMessage() + "); the scenario expects " + exit);
            return;
        }
        Integer rc = exit.isInt() ? Integer.valueOf(exit.asInt()) : exit.has("RETURN-CODE") ? Integer.valueOf(exit.get("RETURN-CODE").asInt())
                : exit.has("return_code") ? Integer.valueOf(exit.get("return_code").asInt()) : null;
        Integer got = o.exit() != null ? o.exit() : o.reply() != null ? Integer.valueOf(o.reply().returnCode()) : null;
        if (rc != null && !rc.equals(got)) {
            d.add("exit: RETURN-CODE " + rc + " expected, got " + got);
        }
    }

    /** The abend code a scenario states: under {@code abend}, {@code code} or {@code ABCODE} (the option of EXEC CICS ABEND). */
    static String abendCode(JsonNode exit) {
        for (String k : List.of("abend", "code", "ABCODE")) {
            if (exit != null && exit.path(k).isValueNode()) {
                return exit.get(k).asString();
            }
        }
        return null;
    }

    private static void compareScreen(JsonNode t, Outcome o, List<String> d) {
        if (!t.has("screen")) {
            return;
        }
        JsonNode sc = t.get("screen");
        Optional<Reply.Screen> got = o.reply() == null ? Optional.empty() : o.reply().lastScreen();
        if (sc.isNull()) {
            got.ifPresent(g -> d.add("screen: no map expected, map " + g.map() + " sent"));
            return;
        }
        if (got.isEmpty()) {
            d.add("screen: map " + Json.text(sc.get("map")) + " expected, no map sent");
            return;
        }
        Reply.Screen g = got.get();
        String map = Json.text(sc.get("map"));
        if (map != null && !map.equals(g.map())) {
            d.add("screen: map " + map + " expected, " + g.map() + " sent");
            return;
        }
        String mapset = Json.text(sc.get("mapset"));
        if (mapset != null && !mapset.equals(g.mapset())) {
            d.add("screen: mapset " + mapset + " expected, " + g.mapset() + " sent");
        }
        Map<String, MethodData.MapField> fields = MethodData.map(g.map());
        boolean erased = g.options().contains("ERASE") || g.options().contains("MAPONLY");
        for (Map.Entry<String, JsonNode> f : Json.fields(sc.get("fields")).entrySet()) {
            MethodData.MapField mf = fields.get(f.getKey());
            int len = mf == null ? f.getValue().asString().length() : mf.length();
            String want = shown(f.getValue().asString(), mf, erased, len);
            String shown = shown(g.fields().get(f.getKey()), mf, erased, len);
            if (!want.equals(shown)) {
                d.add("screen field " + f.getKey() + ": expected \"" + want + "\", shown \"" + shown + "\"");
            }
        }
        for (Map.Entry<String, JsonNode> f : Json.fields(sc.get("map_data")).entrySet()) {
            String sent = g.fields().get(f.getKey());
            if (!f.getValue().asString().equals(sent)) {
                d.add("map data " + f.getKey() + ": expected \"" + f.getValue().asString() + "\", the program set \"" + sent + "\"");
            }
        }
        String cursor = Json.text(sc.get("cursor"));
        if (cursor != null && !Optional.of(cursor).equals(g.cursor())) {
            d.add("screen cursor: expected on " + cursor + ", got " + g.cursor().orElse("(none)"));
        }
        for (String opt : List.of("erase", "alarm", "freekb")) {
            if (sc.has(opt) && sc.get(opt).isBoolean() && sc.get(opt).asBoolean() != g.options().contains(opt.toUpperCase())) {
                d.add("screen option " + opt.toUpperCase() + ": expected " + sc.get(opt).asBoolean() + ", options sent " + g.options());
            }
        }
    }

    /**
     * What a terminal shows for a value of a map field: a field not sent (absent, or all U+0000) shows the map's initial
     * text when the SEND erased the screen, otherwise nothing; U+0000 characters inside a value show as blanks (P9).
     * Applied to the scenario's value and to the program's alike.
     */
    static String shown(String value, MethodData.MapField mf, boolean erased, int len) {
        if (value == null || value.chars().allMatch(c -> c == 0)) {
            return Records.pad(erased && mf != null && mf.initial() != null ? mf.initial() : "", len);
        }
        return Records.pad(value.replace('\u0000', ' '), len);
    }

    private static void compareTransfer(JsonNode t, Outcome o, List<String> d) {
        if (!t.has("transfer")) {
            return;
        }
        JsonNode tr = t.get("transfer");
        Optional<Reply.Transfer> got = o.reply() == null ? Optional.empty() : o.reply().transfer();
        if (tr.isNull()) {
            got.ifPresent(g -> d.add("transfer: none expected, got " + g));
            return;
        }
        if (got.isEmpty()) {
            d.add("transfer: " + tr + " expected, none");
            return;
        }
        Reply.Transfer g = got.get();
        String kind = Json.text(tr.get("kind"));
        if (kind != null && !kind.equals(g.kind().name())) {
            d.add("transfer: " + kind + " expected, got " + g.kind());
        }
        String prog = Json.text(tr.get("program"));
        if (prog != null && !Optional.of(prog).equals(g.program())) {
            d.add("transfer: to program " + prog + " expected, got " + g.program().orElse("(none)"));
        }
        String transid = Optional.ofNullable(Json.text(tr.get("transid"))).orElse(Json.text(tr.get("transaction")));
        if (transid != null && !Optional.of(transid).equals(g.transactionId())) {
            d.add("transfer: transaction " + transid + " expected, got " + g.transactionId().orElse("(none)"));
        }
    }

    /**
     * Whether a commarea field holds what the scenario expects. One equivalence, and only one (M57): where the scenario
     * expects spaces in a field it did not give, LOW-VALUES are accepted too. The scenarios were written reading the
     * source, and state "spaces" for a field nobody set; what such a field holds is what the caller passed, which the
     * scenario does not say. A field the scenario gives, or any other expected value, is compared as it is.
     */
    static boolean sameCommareaValue(String want, String got, boolean given) {
        if (want.equals(got)) {
            return true;
        }
        return !given && got != null && !want.isEmpty() && want.isBlank() && want.length() == got.length()
                && got.chars().allMatch(c -> c == 0);
    }

    private static void compareCommarea(Scenario s, JsonNode t, Outcome o, List<String> d) {
        java.util.Set<String> given = new java.util.HashSet<>(strings(s.given().get("commarea")).keySet());
        given.addAll(strings(s.when().path("link").get("commarea")).keySet());
        Map<String, String> got = o.reply() == null ? Map.of() : o.reply().commarea();
        for (Map.Entry<String, JsonNode> f : Json.fields(t.get("commarea")).entrySet()) {
            if (f.getValue().isNull() || !f.getValue().isValueNode()) {
                continue;
            }
            String want = f.getValue().asString();
            Optional<Records.Field> field = Records.anyField(f.getKey());
            if (field.isPresent() && !field.get().numeric()) {
                want = Records.pad(want, field.get().length());
            }
            String g = got.get(f.getKey());
            if (!sameCommareaValue(want, g, given.contains(f.getKey()))) {
                d.add("commarea " + f.getKey() + ": expected \"" + want + "\", got " + (g == null ? "(not passed)" : "\"" + g + "\""));
            }
        }
    }

    /** What an item of {@code then.messages} states, in the forms the harness compares (P9, PC9). */
    sealed interface Said permits JobLine, Put, Sent {
    }

    /** A line of the job log of a batch program. */
    record JobLine(String text) implements Said {
    }

    /** A message put on a queue; a {@code null} queue is not compared, a {@code null} body is not compared (PC9). */
    record Put(String queue, String body) implements Said {
    }

    /** Text sent to the terminal without a map: SEND TEXT, or SEND FROM an area. */
    record Sent(String text) implements Said {
    }

    /**
     * An item of {@code then.messages}: a string is a job log line (batch) or a message put (online); an item whose
     * {@code kind} is a SEND and that names no queue is sent to the terminal, its {@code text} or {@code body} as text
     * (with {@code fields} instead: not compared); an item with {@code body} is a message put, its body compared only if
     * it is text; an item with {@code text} is a job log line (batch) or text sent (online). Anything else: not compared.
     */
    static Optional<Said> said(Scenario s, JsonNode m) {
        if (failedCall(m)) {
            return Optional.empty();
        }
        if (m.isString()) {
            return Optional.of(s.batch() ? new JobLine(m.asString()) : new Put(null, m.asString()));
        }
        boolean send = Optional.ofNullable(Json.text(m.get("kind"))).map(k -> k.toUpperCase().contains("SEND")).orElse(false)
                && !m.has("queue") && !m.has("api");
        if (send && !s.batch()) {
            JsonNode x = m.path("text").isString() ? m.get("text") : m.get("body");
            return x != null && x.isString() ? Optional.of(new Sent(x.asString())) : Optional.empty();
        }
        if (m.has("body")) {
            return Optional.of(new Put(Json.text(m.get("queue")), m.get("body").isString() ? m.get("body").asString() : null));
        }
        if (m.path("text").isString()) {
            return Optional.of(s.batch() ? new JobLine(m.get("text").asString()) : new Sent(m.get("text").asString()));
        }
        return Optional.empty();
    }

    /**
     * An item that records a call that failed, in one of the three spellings the scenarios use: a condition code other
     * than 0 ({@code result.MQ-CONDITION-CODE} or {@code MQ-CONDITION-CODE}), {@code accepted: false},
     * {@code delivered: false}. The program issued the call and nothing was put: such an item is not a message
     * (decision CD1, found by the agent of CODATE01; {@code legacy/app/app-vsam-mq/cbl/CODATE01.cbl:420-440}).
     */
    static boolean failedCall(JsonNode m) {
        if (m == null || !m.isObject()) {
            return false;
        }
        for (JsonNode code : new JsonNode[] {m.path("result").path("MQ-CONDITION-CODE"), m.path("MQ-CONDITION-CODE")}) {
            if (code.isNumber() ? code.asInt() != 0 : code.isString() && !code.asString().strip().matches("0*")) {
                return true;
            }
        }
        return (m.path("accepted").isBoolean() && !m.get("accepted").asBoolean())
                || (m.path("delivered").isBoolean() && !m.get("delivered").asBoolean());
    }

    /** messages: lines of the job log, messages put on queues, text sent to the terminal (see {@link #said}). */
    private static void compareMessages(Scenario s, JsonNode t, Outcome o, List<String> d) {
        List<String> lines = new ArrayList<>();
        List<Put> puts = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        for (JsonNode m : Json.items(t.get("messages"))) {
            switch (said(s, m).orElse(null)) {
                case JobLine l -> lines.add(l.text());
                case Put p -> puts.add(p);
                case Sent x -> texts.add(x.text());
                case null -> { }
            }
        }
        // text sent to the terminal: in this order, other sends may come between (as job log lines, P9)
        List<String> gotTexts = o.reply() == null ? List.of() : o.reply().sends().stream()
                .filter(Reply.Text.class::isInstance).map(x -> ((Reply.Text) x).text()).toList();
        int next = 0;
        for (String x : texts) {
            int found = gotTexts.subList(next, gotTexts.size()).indexOf(x);
            if (found < 0) {
                d.add("text sent: expected \"" + x + "\"" + (next > 0 ? " after text " + next : "") + ", got " + gotTexts);
                break;
            }
            next += found + 1;
        }
        // lines of the job log a batch scenario states: in this order, other lines may come between (P9)
        int at = 0;
        for (String l : lines) {
            int found = o.log().subList(at, o.log().size()).indexOf(l);
            if (found < 0) {
                d.add("job log: line \"" + l + "\" expected" + (at > 0 ? " after line " + at : "") + ", not found (log of " + o.log().size() + " lines)");
                break;
            }
            at += found + 1;
        }
        if (!puts.isEmpty()) {
            List<Reply.Message> got = o.reply() == null ? List.of() : o.reply().messages();
            boolean same = got.size() == puts.size();
            for (int i = 0; same && i < got.size(); i++) {
                same = (puts.get(i).body() == null || puts.get(i).body().equals(got.get(i).body()))
                        && (puts.get(i).queue() == null || puts.get(i).queue().equals(got.get(i).queue()));
            }
            if (!same) {
                d.add("messages put: expected " + puts + ", got " + got);
            }
        }
        // the identity a scenario states for a message put (M64): some message put on that queue must carry it
        List<Reply.Message> put = o.reply() == null ? List.of() : o.reply().messages();
        for (JsonNode m : Json.items(t.get("messages"))) {
            // only for an item compared as a message put (it has a body, see said): the others state too little to be matched
            Map<String, String> want = m.isObject() && m.has("body") && !failedCall(m) ? descriptor(m) : Map.of();
            String queue = m.isObject() ? Json.text(m.get("queue")) : null;
            if (!want.isEmpty() && put.stream().filter(g -> queue == null || queue.equals(g.queue())).noneMatch(g -> carries(g.descriptor(), want))) {
                d.add("message put" + (queue == null ? "" : " on " + queue) + ": descriptor " + want + " expected, got "
                        + put.stream().filter(g -> queue == null || queue.equals(g.queue())).map(Reply.Message::descriptor).toList());
            }
        }
    }

    /** The fields of a message descriptor that say whose message it is: the only ones a scenario is held to (M64). */
    static final List<String> IDENTITY = List.of("MQMD-MSGID", "MQMD-CORRELID", "MQMD-REPLYTOQ");

    /**
     * The identity an item states: under {@code descriptor} or {@code descriptor_at_call}, or as keys of the item
     * itself (the three spellings the scenarios use). Other fields of a descriptor (format, options) are stated as names
     * of constants, not as values, and are not compared.
     */
    static Map<String, String> descriptor(JsonNode item) {
        Map<String, String> out = new LinkedHashMap<>();
        for (JsonNode from : new JsonNode[] {item, item == null ? null : item.get("descriptor"), item == null ? null : item.get("descriptor_at_call")}) {
            if (from != null && from.isObject()) {
                for (String k : IDENTITY) {
                    if (from.path(k).isString()) {
                        out.put(k, from.get(k).asString());
                    }
                }
            }
        }
        return out;
    }

    /** Whether a descriptor holds every field wanted; fixed-length fields: trailing spaces do not count. */
    static boolean carries(Map<String, String> got, Map<String, String> want) {
        return want.entrySet().stream().allMatch(e -> got.get(e.getKey()) != null && e.getValue().stripTrailing().equals(got.get(e.getKey()).stripTrailing()));
    }

    /** output_contains: for a batch program, each text must be in a line of the job log; for an online program it is not compared (P9). */
    private static void compareOutputContains(Scenario s, JsonNode t, Outcome o, List<String> d) {
        if (!s.batch()) {
            return;
        }
        for (JsonNode c : Json.items(t.get("output_contains")).stream().filter(JsonNode::isString).toList()) {
            if (o.log().stream().noneMatch(l -> l.contains(c.asString()))) {
                d.add("job log: no line contains \"" + c.asString() + "\"");
            }
        }
    }

    private static final Pattern TIMESTAMP = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})(?:[ T-](\\d{2})[:.](\\d{2})[:.](\\d{2})(?:[.,](\\d{1,9}))?)?");

    /**
     * A value of a legacy SQL table against the scenario's text, by the column's type (P10, extended in the completion
     * run): a number by its value ({@code -0000000012.34} is -12.34), a timestamp or date by its instant (the DB2 form
     * {@code 2022-06-10-00.00.00.000000} too), anything else as text without trailing blanks. NULL equals only null.
     */
    static boolean sqlEquals(Object v, JsonNode want) {
        if (v == null || want == null || want.isNull()) {
            return v == null && (want == null || want.isNull());
        }
        String w = want.asString().strip();
        try {
            if (v instanceof Number n) {
                return new java.math.BigDecimal(n.toString()).compareTo(new java.math.BigDecimal(w.replaceFirst("^\\+", ""))) == 0;
            }
            if (v instanceof java.sql.Timestamp || v instanceof java.time.temporal.Temporal || v instanceof java.sql.Date) {
                Matcher a = TIMESTAMP.matcher(v.toString().strip());
                Matcher b = TIMESTAMP.matcher(w);
                return a.matches() && b.matches() && instant(a).equals(instant(b));
            }
        } catch (NumberFormatException e) {
            return false;
        }
        return v.toString().strip().equals(w);
    }

    private static LocalDateTime instant(Matcher m) {
        int nanos = m.group(7) == null ? 0 : Integer.parseInt((m.group(7) + "000000000").substring(0, 9));
        return LocalDateTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)),
                m.group(4) == null ? 0 : Integer.parseInt(m.group(4)), m.group(5) == null ? 0 : Integer.parseInt(m.group(5)),
                m.group(6) == null ? 0 : Integer.parseInt(m.group(6)), nanos);
    }

    private static void compareDataChanges(Scenario s, JsonNode t, Outcome o, List<String> d) {
        Optional<List<ReferenceCase.DdFile>> files = s.batch() ? MethodData.batchFiles(s.program()) : Optional.empty();
        for (JsonNode ch : Json.items(t.get("data_changes"))) {
            String store = Json.text(ch.get("store"));
            Place p = (Place) ScenarioData.place(store, s.program(), files);
            String op = Optional.ofNullable(Json.text(ch.get("operation"))).orElse("WRITE").toUpperCase();
            String key = Json.value(ch.get("key"));
            Map<String, JsonNode> fields = Json.fields(ch.get("fields"));
            switch (p) {
                case KeyedTable kt -> {
                    Optional<byte[]> r = key == null ? Optional.empty() : ScenarioData.find(kt, key);
                    if (op.equals("DELETE")) {
                        r.ifPresent(x -> d.add(store + " " + key + ": DELETE expected, the record is still there"));
                    } else if (r.isEmpty()) {
                        d.add(store + " " + key + ": " + op + " expected, no record with that key");
                    } else {
                        fields.forEach((f, v) -> kt.layout().field(f).flatMap(fd -> ScenarioData.compareField(fd, r.get(), v.asString()))
                                .ifPresent(x -> d.add(store + " " + key + ": " + x)));
                    }
                }
                case SeqFile sf -> {
                    byte[] all = ReferenceHarness.contents(o.datasets().get(sf.dd()));
                    boolean found = ScenarioData.split(all, sf.layout().length()).stream().anyMatch(r -> fields.entrySet().stream()
                            .allMatch(e -> sf.layout().field(e.getKey()).flatMap(fd -> ScenarioData.compareField(fd, r, e.getValue().asString())).isEmpty()));
                    if (op.equals("DELETE")) {
                        // a record of a sequential file goes only when the file is written anew (OPEN OUTPUT): none
                        // with the stated fields is left; with no fields stated, the file is empty (CBIR1)
                        if (found) {
                            d.add(store + ": DELETE expected, a record with " + fields + " is still there");
                        }
                    } else if (!found) {
                        d.add(store + ": no record written with " + fields);
                    }
                }
                case SqlTable q -> {
                    Map<String, JsonNode> keyed = ScenarioData.withKey(q, ch.get("key"), fields);
                    List<Map<String, Object>> rows = Database.jdbc().queryForList("SELECT * FROM " + q.qualifiedName());
                    Map<String, JsonNode> stated = keyed;
                    boolean found = rows.stream().anyMatch(row -> stated.entrySet().stream().allMatch(e -> {
                        return sqlEquals(row.get(ScenarioData.column(e.getKey())), e.getValue());
                    }));
                    if (op.equals("DELETE") ? found && !keyed.isEmpty() : !found) {
                        d.add(store + ": " + op + " expected with " + keyed + ", rows " + rows);
                    }
                }
                case Segments g -> ScenarioSegments.compare(ch, store, s.program(), d);
            }
        }
    }
}
