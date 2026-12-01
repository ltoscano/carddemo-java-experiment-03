package org.carddemo.paritytests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.Predicate;
import org.carddemo.paritytests.ScenarioHarness.Setup;
import org.carddemo.paritytests.StatedAnswer.Change;
import org.carddemo.sharedcore.program.OnlineProgram;
import org.carddemo.sharedcore.program.Programs;
import org.carddemo.sharedcore.program.Reply;
import org.carddemo.sharedcore.program.Task;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The proof of the harness of the scenarios (step 7, section 7): with a stand-in that answers a scenario as it states,
 * it is green, for every scenario it can set up; with one field different, another target program, or one data change
 * missing, it is red, for that reason. The scenarios used for the negative proofs are the first (in name order) that
 * have what is changed.
 */
class ScenarioHarnessProofIT {

    static List<Scenario> runnable() {
        return Scenario.all().stream().filter(s -> ScenarioHarness.cannotSetUp(s).isEmpty()).toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("runnable")
    void a_stand_in_that_answers_as_stated_passes(Scenario s) {
        assertThat(ScenarioHarness.check(s, x -> new StatedAnswer(x, Change.NONE), Setup.FULL)).isEmpty();
    }

    /** The scenario answered with one change, the scenarios it follows answered as stated. */
    private static List<String> changed(Scenario s, Change change, Setup setup) {
        return ScenarioHarness.check(s, x -> new StatedAnswer(x, x == s ? change : Change.NONE), setup);
    }

    private static Scenario first(Predicate<Scenario> p) {
        return runnable().stream().filter(p).findFirst().orElseThrow(() -> new AssertionError("no runnable scenario for this proof"));
    }

    @Test
    void one_screen_field_different_fails_on_that_field() {
        Scenario s = first(x -> !x.batch() && x.then().path("screen").path("fields").size() > 0 && x.then().path("screen").path("map_data").isMissingNode());
        List<String> d = changed(s, Change.ONE_FIELD_DIFFERENT, Setup.FULL);
        assertThat(d).as(s.toString()).singleElement().asString().startsWith("screen field ");
    }

    @Test
    void another_target_program_fails_on_the_transfer() {
        Scenario s = first(x -> !x.batch() && x.then().path("transfer").path("program").isString());
        List<String> d = changed(s, Change.ANOTHER_PROGRAM, Setup.FULL);
        assertThat(d).as(s.toString()).singleElement().asString().startsWith("transfer: to program ");
    }

    @Test
    void one_data_change_missing_fails_on_that_change() {
        Scenario s = first(x -> Json.items(x.then().get("data_changes")).stream().findFirst()
                .map(c -> ScenarioData.place(Json.text(c.get("store")), x.program(), x.batch() ? MethodData.batchFiles(x.program()) : java.util.Optional.empty())
                        instanceof ScenarioData.KeyedTable && !"DELETE".equalsIgnoreCase(Json.text(c.get("operation")))).orElse(false));
        List<String> d = changed(s, Change.ONE_DATA_CHANGE_MISSING, Setup.FULL);
        assertThat(d).as(s.toString()).isNotEmpty();
        assertThat(d.get(0)).as(s.toString()).startsWith(Json.text(s.then().get("data_changes").get(0).get("store")) + " ");
    }

    /** A forced response the program does not ask for is reported, and the scenario is red (PC1). */
    @Test
    void a_forced_response_the_program_ignores_fails() {
        Scenario s = first(x -> !x.batch() && Json.items(x.given().get("responses")).size() > 0);
        assertThat(changed(s, Change.NONE, Setup.FULL)).as(s.toString()).isEmpty();
        List<String> d = changed(s, Change.IGNORES_RESPONSES, Setup.FULL);
        assertThat(d).as(s.toString()).isNotEmpty();
        assertThat(d.get(0)).as(s.toString()).startsWith("given.responses: the program never issued ");
    }

    /** The same for a batch program, whose hook is in the job step. */
    @Test
    void a_forced_response_a_batch_program_ignores_fails() {
        Scenario s = first(x -> x.batch() && Json.items(x.given().get("responses")).size() > 0);
        assertThat(changed(s, Change.NONE, Setup.FULL)).as(s.toString()).isEmpty();
        assertThat(changed(s, Change.IGNORES_RESPONSES, Setup.FULL)).as(s.toString()).anySatisfy(x -> assertThat(x).startsWith("given.responses: the program never issued "));
    }

    /** A scenario that follows another needs the state that one leaves: without it the stand-in answers otherwise (PC2). */
    @Test
    void a_scenario_run_without_the_one_it_follows_fails() {
        Scenario s = first(x -> !x.batch() && x.given().has("after") && carriesCommarea(x) && statesAnAnswer(x));
        assertThat(changed(s, Change.NONE, Setup.FULL)).as(s.toString()).isEmpty();
        assertThat(changed(s, Change.NONE, Setup.WITHOUT_AFTER)).as(s.toString()).isNotEmpty();
    }

    /** The scenario states a map sent or a transfer: an empty answer differs from it. */
    private static boolean statesAnAnswer(Scenario x) {
        return x.then().path("screen").isObject() || x.then().path("transfer").isObject() || x.then().path("commarea").size() > 0;
    }

    private static boolean carriesCommarea(Scenario x) {
        java.util.Map<String, String> own = ScenarioHarness.strings(x.given().get("commarea"));
        return ScenarioHarness.strings(Scenario.find(x.program(), Json.text(x.given().get("after"))).orElseThrow().then().get("commarea"))
                .entrySet().stream().anyMatch(e -> e.getValue() != null && !own.containsKey(e.getKey()));
    }

    /** The fields the terminal holds must reach the program with the key (PC3). */
    @Test
    void a_scenario_run_without_its_screen_fails() {
        Scenario s = first(x -> !x.batch() && statesAnAnswer(x) && ScenarioHarness.strings(x.given().path("screen").get("fields")).keySet().stream()
                .anyMatch(f -> !x.when().path("fields").has(f)));
        assertThat(changed(s, Change.NONE, Setup.FULL)).as(s.toString()).isEmpty();
        assertThat(changed(s, Change.NONE, Setup.WITHOUT_SCREEN)).as(s.toString()).isNotEmpty();
    }

    /** The working storage a called program kept must reach it (PC4). */
    @Test
    void a_scenario_run_without_its_state_fails() {
        Scenario s = first(x -> !x.batch() && statesAnAnswer(x) && x.given().path("state").size() > 0);
        assertThat(changed(s, Change.NONE, Setup.FULL)).as(s.toString()).isEmpty();
        assertThat(changed(s, Change.NONE, Setup.WITHOUT_STATE)).as(s.toString()).isNotEmpty();
    }

    /** What an online task sent before it abended must reach the harness through the abend (PC8). */
    @Test
    void text_sent_before_an_abend_that_the_abend_does_not_carry_fails() {
        Scenario s = first(x -> !x.batch() && ScenarioHarness.abendCode(x.then().get("exit")) != null
                && Json.items(x.then().get("messages")).stream().anyMatch(m -> ScenarioHarness.said(x, m).orElse(null) instanceof ScenarioHarness.Sent));
        assertThat(changed(s, Change.NONE, Setup.FULL)).as(s.toString()).isEmpty();
        assertThat(changed(s, Change.SENDS_LOST_ON_ABEND, Setup.FULL)).as(s.toString()).singleElement().asString().startsWith("text sent: expected ");
    }

    /** The abend code is compared also when the scenario names it ABCODE, as EXEC CICS ABEND does (PC9). */
    @Test
    void another_abend_code_fails() {
        Scenario s = first(x -> !x.batch() && x.then().path("exit").path("ABCODE").isString());
        assertThat(changed(s, Change.NONE, Setup.FULL)).as(s.toString()).isEmpty();
        assertThat(changed(s, Change.ANOTHER_ABEND_CODE, Setup.FULL)).as(s.toString()).singleElement().asString().startsWith("exit: abend ");
    }

    /** A data row's dataset is accepted only when it is the dataset of the store it names (PC6). */
    @Test
    void a_dataset_of_another_store_is_refused() {
        Scenario s = first(x -> Json.items(x.given().get("data")).stream().anyMatch(r -> r.has("dataset")));
        tools.jackson.databind.node.ObjectNode copy = (tools.jackson.databind.node.ObjectNode) s.json().deepCopy();
        for (tools.jackson.databind.JsonNode r : Json.items(copy.get("given").get("data"))) {
            if (r.has("dataset")) {
                ((tools.jackson.databind.node.ObjectNode) r).put("dataset", "AWS.M2.CARDDEMO.TRANSACT.VSAM.KSDS");
            }
        }
        assertThat(ScenarioHarness.cannotSetUp(s)).as(s.toString()).isEmpty();
        assertThat(ScenarioHarness.cannotSetUp(new Scenario(s.program(), s.id() + "-planted", copy)))
                .anySatisfy(x -> assertThat(x).contains("is not the dataset of that store"));
    }

    /**
     * Not a proof: the list of the scenarios the harness cannot set up, with the reasons (decision P9), written to
     * target/cannot-set-up.json for the report. It fails only if the list cannot be written.
     */
    @Test
    void what_the_harness_cannot_set_up_is_listed() throws Exception {
        StringBuilder b = new StringBuilder("[\n");
        List<Scenario> all = Scenario.all();
        for (int i = 0; i < all.size(); i++) {
            Scenario s = all.get(i);
            List<String> why = ScenarioHarness.cannotSetUp(s);
            b.append(" {\"program\": ").append(quote(s.program())).append(", \"id\": ").append(quote(s.id())).append(", \"reasons\": [")
                    .append(String.join(", ", why.stream().map(ScenarioHarnessProofIT::quote).toList())).append("]}").append(i + 1 < all.size() ? ",\n" : "\n");
        }
        java.nio.file.Files.writeString(java.nio.file.Path.of("target/cannot-set-up.json"), b.append("]\n").toString());
        assertThat(all).isNotEmpty();
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /** Spaces expected in a field the scenario does not give are met by LOW-VALUES, and by nothing else (M57). */
    @Test
    void spaces_expected_in_a_field_not_given_accept_low_values_only() {
        assertThat(ScenarioHarness.sameCommareaValue("        ", "\0\0\0\0\0\0\0\0", false)).isTrue();
        assertThat(ScenarioHarness.sameCommareaValue("        ", "\0\0\0\0\0\0\0\0", true)).as("a field the scenario gives").isFalse();
        assertThat(ScenarioHarness.sameCommareaValue("        ", "COSGN00C", false)).isFalse();
        assertThat(ScenarioHarness.sameCommareaValue("        ", "\0\0\0\0\0\0\0 ", false)).as("partly set").isFalse();
        assertThat(ScenarioHarness.sameCommareaValue("COSGN00C", "\0\0\0\0\0\0\0\0", false)).isFalse();
        assertThat(ScenarioHarness.sameCommareaValue("0", "\0", false)).as("a numeric value").isFalse();
        assertThat(ScenarioHarness.sameCommareaValue("        ", null, false)).as("not passed").isFalse();
    }

    private static final class Received extends RuntimeException {
        final boolean commarea;

        Received(boolean commarea) {
            this.commarea = commarea;
        }
    }

    private static boolean receivesACommarea(Scenario s) {
        OnlineProgram probe = new OnlineProgram() {
            @Override
            public String name() {
                return s.program();
            }

            @Override
            public Reply handle(Task task) {
                throw new Received(task.commarea().isPresent());
            }
        };
        try {
            ScenarioHarness.run(s, x -> probe, Setup.FULL);
            throw new AssertionError("the program of " + s + " was not run");
        } catch (Received r) {
            return r.commarea;
        }
    }

    /** A call the scenario records as failed is not a message put: a program that puts it anyway is red (CD1). */
    @Test
    void a_failed_put_is_not_a_message() {
        Scenario s = first(x -> !x.batch() && Json.items(x.then().get("messages")).stream()
                .anyMatch(m -> ScenarioHarness.failedCall(m) && m.has("body") && m.has("queue")));
        assertThat(changed(s, Change.NONE, Setup.FULL)).as("the stated answer leaves the failed put out: " + s).isEmpty();
        JsonNode failed = Json.items(s.then().get("messages")).stream().filter(ScenarioHarness::failedCall).findFirst().orElseThrow();
        OnlineProgram putsItAnyway = new OnlineProgram() {
            @Override
            public String name() {
                return s.program();
            }

            @Override
            public Reply handle(Task task) {
                Reply r = new StatedAnswer(s, Change.NONE).handle(task);
                java.util.List<Reply.Message> more = new java.util.ArrayList<>(r.messages());
                more.add(new Reply.Message(Json.text(failed.get("queue")), "x"));
                return new Reply(r.sends(), r.transfer(), r.commarea(), more, r.returnCode());
            }
        };
        assertThat(ScenarioHarness.check(s, x -> x == s ? putsItAnyway : new StatedAnswer(x, Change.NONE), Setup.FULL)).as(s.toString())
                .anyMatch(l -> l.startsWith("messages put"));
    }

    /** The identity a scenario states for a message is compared, and only it; a message without it fails (M64). */
    @Test
    void the_identity_of_a_message_is_compared() {
        Scenario s = first(x -> !x.batch() && Json.items(x.then().get("messages")).stream()
                .anyMatch(m -> m.isObject() && m.has("body") && !ScenarioHarness.descriptor(m).isEmpty()));
        assertThat(changed(s, Change.NONE, Setup.FULL)).as(s.toString()).isEmpty();
        java.util.Map<String, String> want = java.util.Map.of("MQMD-MSGID", "111111111111111111111111", "MQMD-CORRELID", "AAAA");
        assertThat(ScenarioHarness.carries(java.util.Map.of("MQMD-MSGID", "111111111111111111111111", "MQMD-CORRELID", "AAAA    ", "MQMD-FORMAT", "x"), want)).isTrue();
        assertThat(ScenarioHarness.carries(java.util.Map.of("MQMD-MSGID", "111111111111111111111111", "MQMD-CORRELID", "BBBB"), want)).as("another correlation id").isFalse();
        assertThat(ScenarioHarness.carries(java.util.Map.of("MQMD-MSGID", "111111111111111111111111"), want)).as("no correlation id").isFalse();
        assertThat(ScenarioHarness.carries(java.util.Map.of(), want)).as("no descriptor").isFalse();
        // a program that puts the stated message without its identity is red
        OnlineProgram bare = new OnlineProgram() {
            @Override
            public String name() {
                return s.program();
            }

            @Override
            public Reply handle(Task task) {
                Reply r = new StatedAnswer(s, Change.NONE).handle(task);
                return new Reply(r.sends(), r.transfer(), r.commarea(),
                        r.messages().stream().map(m -> new Reply.Message(m.queue(), m.body())).toList(), r.returnCode());
            }
        };
        assertThat(ScenarioHarness.check(s, x -> x == s ? bare : new StatedAnswer(x, Change.NONE), Setup.FULL)).as(s.toString())
                .anyMatch(l -> l.startsWith("message put") && l.contains("descriptor"));
    }

    /**
     * The task of a scenario has files that are open and a unit of work that works (M62): what the program commits
     * stays, what it rolls back is undone, and what it leaves undone when it fails does not stay.
     */
    @Test
    void the_task_has_open_files_and_a_real_unit_of_work() {
        JdbcTemplate jdbc = new JdbcTemplate(Database.dataSource());
        jdbc.execute("DROP TABLE IF EXISTS public.m62_kept, public.m62_undone, public.m62_left");
        Scenario s = first(x -> !x.batch() && Json.text(x.given().get("after")) == null);
        boolean[] open = new boolean[1];
        OnlineProgram probe = new OnlineProgram() {
            @Override
            public String name() {
                return s.program();
            }

            @Override
            public Reply handle(Task task) {
                open[0] = task.files().isOpenForOnline("USRSEC");
                JdbcTemplate inTask = new JdbcTemplate(task.database());
                inTask.execute("CREATE TABLE public.m62_kept (x int)");
                task.unitOfWork().commit();
                inTask.execute("CREATE TABLE public.m62_undone (x int)");
                task.unitOfWork().rollback();
                inTask.execute("CREATE TABLE public.m62_left (x int)");
                throw new Received(true);
            }
        };
        try {
            ScenarioHarness.run(s, x -> probe, Setup.FULL);
            throw new AssertionError("the program of " + s + " was not run");
        } catch (Received expected) {
            // the probe fails on purpose after its three writes
        }
        try {
            assertThat(open[0]).as("files open").isTrue();
            assertThat(jdbc.queryForObject("SELECT to_regclass('public.m62_kept') IS NOT NULL", Boolean.class)).as("committed").isTrue();
            assertThat(jdbc.queryForObject("SELECT to_regclass('public.m62_undone') IS NOT NULL", Boolean.class)).as("rolled back").isFalse();
            assertThat(jdbc.queryForObject("SELECT to_regclass('public.m62_left') IS NOT NULL", Boolean.class)).as("left by a failed task").isFalse();
        } finally {
            jdbc.execute("DROP TABLE IF EXISTS public.m62_kept, public.m62_undone, public.m62_left");
        }
    }

    /** A program entered by a link that carries no commarea has EIBCALEN = 0; one whose link carries fields has them. */
    @Test
    void a_link_without_a_commarea_gives_the_program_none() {
        Predicate<Scenario> alone = x -> !x.batch() && x.when().has("link") && Json.text(x.given().get("after")) == null
                && (x.given().path("commarea").isNull() || x.given().path("commarea").isMissingNode());
        Scenario none = first(x -> alone.test(x) && x.when().get("link").path("commarea").isNull());
        Scenario some = first(x -> alone.test(x) && x.when().get("link").path("commarea").size() > 0);
        assertThat(receivesACommarea(none)).as(none.toString()).isFalse();
        assertThat(receivesACommarea(some)).as(some.toString()).isTrue();
    }

    @Test
    void every_scenario_is_labelled() {
        Scenario.all().forEach(s -> assertThat(s.toString()).endsWith("(not verified by execution)"));
        Scenario.all().forEach(s -> assertThat(Json.text(s.json().get("label"))).isEqualTo(Scenario.LABEL));
    }

    @Test
    void no_stand_in_is_registered_as_an_implementation() {
        // a translation may be registered; a class of this module (a stand-in of the proofs) never
        Scenario.all().stream().map(Scenario::program).distinct().forEach(p -> {
            Programs.batch(p).ifPresent(i -> assertThat(i.getClass().getPackageName())
                    .as(p).doesNotStartWith("org.carddemo.paritytests"));
            Programs.online(p).ifPresent(i -> assertThat(i.getClass().getPackageName())
                    .as(p).doesNotStartWith("org.carddemo.paritytests"));
        });
    }
}
