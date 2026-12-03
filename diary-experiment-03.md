# Diary of experiment-03

What was done, in the order it happened, with what was observed. Times are UTC, taken from files and logs of
the runs; where a fact was not measured it says so. This file is updated by hand at the end of each piece of
work.

## Purpose of the experiment

Third attempt at a method to migrate a legacy application that is **replicable** (same artifacts and same
behaviour when someone else, or another model, runs it again) and **scalable** (to systems far larger than
the one used here). The method is run one step at a time; each step is a skill, started by the user in a
separate session, which stops when its output is ready for review.

Case used: AWS CardDemo (`aws-samples/aws-mainframe-modernization-carddemo`, commit `59cc6c2`), to be migrated
to a modern Java stack in containers.

Rules that hold for every step (written in `CLAUDE.md`):

- everything written to disk is in English;
- every skill reports its progress as it goes, and says so before installing or downloading anything;
  installations are never system-wide (Python packages in `.venv/`, the rest in containers);
- every output is accompanied by `<output>.metrics.json` with duration and cost, written by
  `tools/run_metrics.py`;
- `legacy/` is read-only.

## How the work is organised: two sessions, two roles (read this first to replicate)

Everything in this diary was done with **two Claude Code sessions in the same folder, never one**. A third
party who wants to repeat the process needs both roles.

| | Orchestration session | Execution session |
|---|---|---|
| How many | one, kept open for the whole experiment | a new one for every run of a skill |
| Started by | the user, who talks to it between runs | the user, who types the name of the skill (`/data-2-java`, ...) and nothing else |
| What it does | writes each skill and its scripts and tries the scripts on the real legacy; after each run reads the report, the metrics and the decisions, reruns the verify commands, fixes the defects the run reported in the method's tools, takes the decisions that fall between steps; keeps this diary and `decision-log.md` | follows the skill from the first step to the last, takes and records the decisions of the step, writes the outputs, the report and the metrics file, and stops |
| What it must not do | run a skill itself | change the method's tools (`tools/`, the scripts of the skills): it reports their defects |
| Model used here | Claude Fable 5.2 | Claude Opus 5.5 (as recorded in every `*.metrics.json`) |
| Measured | **no**: its time and cost are in no metrics file | yes: `<output>.metrics.json`, per phase |

The cycle, repeated for every step: (1) orchestration writes or fixes the skill; (2) the user opens a new
session and runs it; (3) the user tells the orchestration session that it has finished; (4) orchestration
reviews, fixes, records, and says what to run next. The two sessions share nothing but the files of this
folder: the execution session knows only `CLAUDE.md`, the skill and what the earlier steps left on disk.

Why two and not one: a run starts from a clean context, so it shows whether the skill is enough on its own
(which is what a third party will have); its duration and cost are those of the step and nothing else; the
tools are never changed by the run that is being judged by them; and the review is made by a session that
did not do the work. What it costs: the person carries the hand-over by hand ("it has finished, check"),
and the orchestration work is not measured.

**What a third party needs, in practice.** With the skills as they are now in `.claude/skills/`, the
execution sessions alone reproduce the steps on this legacy: the fixes made between runs are already in the
scripts. On another legacy the orchestration role is needed again: every run so far reported at least one
defect of a tool or one case the scripts did not foresee (see the entries of each review below), and
somebody has to fix it between runs and record the decision. That somebody can be a second session, as
here, or a person. The orchestration session is not a skill and cannot be replayed from a file: what it did
is this diary, `decision-log.md` and the state of the skills.

## How issues and tests work together, and what keeps agents apart (read this to replicate steps 7 and 8)

Explained to the user on 2026-11-30 and built the same day (decisions M39 to M43).

**The cycle of one issue**

1. **The tests are already in the repository, and they are red.** All 1187 parity tests fail with
   `<PROGRAM> is not translated yet`. They were written before any translation (step 6), from recordings of
   the legacy or from scenarios read by another model.
2. **Every issue describes one piece of work**, usually one program: the sources to translate, the module of
   the destination, the decisions already taken that concern it, the known limits, and the command that says
   when it is done (`tools/ci.sh <PROGRAM>`).
3. **An agent takes an issue**, works on a branch of its own, translates, and opens a pull request.
4. **GitHub runs the checks on the pull request automatically**, in the same containers used here
   (`.github/workflows/checks.yml`, which calls `tools/ci.sh`).
5. **It is merged only if** the tests of that issue have turned green **and** the pull request has not
   touched tests, scenarios or recordings. The second condition is automatic: `tools/protected_paths.py`
   refuses a pull request that changes those folders.

Nobody has to judge by eye whether a translation is right: the command says so.

**What keeps the agents from stepping on each other**

- **One module per context.** Each agent writes only in the module of its issue, and a check that is already
  active fails the build if a context uses another outside the declared interfaces (conformance rules
  `module-boundaries` and `context-api-only`).
- **The order of the contexts.** Four stages: the contexts of the first start together, the others when
  those they depend on are closed.
- **One issue per program, taken by one agent.** Its state is in the labels (`ready`, `in-progress`,
  `in-review`, `blocked`; `needs-attention` when the agent stopped).
- **Shared files are not touched inside a translation issue.** They are the shared core, the contracts, the
  database migrations and the list of dependencies. Collisions are certain if two agents change them at the
  same time, so a change to them goes through an issue of its own, one at a time. An agent that needs one
  stops and says so on its issue.
- **One working copy and one set of containers per agent** (added while building): each agent clones the
  repository under `.agents/<unit>/`, and `tools/ci.sh` gives each copy its own Compose project.

**Where what was built differs from what was said**: the issue template lets a translation update the list
of dependencies (`destination/lock/`, through `./conformance/check.sh --write-lock`) when its module needs a
new library. The list is kept per module, so two pull requests on different modules change different lines;
a conflict is still possible and is resolved at merge. Not yet tried on real pull requests.

## Planned steps of the method

| # | Step | Status |
| --- | --- | --- |
| 0 | Pre-analysis: destination stack and tools to build (`pre-analysis-2-java`) | run on 2026-11-28; document approved (log S0), open questions decided (S1 to S16) |
| 1 | Analysis: one card per program and the dependency graph (`program-cards`) | run on 2026-11-28; cards rebuilt twice after fixes to the tools |
| 2 | Bounded contexts by data ownership and interfaces between contexts (`bounded-contexts`) | run on 2026-11-28; decisions C1 to C10 applied; recomputed on 2026-11-29 (M15) |
| 3 | Foundation: Java project with one module per context, containers, conformance checks, shared core, interfaces (`foundation-2-java`) | run on 2026-11-28 (decisions F1 to F18); reviewed on 2026-11-29 |
| 4 | Data: record layouts, stores, screens, tables, loader with round trip (`data-2-java`) | run on 2026-11-29 (decisions D1 to D19); reviewed the same day |
| 5 | References recorded by executing the legacy batch programs, with legacy and missing coverage (`legacy-references`) | run on 2026-11-29 (decisions R1 to R15); reviewed and completed the same day (M27, M28) |
| 6 | Parity tests before the code: recordings replayed by a harness; scenarios from another model for what could not be run (`parity-tests-2-java`) | run on 2026-11-29 (decisions P1 to P14); reviewed; two completion runs the same day (PC1 to PC10): 977 of 1144 scenarios runnable; reviewed |
| 7 | Issues: one unit of work per program and per context's data access, a manifest of the whole legacy, published on GitHub (`issues-2-java`) | run on 2026-11-30; 83 units published |
| 8 | Implementation: one agent per issue, in its own clone, to a pull request (`implement-issue-2-java`); merges by the orchestration session | done: the queue is empty (M88) |
| 9 | Sampled adversarial review and totals of time and cost (`adversarial-review`) | done on 2026-12-03: `adversarial-review/REPORT.md`, `adversarial-review/verification.md`, `totals.md`; 15 issues labelled `finding` (#205-#219) open |

**One numbering, 0 to 9** (M98, 2026-12-03): these numbers are the ones of `README.md`, of the description of each
skill and of the decision log. The paper speaks of six phases; they hold the steps so: A know = 0, 1, 2; B build
the destination = 3, 4; C build the judge = 5, 6; D cut the work = 7; E translate in waves = 8 (with `next-wave`,
`review-unit` and the loop); F close = 9. The same table is in `paper/INSTRUCTIONS.md`.

Steps 0 to 5 are done once; steps 6 to 9 repeat per context. Steps 2 and 3 were swapped on 2026-11-28: the
Java skeleton has one module per context, so the contexts have to be known first. On 2026-11-29 the step of
the references was split in two (data first, then references: M18), so the later steps moved by one. This
table is the current plan; the entries below are in the order things happened, with the numbering of their day.

## 2026-11-28: setting up the folder

- `legacy/`: CardDemo exported with `git archive` from commit `59cc6c2` (329 files), permissions set to
  non-writable.
- `collaterals/`: first filled with five tool sets copied from two earlier attempts. That was too much: two
  of them were in Italian and most of the material was expected output and fixtures of CardDemo, not
  reusable tools. An attempt to rewrite the two Italian sets in English with two background agents was
  stopped before completion. **Decision of the user: keep only `legacyscan`**, the one tool that holds no
  application names in its code (conventions live in a configuration file).
- `tools/run_metrics.py` and `tools/pricing.json`: duration, tokens per model and cost at API list prices,
  read from the Claude Code session transcript between `start` and `finish`. Cache-write prices in
  `pricing.json` are assumed multipliers of the input price and still have to be checked on the pricing page.

## 2026-11-28: the skill `pre-analysis-2-java`

What it does: surveys `legacy/`, tries the tools in `collaterals/`, preselects a Java stack in containers,
maps every legacy technology to a counterpart, lists the analysis tools to build, prepares conformance rules,
writes `suggested-destination-stack.md`, optionally has it reviewed adversarially.

Files: `SKILL.md` (11 steps), `scripts/inventory.py` (deterministic census), `references/` (mapping guide,
Java stack baseline with the traps already met, document template, adversarial review instructions).

How it changed during the day, and why:

| Change | Reason |
| --- | --- |
| Renamed from `pre-analysis` and fixed on a Java destination in containers | request of the user |
| Optional adversarial review, by a Claude model or an external agent | request of the user |
| Metrics file with duration and cost | request of the user, made a rule for all skills |
| The skill preselects every choice as an expert and asks one confirmation | in the first run, four multiple-choice questions produced two missing answers and one ambiguous one |
| Progress line at each step, with step durations in the metrics | request of the user, made a rule for all skills |
| English for everything written | request of the user, made a rule for the folder |
| Missing dependencies are installed in an isolated environment, announced first | `legacyscan` needs PyYAML, absent on the machine |

Checks made on the parts, outside a full run: `inventory.py` gives byte-identical output on two runs
(329 files, 44 COBOL programs, 61 JCL); `run_metrics.py` was tried on a real session window and refuses to
write when there is no `start` or no output file.

## Run 1 of the skill (interrupted)

- Started 16:34:34, with the first version of the questions (four multiple-choice questions).
- Only two of the four answers reached the session; the scope answer selected "base application only"
  together with the three optional modules.
- Reached the trial of the collaterals, then was stopped by the user. Its outputs were deleted. No document,
  no metrics.
- What it taught: do not ask the user to design the stack through a questionnaire. Led to the preselection
  with a single confirmation.

## Run 2 of the skill (first part; its conclusion is further down)

Started 17:02:35 in a new session, with the updated skill and `collaterals/` reduced to `legacyscan`.

Progress marks recorded by the skill (`.metrics/pre-analysis-2-java.progress.log`):

| Mark | Time | Note |
| --- | --- | --- |
| 1/11 Take the census | 17:02:38 | |
| 2/11 Preselect the choices, user confirms once | 17:04:27 | the user answered "Proceed" |
| 3/11 Try the collaterals | 17:04:47 | PyYAML 6.0.4 installed in `.venv/`, announced first |
| 4/11 Map every legacy component | 17:06:02 | |
| 5/11 Put the Java stack in containers | 17:07:03 | |
| 6/11 Check versions | 17:12:36 | versions looked up by a subagent with web search |
| 7/11, 8/11, 9/11 | 17:13:17 | **all three marked in the same second**: the document was written in one go and the marks were added afterwards |
| 10/11 Adversarial review | 17:13:27 | Codex CLI, read-only; still running at 17:21 |

What the run produced so far:

- `suggested-destination-stack.md`, 491 lines, all eleven sections of the template.
- `pre-analysis/`: `inventory.json`, `commands.md`, `versions.md`, `collaterals/legacyscan/` (outputs of the
  tool and `RESULT.md`), `review/` (prompt and log of the review in progress).

Main content of the document:

- **Legacy**: 44 COBOL programs (25 online, 17 batch of which one is run by no job, 2 subprograms), 61 JCL
  members, 21 BMS maps, VSAM files with three alternate indexes; three optional modules adding DB2
  (32 `EXEC SQL`), IMS (35 DL/I calls) and MQ (22 calls).
- **Proposed stack**: Java 25 LTS, Spring Boot with Spring Batch, Maven; PostgreSQL for every data store
  (VSAM, DB2, IMS); Apache Artemis for the MQ programs; an Angular front end faithful to the 21 maps; Docker
  Compose. Versions and image tags were looked up on official sources and are listed in
  `pre-analysis/versions.md`.
- **Choices**: all eight preselected points are recorded as "preselected, confirmed by the user". Counterparts
  that were not part of the question (what replaces SORT, FTP, the scheduler, operator commands, assembler
  routines) are recorded as "preselected, not confirmed".
- **Main gap**: there is no way today to execute the online (CICS), IMS and MQ programs to record a
  reference; only batch programs that use files can be run.

Findings on `legacyscan` (in `pre-analysis/collaterals/legacyscan/RESULT.md`): it runs and its tests pass, but
a check by hand against the sources found limits:

1. finds 22 CICS transactions out of 25 (definitions that start in column 1 are missed);
2. cuts JCL `PARM` values at the first comma, so programs started through IMS or DB2 launchers are not linked
   to their jobs;
3. does not extract IMS calls into the read/write matrix;
4. reads 48 JCL members out of 61 (the others are outside the configured directories);
5. labels its reports with the commit of the enclosing repository instead of the legacy's;
6. its configuration limits the partition to the base application;
7. records references with the GnuCOBOL installed on the host, not in a container, for one program only.

Also found, a fact of the legacy and not of the tool: transaction `CDV1` points to program `COCRDSEC`, which
is not in the sources.

## Observations for the method

- **Cross-checking a tool against an independent count works.** The transaction gap was found by comparing
  the tool's 22 with a plain count of 25 on the sources. Worth making systematic in step 1: an independent
  count for everything a tool extracts.
- **A tool born on one application stumbles on small format changes** (leading space in one file, not in
  another). Reusability has to be tried on a second application, not assumed.
- **Progress marks added after the fact give wrong step durations.** In run 2, steps 7 to 9 show zero
  seconds. The skill has to mark a step when it starts it, not when it reports on it.
- **"Everything in scope" has a visible cost.** IMS alone adds an extractor, a data model and an execution
  stub. Suggested order, not yet decided: base application first, optional modules one at a time, IMS last.

## 2026-11-28, 17:23: the skill marks each step when it starts

Fix for the wrong step durations seen in run 2. It takes effect from the next run.

- `SKILL.md`: the mark is the first action of each step, before its work; one mark per command; a skipped
  step is marked with `--skipped "<reason>"`.
- The document is now written as the run goes: created from the template at the start with every section
  `*pending*`, and each step fills the sections it owns (a table in the skill says which). The file on disk
  shows how far the run has got, and each step has real work between its mark and the next.
- `tools/run_metrics.py`: `mark` warns when the previous phase lasted under 5 seconds and was not declared
  skipped; `finish` flags such phases as `duration_unreliable` and adds a line to the limits. Tried on a
  scratch copy: two marks in the same second give the warning and the flag, a skipped one does not.
- Same rule written in `CLAUDE.md` for every skill.

## Run 2 of the skill: conclusion

Finished at 17:40:14. Measures from `suggested-destination-stack.md.metrics.json`:

| Measure | Value |
| --- | ---: |
| Total duration | 2,260 s (37 min 40 s), including the wait for the user's confirmation |
| Steps 1 to 9 (census to document) | 10 min 49 s |
| Step 10, adversarial review and corrections | 26 min 47 s, of which Codex 11 min 36 s |
| Model of the session | `claude-opus-5-5`, 106 requests (80 main, 26 in subagents) |
| Tokens | 134,115 output; 16.3 million read from cache; 336,753 written to cache |
| Cost at API list prices | 8.33 USD, incomplete: the external reviewer has no price |
| External reviewer | Codex CLI 0.172, `gpt-6.1-sol`, 261,533 tokens |

The file flags the durations of steps 7, 8 and 11 as unreliable (marked after the work); this is the defect
fixed above for the next run.

**Adversarial review: NOT SOUND** on the first version of the document. 28 findings: 6 blocking, 20 important,
2 minor (counted on the table of dispositions). All 28 were accepted after being checked on the sources; none rejected. The document grew from 491
to 661 lines. Full output: `pre-analysis/review/review-1.md`; dispositions: section 11 of the document.

The blocking findings:

1. CICS commands miscounted (207 instead of 240) because the census script read one line at a time and missed
   commands continued on the next line. A defect of this method's own script, found by comparing it with
   `legacyscan`.
2. The CICS files are defined as non-recoverable: treating a PostgreSQL transaction as equivalent changes
   rollback and visibility. Left to the user: accept atomicity as a deliberate change, or reproduce the
   non-atomic behaviour.
3. IMS checkpoints are used by a program and were described as hypothetical.
4. Not every component had a pinned image. After the fix every image is pinned by tag and digest; some build
   plugins and ripgrep remain unpinned and are marked so.
5. More program families lack an executable reference than stated: programs calling assembler routines, one
   reading z/OS control blocks, LE services, and programs mixing CICS and DB2.
6. The comparator of `legacyscan` accepts corrupted output (appended text, a changed filler byte), and does
   not compare the exit status. Reproduced by the session.

Note: the document's own tally says "7 blocking, 19 important, 2 minor", but its table of dispositions marks
6 findings as blocking (numbers 1, 8, 9, 17, 21, 22) and 20 as important. The tally in the document is wrong by
one and should be corrected.

Other findings worth remembering: a requirement on DB2 cursors had been invented from matches in comments;
the scheduler extractor keeps 9 job instances out of 15; the conformance rules were descriptions rather than
checks; the user's confirmation was not recorded in the folder (now copied to
`pre-analysis/user-confirmation.md`).

## 2026-11-28, 17:45: census script fixed

`scripts/inventory.py` now joins an `EXEC` block up to `END-EXEC` before looking for the verb. On `legacy/` it
counts 240 CICS commands, the same total as `legacyscan` (XCTL 32, SYNCPOINT 16, REWRITE 5); the other markers
and the program families are unchanged; two runs still give identical output. The `inventory.json` of run 2
keeps the old count: it is the evidence of that run and was not regenerated.

## Observations after the first complete run

- **The adversarial review paid for itself.** Twelve minutes of an external reviewer found a wrong count in
  our own tool, an invented requirement and a comparator that approves corrupted output. None of the 28
  findings was rejected.
- **A reviewer from another provider checks differently.** It recounted from the sources instead of trusting
  the evidence files, which is how the line-continuation defect came out.
- **Two independent extractors expose each other.** The census script and `legacyscan` disagreed on CICS
  commands (207 against 240) and on transactions (25 against 22): each was wrong once. The reconciliation
  should be automatic in step 1.
- **Most of the time went into the review and its corrections** (27 of 38 minutes). The first draft took
  under 11 minutes.
- **The skill did not modify itself.** It recorded the census defect instead of patching the script, as
  intended; the fix was made afterwards, outside the run.

## 2026-11-28, evening: the skill `program-cards` (step 1)

Written after the first complete run of step 0. Name chosen with the user: it says what the skill produces
and holds no reference to an application or to a destination (the cards describe the legacy as it is).

What it does, in nine steps: reads `suggested-destination-stack.md` (scope, extractor, known defects); takes
the independent census; runs the extractor of `collaterals/` over the whole scope; builds the cards; closes
the differences between extractor and census one cause at a time (extractor fixed with a test on synthetic
input, or difference accepted with a verifiable reason); proves that the check can fail; has a model explain
what extraction could not resolve, in notes kept apart from the extracted facts; reports; metrics.

Files: `SKILL.md`; `scripts/build_cards.py` (cards, graph, index and data-store table from the extracted
facts, deterministic), `scripts/check_cards.py` (coverage, evidence, graph, reconciliation with the census,
accepted differences), `scripts/mutation_test.py` (alters the cards and requires the check to fail);
`references/` (card format, facts schema, report template).

`tools/inventory.py`: the census script moved here from the pre-analysis skill, because both skills use it.

Tried on the facts extracted during run 2 of step 0 (not a run of the skill):

- 44 cards, graph of 206 nodes and 578 edges, 30 unresolved items; two builds give identical files.
- The check verified 543 references to the sources and found 12 real differences between the extractor and
  the census: quoted `COPY` members and SQL `INCLUDE` missed by the extractor in 9 programs (among them a
  copybook that holds procedure code), a `CALL` with double quotes missed, 22 transactions against 25, 48
  job members against 61.
- The same comparison exposed two false positives of the census (a data name ending in `-COPY` read as a
  `COPY` statement); fixed in `tools/inventory.py`.
- `mutation_test.py`: 6 alterations out of 6 caught (card deleted, false card, evidence moved, evidence
  beyond the end of the file, evidence in a missing file, graph edge to a missing node).

Lightened the same evening, at the user's request to keep the method scalable and not over-engineered:

- a model no longer writes a purpose for every program: notes only for programs with unresolved items, and a
  recurring item becomes an extractor rule instead of many notes;
- no adversarial review in this step (the cards are checked mechanically; later steps read them critically);
- the report went from ten sections to four: what was done, differences and how closed, what remains, commands.

The rule is now in `CLAUDE.md` ("Keep the method light"): scripts for what grows with the size of the legacy,
a model only on the exceptions.

Known limits of the skill as written: the builder reads the facts in the schema of `legacyscan` (another
extractor needs an adapter); IMS segments are not extracted (the card says so); the evidence check accepts
the expected text within 15 lines of the quoted one, which is loose.

## Run 1 of `program-cards`

Started 18:10:55, finished 18:20:17, in the same session that had run the pre-analysis (not a fresh one).

| Measure | Value |
| --- | ---: |
| Duration | 562.7 s (9 min 23 s) |
| Longest step | 5, closing the differences: 4 min 51 s |
| Model | `claude-opus-5-5`, 54 requests |
| Tokens | 57,442 output; 10.4 million read from cache |
| Cost at API list prices | 4.34 USD (complete: no external agent) |

All nine steps were marked when they started; no duration is flagged as unreliable.

Result: 44 cards, graph of 221 nodes and 607 edges, 564 references to the sources verified, check passing
with **no accepted difference**, mutation test 6 of 6.

What the run fixed in `collaterals/legacyscan`, each with a test on synthetic input (9 new tests, all failing
on the extractor as it was before): quoted `COPY` members and SQL `INCLUDE`; `CALL` with double quotes; CSD
definitions starting in column 1 (25 transactions now, was 22); whole JCL `PARM`, `COND` and in-stream data,
so that programs started by an IMS or DB2 launcher are linked to their jobs; a JCL comment after a
continuation comma; `DSNAME=`; dynamic CALL matched inside literals; scheduler jobs keyed by folder and job
(15 instances, was 9); provenance label. A new configuration covers the optional modules and `samples/`.

Defects of the method's own tools that the run found and, as instructed, did not fix:

1. `tools/inventory.py` counts a dynamic CALL inside `DISPLAY` literals (3 programs).
2. `tools/inventory.py` classifies as "not run" or "not called" five programs that are started through a
   launcher (IMS region controller, `DSN RUN`); the family on their cards is therefore wrong, while their
   `starts.jobs` is right.
3. `check_cards.py` does not compare a card's content with the facts it was built from: a card with its
   writes removed and a false SQL statement passes; SQL evidence is never matched against the line. The
   mutation test only tries structural alterations.
4. `build_cards.py` does not resolve the DD names of a subprogram through the job step of its caller.

Also noted as missing from the cards: IMS segments (7 programs), queue names (all MQ calls collapse into two
nodes), input read with `ACCEPT ... FROM SYSIN`, data that moves through utility steps of a job (sort, copy),
and which generation of a dataset group is the same data.

Only 2 notes were written by a model (CBSTM03B, CBTRN01C); the recurring IMS item was left as an extractor
rule to write, not as seven notes.

Facts for the grouping, from the report: the account data and the transaction data are each written by both
online and batch programs; one program (CBTRN01C) is started by nothing.

## 2026-11-28, 18:35: the four defects of the method's tools fixed

Found by run 1 of `program-cards`; fixed outside the run and tried on the facts of that run, in a scratch
folder (the cards of the run were not regenerated).

| Defect | Fix | Verified |
| --- | --- | --- |
| Census counted dynamic CALLs inside literals | literals are blanked before looking for a dynamic CALL | 0 programs with a dynamic CALL (was 3) |
| Census gave the wrong family to programs started through a launcher | a program named in a JCL `PARM` value or in `RUN PROGRAM(...)` is `batch`, flagged `started_through_launcher` | 16 batch programs (was 11); the only unreferenced one left is CBTRN01C |
| Check did not compare the content of a card with the facts | `check_cards.py` rebuilds every card from the facts and requires the card on disk to be identical; SQL evidence now expects the SQL verb on the line | new alteration in `mutation_test.py` (writes removed, false SQL added): caught; 7 of 7 |
| Builder did not resolve the DD names of a subprogram | when a program has no job step, the job steps of its callers are used; the card records the caller | CBSTM03B: 4 datasets resolved, no unresolved item left |

With the fixed tools the same facts give 44 cards, 220 graph nodes, 607 edges, 11 unresolved items (was 15),
check passing with no accepted difference. Two census runs still give identical output.

## 2026-11-28, 18:40: cards of run 1 rebuilt with the fixed tools

Census retaken and cards, graph, index and data-store table rebuilt in place from the facts extracted by
run 1 (unchanged). Check passing with no accepted difference; mutation test 7 of 7; 11 unresolved items
(7 programs with IMS segments not extracted, and CBTRN01C, which nothing starts). An addendum at the end of
`program-cards/REPORT.md` says what changed and gives the commands; the metrics file of the run is untouched.

## 2026-11-28, late evening: the skill `bounded-contexts` (step 2)

Written light on purpose: one script, one page of rules, five steps, a report of three sections, no
adversarial review.

- `scripts/partition.py` reads only the cards and applies fixed rules without parameters
  (`references/rules.md`): an entity written by one program and read by nobody else is a private output; an
  entity whose writers are a subset of another's joins it; the other written entities anchor a context;
  programs go where they write most, then where they read most; programs without shared data follow their
  callers or callees; the rest forms `no-shared-data`. Every placement records its rule. Interfaces are the
  uses of another context's data; the order comes from the strongly connected components of those uses.
- What a person decides (aliases, moves, names) goes in `decisions.json` with a reason; the skill may record
  aliases proved by the legacy definitions, and only proposes moves and names.
- `--verify` recomputes and requires the files on disk to be identical.

Tried on the 44 cards of run 1 (not a run of the skill), with two aliases for the alternate-index paths:
8 contexts, 12 interfaces of which 1 is a write (the transaction programs updating the account file), order
in 2 stages; the accounts and transactions contexts use each other's data and form one unit; a hand edit of
`contexts.json` is caught by `--verify`.

## Open at the time of writing

- The document `suggested-destination-stack.md` awaits the user's approval. Decisions it leaves to the user
  include: transaction semantics for non-recoverable files, the IMS data model, collating order for parity,
  how job chains and calendars are run, what replaces FTP, PDF generation and operator commands, and the
  order of the optional modules.
- A second, restricted review round is possible (a blocking finding was accepted) only if the user asks.
- `tools/pricing.json`: cache-write prices to be verified; no price for the external reviewer.
- The fixes to the skill made after run 2 (marks at the start of each step, document written as the run
  goes, census of multi-line commands) have not been exercised by a full run.
- The report `program-cards/REPORT.md` awaits the user's reading.
- The skill `bounded-contexts` has never been run as a skill.

## 2026-11-28, night: first run of `bounded-contexts`, and one fix to its script

- **Run**: 3 min 4 s, $1.09 (one model, no subagents). 44 programs in 8 contexts, 33 entities, 12 interfaces
  (1 write), 2 stages; 2 aliases recorded with evidence, no moves, no names. `--verify` passes on what is on
  disk. Report: `bounded-contexts/REPORT.md`, seven decisions waiting for the user.
- **Defect found by the run** (report, item 0): `partition.py` applied the moves after the owners of the data
  had been fixed, so a moved program left its private outputs and its reference data behind, as false
  interfaces. **Fixed after the run**: moves are now applied first. With no moves the output is unchanged
  (`--verify` still passes on the run's files).
- **What the fix showed**: the report's what-if for moving CBACT04C to the transactions context ("3 stages, no
  cycle") was computed on the defective script and does not hold. With the fix the false interface on
  `SYSTRAN(+1)` is gone, but the card cross-reference file, which no program writes and which goes to the
  context with most readers (rule E4), changes owner with the move (12 readers, close vote) and keeps the two
  contexts in one unit. Open point: whether a decision should be able to fix the owner of an entity that no
  program writes.
- **Defect passed back to the previous step**: the card of CBIMPORT misses five output files, and the card of
  CBTRN01C three opened files (record defined by `COPY` inside the `FD`).
- Two marks of the run are flagged as placed too close (3 s and 0.1 s phases); the total is reliable.

## Decision log

Moved on 2026-11-28 to its own file, `decision-log.md`, which every skill now writes to (decisions M4, M5).

## 2026-11-28, night: decisions approved and applied; decisions are now always recorded

- **The user approved all ten proposed decisions on the contexts** and asked that every decision that
  emerges, in any skill, be recorded with its options and with the choice made, so that everything can be
  rechecked. Result: `decision-log.md` (one log for the method), a section in `CLAUDE.md`, a ground rule and a
  hand-over line in each of the three skills. `bounded-contexts` no longer stops at a list of proposals: it
  chooses, applies, records, and the user reviews.
- **Extractor and builder fixed** (decisions M6, M7, C10): a record defined by `COPY` inside an `FD` is now
  linked to its file (legacyscan `cobol.py`, synthetic test added, 13 tests pass); a file that is only opened
  appears on the card. Facts re-extracted, cards rebuilt: check passes (44 cards, 572 evidence references, 0
  accepted differences), mutation test 7 of 7; only the cards of CBIMPORT and CBTRN01C changed. Graph 228
  nodes, 615 edges; 15 unresolved items (11 before: plus the three opened files of CBTRN01C and the DD
  `CARDOUT` of CBIMPORT, bound by no job).
- **Contexts regenerated with the decisions** (1 owner, 3 moves, 7 names, 2 aliases): 44 programs in 8
  contexts, 12 interfaces of which 1 write, **4 stages and no cycle**: `cards`, `transaction-types`, `users`,
  `no-shared-data`; then `accounts`; then `transactions` and `authorizations`; then `export-import`. `--verify`
  passes. `bounded-contexts/REPORT.md` rewritten to the state on disk; its metrics file still describes the
  run (3 min 4 s, $1.09) and not the work done afterwards in the main session, which is not measured.
- **Open**: C7 (CBTRN01C, waits for the scope question of the pre-analysis).

## 2026-11-28, night: the stack is approved; open questions decided by delegation, with a council

- **The user confirmed the approval of `suggested-destination-stack.md`** and delegated every other decision
  to the assistant, "possibly in council with Codex", provided everything is traced. Written in `CLAUDE.md`
  ("Who decides") and in the log (S0, M8).
- **The 16 open questions of section 9 were decided** (log, S1 to S16). First choices written in
  `pre-analysis/council/prompt.md`, then contested by Codex (read-only, 3 min 41 s, 117,703 tokens; answer in
  `pre-analysis/council/codex-answer.md`): 4 agreed, 12 contested; 11 objections accepted, 1 in part. Claims
  checked on the sources before accepting: the CEMT close job, the DD names POSTTRAN lacks, the reply message
  id of CODATE01, and the ASCII and EBCDIC data copies that differ in content (`00000{` against `00150{`).
- **Choices that changed after the council**: the CEMT close/open is kept as a barrier per file (was: drop);
  FTP is performed against a configured endpoint (was: write to a volume); the IBM MQ image is allowed as a
  probe (was: not used); collation is by field type (was: one EBCDIC comparator); source-derived test cases
  are labelled `not verified by execution`.
- **CBTRN01C** (C7, now S6) is migrated as a job without schedule in `transactions`. Contexts regenerated:
  `transactions` 10 programs, `no-shared-data` 4 (menus, utilities, date service); order and interfaces
  unchanged (4 stages, 12 interfaces, 1 write); `--verify` passes.
- The council's cost is not in any metrics file (it ran between steps): the figures above are from Codex's
  own log. Codex's tokens are not priced.
- **Nothing is open.** Next: the skill of step 3 (Java skeleton with one module per context, shared core,
  conformance checks), which starts from the approved stack and from rows S1 to S16.

## 2026-11-28, night: the skill `foundation-2-java` (step 3)

- Written after the user asked for the next step, with the decisions delegated (log, M9 to M14).
- **What it does**: reads the approved stack, the log and the contexts; creates `destination/` with one
  Maven module per context; writes Dockerfiles and Compose for the stack and proves that it builds, starts
  and runs its tests in containers; implements the conformance rules of section 8 and proves each with a
  planted violation; writes the shared core against reference vectors produced by running COBOL in a
  container; writes the interfaces between contexts as Java types. No business logic.
- **Scripts** (`.claude/skills/foundation-2-java/scripts/`): `modules.py` (scaffold and check) and
  `prove_checks.py`. Both tried in a scratch folder: scaffold on the 8 contexts gives 13 modules and the
  check passes; four planted violations (forbidden dependency between contexts, shared module depending on
  an application, undeclared module, stale `CONTEXT.md`) are all reported; `prove_checks.py` on a toy
  project catches a real violation, reports a check that passes on a violation, a check that fails for
  another reason, and a rule without fixture.
- **Not tried**: the skill as a whole. Nothing of the destination stack has ever been built here (the stack
  document says so: no item has status "executed together"), so the first run is where pinned versions
  that do not resolve will surface; the skill treats each as a decision to record.
- **Deferred on purpose** (M10): record layouts, loaders, schema, per-program reference runner.

## 2026-11-29: the foundation run reviewed, three fixes, two skills for step 4

- **The run of `foundation-2-java`** ended on 11-28 at 23:39 UTC: 54 minutes, 13.91 USD at list prices
  (`foundation/REPORT.md.metrics.json`). 13 modules, 21 rules enforced with 30 fixtures caught, a shared
  core with 125 tests on 107 vectors and 256 comparisons produced by COBOL, 6 interface types, decisions
  F1 to F18. Where the time went: shared core 14 min, containers 12.5, clean-state run 10.5, conformance
  checks 8, interfaces 3.5, modules 3. Read from the report and the metrics; not rerun by the assistant.
- **Three points it raised, fixed between runs** (log M15 to M17): the files of CBTRN01C bound by aliases
  limited to that program (contexts recomputed: 14 interfaces, 1 write, 4 stages, verify passes; context
  pages of `destination/` regenerated); `prove_checks.py` accepts a rule declared not applicable yet; the
  default of STARTBR is GTEQ for a keyed file (IBM reference), and the stack document is corrected.
- **Step 4 split in two skills**, as the user asked (M18).
  - `data-2-java`: `layouts.py` (525 records, 10580 fields on CardDemo; 86 copybook records compared with
    the compiler's `LENGTH OF`, 0 different), `stores.py` (32 files; 14 with a layout, 11 with sample data,
    19 with something open for the skill to decide; the data check decodes the samples and was shown
    failing on a corrupted amount, two swapped records and a truncated file), `screens.py` (21 maps, 1166
    fields, 164 input), `schema.py` (10 tables, 71 columns). The skill then writes one loader and proves a
    byte-identical round trip.
  - `legacy-references`: `reference.py` plans, runs and measures. Tried on real programs in the reference
    image: CBACT02C on the delivered card file; the same program with the file absent (ends through the
    abend stub, status 16); CBTRN02C posting the 300 delivered transactions (262 posted, 38 rejected,
    status 4). The delivered data runs 260 of the 402 statements of the two programs (65%).
- **Coverage, as the user asked** (M22): `legacy-coverage.md` lists what the cases made only of legacy data
  run; `missing-coverage.md` lists every other statement with the constructed case that runs it or the
  reason, and the programs with no reference by execution. The command exits 1 while anything is neither
  covered nor explained.
- **Found while trying the scripts**, for the runs to decide: the sample bound to the transaction master
  (`DALYTRAN.PS.INIT`, one record) holds bytes that are not numbers in three numeric fields; the delivered
  transactions never trigger three of the rejection reasons of CBTRN02C; the runtime fixes the clock to the
  second, not to the hundredths.
- **Not tried**: either skill as a whole; the loader (it is written by the run); the case of a program with
  redefinitions and a discriminator (the export file) through `reference.py`.
- Not measured: the work of this session (it ran between steps).
- **Decisions of this entry**, all in `decision-log.md`: M15 (files of CBTRN01C), M16 (rules not applicable
  yet), M17 (STARTBR), M18 (two skills), M19 (layouts by a script, checked against the compiler), M20 (tables
  generated by a fixed rule, one schema per context), M21 (how a batch program is run for a reference), M22
  (coverage files), M23 (the manifest gate waits for the issues step), M24 (interface types still written by
  the model). F1 to F18 are the foundation run's own.
- **Audit asked by the user** (same day): every skill has the start, mark and finish commands of the metrics
  and the rule that every decision goes to the log; the rule "do not change the method's own tools during a
  run" was missing from `bounded-contexts` and is added. The log has 24 M rows, 10 C, 17 S, 18 F, none open.
  Metrics files exist for the four steps that ran; the sessions between steps (this one included) are not
  measured.

## 2026-11-29, afternoon: run of `data-2-java` reviewed

- **The run**: 17 minutes, 6.56 USD at list prices (`data/REPORT.md.metrics.json`). Longest phases: stores
  and their decisions 6 min, loader 5.4 min, clean-state run 3.2 min. Decisions D1 to D19.
- **What it produced**: 525 record layouts (86 agree with the compiler, 0 differ), 32 files of which 31 with
  a layout and 1 left open (an IMS unload file, D5), 21 screens, 12 tables with 90 columns from the keyed
  files, 3 tables copied from the DB2 definitions, one loader driven by `tables.json`. **11 of 11 sample
  files round-trip byte for byte** against the real database; each of the three checks was shown failing on
  a planted defect.
- **Rechecked by the assistant**: the two verify commands (stores, tables) pass; the packaged `tables.json`
  equals the generated one. The container tests were not rerun.
- **Facts it found**: the export cluster is defined with its key one byte off the key the programs declare
  (`CBEXPORT.jcl:32`, D7); the transaction master is loaded with one record of low values (D12, D15); the
  FILLER of four files holds character zeros, not spaces (D16, kept as bytes); the SQL collation of the
  tables is not EBCDIC order, so key order must come from the core's comparators (section 3 of the report).
- **Two tool defects it reported, fixed** (M25): a tab-indented copybook is now flagged instead of being read
  wrong in silence; the data check accepts the irregular record by an explicit decision and exits 0.
- **Still to look at**: the proof of the conformance checks on a copy of `destination/` now needs the
  legacy mounted (`LEGACY_HOST_DIR`), not rerun since; the IMS database and its two unload files wait (D13).
- `reference.py plan` and `selftest` tried on the real `data/`: 12 samples translate and come back identical.
- **One defect of `reference.py` fixed before its first run** (M26): a DD name read with the period that
  ends its clause. Also seen in the plan: CBEXPORT and CBIMPORT declare a record key that is not in the record
  of their file, and GnuCOBOL refuses them; the run of `legacy-references` has to decide what that means.
- **Advice given to the user on what to run next**: go straight to `/legacy-references`, without rerunning
  `data-2-java`: its outputs were regenerated after the fixes and verify. One thing is owed and not done
  yet: rerun the proof of the conformance checks of step 3 with the legacy mounted, after the references
  run so that the two do not compete for Docker.
- **Instruction of the user (2026-11-29)**: the diary is always kept up to date. Written into `CLAUDE.md`:
  every piece of work between runs, and every review of a run, gets its entry before the reply is given.

## 2026-11-29, 15:55 UTC: `legacy-references` running (check asked by the user)

- Started by the user at 15:44 UTC; at 15:55 it is at step 6 of 7 (proving that the recordings mean
  something). Steps so far: plan 7 s, stubs and obstacles 3.4 min, legacy-data cases 1.4 min, coverage and
  constructed cases 5.9 min.
- On disk at that moment: cases for 8 programs (CBACT01C, CBACT02C, CBACT03C, CBCUS01C, CBTRN01C, CBTRN02C,
  CBTRN03C, COBSWAIT), 35 case folders, both coverage files written. Not reviewed yet: the run is not over.


## 2026-11-29, 15:59 UTC: `legacy-references` finished (not reviewed yet)

- **The run**: 15.2 minutes, 5.60 USD at list prices (`references/REPORT.md.metrics.json`). Longest phases:
  coverage and constructed cases 5.9 min, stubs and obstacles 3.4 min. Decisions R1 to R15.
- **What it produced**: 35 cases for 8 of the 19 batch programs, 7 of legacy data and 28 constructed, all
  passing twice identically (`run: 35 cases, 35 ok, 0 failed`). Of 1255 statements, 594 (47%) are run by
  legacy data, 401 (32%) only by constructed cases, 260 (21%) explained; `coverage` exits 0. Three stubs
  (CEE3ABD, and COBDATFT and MVSWAIT from their assembler). Nothing installed or pulled: the reference image of
  the foundation was reused (R1).
- **Without a reference by execution**: 11 programs: 5 IMS/DB2 (plan), CBEXPORT and CBIMPORT (do not compile:
  record key outside the record), CBSTM03A/B (z/OS control blocks at address 0), CSUTLDTC (online callers
  only), and **CBACT04C, the interest program**, because `reference.py` cannot pass a job PARM (R5).
- **Owed, not done**: fix `reference.py` for programs that take a PARM (a generated main that CALLs the
  program) and rerun the step for CBACT04C before the tests step; flag variable-length files in the plan and
  leave the runtime's record prefixes out of the translation (R6). Both are tool changes the skill forbids
  during a run. Still owed from before: the proof of the conformance checks of step 3 with the legacy mounted.
- **Checked in the run**: one changed byte of the account master changes all four outputs of CBACT01C; the
  posting of account 37 worked out by hand (7.00 - 132.88 = -125.88, cycle debit -132.88) equals the
  recording; verbs STOP and NEXT are never named by the trace (R10). Not checked: anything on z/OS (R11 and
  the differences listed in section 3 of the report are not verified by execution).

## 2026-11-29, evening: run of `legacy-references` reviewed, tools fixed, interest program recorded

- **The run**: 15 minutes, 5.60 USD at list prices (`references/REPORT.md.metrics.json`). Longest phases:
  coverage and constructed cases 5.9 min, stubs and obstacles 3.4 min. Decisions R1 to R15, written at the
  end of the run (at the interim check there were none yet).
- **What it recorded**: 35 cases for 8 programs (7 of legacy data, 28 constructed), every case identical on
  two runs. Of 1255 statements: 47% run by legacy data, 32% only by constructed cases, 21% explained. 11 of
  the 19 batch programs had no reference, each with its reason; the 25 online programs are not run by this
  step. It checked one posting by hand (account 00000000037) and showed a changed input byte changing the
  outputs.
- **What the runs showed about the legacy**: all 38 shipped rejections are of one kind (over limit), the
  other three kinds needed constructed cases; CBACT03C and CBCUS01C print each record twice; CBTRN03C stops
  reading at the first transaction outside the dates and then writes no totals; CBEXPORT and CBIMPORT do not
  compile (record key outside the record).
- **Four tool defects it reported, fixed** (M27): job PARM, variable-length files, reasons per statement,
  inputs prepared from other cases. Plan regenerated; all cases rerun.
- **CBACT04C recorded** (M28), by the assistant: 2 legacy-data cases and 6 constructed. The case on the
  samples computes nothing because every category balance is zero; the case chained after the daily posting
  computes 49 interests, one checked by hand (1164.87 at 15% gives 14.56; balance 1288.10 becomes 1302.66).
  **Found by execution**: the last account of the file never receives its interest (line 220 cannot run).
- **State now**: 43 cases for 9 programs, all ok; 1549 statements, 786 run by legacy data (51%), 442 only by
  constructed cases (29%), 321 explained (21%); 10 batch programs without a reference by execution.
- **Lesson for the method**: a legacy-data case that runs many statements can still compute nothing. The
  coverage files count statements, not values. For a program that computes, the case must be fed as the job
  chain feeds it; to add to the skill (not done yet).
- **Owed and not done**: rerun the proof of the conformance checks of step 3 with the legacy mounted; add
  the lesson above to `legacy-references/SKILL.md`; the interim constructed cases of CBACT04C were written
  by the assistant between runs and are not in any metrics file.

## 2026-11-29, evening: the two-session set-up written down (asked by the user)

- The user observed that replicating the process always takes one Claude Code session that orchestrates and
  one that executes. It is true of everything done so far, and it is now the first section of this diary
  ("How the work is organised") and a section of `README.md`, with what each session does, which model each
  used, what is measured and what a third party needs.
- Measured so far, execution sessions only: pre-analysis, program cards, bounded contexts, foundation (54
  min, 13.91 USD), data (17 min, 6.56 USD), references (15 min, 5.60 USD); figures in each
  `*.metrics.json`. The orchestration session: not measured.
- Still running at the time of writing: the proof of the conformance checks of step 3, relaunched by the
  orchestration session with the legacy mounted.


## 2026-11-29, evening: how to see the screens (question of the user)

- The user agreed to have the tests of the online programs written by Codex, and asked whether a terminal
  emulator could save time in viewing the maps.
- Answer given: a 3270 emulator only displays what a running CICS sends, so alone it shows nothing; the
  legacy has no runtime here (S9: no emulator). Two separate needs:
  - **seeing the screens**: `data/screens.json` already holds row, column, length, attributes and initial
    text of all 1166 fields, so a small script can draw each of the 21 maps as a 24x80 grid, with no
    runtime. Proposed as the next small tool, before the skill of the tests.
  - **seeing the behaviour** (what a program answers to a key): needs the COBOL to run under a CICS-like
    runtime. No open-source one was found that runs these programs; the realistic routes are licensed
    products or a cloud service, which cost money and leave this folder: a decision of the user. Not
    verified today which of them are available to him.
- Nothing built yet: waiting for the user's answer on the screen drawings.

## 2026-11-29, evening: the proof of the conformance checks rerun (closes what was owed)

- Rerun by the orchestration session on the project as it is after the data step (loader, migrations V2 to
  V4, round-trip tests), with `LEGACY_HOST_DIR` set to the absolute path of `legacy/`, as the data report
  said it would need: `prove: 22 rules (1 not enforced yet), 30 fixtures run, 30 caught, 0 missed, 0 other
  problems`, exit 0 (`foundation/evidence/prove-checks.json`). The fix M16 is confirmed on the real project:
  the gate `manifest-completeness` is listed as not enforced yet and no longer fails the command.
- To remember when replicating: this command needs `LEGACY_HOST_DIR=$PWD/legacy` since the data step,
  because it works on a copy of `destination/` where the relative path `../legacy` no longer leads anywhere.
  Now written in step 5 of the foundation skill.
- Nothing is owed now except the answer of the user on the screen drawings and on a licensed CICS runtime.

## 2026-11-29, night: screens drawn; the skill `parity-tests-2-java` (step 6)

- **The user's answers**: no access to a mainframe environment, so a runtime for the online programs is
  excluded; proceed with the drawings and the skill (log M29, M30).
- **Screens drawn**: `screens.py --draw` writes every map as a 24x80 grid with the list of its named fields
  (`data/screens/<MAP>.txt`) and one page to leaf through them (`data/screens/index.html`). 21 maps drawn;
  `screens.json` is unchanged by the new option (compared). The data skill now asks for the drawings.
- **The skill** (M30 to M32). Two kinds of test, both written before any translation:
  - programs that were run (9): one harness replays every reference case through a launch contract and
    compares exit status, job log and output files byte for byte. No expected value comes from a model;
  - programs that could not be run (35, of which 25 online): Codex, read-only, writes scenarios from the
    source in a JSON format (given, when, then, evidence lines), labelled `not verified by execution`; a
    script checks them against the legacy and measures which paragraphs they reach, with a file of what is
    missing and why; the session reads a sample itself and reports how often it disagrees.
  Every test ends red with `not translated yet`. The harnesses are proven with stand-ins, never with a
  translated program.
- **Script** `scenarios.py` (prompts, ask, check, coverage), tried for real on one program: 35 prompts
  generated; Codex asked for COSGN00C (sign-on): 14 scenarios in 6.4 minutes, 56,261 tokens; the check found
  0 problems; 6 of 6 paragraphs cited. Planted errors (a field not in the map, an evidence line that does
  not exist, a wrong label, a transfer to a program without a card; evidence removed for two paragraphs)
  were all reported. The trial is kept under the skill's `references/trial-COSGN00C/`.
- **What the trial showed**: Codex read the copybooks and found behaviour a quick reading misses (the typed
  password is upper-cased before the comparison, so a stored lower-case password can never match; the
  commarea received is never copied). It also added keys the format does not name (send attributes, the
  bytes behind the hidden field): the skill keeps them and makes their use a decision of the run.
- **Estimate, not a measure**: at about 6 minutes per small program, three in parallel, the 35 programs
  take in the order of 1.5 to 2 hours of Codex, on the user's Codex account; large programs (COACTUPC has
  over 4000 lines) will take longer. The Codex tokens of the trial are not in any metrics file.
- **Not tried**: the skill as a whole; the two harnesses and the contracts (written by the run); the second
  round of questions to Codex; scenarios for batch, message-driven and called programs.
- **Owed**: nothing. Next: the user runs `/parity-tests-2-java`.

- **Question of the user: why three Codex calls at a time.** Answer given: it is a cautious default, not a
  measured limit. It was never tried with more than one call at a time; the limits of the user's Codex
  account are not known here. Nothing technical prevents more: `ask` has `--parallel`, a failed call is
  reported and a rerun skips the programs already answered. Proposed: 6 to 8, falling back if calls fail.
  Not changed yet: waiting for the user's choice.
- **Proposal of the user: let Codex maximise the parallelism itself, delegating to several agents.** Looked
  at the installed Codex (0.172.0, `codex features list`): `multi_agent` is on but marked deprecated,
  `multi_agent_v2` is stable but off; it could be enabled with `--enable multi_agent_v2`. Not tried.
  Answer given: possible, but not advised for this job. One Codex session that hands 35 programs to its own
  agents gives one prompt, one answer and one log for everything, so the trace per program that the method
  asks for (prompt, full answer, log, tokens, one `scenarios.json` each) is lost, and a failure cannot be
  tied to a program or asked again alone. It also buys no speed: its agents draw on the same account limits
  as 35 separate calls. The same parallelism is obtained by `ask --parallel`, with the trace kept. Proposed
  instead: raise `--parallel` (8, or more if the account holds). Waiting for the user's choice.
- **Decided with the user (M33)**: Codex is asked for 8 programs at a time, by separate calls from the
  script; no fan-out inside Codex. Default of `scenarios.py ask` and the text of the skill changed. The
  estimate for the 35 programs drops to roughly 40 to 50 minutes; still an estimate, from one small program.
- **Question of the user: how are the tests written, are they on GitHub.** Answer given: no; everything is
  files in this folder, which is not a git repository. Raised with the user, not decided: whether the folder
  becomes a repository, and where the issues of step 7 will live (files here, or a hosted tracker, which
  leaves the folder and is the user's decision).

## 2026-11-29, night: `parity-tests-2-java` running (step 7), first half

- Started by the user. Step 1: references coverage exit 0 (43 cases, 9 programs), stores verify passed.
- **Codex asked early** (P7): 35 prompts generated and sent at the start of step 2, in the background, 8 at a
  time (M33); seven prompts got the real map name added, because the cards name `LIT-THISMAP` as a map (P8).
- **Contracts** written in the shared core (`org.carddemo.sharedcore.program`) and put to a council with Codex
  (152 s): it agreed on the lookup (P3), contested the batch and online contracts; seven objections accepted
  before any test ran (ordered sends, RETURN-CODE of called programs, unit of work per S13 and F9, variable-length
  files, datasets only read compared too), the commarea length rejected, forced responses deferred (P1, P2).
- **Module `parity-tests`** added through `stack.json` and scaffold (module check: 14 modules, 0 failures); lock
  rewritten (82 lines, only this module). Parity tests are `*Parity` and run by their own command; the proofs are
  `*ProofIT` and run in `mvn verify` (P4).
- **Harness of the reference cases**: proven with a stand-in that replays each recording: 43 of 43 green; one
  byte of a file, of a table, of the variable-length file, of a dataset only read, one log line, the exit status,
  a return code of 99 without the abend: red each time for that reason (53 proofs). Real run: 43 red, all
  `not translated yet`.
- **Found while proving it** (P6): five cases of CBTRN03C were recorded on an earlier copy of their input file;
  `reference.py run --all` rebuilds the file after running them. The difference is in volatile bytes the program
  does not read; `references/` not touched, defect of the tool recorded.
- **Harness of the scenarios** written and tried on the first ten programs: every scenario it can set up is green
  with a stand-in that answers as stated; a field or a target program changed is red. The answers use many keys
  outside the format (forced responses, IMS call traces, `exit` as an object, prose in `output_contains`): how
  they are treated is decision P9, to be written when all answers are in.
- Still running when written: Codex (14 of 35 programs answered).

## 2026-11-29, 17:06 UTC: `parity-tests-2-java` running (check asked by the user)

- Started by the user at 16:38 UTC. At 17:06 the marks say step 3 of 8 (harness of the reference cases);
  contracts decided with a council (rows P1 to P8 already in the log).
- The run asked Codex at the start of step 2, in the background (its decision P7), 8 programs at a time:
  16 of 35 programs answered, 8 calls in progress, no failure. Per program so far 279 to 794 seconds and
  31,000 to 112,000 tokens; the largest (COACTUPC) took 1244 s and 220,049 tokens for 165 scenarios. Eight
  at a time held on the user's account so far.
- Not reviewed: the run is not over.

## 2026-11-29, night: `parity-tests-2-java` finished (step 7, not reviewed yet)

- **What it produced**: a command for every program. 9 programs rest on recordings (43 cases), 35 on readings by
  Codex (1144 scenarios, labelled `not verified by execution`). Real run: 1187 tests red, all `not translated yet`,
  0 for any other reason. Contracts in the shared core (P1-P3, after a council with Codex); module `parity-tests`.
- **Codex**: three rounds (35 programs; 10 asked again after the check; 8 asked for new scenarios on uncited
  paragraphs) plus the council: 4.55 million tokens, no call failed at 8 in parallel. After the second answer 13
  scenarios of two IMS programs still fail the check (IMS names that no store has, D13): unusable, listed.
- **The sample**: 139 scenarios read blind by readers of this session (subagents that saw only `given` and `when`):
  134 agree, 2 disagree and the source sides with Codex (a truncation to PIC X(25) the reader missed), 3 not decided,
  0 disputed. Coverage: 517 of 534 paragraphs cited, 17 explained by name (dead code, EXIT plus COPY, a header
  continuation); no reason for all programs.
- **Largest finding**: 745 of 1144 scenarios cannot be set up by the harness as written, because Codex invents
  `given` keys for forced responses, chained states and IMS segments (P9). They stay as tests that will fail with
  that reason. To fix in the method: the scenario format and the template must name forced responses in one form.
- **Defects of the method's tools recorded, not fixed**: `scenarios.py check` stops on a `transfer` that is a list
  (P13) and its paragraph detector has three gaps; `reference.py run --all` rebuilds an input after the cases that
  read it (P6); the cards name map variables as maps (P8).
- **Found by the clean-state run and fixed in the step**: the module order broke the architecture tests; JDBC
  connections without a pool failed now and then (P14). Final clean run: everything green that must be, 21
  conformance rules pass.
- **Not measured**: the time of the orchestration session; the Codex time is a sum over calls, not wall clock.
- **Owed**: the user's review of P1-P14; a decision on extending the scenario format for forced responses (needed
  before the issues of most online programs); the tool fixes listed above.

## 2026-11-29, night: run of `parity-tests-2-java` reviewed; scenario format and tools fixed

- **The run**: 102 minutes, 38.57 USD at list prices for the session, plus Codex: 4,549,254 tokens, not
  priced (`tests/REPORT.md.metrics.json`). Eight Codex calls at a time held: no call failed. Longest phases:
  harness of the reference cases 40 min, the sample read by the session 18 min. Decisions P1 to P14, the
  contracts after a council with Codex.
- **What it produced**: the two contracts (batch launch, online interaction) and the lookup by program name;
  one harness for the 43 recorded cases and one for the scenarios; 1144 scenarios for 35 programs from Codex
  (three rounds: first answers, 10 programs asked again, 8 asked for unreached paragraphs); 517 of 534
  paragraphs cited, the other 17 explained. 1187 tests, all red with `not translated yet`, none red for
  another reason; the earlier tests and the conformance checks stay green.
- **How far the scenarios can be trusted**: the session had 139 scenarios read blind by its own subagents:
  134 agree, 2 disagreed and the source settled both for the scenario, 3 not decided, none disputed.
- **The main finding**: only 399 of 1144 scenarios can be run as written. In the other 745 Codex described
  the starting state with keys the format did not name (a forced response of a command, a state reached by
  another scenario), in 39 spellings; the harness rightly refuses to guess. The cause is the first prompt
  template, written by the assistant: it named three keys and did not forbid others.
- **Done by the assistant** (M34 to M36): the format names the keys once; `scenarios.py normalize` asks
  Codex to rewrite only `given` and refuses an answer in which anything else changed (tried on COSGN00C: 2
  scenarios, 172 s, 20,939 tokens); the first template corrected; the check made robust; the paragraph
  detector fixed; the order of dependent reference cases fixed (43 cases rerun, 43 ok); a completion entry
  added to the skill. On a copy of the scenarios the new check gives 535 problems to rewrite and 96 scenarios
  that depend on a condition of the platform.
- **Not done, on purpose**: the rewrite of the 34 other programs and the extension of the harness. They are
  work of an execution session (the completion run), not of the orchestration session.
- **Not measured**: the Codex tokens of the assistant's two trials today (56,261 and 20,939).
- **Also received from the user during this work**: a request about the logo of the site synthetici.com
  (gap of the circle to the left, the logo of the PDF instead of "s.", exports in SVG, PNG, JPG). It is
  outside this folder and nothing here says where that site or the PDF are: asked the user, nothing done.
- **Next**: the user runs `/parity-tests-2-java` again in a new session; it will take the completion path.


## 2026-11-29, 19:48 UTC: completion run of `parity-tests-2-java` in progress (check asked by the user)

- Started by the user at 19:34 UTC; it took the completion path. At 19:48 it is at step 2 of 4, the rewrite
  of `given` by Codex, 8 programs at a time: 8 programs rewritten so far, 8 calls in progress.
- One failure so far, caught by the script: CBSTM03A, whose answer was not valid JSON (nothing changed for
  it; the skill asks such a program once more).
- Seen in the first answers: COACCT01 has 19 of its 20 scenarios marked with a platform condition. To look
  at in the review: whether that is right (a queue manager no test can create?) or the key is used too freely.
- Not reviewed: the run is not over.

## 2026-11-29, 20:11 UTC: completion run still in progress (second check asked by the user)

- Step 2 of 4. First round of the rewrite ended: 35 programs, 4 failed (answers refused by the script),
  2,097,635 Codex tokens, 14,042 s of calls summed. A second round for the failed programs is running
  (8 Codex calls active).
- Not reviewed: the run is not over.

## 2026-11-29, evening: completion run of `parity-tests-2-java` (not reviewed yet)

- **What ran**: the completion path of the skill (`tests/COMPLETION.md`, metrics `tests/COMPLETION.md.metrics.json`):
  63 minutes, 9.46 USD at list prices for the session; Codex 3,154,512 tokens (two rewrites and a council), not priced.
  Decisions PC1 to PC7.
- **Rewrite of `given`**: first pass `normalize --all` on 30 programs (26 accepted), then a second pass for the 12 still
  failing, with the check's lines appended, through a step-local wrapper `tests/normalize-again.py` (PC5): `normalize`
  skips programs whose named keys are only in the wrong shape and would overwrite its prompt and the original file.
  Check: 535 problems, then 177, then 32 (COACTVWC and COPAUA0C refused twice by the guard; IMS names in `then` of
  DBUNLDGS and PAUDBLOD). Every refusal of the guard was a copying slip on a long literal; no expected value moved.
- **Contracts and harness**: a hook for forced responses in `Task` and `JobStep` (`Responses`), chained scenarios on the
  same instance with the screen rebuilt from every send, the screen merged into the fields received, working storage of
  a called program kept by its instance with `Task.state` to set it. Council with Codex: agreed with the four, seven
  objections, five applied, two kept as limits (run-time FSET not modelled; a re-seeded status). The proofs found three
  comparison defects in the harness (SQL values compared as text, batch `text` messages taken for SEND TEXT, object
  items read as text): fixed (PC7). Data-row keys `dataset` and `records`, which the check does not report, accepted
  where exact (PC6): one `dataset` row had blocked 149 COACTUPC scenarios.
- **Result**: 903 of 1144 scenarios runnable (399 before); 130 depend on a platform condition, 52 on the IMS database,
  59 on other stated reasons. Clean-state run: everything green that must be (proofs 968, conformance 21 rules), 1187
  parity tests red, all `not translated yet`, 0 for another reason. Coverage exit 0, 513 of 522 paragraphs cited.
- **Tool defects recorded, not fixed** (skill rule): the selection and overwrite of `normalize`; the check does not
  check data-row keys; the data step has no layout for INPFILE of COBTUPDT. Suggested for the method: let `normalize`
  return only the new `given` by id, merged by the script, so that nothing can be miscopied.
- **Not measured**: the wall clock of each Codex pass is approximate (35 and 15 minutes); the Codex time in the metrics
  is a sum over calls.
- **Owed**: the user's review of PC1 to PC7; the decision on the tool defects above.

## 2026-11-29, late night: completion run of `parity-tests-2-java` reviewed; the rewrite made safe

- **The completion run**: 63 minutes, 9.46 USD at list prices for the session, plus Codex 3,154,512 tokens,
  not priced (`tests/COMPLETION.md.metrics.json`). Decisions PC1 to PC7, after a second council with Codex.
- **Result**: scenarios the harness can run as written went from 399 to **903 of 1144**. The contracts gained
  one hook (`Responses`: a test says what a command answers) and the harness learned chained scenarios, the
  screen held by the terminal and the working storage of a called program, each proven with a stand-in (green
  as stated, red when ignored). 1187 tests still red only with `not translated yet`; earlier tests and
  conformance checks green.
- **The guard did its job**: six answers of Codex were refused because something outside `given` had changed.
  The run looked at each: copying slips on long literals, not deliberate changes. No expected value moved.
- **What the review found**: the key `platform`, meant for what no test can create, had become a container:
  89 of its 130 uses hold answers of commands (queue calls, browse responses) that `responses` can express.
- **Fixed by the assistant** (M37): `platform` must be one line of text; the rewrite asks only for the new
  `given` by scenario id and merges it itself, so nothing else can change and there is nothing long to copy;
  programs are selected by any problem of shape; data-row keys are checked; earlier files kept numbered.
  Tried in a scratch copy on two programs: both fully rewritten in 2 to 3 minutes each (9 before), one of
  them a program refused twice by the old way; platform conditions of COTRN00C from 20 to 2.
- **State of the files in `tests/`**: as the completion run left them; with the new check, 121 problems and
  41 true platform conditions. A second completion run applies the rewrite and recounts.
- **Totals of step 6 so far**, execution sessions: 165 minutes, 48.03 USD, and 7.7 million Codex tokens.
  Not measured: the orchestration session, and the Codex tokens of its four trials today (56,261; 20,939;
  84,461 for the last two programs).
- **Next**: the user runs `/parity-tests-2-java` once more (second completion, expected short); then the
  skill of the issues (step 7), and the open question of where the issues live.


## 2026-11-29, night: second completion run of `parity-tests-2-java`

- **Run**: the completion path again, after M37. 21 minutes and 3.38 USD at list prices for the session, plus
  Codex 329,018 tokens (1,104 s of calls summed), not priced (`tests/COMPLETION-2.md.metrics.json`). Decisions
  PC8 to PC10. No council.
- **The new rewrite worked as M37 intended**: 7 programs, 104 of 104 scenarios rewritten in one pass, none refused.
  COACTVWC and COPAUA0C had been refused twice by the old way. Outside `given`, every file is identical to the one
  before. Check problems went from 121 to 10. The 10 left are not about the shape of `given`: IMS PCB names in
  `then`, plus data rows for `SYSIN` and the MQ queue `REQUEST.Q`. They are recorded, not repaired.
- **Step 3 was marked skipped, wrongly**: the clean-state run found two proofs red on newly runnable scenarios. The
  fixes went in during phase 4, so its 13 minutes include them:
  - what an online program sends before EXEC CICS ABEND: `Abend` now carries the reply (PC8, a small addition to
    the shared core);
  - message bodies written as objects: they had been compared as JSON text, which no translation could ever match.
    They are now not compared (PC9);
  - a SEND read as a message put; the abend code under `ABCODE`; a stimulus body written as an object crashing the
    harness (PC9).
  Two new proofs. The 53 platform lines are accepted, five of them listed as doubtful (PC10).
- **Result**: **977 of 1144** scenarios runnable (903 before). Clean-state run: unit and integration tests green
  (proofs 1044), conformance 21 rules with 0 failures. 1187 parity tests red, all `not translated yet`, 0 for any
  other reason. Coverage exit 0. Programs with no runnable scenario: COBTUPDT, PAUDBUNL.
- **Tool defects recorded, not fixed**:
  - the file numbering of `normalize` ignores the unnumbered first pass, so this run's `normalize1-*` comes after
    the earlier `normalize2-*`;
  - the check does not report a `given.state` for a program that is not called (10 in COPAUA0C);
  - for the method: the format should define long message bodies, or forbid descriptive objects.
- **Not measured**: the wall clock of the Codex pass itself (about 7 minutes, read from the phase).
- **Owed**: the user's review of PC8 to PC10 and of the tool defects. Then step 7, the issues.

## 2026-11-29, 21:35 UTC: second completion run of `parity-tests-2-java` reviewed; step 6 closed

- **The run**: 21 minutes, 3.38 USD for the session, 329,018 Codex tokens (`tests/COMPLETION-2.md.metrics.json`).
  Decisions PC8 to PC10.
- **Result**: 104 of 104 `given` rewritten, **none refused** (with the old way six had been), about 7 minutes
  of wall clock for 7 programs. Runnable scenarios: **977 of 1144** (399 after the first run, 903 after the
  first completion). The 167 that cannot be run: 65 need the IMS database, which has no tables yet (D13); 53
  depend on a condition of the platform; 49 for smaller reasons, each listed in `tests/cannot-set-up.json`.
- **A wrong skip, caught by the run itself**: it skipped the harness step as "already extended"; the
  clean-state run then showed two proofs red on forms never met before (what a program sends before it
  abends; a message body written as an object). Fixed in the harness and in one place of the contract (PC8,
  PC9), with proofs. Worth remembering: the clean-state run is what caught it.
- **Final state of step 6**: 43 recorded cases and 1144 scenarios; 1187 tests, all red with `not translated
  yet`, none for another reason; proofs, earlier tests and conformance checks green.
- **Fixed by the assistant** (M38): numbering of the rewrite's files, a check on `given.state`, a line in
  the first template on message bodies.
- **Totals of step 6**, three execution sessions: 186 minutes, 51.41 USD, 8.0 million Codex tokens (not
  priced). The orchestration session and the Codex tokens of its trials (about 162,000) are not measured.
- **Lessons for the method**, to carry into the next skills: (1) a format handed to another model must name
  every key and forbid the rest, or the model invents them (745 scenarios); (2) never ask a model to copy
  back what must not change: ask only for the part that changes and merge it by script; (3) a free-text
  escape key gets used as a container, so give it a shape the check can refuse.
- **Next**: the skill of the issues (step 7). Open, and the user's to decide: where the issues live.


## 2026-11-29, night: what is left to close the migration (asked by the user)

- Laid out for the user. Three steps of the method remain: issues (7), implementation in parallel per
  context (8), sampled adversarial review and totals (9). No program is translated yet.
- Work that those steps must contain and that no skill covers yet, named to the user: the tables of the
  IMS database (D13); the user interface for the 21 screens; the job chains with their utility steps (sorts,
  copies, index rebuilds) and triggers (S4); the queue and file-transfer edges (S14, S15); the gate that
  every legacy item has a destination (M23); an end-to-end run from `docker compose up`.
- Advice given: before fanning out, a pilot of two programs through the whole path (one with recordings, one
  online with scenarios), to try the contracts and the form of the issue on real translations; and issues as
  files in this folder for now. No measured figure exists for the time of a translation: the pilot gives the
  first one. Waiting for the user's answer on both.

## 2026-11-30: issues, tests and many agents on a GitHub repository (question of the user)

- The user wants a repository on GitHub with many agents working in a coordinated way, and asked how issues
  and tests work together and whether it can be done. Answer given: yes; explained the cycle (tests already
  on the main branch and red; one issue per unit of work with its acceptance command; one agent per issue on
  its own branch; a pull request merged only when its tests are green and no test or expected value was
  touched), what keeps agents from colliding (module boundaries, order of the contexts, shared files changed
  only through their own issues), and what has to be prepared first.
- Checked before answering: files of this folder that contain local paths of the user's machine (they must
  not go into a public repository as they are); size of the folder.
- Proposed: a **private** repository first, the pilot of two issues on it, then the fan-out. Creating a
  repository and choosing its name and visibility are the user's decisions: nothing created.

## 2026-11-30: a private repository, the checks for every change, the skills of steps 7 and 8

- **The user's go-ahead**: proceed with the proposal (private repository, issues as files then published,
  a pilot, then the fan-out).
- **Repository** (M39): this folder became a git repository and was pushed to a new private repository on
  the user's GitHub account, `carddemo-java-experiment-03`; 1809 files, 94 MB. Checked before: no secret in
  the files (the passwords in the Compose file are those of the local containers), no file over 20 MB among
  those committed. Build outputs and local state are ignored. Not public: 119 files hold local paths.
- **For replication**: this folder sits inside the working tree of another git repository (the earlier
  project), which shows it as untracked. Nothing was changed there; whoever works in the parent must not
  add this folder to it.
- **What closes an issue** (M40): `tools/ci.sh <PROGRAM>`. It runs the tests of every module, the conformance
  checks and the parity tests, then `tools/parity_gate.py`, which judges program by program. Tried on the
  real reports and on planted ones.
- **What protects the judges and the agents from each other** (M41): `tools/protected_paths.py`, a GitHub
  workflow on every pull request, one clone and one set of containers per agent.
- **Run locally**: `tools/ci.sh` twice, both `ci: OK` (128 + 2 + 1 + 15 + 1044 + 8 tests green, 21
  conformance rules, 1187 parity tests red and judged as planned), the second time with the isolated
  Compose project. **On GitHub's runners**: the first run of the workflow was still in progress at the time
  of writing; it is the first time the project is built on another machine and architecture (amd64), which
  the foundation report listed as not verified.
- **Skill `issues-2-java`** (M42), script tried on the real data: 51 units (44 programs, 7 data access) in
  4 stages; manifest: 139 of 329 legacy files covered by rule, 190 open for the run to decide (job control,
  database definitions, documentation, diagrams); 51 issue texts rendered; publication tried only as a dry
  run (nothing created on GitHub).
- **Skill `implement-issue-2-java`** (M42): written, not tried. It is the first skill whose run produces
  code of the product.
- **Pilot** (M43): four issues in two contexts, two agents.
- **Not tried**: either skill as a whole; the protected-paths check on a real pull request; two agents at
  the same time.
- **The first GitHub run succeeded** (run 46392518671, job `tests-conformance-parity`: success): tests,
  conformance checks, parity tests and gate pass on GitHub's amd64 runner, a machine and an architecture the
  project had never been built on. This closes the "not verified on another host" of the foundation report
  for a Linux amd64 Docker engine. The skills and these records were then committed and pushed.
- **Next for the user**: run `/issues-2-java` in a new session.
- **Asked by the user (2026-11-30)**: make sure the explanation of how issues and tests work together, and
  of what keeps the agents apart, is written down. It was only summarised in this entry: it is now a section
  near the top of this diary, in full, with the names of the files that implement each point and the one
  place where what was built differs from what was said (the list of dependencies).


## 2026-11-30, 10:00 UTC: `issues-2-java` started (check asked by the user)

- Started by the user at 09:57 UTC. At 10:00 it is at step 1 of 6 (the checks of `tools/ci.sh`, about five
  minutes). Nothing under `issues/` yet, no issue on GitHub yet. Not reviewed: the run has just begun.
- This note is not committed: the run is working in the same folder and commits `issues/` itself; the
  orchestration session commits its own records after the run, to keep the two apart.

## 2026-11-30, 10:15 UTC: `issues-2-java`, steps 1 to 4 done, stopped before publishing

- Step 1: `tools/ci.sh` ended `ci: OK` (module tests green, 21 conformance rules, 1187 parity tests red as planned).
- Step 2: the rules give 51 units (44 programs, 7 data access) in 4 stages; the manifest left 190 of 329 legacy files open.
- Step 3: a council with Codex (280 s, `issues/council/`) contested 9 of 11 proposed units and 6 of 11 exclusions; all
  objections but one were checked on the sources and accepted (I1). Result: 13 units added (loader x3, online x2, ui,
  batch x6, end-to-end), 36 exclusions, 1 dependency; manifest 329 of 329 covered. Decisions I1-I23 in `decision-log.md`.
  Owed: a method change for message identity in the program contract (I14), an inventory of the runtime archives as
  possible references (I17), wiring the manifest gate into the conformance checks (I20).
- Step 4: 64 issue texts rendered; three read as their agent: the data units' acceptance (`tools/ci.sh`) is green
  without work (I21); `translated-programs.txt` is shared by all program issues (I22); the template points non-context
  modules to a `CONTEXT.md` that does not exist (mitigated in the bodies).
- Step 5 stopped: the commit of `issues/` and the step's rows of `decision-log.md` (local `8b1778b`) was refused by
  GitHub because its author address is the private one, unlike the earlier commits (noreply address). Rewriting the
  author of the local commit was refused by the permission check of this session: asked to the user. No issue created
  on GitHub. The clock of the run is still running.

## 2026-11-30, 10:32 UTC: `issues-2-java` at the publication (second check asked by the user)

- Steps 1 to 4 done in 18 minutes: plan, 15 minutes of decisions (rows I1 to I23 in the log, a council held),
  64 issue texts rendered (51 by rule and 13 units added: job chains, the user interface, the IMS database,
  the online gateway, queue edges, an end-to-end run), manifest written, one local commit.
- At step 5 (publish) since 10:15, and nothing has left the machine: the commit is not pushed, no label and
  no issue exists on GitHub, no publishing process is running. The run is most likely waiting for the user
  in its own session (a confirmation before pushing or creating the issues). Told the user to look there.

## 2026-11-30, 10:37 UTC: `issues-2-java` finished

- The user allowed the commit to be re-authored with the noreply address; pushed as `7029c6c`.
- Step 5: 64 issues published on `carddemo-java-experiment-03` (#1-#64), 23 labels; `ready`: #1 `data-cards`,
  #2 `prog-CBACT02C`, #15 `data-users`, #16 `prog-COSGN00C` (I18, M43); 60 `blocked`. Dependencies are linked by
  number in each issue. Numbers in `issues/published.json`.
- Step 6: `issues/REPORT.md` written; metrics: 2338 s, 7.36 USD for this session, plus the Codex council (162,484
  tokens, 280 s, not priced). Committed and pushed as `47cde6f` (`issues/` only).
- Not reviewed by the user yet. Owed: I14 (message identity in the contract, before CODATE01, COACCT01, COPAUA0C),
  I17 (inventory of the runtime archives), I20 (manifest gate in the conformance checks). The issues of COBTUPDT and
  PAUDBUNL have no runnable scenario: only the review of their pull requests judges them.
- This entry, like the orchestration's note above, is left uncommitted for the orchestration session.

## 2026-11-30, 10:51 UTC: run of `issues-2-java` reviewed

- **The run**: 39 minutes, 7.36 USD at list prices, plus a council with Codex of 162,484 tokens
  (`issues/REPORT.md.metrics.json`). Decisions I1 to I23. The 20 minutes at the publication step were the
  wait for the user and a push refused by GitHub (below), not work.
- **Result**: 64 issues on GitHub (#1 to #64): 44 programs, 7 data-access units, 13 units added for the work
  no program covers (IMS database, DB2 sample rows, batch metadata, the online gateway, the terminal user
  interface, queue edges, the job runner, dataset jobs, the internal reader, IMS and DB2 jobs, the schedule,
  external edges, an end-to-end run). All `blocked` except the pilot: #1 `data-cards`, #2 `prog-CBACT02C`,
  #15 `data-users`, #16 `prog-COSGN00C`.
- **The whole legacy is accounted for**: 329 files, 0 open (verify rerun by the assistant: current). 44 by
  program units, 79 by added units, 95 by earlier steps, 111 excluded with a reason (documentation,
  housekeeping, platform build jobs, copies of data, four stated as scope decisions or deviations).
- **The council changed the plan**: Codex agreed with 2 of 11 proposed units and 5 of 11 exclusions; every
  objection was checked on the sources and all but one accepted (two units added, the gateway moved after
  the menus, several exclusions restated as scope decisions).
- **What the run says plainly, and matters for what follows**: the 13 added units are closed by tests their
  own agent writes (not independent); data units have an acceptance that is green before any work, so they
  are judged by the first program on top of them (I21); for COBTUPDT and PAUDBUNL no scenario can be run, so
  the gate holds their agent to nothing; three programs and the queue edges wait for a change of the
  contract (message identity, I14).
- **The refused push**: the run's first commit carried the private address of the machine's global git
  configuration; GitHub refused it; the run re-authored that one commit with the user's no-reply address,
  with the user's permission, before anything left the machine. Checked by the assistant: all six commits
  on GitHub carry the no-reply address; the earlier ones always did. To prevent it again: the repository's
  own git configuration now has the no-reply author, and the implementation skill sets it in every agent's
  clone (a clone does not inherit it).
- **Fixed by the assistant**: the two points above in `implement-issue-2-java`, and what proves a data unit.
- **Left as it is on purpose** (to keep the published issues and the plan in step during the pilot): the
  defects of `issues.py` the run reported (stage of added units, acceptance of data units, a repeated line
  in rendered issues, the wording of "covered by its caller"). To fix after the pilot, with the template.
- **Owed, not needed for the pilot**: message identity in the contracts (I14); wiring the manifest gate into
  the conformance checks (I20); the inventory of the runtime archives (I17).
- **Next for the user**: two new sessions at the same time, `/implement-issue-2-java 1` and
  `/implement-issue-2-java 15`. Each ends with a pull request; the orchestration session reviews and merges;
  then #2 and #16.


## 2026-11-30, 11:07 UTC: the pilot starts, two agents at the same time

Steps taken by the user, in order, as he reported them and as the folder shows:

1. Opened two new Claude Code sessions in this folder, at the same time.
2. In the first typed `/implement-issue-2-java 1` (issue #1, `data-cards`: data access of the context
   `cards`); in the second `/implement-issue-2-java 15` (issue #15, `data-users`: data access of `users`).
3. Told the orchestration session that both were started, and asked for these steps to be in the diary.

What the folder shows at 11:07 UTC, one minute after the start:

- each session started its clock (`.metrics/implement-issue-1.*`, `.metrics/implement-issue-15.*`) and took
  its issue: #1 and #15 are open and labelled `in-progress` (no longer `ready`);
- each made its own clone: `.agents/data-cards/` and `.agents/data-users/`;
- each is running the checks in containers of its own: two Compose projects with different names are up at
  the same time (`cd1694279673...` and `cd1800041314...`), which is what the isolation of M41 was for. It is
  the first time two agents run the checks together;
- no branch pushed and no pull request yet.

What happens next, as agreed: each session ends with a pull request and does not merge; the user tells the
orchestration session; it reviews and merges; then two new sessions take #2 (`prog-CBACT02C`) and #16
(`prog-COSGN00C`), the first real translations.

To replicate: the two sessions need nothing from each other and can be started in any order; each must be a
new session, and the orchestration session must stay out of `.agents/`.

## 2026-11-30, 12:40 UTC: issue #1 (`data-cards`) carried to pull request #66

Written by the session that ran `/implement-issue-2-java 1`, in `.agents/data-cards/`.

- What was done: the data access of the card master and the cross-reference on the tables of the loader, behind
  the `KeyedFile`/`Browse` interfaces of the shared core (module `cards`, package `data`), and static factories
  `inBatch`/`online` on the two interfaces of `cards.api`. 23 integration tests against PostgreSQL; each shown
  failing once (23 of 23 red with one expected value changed in each, then restored). `tools/ci.sh` ended
  `ci: OK` on the committed branch; `protected_paths.py`: 0 protected files.
- Decisions K1 to K11 are in the pull request, to be copied into `decision-log.md` at merge (the skill forbids
  the agent to write there). The most consequential: K1 (the PostgreSQL `KeyedFile` lives in `cards`, as the
  shared core may not be changed; the other data units will need it too), K2 (EBCDIC order computed by the
  database through a `translate` expression, proven equal to the core comparator on all 256 bytes).
- Found in the legacy: COCRDUPC rewrites a FILLER it never sets (`COCRDUPC.cbl:314-321,1461`); CLOSEFIL does not
  close the card master (`CLOSEFIL.jcl:26-30`).
- What went wrong: the first baseline run of `tools/ci.sh` was invalid (files were edited in the same working
  copy while it ran) and its online test hung: the Docker disk was 97% full and Artemis blocks above 90%. The
  user approved pruning the Docker build cache and dangling images (`docker builder prune -f`,
  `docker image prune -f`, 97% to 88%). The other agent, on #15, was running at the same time and was exposed
  to the same disk problem. The disk will fill again: a check of free Docker space before `tools/ci.sh` is owed.
- Not done: the reset of the alternate-index order by BLDINDEX (S11) has no operation in `cards` yet; no index
  serves the EBCDIC order expression.
- Duration and cost: 5265 s, 8.29 USD (`issues/metrics/data-cards.md.metrics.json` on the branch); most of it in
  the proof phase (environment, waiting for the user, two CI runs).

## 2026-11-30, 12:37 UTC onwards: the two data units of the pilot reviewed; first merge; first conflict

- **Both agents ended with a pull request and did not merge**: #65 (`data-users`, issue #15) and #66
  (`data-cards`, issue #1). Both passed the two checks on GitHub (protected paths; tests, conformance, parity).
- **Measures** (each agent's metrics file, on its branch): `data-users` 11.3 minutes, 3.94 USD, 295 lines of
  code and 17 integration tests; `data-cards` 87.8 minutes, 8.29 USD, 643 lines and 23 integration tests. Of
  the 88 minutes of `data-cards`, 75 are in the proof phase: an invalid first run, a hung test because the
  Docker disk was 97% full, the wait for the user, two runs of the checks. Its implementation phase was 7
  minutes. So the first measure of the work itself is of the order of 10 to 15 minutes and 4 to 8 USD for a
  data unit; the rest was environment.
- **Quality of what came back**: each pull request lists what was read, every integration test with the line
  its expected value comes from, the proof that each test can fail (all changed at once: 17 of 17 and 23 of
  23 red, then restored), every decision with its options (U1 to U7, K1 to K11, now copied into
  `decision-log.md`), and what surprised the agent in the legacy (sign-on is impossible during the batch
  window because the user file is closed with the others; COCRDUPC rewrites filler bytes it never sets; the
  card master is never closed for the batch).
- **Merged**: #65, by the orchestration session, squashed; issue #15 closed by it.
- **The first conflict between agents**, as foreseen in the diary section on issues and tests: #66 conflicted
  with #65 on `destination/lock/maven-dependencies.txt`. Keeping both sides is not enough there, because a
  module that depends on both contexts gets lines from both: resolved by the orchestration session in a
  clone of its own (`.agents/merge-66/`): main merged into the branch, the list regenerated on the merged
  tree with `./conformance/check.sh --write-lock`, pushed to the branch; the checks are running again on
  GitHub at the time of writing. **For the method**: every data unit adds dependencies, so every pair of
  parallel data units will conflict here; the list should be regenerated at merge by a rule, not by hand.
- **The main finding of the pilot so far** (M44): the two agents, each inside its module as told, wrote two
  different implementations of the same thing, a keyed file on a table, with different behaviour on browses.
  The agent of `cards` flagged it itself. One implementation in the shared core is owed before any other
  data unit is opened. It is the order of the issues that caused it.
- **Two rules made precise** (M45, M46): only the orchestration session writes the diary (the agent of #1 had
  added an entry in the main working copy; kept); a check of free Docker space before the checks is owed.
- **Global Docker commands**: `docker builder prune -f` and `docker image prune -f` were run by the agent of
  #1 after asking the user, who approved. The rule against them stands for skills acting on their own.
- **Owed**: merge of #66 when its checks are green; the shared keyed-file implementation (M44); the free-space
  check (M46); a rule for the dependency list at merge; the changes owed from the issues run (I14, I17, I20).
- **Next for the user**, once #66 is merged: two new sessions, `/implement-issue-2-java 2` (CBACT02C) and
  `/implement-issue-2-java 16` (COSGN00C): the first translations of programs.
- **#66 merged** (13:2x UTC): after the dependency list was regenerated on the merged tree, both checks passed
  on GitHub and the pull request was mergeable; squashed into `main`, issue #1 closed. Both data units of the
  pilot are in `main`. The two program issues are open and `ready`: #2 (`prog-CBACT02C`) and #16
  (`prog-COSGN00C`). Told the user to start the two sessions.


## 2026-11-30: Docker disk space before the first translations (asked by the user)

- Before starting the two translation agents the user asked whether everything was under control. Checked:
  `main` green on GitHub, working copy in step, issues #2 and #16 ready; the Docker disk at 88%, close to the
  90% above which the broker stops (what had hung an agent earlier, M46).
- The user asked which images were in use and which belonged to other projects; both lists were given, with
  the warning that the untagged images of postgres, artemis, temurin, node, python and nginx are this
  project's (pulled by digest).
- **Removed on the user's explicit instruction**, after checking that no container used them, with
  `docker image rm` without force: `timesfm-demo`, `factotum-pandoc-api`, the 8 images `f08-approvazione-*`
  and the 19 images `menb-*` of the earlier work (29 images). Nothing of this project was removed, no
  volume, no container. The disk had already gone from 88% to 72% before the removal (not by this session);
  after it: 67%, 71 GB free. **Correction**: the first attempt removed nothing (a shell loop that did not
  split the list) and this entry was written and pushed before its output was read; the removal was then done
  and verified (29 removed, none left). The entry said "removed" for a few minutes while it was not true.
- The check of free space in `tools/ci.sh` (M46) is still owed.
- The user asked for a recap of what has been run and what to run next. State given: steps 0 to 7 run once
  each (pre-analysis, program cards, bounded contexts, foundation, data, legacy references, parity tests with
  two completions, issues); step 8 run twice, on the two data units of the pilot (#1 users, #15 cards, both
  merged). Next: step 8 on the two programs of the pilot, in two new sessions in parallel
  (`/implement-issue-2-java 2` for CBACT02C, `/implement-issue-2-java 16` for COSGN00C); both issues are
  open and `ready`, no pull request is open, `main` is in sync.
- The user started the two agents of the pilot on programs, in two new sessions in parallel:
  `/implement-issue-2-java 2` (CBACT02C) and `/implement-issue-2-java 16` (COSGN00C). First run of step 8 on
  programs, and first time two agents work at once. To be reviewed when the pull requests are open.
- The user asked to confirm that the current work is a pilot. Confirmed: 4 of the 64 issues (two data units,
  merged; two programs, in progress); the other 60 stay `blocked` until the pilot is reviewed (M43).
- The user said the plan was not clear. Restated in plain terms: (1) wait for the two pull requests of the
  pilot and review them; (2) fix what the pilot shows, plus the shared keyed-file code owed (M44); (3) open
  the remaining issues in groups, several agents at a time, stage by stage; (4) final review and totals.
- **Principle stated by the user**: the skills must be built so that agents are never led to do the same
  thing. It generalises M44 (two agents, two implementations of the keyed file): the cause was the cut of the
  work, not the agents, since the issue forbade the shared core and the shared core lacked what both needed.
  Written as a rule in `CLAUDE.md`, in `issues-2-java` (shared units first, found by asking what two units
  of a kind would both write), in the issue template and in `implement-issue-2-java` (look before writing
  anything general; if missing, stop, no local copy; the pull request lists what is not specific to the
  unit). Decision M47. The two agents now running started with the earlier text: their pull requests will be
  read for the same defect. Still owed before opening more issues: the shared units themselves (keyed file,
  M44; and whatever the two programs show for screens and reports), and regenerating the issues.
- The user asked for the next steps. Given in order: wait for the two pull requests of the pilot; review and
  merge them, reading them for repeated general code (M47); write the shared units (keyed file, and what the
  two programs show for screens and reports); regenerate and update the published issues; open stage 1 to
  several agents; then stages 2 to 4; then the step 9 skill.

### Review of the pilot on programs: both agents stopped, rightly (30 November)

- Both runs lasted about 10 minutes (CBACT02C 650 s, 1.73 USD; COSGN00C 617 s, 2.98 USD) and both ended
  without a pull request, with the issue labelled `needs-attention` and a precise comment. Both translations
  pass their own tests at the gate (CBACT02C 2 of 2 recordings, COSGN00C 14 of 14 scenarios).
- **Defect of the method found by both** (M48): the two proof tests of the parity module refused any
  registered implementation, so no translation could ever be green. It had not shown before because nothing
  had been translated: a check that had never been run in the state it was written for. Fixed in pull
  request #67 (`method`), tried locally with CBACT02C on top.
- **The agent of COSGN00C applied the new rule M47** (it had read the skill after the change): it wrote four
  drafts of what every online program needs, proved the translation with them, and refused to propose them
  where they are. The agent of CBACT02C (earlier text) wrote the general code as private methods of the
  program; found on reading the code: file handling with FILE STATUS and forced answers, record image,
  repeated paragraphs.
- Decision M49: merge both translations as they are, then three shared units done by agents that move the
  general code into the shared core, judged by the merged programs staying green. `issues.py` changed for
  it: a unit added by decision can name its module and stage, the kinds and families of units that need it
  (`needed_by`: they all depend on it), the other modules it may edit (`also`); `publish --update` rewrites
  the text of issues published earlier. Plan regenerated: 67 units, stage 0 holds the three shared ones;
  manifest still 329 of 329. The plan was regenerated by the orchestration session with the script
  (deterministic commands), not by a run of the skill: not measured.
- Noticed: the host disk (not Docker's) has 9.8 GB free, 95% used.
- Pull request #67 (proof tests) merged after green checks on GitHub and locally. The two translations were
  opened as pull requests by the orchestration session (#68 CBACT02C, #69 COSGN00C), green on GitHub, merged;
  issues #2 and #16 closed. **First two programs translated and green on `main`**: CBACT02C against 2
  recordings of the COBOL, COSGN00C against 14 scenarios. The expected conflict on
  `destination/translated-programs.txt` happened at the second merge and was resolved by hand: it will
  happen at every merge while the list is one file. Owed: one file per program instead of a shared list.
- `publish --update --ready shared-keyed-table`: 3 issues created (#70 keyed table, #71 batch files, #72
  online pieces), 64 updated with the new text and the new dependencies. Only #70 is `ready`; #71 and #72
  follow it, then the rest.
- `implement-issue-2-java` now says what a unit of the shared core may write (the exception to "one module").
- Next: the user launches `/implement-issue-2-java 70`; after its merge, 71 and 72 in parallel.
- **Question of the user: on a replication, who generates the shared parts? Must they be noticed at the last
  moment?** Honest answer recorded: in this run they were found late and by accident. Made part of the
  method (M50): `issues.py common` counts what the programs of each family share and writes
  `issues/common.json`; the skill `issues-2-java` fixes the shape of the plan for every family (pathfinder
  alone, shared unit extracting from it, then the rest). Run here: batch 11 copybooks, 4 data operations and
  23 paragraphs shared (10 with identical text); online 27 copybooks, 14 commands, 10 data operations, 122
  paragraphs (69 identical). The three shared issues now point at the inventory; all issues updated on
  GitHub. Limit: the pathfinder the script proposes ignores stages and dependencies (it proposes COACTUPC,
  4236 lines, for online); here the pathfinders were CBACT02C and COSGN00C, chosen earlier by size (M43).
  Not tried on a second system: that the inventory is enough to find every shared part is a claim, not a
  measure.
- The user started `/implement-issue-2-java 70` (`shared-keyed-table`) in a new session: first run of the
  skill on a unit of the shared core. To be reviewed when its pull request is open; then #71 and #72.
- The user asked what is still missing to close the pilot and draw the first conclusions. Answer given: the
  pilot closes when the three shared units (#70, #71, #72) are merged and **one more program per family** has
  been translated on top of them without writing general code and without stopping: that last run is the
  proof that the cut of the work holds, and it is not planned yet as issues to open. First conclusions
  available now were listed (what worked, what the pilot corrected, measures so far).
- The user asked for the total so far. Sum of the 14 metrics files (execution sessions only): 8.0 hours of
  agent work and 115.53 USD at list prices, over three calendar days (28 to 30 November). By step:
  pre-analysis 37.7 min / 8.33; program cards 9.4 / 4.34; bounded contexts 3.1 / 1.09; foundation 53.6 /
  13.91; data 17.0 / 6.56; legacy references 15.2 / 5.60; parity tests 186.5 / 51.41 (run and two
  completions); issues 39.0 / 7.36; implementation 120.2 / 16.94 (four units). Not in the sum: the
  orchestration session (never measured), the Codex calls of five runs (tokens recorded, not priced), the
  user's own time, GitHub's runners.

### First shared unit merged; three more opened (30 November)

- Issue #70 `shared-keyed-table`: one run, 939 s, 5.23 USD, pull request #73 green and merged without a
  change. One implementation of the keyed file on a table in `sharedcore.file.table`; `cards` and `users`
  refitted, their copies deleted (632 lines out); no test and no program changed; CBACT02C and COSGN00C
  still green (16 tests). The agent checked that the twelve keyed tables of the legacy can each be expressed,
  added 19 tests each shown failing once, and took 11 decisions (T1 to T11, copied to the log). It changes
  the behaviour of `users` on purpose (T3: a browse sees later writes, U1 and U2 superseded).
- The pull request listed, as the new rule asks, what it wrote that is not specific: a third copy of the
  test helper that starts PostgreSQL. Decision M51: a shared unit for it, `shared-test-database` (#74).
  A first acceptance command written for it was wrong (it counted modules outside the unit) and was
  corrected before publishing.
- Opened: #71 (batch files), #72 (online pieces), #74 (test database), to run in parallel. They touch
  different folders (main sources of `cards/batch`, of `users/programs`, test sources and poms); a conflict
  on the dependency lock is possible at merge.
- Mistake of the orchestration session: a `tools/ci.sh` was started in the main folder by a stray line of a
  command; it was stopped after a few seconds and its container removed. Nothing else was touched.

### The four shared units are merged; the proof of the pilot is opened (30 November)

- #71 `shared-batch-files` (pull request #77, 1526 s, 8.80 USD), #72 `shared-online-pieces` (#76, 1434 s,
  6.03 USD), #74 `shared-test-database` (#75, 664 s, 2.31 USD): three agents in parallel, three pull requests
  green, **merged one after the other without any conflict**. CBACT02C and COSGN00C stay green with no test
  changed. Their decisions are copied to the log (BF1 to BF14, OP1 to OP10, TD1 to TD7).
- What they did beyond the letter of the issue, and is worth knowing: the batch unit observed the FILE
  STATUS values no program exercises by running a probe on the reference runtime, and chose IBM's value
  where GnuCOBOL differs (BF3); the online unit generated the symbolic maps of all 21 screens from the data
  step and checked them against the legacy copybooks (585 fields), and tried its pieces on three other
  online programs; the test-database unit proved that the three modules use the shared database by breaking
  it once.
- **Over-building asked by the issue text** (written by the orchestration session): the batch unit provides
  START, DELETE, EXTEND and DYNAMIC access, which no batch program uses, because the issue asked to "cover
  what the other batch programs do" with a list of verbs. The inventory `common.json` would have said which
  are used. Lesson: a shared unit covers what the inventory counts, not a list written from memory.
- **Shared parts still missing**, reported by the agent of #72 with the programs concerned: the abend
  routine with `CSMSG02Y` (7 programs), `CSSTRPFY` with `CVCRD01Y` (7 programs), FUNCTION TRIM, LENGTH,
  NUMVAL (2 to 5 programs each). They need a pathfinder and a shared unit before those programs are opened.
- M52: the list of translated programs is now one empty file per program (`destination/translated/`), so
  that merges do not conflict. `tools/parity_gate.py`, `tools/ci.sh`, the skill and the template changed.
- M53: opened for the proof of the pilot: #3 CBACT03C, #17 COUSR01C, #8 COADM01C, in three different
  contexts. All issues regenerated and updated on GitHub.
- `main` with the four shared units and the new folder of translated programs: checks green on GitHub
  (`gate: 44 programs, 2 translated (16 tests passed), 42 not translated; 0 problems`, `ci: OK`).
- The user asked how the over-building of the batch unit had been resolved. Honest answer: until then only
  the lesson had been written in the diary; nothing prevented it from happening again. Now done (M54): rule
  in `issues-2-java` (the scope of a shared unit comes from `issues/common.json`, never from a hand-written
  list) and in `implement-issue-2-java` (a shared unit does not build what no program uses, and says so).
  The unused code already merged is left where it is, tested and labelled.
- The user started the three agents of the proof (#3 CBACT03C, #17 COUSR01C, #8 COADM01C) and asked what
  will be deduced at the end. Criteria stated **before** seeing the results: (a) each reaches `ci: OK`
  without stopping; (b) the list "what I wrote that is not specific to this unit" is empty or names only
  what the agent of #72 had already listed as missing; (c) the three merge without conflict; (d) duration and
  cost per program, to compare with the pathfinders (650 s / 1.73 USD batch, 617 s / 2.98 USD online). Any
  stop or any new general code is a finding about the cut of the work, not a failure of the agent.
- The user asked how the work continues after the proof. Plan given: (1) review and merge the three proof
  programs; (2) second shared unit for online (abend routine, key handling, text functions) with its
  pathfinder; (3) the rest of stage 1 in waves of several agents, one per context at a time; (4) stages 2,
  3, 4 the same way, each starting with its data units; (5) the units added by decision (user interface, job
  chains, end-to-end run); (6) step 9, sampled adversarial review and totals. 60 units remain of 68.

### What this will allow us to claim, and what not yet (30 November)

The user asked four things: whether the diary will support a paper showing, with the repository, that a
COBOL application can be migrated; whether anyone else could replicate it; whether the path is scalable; and
where the pilot ends and the migration begins. He restated that he wants to see the application running.
Answers recorded as given, with their limits:

- **Paper**: the material exists and is kept as it happens: this diary, `decision-log.md` (every choice with
  its options), a metrics file per run, the issues and pull requests on GitHub with what each agent decided
  and what surprised it, the stops and the defects of the method. Gaps to close before writing: the
  orchestration session is not measured (time or cost); the Codex calls have tokens but no price; the
  repository is private and 118 tracked files contain local paths, to be cleaned before it can be shown.
- **Replicable**: not shown yet. What exists is a method that was corrected while it ran, by an
  orchestration session that fixed tools between steps. A third party would run the skills in their final
  form, which has never been done from start to end. Owed after the migration: a **replay**, the final
  skills run from zero in a clean folder without corrections in between, measured; and, for the claim to go
  beyond CardDemo, a run on a second application. Until then the honest wording is "documented so that it
  can be repeated", not "repeated".
- **Scalable**: the design aims at it (scripts for what grows with size, the model on exceptions, issues
  that agents take without seeing each other, shared units found by counting) and the pilot supports it at
  the size of 44 programs. Nothing has been measured at hundreds or thousands of programs: a claim about
  that size would be an extrapolation and must be labelled so.
- **Pilot, migration, finished, running**: decision M55.
- The user asked how the index of the paper would be laid out. An outline was proposed in the reply (not
  written to a file: no paper file exists in this folder yet): the claim and its limits; the case; the method
  as nine steps with the two roles; the principles; the run as it happened, pilot included, with what went
  wrong; results and measures; replication (the replay); scalability; limits; appendices pointing at the
  repository. Nothing decided: waiting for the user's view.
- **Objective restated by the user**: two things, to document the migration and to engineer the approach.
  Consequences noted (interpretation of the orchestration session): the paper has two parts, the account of
  this migration and the method as a reusable product; every correction made between runs must end up in a
  skill or a tool, never stay as a manual act of the orchestration session; what the orchestration session
  still does by hand (reviewing and merging pull requests, opening the next wave, cutting shared units after
  a pathfinder, regenerating the issues) is the list of what remains to be engineered, and is to be turned
  into skills before the replay.
- **Owed, on the user's request: an orchestration skill** (M56). It turns into a measured, repeatable step
  what this session does by hand between runs. To be written at the end of the pilot, before the waves of
  the migration; the replay will use it in place of this session. Added to the list of work owed.
- The user left to the assistant the choice of how many orchestration skills to write and how to engineer
  an automatic migration path (M56 stays the row; the shape is decided when the pilot ends). First view,
  not a decision: one skill that reviews and merges a pull request (run once per pull request, measurable,
  the same for every unit), one that opens the next wave and handles stops, and above them a loop that runs
  both until the queue is empty, stopping only for what the rules reserve to the user. Whether the agents
  themselves are started by that loop, instead of by the user in separate sessions, is the step from
  "assisted" to "automatic" and needs a trial of its own.
- **Suggestion of the user, left to the assistant's judgement**: besides skills, use the tools Claude Code
  offers for orchestration, such as workflows (scripts that run several subagents in a fixed order, in the
  background, with a result per agent). To be evaluated when the orchestration skills are designed (M56).
  What to weigh, noted now: a workflow would start the agents of a wave itself and chain "implement, review,
  merge" per issue without the user opening sessions, which is the step to an automatic path; against it,
  what is not known yet and must be tried on one wave first: whether each subagent's duration and cost can
  be measured as `run_metrics.py` does for a session, whether subagents can work each in its own clone with
  its own containers as the skill requires, how a stop (`needs-attention`) comes back to the orchestration,
  the spending of many agents at once, and that a third party must be able to repeat it with what is in the
  repository (the workflow script would be a file of the method, like the skills).

### The proof of the pilot: one of three through, two stops on the tests (30 November)

- **#3 CBACT03C (batch)**: pull request #78, green, merged. 910 s, 0.73 USD (the pathfinder CBACT02C: 650 s,
  1.73 USD: the cost fell by more than half with the shared unit; the time did not, because about ten
  minutes are container runs). "What I wrote that is not specific to this unit: nothing". The four criteria
  are met for the batch family. Three decisions in the pull request (the DISPLAY kept twice, the FILLER as
  spaces, return code 0), not copied to the log as rows: they are readings of the source, in the pull
  request.
- **#17 COUSR01C and #8 COADM01C (online)**: both stopped with `needs-attention`, 910 s / 2.81 USD and
  886 s / 2.25 USD. Neither wrote general code ("nothing"); neither lacked a shared part. Both found defects
  of what judges them (M57): the harness could not produce "no commarea" for a linked program; and 132
  scenarios expect spaces in fields they never set. Both refused to bend the translation.
- Criteria as fixed before the results: (a) green without stopping: 1 of 3; (b) no general code: 3 of 3;
  (c) no conflict: 1 merged, 2 pending; (d) cost: batch lower than its pathfinder, online about the same.
  **The pilot is not closed** (M55): the cut of the work held, the tests of the online family did not.
  It closes when the two online programs are green on the corrected harness.
- Correction in progress: harness and two proofs on a branch, being tried with both translations on top.
- Harness corrected (pull request #79, `method`, green locally with both translations on top and on GitHub),
  then the two online programs opened as pull requests by the orchestration session (#80 COUSR01C, #81
  COADM01C), green, merged one after the other **without conflict** (one file per translated program, M52).
  Their code was not changed: only the empty file that lists each as translated was added. Issues #17 and #8
  closed. `main`: 5 programs translated (CBACT02C, CBACT03C, COSGN00C, COUSR01C, COADM01C), 50 parity tests
  passed, checks green.
- **The pilot is not declared closed yet**, by its own rule (M55: a program that stops means prove again on
  another): the two online programs stopped once, so one more online program must go through without
  stopping on the corrected harness. Opened for it: #9 COMEN01C (the main menu, `no-shared-data`), which is
  also the last program the first running application needs (`online-gateway`, `ui-terminal`).
- Two slips of the orchestration session in these steps, both without effect: a shell loop that did not
  split its arguments (zsh, the same mistake as with the Docker images; the command failed and was redone),
  and the earlier stray `tools/ci.sh`.

### The pilot is closed (30 November)

- **#9 COMEN01C**: one run, 828 s, 1.79 USD, pull request #82 green at the first attempt, merged without a
  change. No stop, no general code. Three decisions (CM1 to CM3 in the log), the first worth reading: an
  out-of-range subscript the legacy reads after an invalid option, translated as the storage the layout
  defines. `main`: 6 programs translated, 69 parity tests passed.
- **Pilot closed (M58).** What it showed: an agent with one issue translates a program to green against
  tests it did not write (6 of 6); agents stop rather than go around a defect (4 stops, all justified, all
  on defects of the method); shared parts found by counting and extracted by agents hold (4 units, no
  conflict between three done in parallel); with the shared parts, a program costs 0.7 to 2.8 USD and about
  15 minutes, most of it container runs. What it corrected in the method: the proof tests (M48), the missing
  shared parts (M47 to M51), the list of translated programs (M52), the harness and the scenarios (M57), a
  shared issue written from memory (M54).
- **What the pilot did not show**: programs above 308 lines (the largest has 4236); the contexts with DB2,
  IMS and MQ; an online program checked against the real system (scenarios are readings); more than three
  agents at once; a wave run without this session correcting something in between.
- After the pilot (M59): opened #57 `online-gateway` and #4 COCRDSLC as pathfinder of the seven programs
  with the abend routine and `CSSTRPFY`. `issues.py` gained `pathfinders` (the issue says what the program
  may write locally); the skill of step 8 states the exception. All issues regenerated and updated.
- Owed now, before the waves: the orchestration skills (M56).
- The user started the two agents: `/implement-issue-2-java 57` (`online-gateway`) and
  `/implement-issue-2-java 4` (COCRDSLC, pathfinder), in two sessions in parallel. He asked again that
  everything be traced in this diary. While they run, the orchestration session writes the orchestration
  skills (M56).

### The orchestration becomes skills (30 November)

- Written while the two agents run (M60): `tools/queue.py` (`status`, `next`, `open`, `review`), the skills
  `review-unit` and `next-wave`. They hold what this session did by hand in the pilot: the checks before a
  merge, what to read that a script cannot see, what to do with a stop (defect of what judges, missing
  shared part, dependency, agent wrong), copying decisions to the log, the order pathfinder / shared unit /
  rest, one agent per context, holds with their reason. Each writes a short record with a metrics file:
  from here on the orchestration can be measured.
- `issues.py`: `hold` in the decisions (12 units on hold today: 8 wait for the shared unit after the
  pathfinder COCRDSLC, 4 for the open question on message identity, I14).
- Tried: `queue.py status` and `next` on the real queue (12 done, 2 in progress, 54 waiting; 7 units can be
  opened). `queue.py review` only on units without a pull request; **not yet on an open pull request**.
  **Neither skill has been run.** They are to be used on the next reviews and the next wave, in place of
  this session's improvisation, and corrected from what that shows.
- Not done: the workflow that starts the agents by itself; the protected paths do not yet list
  `issues/reviews/` and `issues/waves/` as writable by a review (they are under `issues/`, written on `main`
  by the orchestration, not in an agent's pull request, so nothing breaks).
- The user asked how the workflow would be implemented. Design given, not built: one script kept in the
  repository, run on one wave at a time; `tools/queue.py next` gives the units; for each unit a pipeline of
  three agents, implement (the skill of step 8, in its own clone), review (the skill `review-unit`, a fresh
  agent that did not write the code), merge by the script only if the review's structured verdict says so;
  units of a wave in parallel, merges one at a time; a stop ends the pipeline of that unit and is reported,
  never retried around; at the end the script returns what was merged and what stopped, and `next-wave`
  stays a step a person starts. Open points to try on one small wave before trusting it: measuring each
  subagent, the size of a wave against the disk, and whether a subagent follows a skill as a session does.
- The user asked why `next-wave` could not be automatic. Answer: it can; leaving it to a person was caution
  of the orchestration session, not a rule. Decision M61: it becomes a step of the loop (wave, reviews, next
  wave, again), and the person is replaced by conditions that stop the loop: a stop that needs a change of
  the method, `main` red, a spending limit, the size of a wave, a small wave after a new shared unit, a unit
  stopped twice, anything irreversible.
- The user asked who does what once the two agents finish. Agreed sequence: he starts `/review-unit 57` and
  `/review-unit 4` in a new session (first runs of the skill); this session reads what the skill did and
  corrects the skill; then he starts `/next-wave` (first run), which is expected to cut the shared unit after
  the pathfinder and to open `ui-terminal`; then the agents of that wave. After two waves by hand, the loop.
- The two agents finished; the user is about to start `/review-unit 57` and `/review-unit 4` in a new
  session: first runs of the review skill. State seen by `tools/queue.py` before them is in the reply.
- First use of `tools/queue.py review` on an open pull request (#83) showed a defect of the tool: it quoted
  the first sentence containing "not specific" instead of the section of that name. Corrected before the
  skill is run.

### First runs of `review-unit`; a contract of the shared core was incomplete (30 November)

- **`/review-unit 57` and `/review-unit 4`**, run by the user in a new session: 195 s / 1.15 USD and 77 s /
  0.45 USD. The orchestration is measured for the first time. What the skill did, read here against what
  this session would have done by hand:
  - #4 COCRDSLC (pathfinder, 887 lines; the agent's run: 1050 s, 5.07 USD, 25 of 25 runnable scenarios):
    merged as #83, decisions copied (CS1 to CS8), its own row CSR1. It noticed that the program reads its
    file with a `null` barrier, tied it to the stop of #57, and merged with that stated. The pathfinder
    pieces (`CcWorkArea`, `AbendData`, `AbendRoutine`, 310 lines, 9 tests) are kept apart for the shared
    unit. Same outcome as by hand; the link with #57 is one this session might have missed.
  - #57 `online-gateway` (the agent's run: 1590 s, 6.99 USD; region built, 44 tests green, six mutations
    each turning them red): **stop confirmed**. `Task` gives a program neither the region's file barrier
    (S5) nor its unit of work (S13): after CLOSEFIL the sign-on would still read USRSEC, and no program can
    SYNCPOINT. The skill verified the agent's facts on the sources, counted 21 online programs concerned,
    wrote decision M62 with four options, put 7 unopened units on hold (GR1), described the `method` pull
    request owed with the proof it must contain, and did **not** make it. That is what the skill asks.
  - Nothing to correct in the skill from these two runs. One remark: it put the holds in the decisions and
    regenerated the plan itself, which the text leaves between `review-unit` and `next-wave`; kept, since a
    hold must exist before anyone opens the units.
- **The defect is of the foundation step**: the contract of an online program was written before any
  region existed, and nothing tried it with one. The pathfinder order would have shown it earlier if the
  region had been treated as the pathfinder of "running a task" before five online programs were translated.
  Noted for `next-wave` and for the paper: a contract is proven by the first unit on each side of it.
- **Correction in progress (M62), by this session**: `Task` gains `files` and `unitOfWork`;
  `FileBarrier.ALWAYS_OPEN` and `TaskUnitOfWork` (one implementation for the region and the harness) in the
  shared core; the harness gives a real unit of work (commit at the end of the task, rollback on abend); the
  three translated programs that read a file pass `task.files()`; the constructor without a barrier is
  removed. Proof: a stand-in that commits, rolls back and then fails leaves only what it committed. Being
  tried with the full checks.
- **M62 made and merged** (pull request #84, `method`): green locally (`gate: 44 programs, 7 translated (94
  tests passed)`) and on GitHub at the first run; the proof shown failing once with a unit of work that
  does nothing. Decision M63 records what was chosen in making it.
- **Gap found in the skills: nothing said how a stopped unit is taken up again** when work is left for the
  agent. Added: the review comments "May go on" and relabels the issue `ready`; `implement-issue-2-java`
  then resumes on the existing branch (merge of `main`, only what is left, a second metrics note). Not yet
  run: #57 is the first use.
- #57 commented and relabelled `ready`. The seven units held for M62 (GR1) are released in the decisions;
  three of them are in `users`, to be opened by `next-wave`.
- The user asked what "run `/review-unit` on the finished units" means. Explained: every agent ends either
  with a pull request or with a stop, and never merges; `/review-unit` without a number reviews everything
  `tools/queue.py status` shows as in review or stopped; with a number, that issue only.

### First run of `next-wave`: wave 1 (30 November)

- **`/next-wave`**, first run, in this session: 444 s / 1.98 USD (`issues/waves/1.md.metrics.json`). Report
  `issues/waves/1.md`; decisions NW1-1 to NW1-4.
- What the reviews of #4 and #57 taught: the pathfinder's three pieces go into a new shared unit,
  `shared-online-abend-keys` (#85), which also takes TRIM, LENGTH, NUMVAL, NUMVAL-C and CSSETATY, used by two to
  four online programs each and written by nobody (the pathfinder said so). Left to their single user:
  TEST-NUMVAL-C, LOWER-CASE, CSUTLDPY/CSUTLDWY (COACTUPC), INTEGER-OF-DATE, DATE-OF-INTEGER (CORPT00C).
- The hold of M59 became 11 dependencies on #85 (NW1-2): lifted by the merge, not by memory.
- Found while cutting it: `destination/tools/` is protected, so the agent cannot add the functions to the
  foundation's `VECTORS.cbl`; it runs its own COBOL program in the reference image instead (NW1-3).
- Opened, on `main` green at `3d32e84`: #85, #21 `data-accounts`, #29 `data-transactions`. Five units offered
  by the queue left for wave 2 (NW1-4: four agents at once with #57, Docker VM 8 GB / 6 CPUs, 33 GB free).
- Owed and not done: the `method` pull request of I14 (message identity), which keeps CODATE01, COACCT01,
  COPAUA0C and `online-queue-edges` on hold.
- Not measured: whether the machine holds four agents at once; this wave is the first measure.
- Mistake made and corrected before the commit: the report first said 31 units waiting; `tools/queue.py next`
  says 43.

### First run of `next-wave`; the region resumed (30 November)

- **`/next-wave`**, run by the user: 444 s, 1.98 USD. Read against what this session would have done:
  - it cut the shared unit that follows the pathfinder, `shared-online-abend-keys` (#85): the three pieces
    COCRDSLC wrote, plus what two or more waiting programs need and nothing provides (TRIM, LENGTH, NUMVAL,
    NUMVAL-C, the attribute setting of `CSSETATY`), each with the programs that use it found by `grep` and
    `issues/common.json`; what a single program uses is left to that program (NW1-1). The rule M54 (scope
    from the inventory, not from memory) held at its first test;
  - it replaced the hold of M59 with dependencies on #85, extended to three more programs that need the
    functions (NW1-2): better than the hold this session had written, and now the rule of the skill;
  - expected values of the functions from a COBOL run made by the agent in its own scope (NW1-3);
  - a wave of three (the shared unit and the two data units most others wait for), with its reason: four
    agents at once with #57, a Docker VM of 8 GB, first wave after a change of the method (NW1-4).
  - Nothing to correct in what it did. One change to the skill from it: dependencies before holds.
- **#57 resumed** by the agent's skill on its existing branch (first use of "May go on"): pull request #86
  open, checks green, 18 files, none outside the unit, "not specific: nothing". Waiting for `review-unit`.
- Owed by this session and not done: the `method` pull request for message identity (I14), which holds four
  units; not needed by this wave.
- The user asked what follows this wave. Sequence given: `/review-unit` (no number) when the three agents
  end, then "check" to this session, then `/next-wave` (expected: `ui-terminal`, the programs released by
  #85 and by the two data units), then its agents; after that wave, the loop is built and tried.
- **The debt of I14 is being paid** on the user's request (M64): message descriptors by legacy field name on
  `Task.MessageArrived` and `Reply.Message`; the harness compares the identity a scenario states for a message
  put. Read first: how the three programs use the descriptor (they save message id and correlation id from
  the MQGET and set them on the reply; COPAUA0C sets only the correlation id) and how the 65 scenarios of
  the three programs state it (three spellings; 13 items with a body). Full checks running.
- **Mistake of the orchestration session, and the rule drawn from it**: its commit `d3eda10`, made with
  `git add -A`, took in the uncommitted work of the review session running in the same folder (the review
  record of #57 after its merge and its rows in `decision-log.md`). Nothing is lost or wrong in content; the
  work of another session went under this session's message. Rule added to `CLAUDE.md`, `review-unit` and
  `next-wave`: commit only one's own files by name, rebase before pushing. The loop to come must give each
  step its own clone, as the agents have.
- The user asked whether the pilot is finished and what is missing before the industrialisation. Answer:
  the pilot is closed (M58, six programs). What stands between now and the automatic loop, in order: (1)
  wave 1 reviewed with the two skills (in progress); (2) a second wave by hand, with `ui-terminal` in it, so
  that the user sees the application run; (3) the message identity change merged (M64, checks running);
  (4) the loop itself: a script that chains wave, review, next wave, each step in its own clone, with the
  stop conditions of M61, tried on one small wave and compared with the waves done by hand; (5) the free
  space check owed since M46. Not needed before the loop, needed before the paper: the replay from zero, the
  measure of this session, the cleaning of local paths.
- **M64 merged** (pull request #87, `method`): green locally and on GitHub at the first run (`gate: 44
  programs, 7 translated (94 tests passed)`). The hold of I14 on CODATE01, COACCT01, COPAUA0C and
  `online-queue-edges` is removed from the decisions and the plan regenerated; they are offered when their
  other dependencies are merged. The debt of I14 is closed.
- Opened by this session, outside a run of `next-wave` (said here so that the trace is complete): #63
  `ui-terminal`, with `tools/queue.py open`. Reason: `online-gateway` is merged, so it can start; it is what
  lets the user see the application run; and wave 1 was sized for four agents at once (NW1-4), of which #57
  has ended, so the machine holds one more.
- **Review of wave 1 (and #63)**, `/review-unit` with no number, 2026-12-01: four pull requests, all merged in
  the order of the plan. #85 `shared-online-abend-keys` (pull request #88; SA1-SA9): functions with expected
  values from a COBOL run, the pathfinder package gone; eleven units unblocked. #21 `data-accounts` (#89;
  A1-A7, AR1-AR3). #29 `data-transactions` (#90; its T1-T8 copied as TX1-TX8 because T1-T11 were taken; TR1).
  #63 `ui-terminal` (#91; UT1-UT10, UR1-UR3). Agents: 1169.7 s / 4.99 USD, 1486.3 s / 5.81 USD, 1933.3 s /
  7.51 USD, 1365.9 s / 9.41 USD. Reviews: 74.8 s, 106.3 s, 130.1 s, 88.5 s (`issues/reviews/*.metrics.json`).
  Mutations the agents state were read, not re-run.
- **Found in the review, owed to the next wave** (TR1, with AR1 and AR3): the shared keyed table answers
  NOT_FOUND to STARTBR with a key of HIGH-VALUES (`TableBrowse.java:93`; CICS positions at the end of the
  file, from the manual, not verified by execution), used by COBIL00C, COTRN00C, COTRN02C, COUSR00C; and
  `KeyedTable.write` throws on a NULL column. One shared unit for these plus the in-memory `FileBarrier`
  written now three times in test code (AR1) and a scale guard (AR3). The four programs' issues (#20, #33,
  #37, #39) carry a comment until `next-wave` adds the dependency. Also owed: UR2 (`destination/ui/check.sh`
  is not run by any check: a `method` change), and the CREASTMT findings of #21 passed on to #26 and #44
  (AR2). Not done: no hold was written in `issues/decisions.json`; that is the next wave's to do.

### The application runs (1 December)

- Read here: the review of wave 1 by `/review-unit` (four pull requests merged in the order of the plan, 75
  to 130 s and 0.49 to 0.86 USD each; the skill also wrote the entry above in this diary, which the rule
  allows since it is a step of the orchestration). Nothing to correct in what it did. It found, on its own,
  gaps of the shared keyed table needed by four programs (STARTBR with HIGH-VALUES, a NULL column on write)
  and a test helper written three times: one shared unit owed to the next wave (TR1, AR1, AR3).
- **First run of the migrated application**, started by this session in the main folder:
  `LEGACY_HOST_DIR=<legacy> docker compose up -d --wait` in `destination/`: postgres, artemis, online and
  ui healthy, the loader ended after loading. Walked through the terminal's own address
  (`http://localhost:8080/api`, nginx of the `ui` service to the region): transaction CC00 shows the sign-on
  map of COSGN00C; USER0001 with a wrong password answers "Wrong Password. Try again ..."; with PASSWORD the
  region carries out the XCTL to COMEN01C and the main menu comes with its eleven options; PF3 returns to
  the sign-on. Three translated programs, the region, the terminal and the loaded data, together, from
  containers. **Verified by this session: the API path above. Not verified by this session: what the browser
  draws** (the agent of #63 ran it by hand once; its check judges the screen model, not a browser).
- Seen on this machine: another program of the user listens on `127.0.0.1:8080`; `localhost` reaches the
  application (IPv6), `127.0.0.1` reaches the other program. The address to give is `http://localhost:8080/`.
- The menu options lead to programs not translated yet: the region answers as CICS does for a program that
  is not installed. They come with the next waves.
- The user started `/next-wave` (second run: wave 2). Sequence given for what follows: the agents it names,
  `/review-unit`, "check" here; meanwhile this session builds the loop (M61) and the free-space check (M46),
  to be tried on wave 3.
- **The user looked at the application in the browser**: "practically a copy of the 3270 terminal
  application, fine for the moment". Taken as: the terminal does what decision I6 asked (the screens as they
  were); a different user interface is not asked now and may be asked later.
- **Debt of M46 paid**: `tools/ci.sh` measures the use of Docker's disk before building anything and stops
  with a message above 85% (`CI_MAX_DISK_USED`), instead of letting a test hang at 90%. Shown stopping (limit
  set to 10%: exit 3) and passing (63% used). It frees nothing: that stays the user's decision.
- **The loop is written** (M65): `tools/workflows/migration-loop.js`, a workflow script of Claude Code kept
  as a file of the method. Not run: a workflow starts many agents and is launched only on the user's
  explicit request; the trial is planned on wave 3. What is not known and the trial must show is listed in
  M65.
- Seen again while pushing: the session running `next-wave` had uncommitted work in this folder, and a
  rebase was refused because of it; pushed without touching it. Two sessions in one working copy keep
  getting in each other's way: in the loop the steps run one after the other, which removes this.

### Review of wave 2 (1 December)

- `/review-unit` without argument: four units, the two pull requests first.
- **Merged**: #94 (#30 CSUTLDTC; 1869 s, 2.80 USD; CEEDAYS written next to its only caller, limited to the
  pictures the callers pass, not verified by execution: DC1-DC6) and #93 (#43 Spring Batch metadata as
  migration V5 in schema `batch_metadata`, tested against the script of the locked jar executed in a scratch
  schema; 1848.6 s, 2.39 USD: BM1-BM6). The table prefix the batch application must set is written on #44
  (BR1). 8 of 44 programs translated.
- **#92 stopped, may go on** (KR1): a test of `users` written by #65 asserts STARTBR at HIGH-VALUES =
  NOTFND, against the CICS manual the unit implements; the only such assertion in the destination. #92
  corrects it itself, shows it red on `main`, and runs the full acceptance (the modules after `users` and the
  parity tests did not run on its branch). Relabelled `ready`: the user restarts `/implement-issue-2-java 92`.
- **#5 COCRDLIC stopped, a `method` change owed** (LR1): 12 of 40 scenarios rest on commarea defaults stated
  only in Codex's prose; the harness gives LOW-VALUES (OP4). Same convention in COTRTLIC; not in the other
  three files the agent named (checked). Chosen: a script writes the stated convention into `given` for the
  two programs, harness unchanged, and the normalization prompt is told to carry such conventions. Not made
  in the review: it changes what judges the agents. Also found reading the branch (LR2): two different
  readings of a non-numeric PIC 9 commarea field in `cards` (COCRDSLC, COCRDLIC), a conversion owed to the
  shared core, to settle when COCRDLIC's pull request is reviewed.
- Reviews: 62.6 s / 0.53 USD (#30), 62.4 s / 0.35 USD (#43), 61.6 s / 0.35 USD (#92), 127.2 s / 0.81 USD (#5).
  The phase marks of #92 and #5 were partly placed late (the tool warned): their phase durations are not
  reliable, their totals are. `main`: checks of the review commit still running when this was written.
- Owed: the `method` pull request of LR1; the restart of #92; LR2 at the review of COCRDLIC.

### Wave 2, by hand with the skills (1 December)

- **`/next-wave`** (749 s, 1.95 USD): four units. It cut the shared unit owed by the reviews of wave 1
  (#92 `shared-keyed-table-gaps`: STARTBR at HIGH-VALUES, a NULL column on write, one in-memory barrier for
  tests, a scale guard), found by `grep` that the barrier is written five times and not three, and made its
  acceptance command fail before the work. It admitted a slip of its own in its record: it opened the units
  while the run of `main` was still in progress (it ended green).
- **Agents**: #30 CSUTLDTC (first subprogram; 1869 s, 2.80 USD) and #43 `loader-batch-metadata` (1849 s,
  2.39 USD) merged by the review. #5 COCRDLIC (1459 lines) and #92 stopped.
- **`/review-unit`** on the four: 62 to 127 s, 0.35 to 0.81 USD each.
  - #92: the stop was a test of `users` that asserted the behaviour the unit corrects; one item, not a rule:
    the review told the unit to correct that expectation itself and relabelled it `ready` ("May go on", KR1).
    The user starts `/implement-issue-2-java 92` again.
  - #5 COCRDLIC: 28 of 40 scenarios; the other 12 rest on commarea values their author stated only in the
    prose of its answer (omitted fields initialised, screen number 1, last page 9). The review counted the
    programs concerned (two: COCRDLIC, COTRTLIC), chose a rule over editing scenarios, and left the `method`
    change to this session (LR1). It also recorded that two translations read a non-numeric PIC 9 commarea
    field differently: a missing shared conversion (LR2).
- **LR1 in progress, by this session**: `scenarios.py defaults` reads `tests/scenarios/<PROGRAM>/given-defaults.json`
  (written from the prose, with its line) and adds to `given.commarea` what a scenario does not give: the
  INITIALIZE value of every elementary field of the layouts named (from `data/layouts.json`), then the values
  stated; never a field the scenario gives; `--verify` fails when something is missing (shown: 1982 values
  missing before, 0 after). Wider than the agent's experiment, which added only the program's own area: the
  prose says all omitted fields, so the common commarea is initialised too. Being tried with the translation
  on top; if the 40 scenarios do not pass, the difference is a finding, not something to tune away.
- The two skills have now run on two waves. Corrections made to them from these runs: none to `review-unit`;
  to `next-wave`, dependencies before holds (after wave 1). To add after this wave: `next-wave` waits for
  the run of `main` to end before opening.
- The user started `/implement-issue-2-java 92` again (the unit resumes on its branch). Next for him:
  `/review-unit` when it ends; then, once LR1 is merged and COCRDLIC is in, wave 3 is the trial of the loop.
- The user asked why the loop might stop. Answer given, with what the two waves by hand show: of 16 units
  worked since the pilot closed, 4 stopped at least once, and 3 of those stops needed a change of what
  judges the agents (the task contract, the scenario defaults) or of a test; the loop is built to stop on
  exactly those, so at first it is expected to stop about once a wave.
- The user asked how long a complete migration will take. **Estimate, labelled as such**, from the measures
  so far: 8 programs translated (2555 lines) in 129 minutes of agent time and 20.17 USD (about 12 minutes
  fixed per program, mostly container runs, plus roughly 0.6 minutes and 0.6 to 0.8 USD per 100 lines); 12
  other units at 29 minutes and 6.13 USD on average; 13 runs of the orchestration skills, 41 minutes and
  11.41 USD. Left: 36 programs (27620 lines, one of 4236), 14 other units, plus shared units not yet known.
  Given to the user: 20 to 30 hours of agent time, 350 to 600 USD, two to four working days of calendar with
  four agents at a time and stops attended; measured so far, without this session: about 204 USD. Not in
  the estimate: this session; step 9; the replay. What can break it: the large programs (no measure above
  887 lines), the contexts with IMS, DB2 and MQ, and the number of stops.
- **LR1 made and merged** (pull request #95, `method`; M66): with every omitted commarea field initialised
  as the scenarios' author stated, COCRDLIC passes 40 of 40 with its translation unchanged; nine programs,
  147 parity tests green locally. Its branch is brought up to date and opened as pull request by this
  session, left to the next `/review-unit` (first review by the skill of a pull request an agent did not
  open; LR2 is to be settled there).
- Seen: the checks on GitHub took 12 minutes for #95, against 7 a day ago. Each agent runs them at least
  twice. To watch: the fixed cost per unit grows with every program translated.
- **Decision of the user (M67)**: agents run only the tests of their module; the full checks are left to the
  final control. Made: `tools/ci.sh --quick <module> [PROGRAM...]` (74 s measured on `cards` with COCRDSLC;
  the full run takes about 8 minutes locally and 12 on GitHub); `implement-issue-2-java` uses it while
  working and before the pull request, no longer re-runs the base (it reads the last run of `main`), and
  treats the checks of the pull request as the run that decides; the issue template says the same;
  `review-unit` is told that those checks are the only full run. Expected effect: about 15 minutes less per
  program unit. Not tried yet with an agent: the next wave is the first use.
- **Review of #92 and #5 (2026-12-01)**, `/review-unit` with no argument.
  - #92 `shared-keyed-table-gaps`: pull request #96 merged. STARTBR at HIGH-VALUES (with the CICS passages, not
    verified by execution), WRITE of NULL, the scale guard from the database catalog, one
    `InMemoryFileBarrier`. The only test changed is the one KR1 authorized, shown red on `main`. Decisions KG1-KG6.
    Agent: 1357 s + 489 s, 6.68 USD in all; review 71 s, 0.71 USD.
  - #5 `prog-COCRDLIC`: pull request #97 merged. This was the first pull request reviewed by the skill that an
    agent did not open (the orchestration session opened it after LR1). Its checks had started before #96
    changed `TableBrowse`, so the branch was brought up to date and the full run repeated: COCRDLIC 40/40,
    9 programs, 147 tests green. Decisions LC1-LC6. Agent: 1793 s, 5.37 USD; review 916 s (about 12 minutes of
    it waiting for the checks), 1.40 USD.
  - LR2 was settled by running, not by reading (LR3). In the reference image, a PIC 9 field at LOW-VALUES or
    spaces compares `= 0` TRUE (`issues/reviews/prog-COCRDLIC-pic9.cbl`). So COCRDLIC is right and COCRDSLC's
    `numericZero` has a latent defect. **Owed**: a shared unit with that reading, used by both, to be added by
    `next-wave`, which also counts the other units that compare a PIC 9 commarea field. z/OS is not executed.
  - Seen: a pull request whose checks ran before another merge touched code it uses is not covered by those
    checks. Here it was caught by reading; `tools/queue.py review` does not flag it (it reported "mergeable").
    Not changed: a candidate for the method.
  - After the merges: `main`'s run on `4bd2a4a` was still running at the end of the review; `tools/queue.py next`
    offers 8 units.

### Wave 2 closed (1 December)

- **`/review-unit`** on the two pull requests: #96 `shared-keyed-table-gaps` merged (71 s, 0.71 USD; the
  agent: 1357 s / 5.62 USD stopped, then 489 s / 1.07 USD resumed) and #97 COCRDLIC merged (916 s, 1.40 USD;
  the agent: 1793 s, 5.37 USD). `main` green: 9 programs translated, 147 parity tests.
- What the review did on COCRDLIC, beyond what was asked of it: it noticed that the checks of #97 had
  started before #96 changed a class COCRDLIC uses, brought the branch up to date and waited for a second
  full run; and it **settled LR2 by executing COBOL** in the reference image (a field PIC 9 holding
  LOW-VALUES or spaces compares equal to zero while it is not NUMERIC): COCRDLIC's reading is right and
  COCRDSLC's is a latent defect that no scenario reaches. A shared unit is owed for it (LR3), to be cut by
  `next-wave`. This is the review finding a defect in a program already merged and green: the scenarios do
  not cover it.
- **Two waves done by hand with the skills.** Totals of the orchestration skills so far: 4 runs of
  `next-wave` and `review-unit` per wave on average; no run needed this session to correct its outcome.
  Units since the pilot closed: 18 worked, 5 stopped at least once (3 for defects of what judges, 1 for a
  test asserting the wrong behaviour, 1 resumed cleanly).
- The loop script now starts its agents on the model the steps were measured with (`opus`), not on the
  model of the session that launches it, so that wave 3 compares with waves 1 and 2.
- Next: wave 3 with the loop, on the user's explicit request. Eight units can be opened; the loop opens at
  most four.

### Wave 3: first run of the loop (1 December)

- Checked before the launch, at the user's request, that this diary agrees with the repository: 22 units
  done, 48 waiting, 9 of 44 programs translated (CBACT02C, CBACT03C, COADM01C, COCRDLIC, COCRDSLC, COMEN01C,
  COSGN00C, COUSR01C, CSUTLDTC), decisions up to M67, `main` in sync, its last run in progress on a commit
  that changes only this diary and the loop script. The sections of 1 December are not in strict order of
  time: the review session wrote "Review of wave 2" before this session wrote "Wave 2, by hand".
- The application started yesterday in the main folder was stopped (`docker compose down`, volumes kept) to
  leave its memory to the agents: the Docker VM has 8 GB.
- **The user asked to start the workflow** ("avvia il workflow"). Launched: `tools/workflows/migration-loop.js`
  with one wave, at most four units, a limit of 40 USD, agents on `opus`. Expected: nine agents, about an
  hour, 20 to 30 USD. First use also of the quick run of M67 by the agents.
- **Before the launch, two requests of the user arrived**: that the steps of the workflow be traced with
  duration and cost, and that the limit be 150 USD, not 40. Checking the first showed that the launch as
  prepared would have produced wrong numbers: a subagent has the session id of the session that launched it
  (verified by starting one and reading its environment), and `run_metrics.py` counts the whole session.
  Corrected before launching (M68): tokens left "for later" by the agents, attached afterwards from each
  agent's own transcript; `session-agents` gives the loop what it has spent. Tried on a real transcript and
  with a dry run of the script with stand-in agents (order of calls and report as expected). The launch
  recorded above had not happened yet when this was found; it happens now.
- **The loop is launched** at 10:24 UTC: run `wf_74c71f7a-74f`, one wave, at most four units, limit 150 USD,
  agents on `opus`. Its transcripts are under the session's `subagents/workflows/` folder, which
  `run_metrics.py session-agents` reads. While it runs this session writes only this diary.

### Wave 3 by the loop: result (1 December)

- **Run `wf_74c71f7a-74f`**, 10:24 to 12:09 UTC (105 minutes), ten agents, none failed, **no action of the
  user**. `main` green at the end: 10 programs translated, 25 units done of 71.
- `next-wave` (2.38 USD) opened #98 `shared-commarea-numeric` (the shared unit owed by LR3; it found a third
  reading of the same thing in the shared core itself), #11 `data-transaction-types`, #40
  `data-export-import`, #7 COBSWAIT. It waited for the run of `main` before opening, as corrected after wave 2.
- Implemented at once: #98 (4.24 USD, pull request #100), #40 (4.79, #101), #7 (2.77, #99), and #11, which
  stopped after 4 minutes (2.19) before writing code: the shared core has no way to run an SQL statement
  that leaves the unit of work usable after a failure and answers a DB2 SQLCODE; it proved it with a probe
  on the PostgreSQL image. Four programs need it.
- Reviewed in turn (6.08 USD): #100, #101, #99 merged; the stop of #11 confirmed as a missing shared part
  (TTR1), to be cut by the next `next-wave`. The reviews recorded their decisions and three things owed
  (ACCEPT from SYSIN read once for the batch programs; VSAM status 21 for CBEXPORT; a gap in the sample).
- **Measure** (M68, first use): tokens and cost attached from each agent's transcript to the nine metrics
  files of the run; total 22.44 USD, against 23.35 USD for wave 2 by hand. The stopped agent of #11 left no
  metrics file of its own on `main` (its note is on its branch): its 2.19 USD are in the total, not in a file.
- **What did not work** (M69): the spending limit was not applied (the agent reading the cost answered 0
  before reading the output); reviews spent most of their time waiting for runs of `main`; record-only
  pushes started full checks that agents waited for. All three corrected; the corrections are not tried.
- Compared with the waves by hand: same outcomes and about the same cost; elapsed time not better yet (105
  minutes for four units) because of the waits just described; the person's work went from about twelve
  commands and waits to none.
- Open for the user: whether to go on with the loop for several waves in one run.
- **Decision of the user (M70)**: no spending limit in the loop; and another single wave, to try the
  corrections of M69. The limit is removed from `tools/workflows/migration-loop.js`; the cost is still
  measured and reported. Launched next: one wave, at most four units.
- **Wave 4 launched by the loop** at 12:40 UTC: run `wf_baf9d0e3-855`, one wave, at most four units, no
  spending limit, agents on `opus`. It is the first trial of the corrections of M69 (cost read after the
  command, `main` checked once per wave, no checks for record-only pushes).

### Wave 4 by the loop: result (1 December)

- **Run `wf_baf9d0e3-855`**, 12:40 to 14:03 UTC (82 minutes, 105 for wave 3), eleven agents, none failed,
  no action of the user. `main` green: **11 programs translated, 28 units done of 72**.
- `next-wave` (2.73 USD) cut the shared unit asked by the stop of #11, `shared-sql-statement` (#102), and
  opened with it #46 `loader-db2-sample-rows`, #10 CODATE01 (first program of the MQ side, released by M64)
  and #6 COCRDUPC (1560 lines).
- Implemented at once: #102 (8.81 USD, pull request #105: statement atomicity by savepoint, SQLCODE mapping,
  found by running that PostgreSQL answers ON DELETE RESTRICT with 23001); #46 (3.77, #103); #6 COCRDUPC
  (7.63, #104: 47 of 47 scenarios); #10 CODATE01, which stopped at 9 of 10 scenarios (3.78).
- Reviewed in turn: three merged (1.31, 0.82, 0.94 USD); the stop of #10 confirmed as a defect of the
  harness (0.95): a scenario lists a failed MQPUT among the messages, and the harness counts it as a message
  put (CD1); four runnable scenarios of two programs concerned. The loop stopped on it, as it must:
  `stopped_because: a change of the method is owed`.
- **The corrections of M69 held**: the cost was read (31.52 USD reported by the loop, 31.55 by this session
  afterwards); each review took 100 to 155 s (14 to 25 minutes in wave 3); `main` was checked once (10
  minutes); record-only pushes started no checks. Measures attached to the ten metrics files; the stopped
  agent of #10 again left its note only on its branch.
- Where the 82 minutes went: opening the wave 22 (of which waiting for a run of `main` started by this
  session's own change of the tools), implementing 41, reviewing 9, checking `main` 10.
- Total of wave 4: 31.55 USD for four units, one of 1560 lines and one shared unit of 8.81.
- After the run, by this session: #11 relabelled `ready` with "May go on" (what it lacked, #102, is merged);
  `next-wave` now does this itself for stopped units whose blocker is merged; the change of the method for
  CD1 and CD2 written (an item that records a failed call is not a message put; the RESP2 text of three
  scenarios as the source writes it, `CODATE01.cbl:151` moves a field to itself), with its proof, being tried
  with the translation of CODATE01 on top.
- **CD1 and CD2 merged** (pull request #106, `method`; M71). CODATE01 opened as pull request #107 by this
  session; #10 relabelled `in-review`. The queue is ready for the next wave: #107 to review, #11 to resume,
  and whatever `next-wave` opens.
- The user asked for a summary of the situation; given in the reply, with the totals measured so far.
- The user asked how many waves are left. Simulated on the plan (dependencies, one unit per context at a
  time): the numbers are in the reply; they are a lower bound, since units that will be added (shared units)
  and stops are not in the plan.
- **The user approved the proposal and asked to start**: wave 5 by the loop as it is (one agent per context,
  at most four units), which begins by reviewing #107 (CODATE01) and resuming #11; meanwhile this session
  prepares two agents per context (one registration per program instead of one file per module), to be
  tried on wave 6 with six units.
- **Two programs per context, prepared (M72)** while wave 5 runs (run `wf_4bdd9057-6e0`, launched 14:55
  UTC): one registration file per program in the shared core, with tests; `tools/queue.py --per-context`;
  the loop's `perContext`; the two skills. On branch `method-program-registration`, pushed, not merged: the
  agents of wave 5 are registering their programs the old way, and merging now would change the rule under
  them. With two per context the queue offers nine units today instead of five.

### Wave 5 by the loop: result (1 December)

- **Run `wf_4bdd9057-6e0`**, 14:55 to 16:27 UTC (92 minutes), eleven agents, none failed, no action of the
  user. `main` green: **13 programs translated, 32 units done of 73**. Measured: **41.09 USD**.
- `next-wave` (4.43 USD, 17 minutes) first reviewed and merged #107 (CODATE01, opened by this session after
  CD1), then cut the shared unit that follows that pathfinder, `shared-mq-time-display` (#108: the MQ side,
  ASKTIME/FORMATTIME, DISPLAY), and opened it with #47 `loader-ims-database`, #22 CBCUS01C and the resumed
  #11.
- Implemented at once: #108 (14.07 USD, 56 minutes: the most expensive unit so far; pull request #111), #47
  (8.16, #112: the IMS segment tables, with a sample root whose packed key holds spaces), #22 CBCUS01C (2.09,
  #109), #11 resumed (6.72, #110).
- Reviewed in turn: #111, #112, #109 merged (1.99, 1.32, 0.77 USD); **#110 sent back**: its description was
  the one of #108. The review found the cause (M73): a description file shared outside the clones. First
  collision between agents of one run. Corrected in the skill and in `tools/queue.py review`, shown failing
  on #110. #11 released: only its description is to be rewritten.
- The reviews also noted: the layouts give INPFILE 54 bytes where the FD has 53 (to check in the data
  step's output); a placeholder left in the description of #111; the accounts module's services file as a
  future conflict, which M72 removes.
- Measures attached to nine metrics files of the run; the resumed agent of #11 left none on `main` (6.72 USD
  in the total, not in a file): third time an agent whose pull request is not merged leaves no file. Owed:
  attach those when their pull request is merged.
- **Three waves by the loop**: 105, 82, 92 minutes; 22.44, 31.55, 41.09 USD; 9 units merged of 12, 2 stops
  for defects of what judges or missing shared parts, 1 sent back. The cost per wave grows because the units
  are getting larger (a shared unit of 14 USD, the IMS loader), not because of the loop.
- Pull request #113 (two programs per context, M72) opened; when its checks are green it is merged and wave
  6 is launched with six units and two programs per context, as the user approved.
- **M72 merged** (pull request #113, `method`, checks green). **Wave 6 launched by the loop**: one wave, at
  most six units, two programs per context. First trial of several programs of one context at once and of
  six agents building together on the 8 GB of the Docker VM.

### Wave 6 by the loop: six units, two programs per context (1 December)

- **Run `wf_a55a20e8-1b7`**, 16:40 to 17:57 UTC (77 minutes), fifteen agents, none failed, no action of the
  user. **15 programs translated, 36 units done of 73.** Measured: **33.72 USD** (the loop read 33.70).
- `next-wave` (1.35 USD) opened six: #11 (description to rewrite), #48 `data-authorizations`, #18 COUSR03C
  and #19 COUSR02C (both `users`), #23 CBSTM03B and #24 CBACT01C (both `accounts`).
- Implemented at once: #48 (11.40 USD, 40 minutes: DL/I access to the IMS segments and two SQL statements,
  19 integration tests), #24 CBACT01C with the assembler routine COBDATFT (3.64), #19 COUSR02C (3.52, 33 of
  33 scenarios), #11 (2.53); #23 stopped after 3 minutes (2.03), #18 stopped at 20 of 21 scenarios (2.37).
- Reviewed in turn (6.01 USD for six): four merged; two stops confirmed (M74).
- **Two programs per context**: no conflict at merge. **Six agents at once**: no failure; the units took
  about as long as with four.
- Measures attached to eleven files; the two stopped agents left none on `main` (4.40 USD in the total).
- **By this session after the run**: DU1 made (pull request #117). The loop said `main` was not green; it
  was still running after ten minutes of watching (queue of GitHub with six pull requests): to correct in
  the loop, "not ended" is not "red".
- **Four waves by the loop**: 105, 82, 92, 77 minutes; 22.44, 31.55, 41.09, 33.72 USD; 13 units merged of
  18; every stop justified. Since the loop started: from 10 to 15 programs, from 25 to 36 units.
- Owed: AUR2 (six scenarios of CBPAUP0C, with a council); the shared unit of SBR1 (next wave); the metrics
  files of agents that stopped; the loop's reading of a run still in progress.
- The user asked where things stand; summary given in the reply (15 of 44 programs, 36 of 73 units, ten can
  be opened, pull request #117 and the run of `main` still in progress on GitHub).

### COUSR03C resumed after the scenario correction (1 Dec, evening)

- Pull request #117 (`method`, DU1: `COUSR03C/no-commarea-sign-on` links with `"commarea": null`) had its full
  run green and was merged (`22c81cf`).
- The orchestration session resumed `prog-COUSR03C` in the agent's clone: merged `main`, added
  `destination/translated/COUSR03C`, ran `tools/ci.sh --quick users COUSR03C` (`COUSR03C: 21 tests, 21 passed`;
  16 programs translated, 263 tests), and opened pull request #118 with the agent's four decisions; issue #18 is
  `in-review`. `Cousr03c.java` is unchanged. Not done: the review of #118 (left to `/review-unit 18` or to the
  next wave of the loop, once its checks end) and the attachment of the agent's measure.
- The run of `main` on `190486a` ended green. Queue: 36 done, 1 in review (#18), 1 stopped (#23, waits for the
  shared unit SBR1), 35 waiting. The user asked again where things stand; no wave was launched (it needs the
  user's word).
- Pull request #118 had its full run green; `tools/queue.py review 18` found nothing missing; merged by the
  orchestration session (DU2, with the agent's four decisions copied into the log). 16 of 44 programs translated.
- The user said "avvia": wave 7 launched with the loop, `{"maxWaves":1,"maxUnits":6,"perContext":2,"model":"opus",
  "startedAt":"2026-12-01T22:02:00Z"}`.
- The user asked what the run of `main` is for; explained in the reply (the base every agent starts from is checked in full once, after the merges, not by each agent). Wave 7 still running.
- The user wants to start the paper while wave 7 runs: first in Italian (his choice: an exception to "everything on disk in English", to be recorded in the log when the file is created), for Zenodo. He asked which sections; an outline of ten sections and four appendices was proposed in the reply. Nothing written yet: it waits for his choices on the outline.
- The user asked for a comparison with the `code-modernization` plugin of `anthropics/claude-plugins-official` (README read through `gh api`, 1 Dec). Given in the reply: the plugin is stronger on the proof of one module (inputs invented after the build, a deliberate break that must turn tests red, human gates, hostile-source handling, any language); this method is stronger on what the plugin does not address (cutting a whole estate for parallel agents, shared units before the family, stop protocol, measured cost per step, replicable record). Its CardDemo trial (one batch job, five rounds of independent checks, ended NOT PROVEN on malformed inputs) is a warning for our green tests: step 9 should take from it fresh inputs and a per-program canary. Proposed, not decided.

### The paper started (1 Dec, night; wave 7 running)

- The user approved recording the design of step 9 (M75: inputs invented after the translation and one deliberate
  break per sampled program, taken from the `code-modernization` plugin, cited as related work).
- The user asked to start the paper: Italian first, a Word file with the layout of a preprint in one column, in a
  folder `paper/`, no abstract for now, first the section "Il problema e il caso" with the position (a total
  migration, actually done and replicable, where others indicate a path and test pieces), then CardDemo described
  in detail with the focus on COBOL and its ecosystem, archives and data dumps included, and what that teaches on
  how to organise the content to migrate. M76.
- Written: `paper/build.js` (layout, numbering of sections and tables), `paper/chapters/01-problema-e-caso.js`
  (eight subsections, four tables: programs by module, data dumps with record lengths and counts, technologies
  with measured presence, the classes of the manifest), `paper/chapters/references.js`, `paper/package.json`,
  `paper/INSTRUCTIONS.md` (for another session: outline, state, rules of style and content), `paper/paper-it.docx`
  (about 3,800 words). Installed: `docx` 9.5.1 with `npm install` inside `paper/` (git-ignored).
- Looked at for the chapter, read-only: the two archives under `legacy/samples/m2/` (`unzip -l`: 30 compiled
  programs of the core each, adapted jobs, keyed files in the format of the runtime; in the Micro Focus one a
  transaction master of 131,904 bytes and five backup generations), the sizes of the EBCDIC files (record counts
  by division: 50 accounts, customers, cards; 300 daily transactions; 10 users; 500 export records).
- A mistake of mine corrected before the build: a class of the manifest counted 57 files where the manifest gives
  55 (the classes now sum to 329). The style was reworked after the user's rule on colons.
- Not verified: only the first page was looked at as rendered. Not done: sections 2 to 9, the abstract.

### The paper: section 2 written (2 Dec, a new session started for the paper)

- The user asked to read `paper/INSTRUCTIONS.md` and go on writing. A session other than the orchestration one
  wrote `paper/chapters/02-principi-del-metodo.js` (section 2, "I principi del metodo", about 3,500 words: ten
  principles, each with the failure it came from, and Table 5, principle by mechanism), added it to `CHAPTERS` in
  `paper/build.js`, rebuilt `paper/paper-it.docx` (about 7,500 words) and updated `paper/INSTRUCTIONS.md`.
- Numbers checked on their sources before writing: `tests/REPORT.md` section 3 (sample of 139 scenarios),
  `tests/COMPLETION-2.md` (1,187 tests, 43 cases, 1,144 scenarios), `foundation/evidence/prove-checks.json` (22
  rules, 30 fixtures caught), `data/REPORT.md` (86 records against the compiler), `issues/common.json` through M50.
  The count of the decision log ("more than five hundred rows") is a count of table rows on 2 Dec.
- No decision taken: the division of the section into ten principles follows the outline and waits for the user's
  review. Not verified: the rendered pages were not looked at, only the text (`pandoc -t plain`). Not done:
  sections 3 to 9, the abstract.

### The paper: section 3 written, section 1 corrected (2 Dec, the session of the paper)

- The user said to go on. Written: `paper/chapters/03-preparazione.js` (section 3, "La preparazione, passo per
  passo", about 4,900 words: one subsection per step 0 to 7, Table 6 with the steps and Table 7 with duration, cost
  and Codex tokens of the ten runs, summed from the metrics files: 21,682 s, 98.59 USD, 8,456,801 tokens). Added to
  `CHAPTERS`; `paper/paper-it.docx` rebuilt (about 12,400 words).
- **A mistake of section 1 found and corrected.** It had been written from `pre-analysis/inventory.json`, the
  evidence of the first run of step 0, whose census read one line at a time: 207 CICS commands (240), SYNCPOINT 7
  (16), 13 batch programs and 6 subprograms (17 and 2), two batch programs run by no job and four subprograms not
  called (only CBTRN01C), three programs with a dynamic call (none: matches inside literals). Corrected from
  `program-cards/evidence/inventory.json`, which a rerun of `tools/inventory.py legacy` reproduces byte for byte
  (checked with `cmp`). The section now names that file and says the first census was wrong; `INSTRUCTIONS.md` warns
  the next session.
- Checked on the sources: every figure of section 3 against the report of its step and its metrics file. Not
  verified: the rendered pages (text only, `pandoc -t plain`). No decision taken.
- Not done: sections 4 to 9, the abstract.

- The user asked to remember and note the purpose of the paper: to give, through it, a replicable, scalable and
  proven method for migrating legacy COBOL. Written in `paper/INSTRUCTIONS.md` ("What the paper is") for every
  session that continues it. No text of the chapters changed; sections 1 to 3 are to be reread against it when the
  user reviews them.
- Wave 7 asked about at 23:17Z, before the loop ended (it was waiting for the run of `main`): opened #119 `shared-batch-api-input`, #50, #51, #20, #31, #37; merged #119 (PR #124), #51 DBUNLDGS (#123), #20 COUSR00C (#122), #31 COTRN01C (#121); stopped #50 PAUDBUNL (missing shared part: DL/I calls not announced to the forced answers, PDR1, for next-wave) and #37 COTRN00C (defect of the scenarios: 254 record values stated only in prose, TLR1, a `method` change owed by this session). 19 of 44 programs. Another session of the user now writes the paper.

### The user asks to go on alone until the end (2 Dec, 00:25 local)

- Instruction of the user: "portami in autonomia avanti tutto fino alla conclusione ... domattina voglio svegliarmi
  con la migrazione completa". Taken as the explicit word to launch the loop wave after wave without asking, and
  to make the `method` corrections between waves (M77). Still his alone: what cannot be undone or leaves the
  folder. Said to him: 25 programs are left, 8 to 10 waves of about 80 minutes plus the corrections, so the end by
  the morning is not promised.
- The user repeated: always keep the diary and the traces up to date, they are the material of the paper.
- TLR1 made by this session while wave 7 waited for `main`: `scenarios.py defaults` extended to the records of a
  store (`data: [{store, values}]` in `given-defaults.json`); `tests/scenarios/COTRN00C/given-defaults.json` written
  from `codex-answer.md:3`; 254 values added to 87 TRANSACT records (the review had counted 254: `--verify` failed
  with exactly that number, then passed). Proof with `prog-COTRN00C` on top, quick run: `COTRN00C: 41 tests, 39
  passed, 2 cannot be set up, 0 failed` (11 failed before). Pull request #125, labelled `method`, checks running.
  Done in a clone of its own (`.agents/method-tlr1`): the paper session and the loop write in the main copy.
- AUR2 started: prompt of the council written (`tests/scenarios/CBPAUP0C/council-aur2/prompt.md`, in the clone
  `.agents/method-aur2`), Codex launched read-only with standard input closed. Two questions: DLET of the root
  after a GNP that answered GE (AU2: DJ), and the position after CHKP in a BMP (AU3: lost). Seen while writing it:
  the job runs the program as a BMP (`CBPAUP0J.jcl:25`), and if the position is lost a run that takes the periodic
  checkpoint with nothing deleted reads the same roots again and never ends, so three scenarios could not state an
  end at all. Two web searches on IBM's documentation agree with AU2 and AU3 in substance (status table: DJ, "no
  preceding successful GHU or GHN call"); the exact sentences are left to the council.
- The user asked whether waves run one or two at a time. Answer: one wave at a time (six agents fill the 8 GB of the Docker VM, and two waves would start from the same `main` and want the same units), but the loop is launched with `maxWaves: 3` from wave 8 on, so that a wave with no stop that needs a `method` change is followed by the next without waiting for this session.

### Wave 7 closed, wave 8 launched (2 Dec, about 00:45 local)

- Wave 7 (run `wf_094e2ccb-d53`): 85 minutes, 15 agents, 32.54 USD (`run_metrics.py session-agents`). Six units
  opened by `next-wave` (20 minutes, of which most waiting for the run of `main` after the merge of #118): the
  shared unit #119 `shared-batch-api-input` (SBR1, cut by the wave itself) and five programs. Four merged (#119,
  #51 DBUNLDGS, #20 COUSR00C, #31 COTRN01C), two stopped with a stop the review confirmed: #50 PAUDBUNL (a shared
  part is missing: DL/I calls are not announced to the forced answers; PDR1, seven programs need it) and #37
  COTRN00C (defect of the scenarios, TLR1). 19 of 44 programs translated. `main` green after the wave (the loop
  waited 17 minutes for it and read it right this time).
- New tool `tools/attach_wave.py`: maps each agent of a run to its metrics file and attaches tokens and cost from
  the transcript; written because this is now done after every wave. Wave 7: 11 files attached (25.60 USD), 4
  agents without a file (6.94 USD: the two stopped agents, whose files are on their branches, and the two service
  steps of the loop).
- Wave 8 launched on the user's standing word (M77): `{"maxWaves":3,"maxUnits":6,"perContext":2,"model":"opus"}`.
  Pull request #125 (TLR1) still waits for its checks in GitHub's queue; when green it is merged and COTRN00C is
  opened as a pull request by this session.

- The user gave notes to keep in `paper/INSTRUCTIONS.md` for section 5: why two waves are not run together (memory
  of the Docker machine; the same base and the shared parts), and the change from wave 8 (up to three waves in a
  row, the loop stops only when a correction is needed; six units per wave, two programs per context). Recorded as
  given, to be checked on the sources when the section is written.

### The council on IMS in CBPAUP0C, and a limit it uncovered (2 Dec, about 00:50 local)

- Codex answered in 333 s (205,961 tokens), with IBM's sentences quoted. It confirmed AU3 (position lost after
  CHKP), amended AU2 (the refused delete does not come back to an EXEC DLI program as DJ: abend U1041 and backout),
  and found two more scenarios concerned (eight, not six). Record: `tests/scenarios/CBPAUP0C/council-aur2/`, pull
  request #126 (`method`, record only). Decision AUR3.
- **What I found while preparing the correction, and had not seen before**: none of the eight scenarios runs
  today. The harness cannot set up scenarios whose data are segments of the hierarchical database
  (`tests/cannot-set-up.json`, written at step 6 when that store had no tables): CBPAUP0C 23 of 26, PAUDBUNL 15 of
  15, PAUDBLOD 16 of 18, DBUNLDGS 6 of 8, and a third to a half of the online authorization programs. The issues
  say it honestly ("26, of which 3 can be run") and the reviews repeated it, but nobody had drawn the consequence:
  the authorizations module is the least judged part of the migration. For the paper: a number to show next to
  "translated", and the reason (the store came late, the harness was not extended when it came).
- Decided (AUR3): rewrite nothing now; drop the hold on #53; a shared unit for the command-level rule (U1041) to
  be cut by `next-wave`; the harness for the hierarchical store, then the eight scenarios, owed by this session
  before the migration is called finished. My earlier plan (rewrite six scenarios tonight) was wrong on the facts:
  the proof it needed could not exist.
- Wave 8 is running (launched 23:28Z). Pull request #125 still in GitHub's queue.
- 23:33Z: pull request #125 (TLR1) green on the full run (10 min) and merged. COTRN00C resumed in the agent's
  clone: `main` merged, `destination/translated/COTRN00C` added, quick run `COTRN00C: 41 tests, 39 passed, 2
  cannot be set up, 0 failed` (20 programs, 366 tests). Pull request #127 opened, issue #37 `in-review`.
- Unlike COUSR03C (DU2), the translation of COTRN00C was never read against the source (the review of the stop
  only confirmed the stop), and the loop does not review a pull request it did not open: a review agent (Opus,
  the skill `review-unit`, issue 37) was launched by this session outside the loop. Its measure will be attached
  from its transcript like the others.
- 23:40Z: part (c) of AUR3 given to an agent (M78): teach the scenario harness the hierarchical store, regenerate
  `tests/cannot-set-up.json`, a proof that can fail, a pull request labelled `method`, no merge. Running in
  `.agents/method-harness-ims`. Three things now run at once besides this session: the loop (wave 8), the review
  of #127, the harness agent. The checks of GitHub are the shared queue (each full run about 10 to 13 minutes).
- A push of the diary was refused: the agent of `next-wave` had uncommitted files in the main copy, so a rebase
  was not possible; the commit stays local and goes up with the next push. Seen for the third time: the
  orchestration session and the loop's agents share one working copy. Not fixed tonight.
- A mistake of mine, 23:42Z: the commit of M78 added `decision-log.md` by name while the agent of `next-wave` had
  three rows of its own in it, not yet committed (NW8-1, NW8-2, NW8-3): they went into my commit. Nothing is lost
  (the rows are the agent's, whole), but the commit says M78 and carries more. "By name" is not enough for the two
  files every session writes; before adding one of them I now look at `git diff` of it and wait if it holds
  someone else's lines.

### COTRN00C merged; wave 8 opened (2 Dec, 01:05 local)

- The review of #127 (agent outside the loop, `review-unit`) read all 684 lines of `Cotrn00c.java` against the
  source, merged it (`b939d19`) and closed #37: **20 of 44 programs**. It wrote the agent's choices as TL1 to TL10
  and found one divergence nobody had stated (TLR3): the date of the low-values record of TRANSACT, where a MOVE
  from an alphanumeric item to a PIC 9 field gives digits in the reference image (a probe it ran with GnuCOBOL,
  kept as `issues/reviews/prog-COTRN00C.probe.cbl`) and raw bytes in the translation; no scenario lists that
  record. Owed: a change of the shared core with a test from the reference image, then a scenario. Also noted:
  line numbers in the comments of the translation off by up to 14, and the two-line helper `empty(field)` copied
  for the eighth time (TVR2).
- Two crossings in the shared working copy, both reported by that agent: the commit of `next-wave` swept its
  uncommitted rows (as mine had swept `next-wave`'s an hour before), and the marks of its clock
  (`.metrics/review-unit-37.progress.log`) hold phases it says it did not write, so its metrics file (306 s) is
  not reliable. Cause not found. The agents' work is in clones; the records are not, and that is where sessions
  collide. For the paper: a real cost of running several sessions on one copy, seen three times in one night.
- Wave 8 (run `wf_c23b15d6-c03`) opened five units: two shared ones cut by `next-wave` from what the reviews owed
  (#128 `authorizations-dli-responses`, PDR1; #120 `shared-string-statement`, UUR2), #23 CBSTM03B released after
  SBR1, #32 CBTRN01C, #41 CBIMPORT. 76 units in the plan now.
- #128 stopped within minutes, before writing code, on the clause its own issue gave it ("if a runnable scenario
  contradicts this rule, stop"): twelve runnable scenarios of COPAUS0C and COPAUS1C give the segment a forced get
  returns only as the `detail` of the forced answer, with an empty database, while the rule taken from DBUNLDGS
  (DB3, DB4) does not apply a forced area. Left to the review of the loop, which is made to decide a stop; my
  reading, if it asks: the forced area should be returned, as for a forced MQGET and a forced RECEIVE.

### The harness learns the hierarchical store; what that uncovered (2 Dec, about 01:45 local)

- The agent of M78 ended after 37 minutes of measured work (51 minutes with the wait for the checks): pull
  request #132, full run green, merged by this session (HR1; the diff was skimmed, not read line by line, and the
  log says so). `ScenarioSegments` writes and reads segments through the module's own data access. Scenarios of
  the authorizations module that cannot be set up: 102 before, 56 after; CBPAUP0C from 23 to 0 of 26. The 46 that
  became runnable are green against the stand-in; the two of DBUNLDGS pass against the translation. Decisions H1
  to H9 copied into the log.
- **Second finding of the night on what judges the agents** (HR2): the harness never compared `output_contains`
  items written as objects (`{text, length}`) nor the call records of `then.messages`. 66 scenarios use the object
  form, among them those of CODATE01, COUSR00C and DBUNLDGS, all translated and all "green". A second agent was
  launched for it (clone `.agents/method-harness-output`), told that scenarios of translated programs may go red
  and that it touches neither program nor scenario: it reports who is wrong.
- **Third consequence**: now that the eight scenarios of CBPAUP0C can be set up, three of them would run without
  end against a faithful translation. The hold on #53 stays (HR1 overturns point (a) of AUR3, an hour after it was
  written). Codex was asked to rewrite the eight under the two rules of the council
  (`council-aur2/rewrite-prompt.md`): U1041 with backout for the three deletes; for runs that never end,
  `exit: does-not-return` and a `given.platform` sentence, so that the harness lists them as impossible to set up
  until a bounded run exists. Running.
- For the paper: three defects of the judge in one night (record defaults stated in prose, a store the harness
  did not know, stated output not compared), each found by an agent that stopped or reported instead of going
  round it, none by the checks themselves.

### Wave 8 closed, wave 9 launched (2 Dec, 01:50 local)

- Wave 8 (run `wf_c23b15d6-c03`, asked for three waves, stopped after one): 81 minutes, 13 agents, about 32.2 USD
  (50.36 USD for the session since its launch, less the three agents this session started outside the loop: the
  review of #127 3.83, the harness for the hierarchical store 8.66, the output comparison 5.68 so far). Five units:
  merged #120 `shared-string-statement` (twelve STRING statements of seven programs moved to one class, expected
  values from a COBOL program run in the reference image), #23 CBSTM03B (resumed on the unit of wave 7: the
  pattern stop, shared unit, resume worked end to end), #32 CBTRN01C. **22 of 44 programs.**
- #128 `authorizations-dli-responses`: stopped in three minutes on the clause of its issue, the review amended
  the rule (ADRR1: a forced get returns the area its `detail` states, over the segment returned or an initialized
  one) and released it: `ready`, resumes in wave 9.
- #41 CBIMPORT stopped at 21 of 24: **fourth defect of the judge tonight** (CBIR1): the harness ignores an expected
  DELETE on a sequential file, so a scenario can pass only if OPEN OUTPUT does not empty the file. The loop stopped
  there, as it must (a change of the method is owed). To be made by this session with the pull request of the
  eight scenarios, which already touches the harness.
- Seen by two agents: with five agents building at once, a test of the authorizations module failed locally on a
  timeout connecting to Postgres; the full run on GitHub passed. The machine is at its limit with six.
- Measures attached with `tools/attach_wave.py`: 8 files, 20.46 USD.
- Wave 9 launched on M77, same arguments. Docker's disk 63%.
- 01:05Z to 01:20Z, two `method` pull requests by this session, each in a clone of its own:
  - #133 (CBIR2): the harness honours an expected DELETE on a sequential file; proof added; with CBIMPORT on top
    22 passed, 0 failed, as the review predicted.
  - #134 (AUR4): the eight scenarios of CBPAUP0C rewritten by Codex under the two rules of the council. The first
    full run found a defect of the stand-in used by the proofs (it always abended with 999, the scenarios now state
    U1041): corrected, second full run green. Four scenarios describe runs that never end and are listed as
    impossible to set up, with the reason; a bounded run is owed.
- Two full runs of 13 minutes each were made locally for #134 while wave 9 was opening: the machine held.
- 01:25Z, **the same mistake a second time**: my commit of AUR4 and CBIR2 added `decision-log.md` while the agent
  of `next-wave` had four rows of its own in it (NW9-1 to NW9-4); they went into my commit. I had printed the
  diff and not read it. Decision M79: this session now writes diary and log in a clone of its own
  (`.agents/orchestration`) and commits nothing in the shared copy. For the paper: a rule that depends on someone
  remembering fails under load, also when the someone is the orchestrator; the fix is a place, not a promise.
- Wave 9 opened by `next-wave` (NW9-1 to NW9-4): six units: #128 resumed, a new shared unit `shared-batch-helpers`
  (the small helpers the reviews of wave 8 found copied), COBTUPDT, COTRTUPC (1,702 lines, the first of the large
  ones), COACCT01, CBSTM03A. It also cut `authorizations-dli-command-statuses` (the U1041 rule, AUR3 b) and made
  CBPAUP0C and three online programs depend on it, so dropping the hold on #53 is harmless: the dependency holds it.

### The output comparison is ready and not committed: left for the user (2 Dec, about 02:40 local)

- The agent of HR2 finished the work in its clone (`.agents/method-harness-output`, branch `method-harness-output`,
  files staged by name, pull request text in `.git/pr-body.md`, 1,872 s measured) and reported that the permission
  system refused its `git commit` twice ("Destructive or Unwanted Actions", then "Unsanctioned Communication").
  It did not go round the refusal, and neither does this session: an action refused to an agent is not done by
  another in its place. **Nothing of it is on GitHub. It waits for the user**, who can run in that clone:
  `git commit -F .git/commit-msg.txt`, then rebase, push and `gh pr create --label method --body-file .git/pr-body.md`.
- What it reports (not verified by this session, the code is not on `main`): the harness would now compare the
  `{text, length}` form of `output_contains`, the counts and contents of SENDs, command counts announced to the
  forced answers, message bodies stated by prefix or length; 10 new proofs. A new field `not_compared` in
  `tests/cannot-set-up.json` would list, per scenario, the parts still not compared (758 runnable scenarios have
  at least one: DL/I call records, attributes and colours, commarea lengths). With the comparison on, two
  scenarios of COTRN00C go red (`pf8-error-on-discard-keeps-old-page`, `pf7-endfile-on-discard-preserves-old-page`:
  2 sends expected, 3 made); its reading is that the scenarios are wrong (no TRANSACT record given, so STARTBR
  answers NOTFND and sends once more: `COTRN00C.cbl:591-611`). Every other translated program passes.
- Consequence for the night: the migration goes on with the harness as it is on `main`; programs translated from
  now on are judged without these comparisons until that branch is merged. Owed after the user's word: commit and
  pull request, the two scenarios of COTRN00C through Codex, and a look at whether `tools/parity_gate.py` should
  print the parts not compared (the agent's proposal HO5).
- 01:55Z: both `method` pull requests of this session green on the full run (12m28s, 12m49s) and merged: #133
  (DELETE on a sequential file) and #134 (the eight scenarios of CBPAUP0C). #41 CBIMPORT released with "May go on"
  and `ready`: the next opening of a wave resumes it. Owed and open after this: the bounded run for the four
  scenarios that never end; SBR3 (eight scenarios of CBSTM03B name fields the store layouts do not have); TLR3
  (the MOVE from alphanumeric to PIC 9 in the shared core); UR2; the output comparison waiting for the user.

### Waves 9 and 10 done by the loop; one stop, a defect of the scenarios again (2 Dec, 03:10Z)

- One launch of the loop (`maxWaves` 3, `maxUnits` 6, `perContext` 2) ran two waves and stopped itself on a
  method change owed: 30 agents, 140 min, **75.05 USD** measured from the transcripts (complete). Measures attached
  with `tools/attach_wave.py --since 2026-12-02T00:49:17Z --wave 9`: 22 files, 61.83 USD; 8 agents without a file,
  13.22 USD (service steps of the loop, and the three stopped agents whose metrics file is on their branch).
- **Wave 9** (six units): merged #128 `authorizations-dli-responses` (resumed after ADRR1; pull request #140),
  #135 `shared-batch-helpers` (#138), #12 COBTUPDT (#137), #26 CBSTM03A; stopped #13 COTRTUPC
  (`FUNCTION TEST-NUMVAL` not in the shared core, needed by COACTUPC too: TPR1) and #25 COACCT01 (`MqCalls` reads a
  forced reason code only as a number, the scenarios give `MQRC-*` names: ACR1). Both stops are a missing shared
  part, not a change of the method: `next-wave` cut one unit for the two (#141, NW10-1) and the loop went on alone.
- **Wave 10** (six units): merged #141 `shared-functions-mq-reasons` (#145), #136
  `authorizations-dli-command-statuses` (#146, the U1041 rule of AUR3), #34 CBTRN03C (#143), #14 COTRTLIC (#144,
  60 of 60 scenarios), #41 CBIMPORT (resumed after #133); #13 and #25 released "May go on". Stopped: #27 COACTVWC,
  3 of 34 scenarios red because the record defaults stated in prose never reached `given` (AVR1). `main` green
  after both waves (run 46798950623).
- Queue: **54 units done of 79, 27 of 44 programs translated**; ready #13, #25; stopped #27.
- What the two waves show for the paper: (a) a stop for a missing shared part is absorbed by the loop in one
  wave, with no person (stop in wave 9, shared unit and release in wave 10); (b) only a defect of what judges
  the agents stops the loop, and it is the third of the same kind (LR1, TLR1, AVR1): scenarios written before the
  rule "a convention is a file, not a sentence"; (c) COBTUPDT has 21 scenarios and none can be set up (INPFILE has
  a text layout), so only the agent's own 12 tests judge it: recorded as owed (TUR2), with the 54-against-53 bytes
  of INPFILE in `data/stores.json` and the false MISSING of `queue.py review` on the word "transcript".
- Correction made by this session (AVR2): pull request #147, `given-defaults.json` for COACTVWC, 33 values. Proof
  with the agent's branch on top: 30 passed, 4 cannot be set up, 0 failed; before 27/4/3. When it is merged, #27
  gets "May go on" and the loop is launched again.

### Wave 11 done; COPAUS2C stopped on its scenarios; the review's fix failed its proof and was narrowed (2 Dec, 05:25Z)

- #147 (AVR2) went green and was merged at 03:33Z by the agent that opens the wave (a pull request no agent of the
  run opened is reviewed first, as the skill says); this session gave #27 "May go on" so that it entered wave 11.
- **Wave 11** (one launch, 14 agents, 107 min, **28.93 USD**; attached with `attach_wave.py --wave 11`: 7 files,
  21.83 USD): merged #13 COTRTUPC (1,702 COBOL lines, 63 of 63 scenarios, pull request #152), #25 COACCT01 (#149),
  #27 COACTVWC (#148), #35 CORPT00C (#150; its first full run failed on the rule `collation-in-core`, a
  `String.compareTo`, corrected by the agent), #50 PAUDBUNL (#151; its 15 scenarios still cannot be set up, judged
  by 4 integration tests only). Stopped: #49 COPAUS2C (PS2R1). Queue: **59 units done of 79, 32 of 44 programs**.
- Resumed units are cheap, as the stop protocol intends: COACCT01 247 s, COACTVWC 173 s after the correction.
- PS2R2 (pull request #153): the review proposed to apply a program's stated commarea defaults to the commarea
  entered by a link too. Run against every translated program, that turned two scenarios of COCRDLIC red. The
  change was narrowed to a section `link` of its own, used by COPAUS2C alone: then 7/3/0 for COPAUS2C and every
  other program green. For the paper: a correction of the judge is itself judged by the programs already
  translated, and here that is what caught a wrong generalisation proposed by a reviewer agent.
- Owed, noted by the reviews of the wave: GR3 (a broker failure after the commit in `Region.run`, to be cut as a
  small unit of the online module); PAUDBUNL and COBTUPDT judged only by their own tests.
- Loop launched again at 05:25Z (`maxWaves` 4).

### Wave 12 done; the loop meets the judge's defect that waits for the user (2 Dec, 07:05Z)

- #153 (PS2R2) green and merged at 05:39Z; #49 released and taken by wave 12.
- **Wave 12** (15 agents, 96 min, **36.09 USD**; `attach_wave.py --wave 12`: 10 files, 24.67 USD): merged #49
  COPAUS2C (#155, resumed in 183 s), #52 PAUDBLOD (#156; 3 of 18 scenarios runnable, the child path untested),
  #154 `online-broker-failure` (#159, GR3 paid: a broker failure after the commit no longer undoes the task's
  outcome), #36 CBACT04C. Stopped: #28 COACTUPC (the copybook CSUTLDPY calls CSUTLDTC, which lives in the module
  transactions: a shared part to move, AUPR1; AUPR2 notes that the inventory does not see CALLs inside copybooks)
  and #33 COBIL00C (BPR1). Queue: **63 units done of 80, 35 of 44 programs**.
- BPR1 is the fifth defect of the judge found by the agents, and the first found by a reviewer on a green pull
  request: `compareScreen` ignores `then.screen.sends`, so 60 runnable scenarios pass without their screens being
  compared. It is the same gap HR2 measured and corrected in the branch that waits for the user (BPR2): this
  session does not commit it and does not rewrite it. COBIL00C, COPAUS0C and COPAUS1C wait; the rest goes on.
- For the paper: the agent of COBIL00C wrote in its own pull request that the harness did not compare what its
  scenarios stated, and the reviewer refused to merge a green pull request for that reason. Green was not taken
  as proof.
- Loop launched again at 07:05Z.

### Wave 13 done; two corrections of the judge delegated, the loop goes on (2 Dec, 08:00Z)

- **Wave 13** (10 agents, 52 min, **20.40 USD**; `attach_wave.py --wave 13`: 6 files, 12.39 USD): merged #160
  `shared-date-routines` (#162: CSUTLDTC and CEEDAYS moved to the shared core, what COACTUPC's stop owed; cut and
  opened by `next-wave` alone) and #42 CBEXPORT (#161, 17 of 19 scenarios). Stopped: #53 CBPAUP0C before
  translating (its 26 scenarios give the SYSIN card as PARM: PUR1, PUR2) and #55 COPAUA0C after translating (14 of
  19 runnable scenarios green; the other 5 contradict the source or the rules: AAR1 to AAR4). Queue: **65 units
  done of 81, 36 of 44 programs**. On hold by BPR1/BPR2: COPAUS1C, COPAUS0C; stopped by it: COBIL00C.
- AAR1 found an error of an earlier review: DCSR1 had read `tests/cannot-set-up.json` as "listed means not
  runnable", while every scenario is listed and an empty list of reasons means runnable. Eight scenarios thought
  out of play were runnable and wrong. A reviewer agent corrected a reviewer agent, from the file.
- M80: both corrections given to measured agents in their own clones; expected values restated by Codex. The loop
  runs meanwhile on COACTUPC (4,236 lines, the largest program), CBTRN02C and COTRN02C.
- State of the night for the paper, 08:00Z: 13 waves, 36 programs; loop cost since wave 7 about 245 USD measured
  (32.5, 32.2, 75.05 for 9 and 10, 28.93, 36.09, 20.40); six defects of the judge found by agents (TLR1, IMS store,
  output not compared, DELETE on a sequential file, AVR1, PS2R1) plus BPR1, PUR1, AAR2-4 in the last two waves:
  the last third of the programs (IMS, MQ, DB2) is where the scenarios, written from the source by another model,
  meet the decisions the method took after they were written.

### Wave 14: both units stop; three corrections in flight, one merged (2 Dec, 09:15Z)

- **Wave 14** (8 agents, 37 min, **32.18 USD**, of which 14.77 the translation of COACTUPC alone; `attach_wave.py
  --wave 14`: 3 files): nothing merged. #28 COACTUPC translated (4,236 COBOL lines), 162 of 164 runnable scenarios
  green, two scenarios wrong (AUPR3: nulls sent with ERASE show the map's INITIAL `999-99-9999`, the scenarios
  expect blanks). #38 CBTRN02C translated, 6 of 7 recorded cases red on TRANFILE only: OPEN OUTPUT of an indexed
  file does not empty it in the shared core (decision BF12), while the recordings of the COBOL run show it emptied;
  a shared part, owed to `next-wave` (overturns BF12). Queue unchanged: 65 units done, 36 of 44 programs.
- This is the first wave with no merge. Every remaining program now waits on a correction: COBIL00C, COPAUS0C,
  COPAUS1C on the output comparison (the user); CBPAUP0C on #163 (merged now); COPAUA0C on the AAR pull request
  (agent still working); COACTUPC on #164 (checks running); CBTRN02C on a shared unit; COTRN02C behind them.
- PUR3: #163 read and merged, #53 released. AUPR4: Codex asked again for COACTUPC, five values, #164.
- For the paper: the last eight programs are stopped by eight different findings, none of them a translation
  that could not be written. In every case the translation existed within minutes to an hour and what failed was
  the agreement between scenarios, harness and decided rules. The cost of the tail is the cost of the judge.
- A trap met: a probe that merges an agent's old branch on a fresh `main` conflicts in the record files
  (`decision-log.md`, `issues/`), which every wave touches. The code merges cleanly; the run of the gate was valid,
  the conformance step was not. Records written by many hands in one file are the recurring friction (M79).

### #164 and #165 merged; COACTUPC and COPAUA0C released (2 Dec, 09:50Z)

- #164 (AUPR4) green (17m22s) and merged; #28 COACTUPC released. #165 (AAR5) read, its check run again, merged;
  #55 COPAUA0C released. Measures of the two method agents attached: `method-sysin` 7.04 USD, 2,411 s;
  `method-aar` in `issues/metrics/method-aar.md.metrics.json`, 4,298 s, plus Codex 207,666 tokens.
- For the paper, from #165: the model that translates does not write expected values, but it can refute them. The
  agent ran the translation against Codex's restated scenario, found a 25-character value where the program keeps
  24, and gave the lines back to the author, who corrected it. Two models, each checking the other with the source
  as the only authority, is what kept a wrong expected value out of `main` twice in one pull request.
- The loop (launched 09:17Z) is running; it takes #53, #28, #55 as they become ready.

### The session ended while wave 15 ran; the loop relaunched on the same four units (2 Dec, 10:45Z)

- The Claude Code process that ran the loop ended at some time after 09:50Z (not measured; the workflow has no
  completion record). Wave 15 had been opened by `next-wave` (`issues/waves/15.md`: a new shared unit #166
  `shared-indexed-open-output` for CBTRN02C's stop, and #53 CBPAUP0C), and its two agents died with it: no branch
  for #166, the clone of #53 only brought up to date. Nothing half-written reached `main`, which is green
  (`33dd8e6`). `attach_wave.py --since 09:17Z` finds no agent of that run: what the interrupted wave spent is
  **not measured**.
- Recovery: #166 and #53 relabelled `ready`; the loop launched again with the four ready units given by hand
  (`units`: #166, #53, #28, #55), so `next-wave` is not run twice for the same wave. For the paper: the queue on
  GitHub and one clone per unit made the interruption cost only the time lost; no state lived in the session.
- Queue at relaunch: 65 units done of 82, 36 of 44 programs; stopped #33 (waits for the user's word on the output
  comparison) and #38 (waits for #166); on hold COPAUS1C, COPAUS0C.

### The user's word on the output comparison; committed and under its full run (2 Dec, 10:55Z)

- The user, back: "ok procedi e sistemiamo e riprendiamo con la finalità di chiudere la migrazione", then "sistema
  anche le cose che aspettano me" (M81). The branch `method-harness-output` is committed (the agent's own message),
  rebased on `main`: 14 programs and five corrections of the judge were merged since it was written, and only the
  generated file conflicted. Its full run is going, with the loop's four agents on the same machine.
- Human time for the paper: the branch waited from about 01:40Z to 10:50Z, some nine hours, for one sentence. In
  that time three programs queued behind it. The refusal came from the permission system, not from a review.

### The output comparison is on `main`; nothing waits for the user any more (2 Dec, 11:15Z)

- #169 merged (BPR3). The full run on the rebased branch found exactly the two red scenarios the agent had
  predicted ten hours earlier, plus one of COMEN01C that stated nothing comparable. 14 programs translated while
  the harness did not compare screens' sends, and all 14 pass now that it does: the false-green risk BPR1 named
  (60 scenarios) did not hide a wrong translation among the merged programs.
- COBIL00C is the first program the comparison judges before merge: 28 of 30, two scenarios disagree with the
  translation on how many SENDs are made. Released to its agent with both cases.
- The hold on COPAUS0C and COPAUS1C is lifted. Every one of the eight remaining programs is now either in the
  loop's hands or waiting only for a unit the loop is working on.

### Wave 15 done; one more correction of two scenario files; loop relaunched (2 Dec, 11:45Z)

- **Wave 15** (the relaunch on four units; 6 agents measured, **6.04 USD**, 57 min): merged #166
  `shared-indexed-open-output` (#170: OPEN OUTPUT of an indexed file empties it, decision BF12 overturned from the
  recordings; with it CBTRN02C passes 7 of 7). #28 COACTUPC sent back (AUPR5): its pull request #167 is green on
  parity, red on conformance, because a unit test reads the legacy, which the build service does not mount; for
  its agent. #53 CBPAUP0C translated, stopped on its scenarios (PUR4, PUR5). #55 COPAUA0C: pull request #168 green
  on a base older than #169; the reviewer brought it up to date before merging and one scenario went red (AAR6,
  AAR7), and wrote AAR8: green checks older than a merged change of the judge are not a proof.
- PUR6 (pull request #171, by this session, by script): CBPAUP0C's counters in the measured ten-digit form (54
  strings; the review had counted 48), one unreached forced response dropped, two correlation ids of COPAUA0C cut
  to 24. With both agents' branches on top: CBPAUP0C 22 passed / 4 cannot be set up / 0 failed, COPAUA0C 19 / 11 /
  0; 38 programs green in that probe.
- For the paper: the eight-digit counters are a case where the scenarios' author reasoned from the manual and the
  method's oracle is a measured run (SMT4). Neither form is what z/OS prints (sign overpunched); the method judges
  against its reference runtime and says so. This limit belongs in the threats to validity.
- AAR8 is owed to the method: `review-unit` must re-run checks when `main` changed `tests/`, the parity tests or
  `tools/` after they ran. Not yet written into the skill.
- Correction of an earlier entry: the merge of #169 was at 11:13Z, not 12:10Z.

### Wave 16: 38 programs; the last correction COBIL00C needs is in review (2 Dec, 12:50Z)

- #171 (PUR6) green (16m38s), merged; #53 and #55 released.
- **Wave 16** (9 agents, 49 min, **10.86 USD**): merged #38 CBTRN02C (#172, resumed in 174 s after #166) and #28
  COACTUPC (#167, after AUPR5's correction: the copybook comparison became an integration test). Stopped: #33
  COBIL00C, whose two red scenarios state `prefix_only` and the harness ignored it (BPR4). Queue: **68 units done
  of 82, 38 of 44 programs**. `main` green (`486db88`).
- BPR5: #173 by this session, the proof shown red and green, COBIL00C 30 of 30 on top of it.
- COACTUPC, the largest program (4,236 lines), in numbers for the paper: first run stopped in 227 s on a missing
  shared part; translated in the second (14.77 USD), 162 of 164; two scenarios corrected by their author; sent
  back once for a test that read the legacy; merged in wave 16. Four passes of an agent, one human sentence none.
- Loop launched again at 12:47Z for #53, #55 and what `next-wave` can open (COTRN02C, COPAUS0C, COPAUS1C,
  the batch units).

### #173 merged; 41 programs; the replay from zero waits for the user (2 Dec, 13:45Z)

- #173 (BPR5) green (16m45s), merged; #33 COBIL00C released. At 13:38Z the queue says 71 units done of 83, 41 of 44
  programs, `main` green (`98a98be`); the loop launched at 12:47Z is still running, so which units it merged is
  read at its notification. Seen meanwhile: #44 `batch-job-runner` stopped; pull request #158 red on its full run
  after it was brought up to date.
- The user asked what is left after this run. Given: the last three programs; the final units (batch runner and
  jobs, queue edges, end-to-end); the M55 criterion (clean clone, application running, batch cycle); step 9; the
  debts of the night; the replay from zero; cleaning local paths before any publication.
- M82: the replay from zero is started only when the user asks.

### The user asks whether the approach is solid; the assessment given (2 Dec, 13:55Z)

- Given as this session's judgement, not as a result. Solid: the judge is separate from the translator (scenarios
  by another model, harness with proofs that fail), stops are results, a wrong correction is caught by the programs
  already translated (PS2R2), state lives in the queue and the clones (the interrupted session lost only time).
- Weak, to be said in the paper: the oracle is a GnuCOBOL run and scenarios read from the source, never a z/OS
  run; online, IMS, MQ and DB2 behaviour is judged against scenarios nobody executed on the legacy; several
  programs are judged mostly by tests their own agent wrote (PAUDBUNL, COBTUPDT, PAUDBLOD); the scenarios needed
  about a dozen corrections in the last third, each cheap, but a sign that step 6 should carry its conventions
  as data from the start; one case only (CardDemo), so "scalable" is argued, not shown; the end-to-end run and
  step 9 are still ahead and are the real test.

### Wave 17: 42 programs of 44; four stops, three corrections under way (2 Dec, 15:10Z)

- **Wave 17** (two waves of the loop, 23 agents, 2h03m, **40.41 USD**): merged #39 COTRN02C (#175, 52 of 52 at
  the first run, 564 s), #53 CBPAUP0C (#174), #55 COPAUA0C (#168), #33 COBIL00C (#158, after #173) and the new
  shared unit #176 `shared-table-records` (#177, opened by `next-wave` from the stop of #44). Queue: **73 units
  done of 83, 42 of 44 programs**; `main` green (`a19823c`).
- Four stops, none a translation that could not be written:
  - #44 `batch-job-runner`: needed the loader's table codec in the shared core (JRR1). Answered inside the same
    run by #176; released by this session, loop relaunched for it at 14:55Z.
  - #56 COPAUS0C: translated (976 lines), 29 passed / 7 cannot be set up / 5 failed; the five give CUSTDAT and
    ACCTDAT rows with only the key and expect blanks (PS0R1, the defect of AVR1 again; its scope count had missed
    this program).
  - #54 COPAUS1C: stopped before code on three facts (PS1R1): `{"hex"}` commarea values reach the program as
    JSON text; five PF5 scenarios expect a LINK transfer where the task ends with RETURN TRANSID; no rule for a
    forced LINK.
  - #62 `online-queue-edges`: `MqCalls` ignores the syncpoint options (QER1); the reviewer found what the stop
    missed (each MQ program issues SYNCPOINT inside its loop) and chose a different design from the agent's.
- M83: the three corrections in parallel. PS0R1 by this session: `tests/scenarios/COPAUS0C/given-defaults.json`
  (ACCTDAT 11 fields, CUSTDAT 17), `defaults --verify` 260 missing then 0, the count the reviewer gave; probe
  with the agent's branch running. PS1R1 and QER1 by one Opus agent each, in `.agents/method-ps1r1` and
  `.agents/method-qer1`.
- For the paper: the fourth time a convention the author stated in prose did not reach `given` (LR1, TLR1, AVR1,
  PS0R1); each costs one wave of delay for one program. The stops of this wave cost 15.71 USD of agents whose
  files are not on `main` yet (stopped branches).

### Three corrections merged, four units released; GitHub stops running the checks (2 Dec, 15:50Z)

- #178 (PS0R2, this session) green and merged. #179 (QER2, agent, 4.24 USD, 31 min) and #180 (PS1R2, agent,
  11.58 USD, 40 min, council of 259 s with the author, no disagreement) read and merged (M84). Released: #62,
  #54, #56.
- **Wave 18** (the loop of 14:55Z, #44 alone, 42 min, 3.32 USD measured by the loop; the implementing agent's
  9.23 USD is in its transcript, its file not written): the agent wrote the runner (commit `437a8f0`, 25 files,
  3,136 lines, `JobRunnerIT` 13 of 13) but its turn ended with `tools/ci.sh` still running in the background, so
  nothing was pushed (JRR2). Not a defect of the method's content, a defect of how an agent waits: released with
  the instruction to run the proof in the foreground. Owed to the skill: say it there.
- **Blocker (M85).** From 15:32Z GitHub does not start the jobs: "The job was not started because recent account
  payments have failed or your spending limit needs to be increased". The run on `main` after #180 shows as
  failed with zero steps; the two before it were cancelled by the next push, as usual. The loop stopped on "main
  is not green". No pull request can be judged until the account is fixed. Local full run of `main` (`1afcc0a`)
  started to know its real state. The user is asked.
- State: 73 units of 83, 42 of 44 programs; ready: #44, #54, #56, #62. Spent since 14:50Z: 28.35 USD.

### The user asks whether the Actions billing setting is per repository (2 Dec, 15:55Z)

- Answered from what is known of GitHub's billing, not verified on his account: minutes and spending limit belong
  to the account that owns the repository, not to one repository; private repositories draw on the same monthly
  quota, public ones on standard runners do not. Fact for the paper: a private repository makes the method's
  checks a metered cost (about 16 minutes a run, some tens of runs a day in the last waves).

### Asked to make the repository public; what would be exposed, and one question back (2 Dec, 16:05Z)

- The user chose the third way out of the billing block: public repository, without the paper files, `CLAUDE.md`,
  `INSTRUCTIONS.md` "etc.". M86: scan made before anything is published (results in the row); the question of the
  history put to him, since a public repository is copied and indexed and cannot be taken back.
- The first local run of `main` (`1afcc0a`) failed in `TerminalGatewayIT` with `ClassNotFoundException:
  ...COPAUS0C`: a registration left in `target/` of my clone by the probe of PS0R2 (the probe merged the
  agent's branch, the build output stayed). Not a failure of `main`: a clone used for a probe is not clean.
  Build output removed, run started again. For the method: `tools/ci.sh` trusts `target/`; a probe needs a
  fresh clone or a clean.

### Repository public; the checks run again; loop relaunched on the four units (2 Dec, 16:12Z)

- M87: the user refused the question and said to publish as it is and go on; the clean rebuild comes before the
  repository is announced. Public since 16:10Z. GitHub starts the jobs again (Actions is free on public
  repositories): the block of M85 lasted 38 minutes of checks, about an hour of the session.
- Loop launched at 16:12Z with #44, #54, #56, #62. A clean local run of `main` is also going.
- For the paper: the method's acceptance depends on a hosted runner; 100 runs of 16 minutes in a day used up a
  private account's quota. Say it in the cost section, with the two ways out (public repository, own runner).

### Wave 19: all 44 programs translated (2 Dec, 17:30Z)

- `main` at `1afcc0a` green on GitHub after the repository became public, and green in a clean local run (994
  tests, 0 problems): #178, #179, #180 hold together.
- **Wave 19** (the loop of 16:12Z, 14 agents, 73 min, **7.76 USD**): merged #56 COPAUS0C (#181, 34 passed / 7
  cannot be set up / 0 failed), #54 COPAUS1C (#183, 33 of 33 runnable at the first run after PS1R2, 828 s),
  #62 `online-queue-edges` (#184, the region now delivers MQ work through the unit of work, `QueueEdgesIT` 5
  tests) and #44 `batch-job-runner` (#182, `JobRunnerIT` 13 tests, the proof run in the foreground this time).
- **Queue: 77 units done of 83; 44 of 44 programs translated.** The last program entered about 26 hours after
  the first wave of the migration proper. Left: `batch-external-edges` (#45, stopped), `batch-dataset-jobs`,
  `batch-internal-reader`, `batch-jobs-ims-db2`, `batch-schedule`, `end-to-end`.
- Stop of #45 (EER1): the unit needs a pinned FTP test image and two libraries Boot does not manage; the
  allow-list and `compose.yaml` are protected, so the change is the orchestration's. Being made in
  `.agents/method-eer1`: digest checked with `docker buildx imagetools inspect`, both versions found on Maven
  Central; `conformance/check.sh` seen red without the lock line (rule `base-images`) and red without the
  allow-list lines (rule `spring-boot`).
- For the paper: of the 44 programs none was left untranslated and no stop was a translation an agent could
  not write; every stop was the judge (scenarios, harness), a missing shared part, or a protected file.

### The checks of the method PR never started: three hours lost waiting (2 Dec, 20:40Z)

- PR #185 (EER1) was opened at 17:12Z and no run of `checks` ever started for it: zero check runs on its
  commit, GitHub status all green, the last run of the repository the one on `main` at 16:42Z. The event was
  lost on GitHub's side (the first PR opened after the repository became public; cause not known).
- My wait looked only for a `pass` or `fail` line of `tests-conformance-parity`, so a check that never starts
  kept it waiting for ever: about 3 h 20 min of calendar time with nothing running, seen only when the user
  asked where we were. Closing and reopening the PR at 20:33Z started the run.
- Owed to the method: a wait on a check must also end when no run exists for the commit after a few minutes,
  and say so. Lost time, to be counted as such in the paper.

### EER2 merged, #45 released, loop relaunched (2 Dec, 20:46Z)

- PR #185 green in 9 min 57 s once its run existed; merged at `bb3dda7`. #45 has its "May go on" and is `ready`.
- Loop relaunched (up to 4 waves, 5 units a wave) on the six units left; next wave is 20.

### Wave 20: the external edges are in, and `main` is red for a reason nobody can see (2 Dec, 22:35Z)

- Wave 20 (14.24 USD, 89 min): #45 `batch-external-edges` merged with PR #186 (`ExternalEdgesIT` 6 tests, the FTP
  PUT against a real server, the PDF with PDFBox; the layout parity of the PDF declared unresolved). 78 of 83.
- The loop stopped on "main is not green": two conformance rules failed on GitHub and the parity step gave no
  report, on a commit that is green locally and was green on the rerun of the PR. Intermittent, cause unknown.
- The checks could not say which rules: `ci.sh` shows the last six lines only and the log artifact was empty
  (dot files). Corrected in PR #187 (EER5); `main` rerun in the meantime.
- For the paper: a check that fails without saying why costs a full round each time; the agent of #45 saw
  both defects and could not touch either file, which is the protection working and also its price.

### `main` green again, cause of the red still unknown; loop relaunched (2 Dec, 22:50Z)

- The rerun of `main` at `0cde8ae` failed a second time; PR #187 (EER5) was green and is merged (`ba6f432`); the
  run of `main` that followed is green (21 rules, 0 failed, gate 44 of 44). So the commit of #186 failed
  three runs of five on GitHub and never locally. The next red run will name its rules and keep its logs.
- Loop relaunched on the five units left (wave 21 next).

### Wave 21, and the red of `main` has a name (3 Dec, 00:10Z)

- Wave 21 (65 min): #58 `batch-dataset-jobs` merged with PR #188 (the 15 define and refresh jobs, IEBGENER, SDSF,
  the IDCAMS functions; `DatasetJobsIT` 12 tests, two mutation runs red). 79 of 83. Owed, noted on #64: nothing
  in the product puts the sample `.PS` files on the datasets volume.
- `main` red again after the merge, and this time the log says why (EER5 paid back on its first use): the FTP
  container of the test of #45 dies after its first session, about one run in two, on GitHub only (EER6).
- An agent fixes the container setup; the proof asked is five green runs in a row on one commit.
- For the paper: an intermittent test entered `main` because one green rerun was accepted as the answer to an
  unexplained red, by the agent and by the review. The rule owed: an unexplained red is not cleared by a rerun.

### The FTP server died of its own PID: fixed, with a proof that could fail (3 Dec, 01:40Z)

- `main` went green on the third rerun (00:14Z) and the loop was relaunched on the four units left (wave 22).
- PR #189 merged (EER7). The agent first made the test say why it fails, then caught the failure on GitHub with
  the container's exit code 139, then reproduced it locally without the test: vsftpd as PID 1 crashes when it
  reaps an orphan. One line fixes it (an init process as PID 1). Five green runs in a row on one commit.
- The agent took 100 minutes, most of them waiting for seven runs of the checks. My hypothesis was right in
  kind (PID 1) and it did not take it on my word: the evidence is its own.
- For the paper: the whole episode (EER5 to EER7) cost about four hours of calendar time and five red runs of
  `main`, for one missing `--init`. What made it short in the end was a failure that reports its own state.

### Waves 22 to 25: every batch unit is in; the last unit found that the product did not build (3 Dec, 04:10Z)

- One run of the loop, 3 h 39 min, 47.50 USD, `main` green after each wave (the fix of EER7 held):
  wave 22 #59 `batch-internal-reader` (PR #190, `InternalReaderIT` 5 tests), wave 23 #60 `batch-jobs-ims-db2`
  (PR #191, `ImsDb2JobsIT` 9 tests; DBPAUTP0's unload step ends S806, stated), wave 24 #61 `batch-schedule`
  (PR #192, the 12 chains, `ScheduleIT` 16 tests). **82 units of 83.**
- Wave 25, #64 `end-to-end`: stopped. On a clean checkout the images do not build: `.dockerignore` drops
  every `.md`, `CONTEXT.md` included, and the architecture test run inside the image build fails. No check
  ever built an image; the images on this host were days old. With the one line added locally the agent's
  `run.sh` ended `end-to-end: OK` in 222 s (batch cycle against the recordings, the online path, the job
  CORPT00C submits), and a mutation gave 5 differences.
- Method change E2ER2 (PR #193): the line, and the full run of the checks now builds the images. Seen red
  without the line and green with it, by me, on a clean clone.
- Owed after it: bring the branch `end-to-end` up to date and open it as a pull request unchanged; copy
  E2E1-E2E8. Then the closing criteria of M55. Findings of the agent kept for then: the datasets volume
  starts empty, the batch application has no clock setting, `compose run` reruns the loader.

### E2ER2 merged, the last unit released (3 Dec, 04:12Z)

- PR #193 green in 14 min 56 s with the new fourth step (the images build on the runner) and merged at
  `c11a1f7`. #64 has its "May go on" and is `ready`; loop relaunched for it (wave 26).
- Not measured apart: how much of the 14 min 56 s is the image build (earlier full runs took 10 to 14 minutes).

### The migration is closed: 83 units of 83, the application runs from a clean clone (3 Dec, 05:35Z)

- Wave 28 (71 min, 6.03 USD): #64 `end-to-end` resumed after E2ER2, PR #194 merged at `7d10292`; `run.sh`
  `end-to-end: OK` with 83 comparisons, rerun by the review on a clean clone (E2ER3). `main` green.
- `tools/queue.py status`: 83 done of 83, 44 of 44 programs translated; no issue and no pull request open.
- Closing check by the orchestration (M88): fresh clone of the public repository at `d390864`,
  `docker compose up -d --build --wait` exits 0 in 26 s (layers already built on this host; a cold build not
  timed), four services healthy, loader exited, UI 200 on `http://localhost:8080`. Left running for the user.
- Since the relaunch of 2 Dec 20:45Z: waves 20 to 28, 76.04 USD by the loop, 4.55 USD the agent of EER7; five
  method changes by the orchestration (EER2, EER5, E2ER2 as pull requests; EER7 through an agent).
- **Not done, and not started on my own:** the replay of the method from zero (M82, on the user's word only);
  the clean rebuild of the repository before it is announced (M87).
- **Owed to the method** (none blocks the result): a wait on a check ends when no run exists for the commit;
  an unexplained red is not cleared by a rerun (into `implement-issue-2-java` and `review-unit`); "run the
  proofs in the foreground" and AAR8 into the skills; the import change that retires the loader adapters
  (I15); the letters-to-spaces duplication (AUPR6); the private `isNumeric` copies; a bounded run for the four
  endless CBPAUP0C scenarios; the README still says the loop is "not tried yet".
- **Owed to the product, found by the end-to-end unit and handled only in its `run.sh`:** the datasets volume
  starts empty; the batch application has no clock setting; `compose run` with dependencies reruns the loader;
  the image tags are shared by the working copies of a host; DBPAUTP0's unload ends S806 (IJ3); the layout
  parity of the statement PDF is unresolved (EE); an optional compose service for the internal reader (IR6).
- **Limits for the paper:** the oracle is GnuCOBOL, not z/OS; the online, DB2, IMS and MQ programs are judged
  by scenarios derived from the source, not by execution; PAUDBUNL, COBTUPDT and PAUDBLOD mostly by their own
  tests; one case only; the checks ran on hosted runners of a public repository.

### The user asks whether step 9 is finished too (3 Dec)

Asked by the user after the closing summary. Step 9 is `implement-issue-2-java` (one issue of the queue to a pull
request). Checked again: `gh issue list --state open` and `gh pr list --state open` both return 0; the queue holds 83
units of 83, each carried to a merged pull request by that skill. Answer given: yes, step 9 is finished, and it is the
last step of the method. Not done and not started: the replay from zero (M82) and the clean rebuild of the repository
(M87); the owed items of the closing entry stand as they are.

### The user tries the application: admin sign-on and the user list (3 Dec)

The user asked how to sign on as administrator and use List Users on the stack left running. Checked on that stack,
through the region API (`/api/terminals`, then three key presses): `CC00` + ENTER shows the sign-on map; `ADMIN001` /
`PASSWORD` + ENTER reaches the admin menu (COADM01C, CA00); option `1` + ENTER reaches the user list (COUSR00C, CU00)
with the 10 users of the sample data (5 of type A, 5 of type U). Not checked: the same path by hand in the browser.
Seen on the way: nothing in the terminal page tells a first-time user to type `CC00` on the clear screen; it is written
only in `destination/ui/README.md`. Owed to the product, not blocking.

### Correction: step 9 of the plan has not run; three answers for the paper session (3 Dec)

- **My answer on "step 9" was wrong.** The plan (table "Planned steps of the method") counts from 0: 8 is the
  implementation, 9 is the sampled adversarial review with the totals of time and cost (design in M75, no skill, never
  run). I answered from the skill descriptions, which count from 1 and call `implement-issue-2-java` the ninth step.
  M88 did not name step 9 among what the closing leaves out. Corrected by M89; told to the user.
- The paper session asked three things through the user. Checked before answering:
  1. *GitHub permissions.* `gh pr list --state all`: 111 pull requests, all opened and merged by the one account of
     the user; 83 issues by the same account; one collaborator; `main` is not protected and has no rulesets
     (`gh api .../branches/main/protection`: 404; `/rulesets`: `[]`). So the separation between who translates and
     what judges is held by the check `tools/protected_paths.py` in the workflow and by the review that reads the
     checks before merging, not by permissions. The check is skipped for a pull request labelled `method`
     (`checks.yml:22`; 27 merged), and the label is put by the same account. Not required by GitHub: no required check.
  2. *Final adversarial review.* Not run, not written (M75 as it stands; M89).
  3. *Added units and data-access units* (`issues/plan.json`: 44 program, 32 added, 7 data). Data: the command is
     `tools/ci.sh` with no program name, green before any work; the issue says the unit "is judged by the programs
     that use it" and asks the agent for integration tests of its own. Added: true for the 16 that are not shared
     units (a test class written by the same agent must exist, run at least one test and have no failure; `ui-terminal`
     and `end-to-end` run a script of their own). The 16 shared units are different: their command names programs
     already translated, whose parity tests existed before and must stay green, and half of them also require that
     the local copies are gone.
- Not done: the step 9 skill; the totals; one numbering for the steps.

### Step 9 written and started: the adversarial review on a sample (3 Dec)

The user said to proceed. Done so far:

- **Skill `adversarial-review`** (M90), from the design of M75: the run (sample, one agent per program, report,
  totals) and the review of one program (three deliberate breaks, one at a time, that the tests of the program must
  catch; where the legacy runs, three to five invented inputs, legacy against translation). `scripts/sample.py` drew
  8 of 44 programs; `scripts/report.py` counts from the `review.json` files; `tools/workflows/adversarial-review.js`
  starts one agent per program, four at a time. In pull request #195, labelled `method`.
- **Totals** (M91): `tools/totals.py` and `tools/attach_left.py` written. 47 of the 56 metrics files left without
  tokens now hold them. First trial of the totals, before step 9: 773.06 USD in 243 metrics files, 45.6 h as the sum
  of the durations, 4.5 days of calendar; the two lines from the transcripts are still to be redone with the right
  start (the first trial counted six agents of the earlier experiment).
- The numbering: the skills count from 1, the plan from 0. The new skill says both ("tenth and last step, step 9 of
  the plan"). The older descriptions are not changed.
- Not done yet: the eight reviews; the report; the totals with step 9 in them; the issues for what is found.

## 2026-12-03, 12:30 UTC: step 9 run and closed: the green is worth little outside the shipped inputs

- The run: workflow `tools/workflows/adversarial-review.js`, eight agents (Claude Opus 5.5), four at a time, from
  10:27 to 11:48 UTC (81 minutes; the estimate given to the user was three hours). Pull requests #197 to #204, each
  touching only `adversarial-review/<PROGRAM>/`, checks green, merged by the orchestration session. Cost of the
  eight agents 29.92 USD, attached to their metrics files from their transcripts.
- What they recorded: 24 deliberate breaks, 3 caught and 21 survived; 20 invented inputs on the four programs
  that can be run, 14 same, 4 different, 2 not comparable; 25 findings.
- Repeated by the orchestration session before anything counted (`adversarial-review/verification.md`, 31 runs of
  `tools/ci.sh --quick`, script kept in the scratchpad, not in the repository): the 21 survived breaks survive;
  the 4 differences repeat; of the 3 caught, one is caught by a parity test (CBACT03C, alternate index) and two
  (CODATE01) only by `QueueEdgesIT` of module online. With the run the skill prescribes: 1 of 24 caught.
- Two defects of the migration, by execution of the legacy: a record DISPLAYed with its FILLER shown as spaces
  (CBACT03C, CBCUS01C; #205), and records with non-numeric bytes in a numeric field refused by the loader where
  the legacy reads them (#206, a limit of the data model). Both invisible on the shipped data.
- Four holes of the scenario harness, read on its code: an empty `data_changes` asserts nothing (#207), text of
  an online program in `output_contains` is not compared (#208), `sqlEquals` strips text (#209), `given.platform`
  rejects scenarios whose condition the program never reads (#210). One doubt on the reference: the runtime
  orders keys in ASCII (#211). The test holes of each program: #212 to #219, one issue per program (M92).
- Defects of the step itself: the review of CBACT03C recorded for two breaks the diff of another program
  (CBTRN02C); they were made again by hand from their description. One repetition (CBCUS01C break 1) was red the
  first time on a case that should not have been there and green the second; cause not found. `totals.py`
  counts only tracked metrics files: the step's own file has to be added to the index before the totals are run.
  Owed to the skill: the agent checks that each recorded diff touches the file it names; `--quick <module>` does
  not run the tests other modules hold for the program (CODATE01), so "caught" needs the module named.
- Totals (`totals.md`, M91): 252 metrics files, 49.9 h of summed durations, 808.05 USD; agents with no metrics
  file 99.76 USD (79 agents); conversation of the orchestration session outside the measured steps 270.19 USD;
  everything measured 1177.99 USD; calendar 2026-11-28T17:02Z to 2026-12-03T12:20Z, 4.8 days. Not measured: the
  tokens of Codex (14.4 h of its work), the person's time, the minutes of the hosted runners.
- Nothing was corrected (M90). Said to the user, who asked whether the holes of the judge get corrected: yes, as
  a change of the method after this step; first the three checks of the harness, then the count of scenarios
  that turn red, reported before any translation is touched (M93).
- For the paper session: its point 2 (adversarial review "designed, not run") is no longer true; the numbers
  above replace it.

## 2026-12-03, 15:00 UTC: the scenario harness tightened; 2 of 1144 scenarios turn red, no translation among them

- Asked by the user ("ok procedi") after M93. Branch `method-harness-holes`, pull request #220 (label `method`).
- #207: every table of the product is digested before the program runs and when the scenario is compared; a table
  that changes and is not stated in `then.data_changes` is a difference. Applies to the 994 scenarios that have the
  key (898 of them state `[]`); the 150 without it are not judged on the data. #209: text of a VARCHAR column is
  compared with its blanks. Two proofs added, both green with the other 1056.
- First run lost to a compilation error of mine (a variable named twice).
- Measured on the translations as they are: 2 scenarios red (`COTRTLIC/update-positive-warning-is-unhandled`,
  `COTRTUPC/update-positive-warning`). Both force SQLCODE +1 on an UPDATE and say in the response's detail that
  no data changes; `ExecSql` performs a statement answered with a warning, as DB2 does, so the row changes. The
  scenario states a condition no test can create: both are now "cannot be set up" (126 to 128), M96.
- Checked that the tighter harness sees the two breaks that showed the holes: COACTUPC break 3 fails
  `account-rewrite-fails`; COTRTLIC break 3 fails three scenarios.
- #208 not changed in the harness (M95): of 238 strings, many are DISPLAY lines or prose; the remedy is in the
  scenarios. Commented on the issue.
- Not done: the merge of #220 (its checks run); #205, #206, #210, #211 and the test holes #212-#219.

## 2026-12-03, 15:08 UTC: after step 9: cases promoted, #205 given to an agent

- Asked by the user what comes next; the order said to him: merge #220, promote the invented cases, #205, #206.
- Pull request #221 (`method`): the 14 invented cases that legacy and translation answer the same are copied to
  `references/cases/` (CBTRN02C 5, COBSWAIT 4, CBACT03C 2, CBCUS01C 3), each recorded again from the legacy
  first: outputs equal outside the volatile bytes; `result.json` and `coverage.json` of the CBTRN02C cases now
  carry the case name without the `adv-` prefix the review used. `references/missing-coverage.*` not regenerated.
- #205 given to one agent (Claude Opus 5.5, clone `.agents/finding-205`, metrics `finding-205`): fix the two
  programs, copy the two `filler-not-spaces` cases unchanged, list the same pattern elsewhere without fixing it,
  pull request not merged and not labelled (the orchestration session checks the copied cases and labels it).
- Waiting: checks of #220 and #221; the agent of #205. Not started: #206 (decision owed), #208 scenarios, #210,
  #211, the rest of #212-#219.

## 2026-12-03, 15:10 UTC: the review stays a sample (decision of the user, M97)

- Asked what follows the open work, the user was given the two ways for the 36 programs not sampled; he chose to
  declare the limit in the paper, not to extend the review.
- For the paper session: the statement to make is the one of M97, with the numbers of
  `adversarial-review/REPORT.md` and `adversarial-review/verification.md`, the result of the tighter harness
  (2 of 1144 scenarios red, no translation among them, #220) and the list of what was corrected or declared.
- Still owed after #220, #221 and #205: #206 (proposed to the user: declared as a known difference; not yet
  recorded as a decision), #208 and #210 (scenarios regenerated by Codex), #211, the rest of #212-#219.

## 2026-12-03, 15:14 UTC: one numbering of the steps; the declaration written down for the paper

- Asked by the user: keep the declaration of M97 where the session that writes the paper will find it, and make
  the numbering of step 9 coherent, in the paper's instructions and here.
- The numbering (M98): the diary, the log and the README counted from 0, the descriptions of the skills from 1
  ("Ninth step" was the implementation), which is how "step 9" came to mean two things and how a wrong answer was
  given on 3 December (M89). Now 0 to 9 everywhere: pull request #222 (`method`) changes the description of the
  ten skills, adds the row and the section of step 9 to `README.md`, and the wording of the workflow. The plan
  table above is brought up to date (step 7 was still "not yet run") and names the phase of the paper for each step.
- `paper/INSTRUCTIONS.md` (the file of the paper session, edited at the user's request, left uncommitted with
  that session's own changes): two new sections, "The steps and the phases" (the table step, skill, phase, state)
  and "The declaration on the adversarial review" (M97: what to state, with the numbers and their sources); the two
  passages that said step 9 had not run and had no skill are corrected.
- **The declaration, for whoever writes the paper**: the adversarial review is a sample (8 programs of 44) and
  is declared as a measured limit, not extended. The method guarantees parity on the cases fixed before the
  translation; on the sample 1 deliberate break of 24 is caught by the tests of the program (3 counting a test of
  another module), 4 invented inputs of 20 differ, two defects of the migration were found on inputs the legacy
  data never had (#205, #206); with the judge tightened (#220) 2 of 1144 scenarios turn red, neither for a
  translation. Sources: `adversarial-review/REPORT.md`, `adversarial-review/verification.md`, `totals.md`,
  M89 to M97.
- Waiting: checks of #220, #221, #222; the agent of #205.

## 2026-12-03, 16:15 UTC: what step 9 found, corrected or declared so far

- Merged: #220 (the tighter scenario harness; closes #207, #209), #222 (one numbering, M98), #221 (the 14
  invented cases promoted), #223 (the fix of #205).
- #221 was red at first: `ReferenceHarnessProofIT.the_cases_are_all_there` asserts the number of reference cases
  (43). Set to 57, then 59 with the two cases of #223. A count written in a proof: every promotion of a case has
  to change it. Owed to the method: say it where cases are added (`legacy-references`), or count the folders.
- #223, by an agent (Claude Opus 5.5, 542 s on its clock, 3.32 USD attached from its transcript): CBACT03C and
  CBCUS01C read each record with its `filler_bytes` through a new view of the table (`TableLayout.withFiller()`,
  `RecordLayout.characters(values, filler)`, shared core) and display them; the record types of the contexts
  are unchanged. Two unit tests that asserted the FILLER as spaces were corrected. Reviewed by the
  orchestration session: the two cases copied to `references/cases/` are byte for byte those of the review, but
  one docstring. Its branch was rebased on main and the count set by the orchestration session; merged on the
  first green of `tests-conformance-parity` on that commit (a rerun of the skipped `protected-paths` job had
  started the long job again; not waited for).
- The agent found the same pattern in CBACT01C, CBACT02C and CBSTM03B. Issue #224; two cases built and recorded
  from the legacy by the orchestration session (the legacy displays the text put in the FILLER); branch
  `finding-filler-acct-card` with the cases and the count 61; a second agent (metrics `finding-224`) fixes the
  two programs and reads CBSTM03A to say whether the FILLER reaches an output.
- Declared, not corrected (`adversarial-review/declared-limits.md`): #206 (M99) and #211; both issues closed as
  not planned.
- Still open: #208 and #210 (scenarios, to be regenerated by Codex), #212 to #219 (what the promoted cases do
  not close), #224.

## 2026-12-03, 17:20 UTC: the promoted cases proven on the breaks; one more case for CBTRN02C

- The 12 breaks of the four executed programs put back on main (after #221 and #223), `tools/ci.sh --quick`:
  **10 are now caught** (1 before the promotion): COBSWAIT 3 of 3, CBCUS01C 3 of 3, CBTRN02C 2 of 3, CBACT03C 2 of 3.
  The two left: the READ error branch of CBACT03C (no input makes the runtime return that status, R9, declared)
  and the account read by XREF-CUST-ID in CBTRN02C (no case had customer id different from account id).
- Of the first 12 runs, four clones at a time, two failed outside the program's tests
  (`AccountFilesIT.load: Failed to obtain JDBC Connection`, the intermittent error an agent had met in the
  review) and three recorded diffs no longer applied after #223; run again two at a time, two breaks of CBCUS01C
  rewritten by hand on the new code. Owed to the method: four quick runs at once on this host are too many for
  the tests of module accounts.
- New case `references/cases/CBTRN02C/xref-customer-differs`, built and recorded by the orchestration session
  (every record of the cross-reference with another existing account as customer id): the legacy posts to the
  accounts of XREF-ACCT-ID; the translation as it is passes, with break 3 put back it fails. Pull request #226
  (`method`, closes #212; count of cases 60).
- Issues closed with what closes them written in each: #213, #214 (its READ branch declared), #215.
- Open findings now: #208, #210, #216 to #219 (scenarios, for the other model), #212 (until #226), #224 (agent).

## 2026-12-03, 17:10 UTC: #224 fixed; the review round of scenarios from the other model

- #226 merged (closes #212). #225 merged (closes #224): CBACT01C and CBACT02C display the FILLER bytes of the
  record, with the shared parts of #223 and nothing new in the core. Agent: Claude Opus 5.5, 725 s on its
  clock, 3.62 USD attached. Its first run of the checks failed at the build of the images (`npm ci`, idle
  timeout of the registry) after 1077 tests had passed; the orchestration session merged main into the branch
  (count of cases 62) and the second run was green. CBSTM03B: by reading CBSTM03A the agent concludes that no
  FILLER byte of the records it returns reaches an output (everything written is a named field); not shown by
  execution; CBSTM03B unchanged.
- Review round of scenarios (#208, #210, #216 to #219), branch `scenarios-review-round`: four prompts in
  `tests/review-round/scenarios/<P>/prompt.md`, each the prompt of the first round plus the behaviours the
  review found unjudged (where to look, not the answer) and three rules of the harness the first answer could
  not know (a text is compared only as a screen field; `data_changes: []` is compared; `given.platform` only
  for what the program reads). Codex, read-only sandbox, stdin closed, four sessions: 73 scenarios
  (COACTUPC 39, COTRTLIC 22, CODATE01 6, COUSR02C 6), 483448 tokens, 1913 s summed (717 s the longest).
  `scenarios.py check`: no problem on the four programs (the 19 lines are of COPAUA0C, DBUNLDGS, PAUDBLOD, as
  before). `defaults`: 393 values added for COTRTLIC from its stated convention.
- On the translations: 72 of 73 pass, none cannot be set up. The one that fails is left out (M100, issue #227).
  Local paths in the four `codex-run.log` shortened before the commit.
- Running: the 12 breaks of the four programs put back with the new scenarios, two clones at a time.
- Not done yet: `tests/cannot-set-up.json` regenerated after the scenario was left out (it holds one entry too
  many); the pull request of the round.

## 2026-12-03, 17:31 UTC: the breaks against the new scenarios; two defects of the tools

- The 12 breaks of COACTUPC, COTRTLIC, CODATE01, COUSR02C put back with the 72 new scenarios: COTRTLIC 3 of 3,
  COUSR02C 3 of 3, COACTUPC 2 of 3 at first, CODATE01 three runs not valid.
- **`tools/ci.sh` could say OK on old reports.** In the clone of CODATE01 a `failsafe-summary.xml` with failures
  had stayed in module `online` from an earlier break; with `-Dit.test='*Parity'` Maven stopped there, the parity
  tests never ran, and the gate judged the parity reports of the earlier run: `QUICK OK`, 15 tests instead of 21.
  Fixed: the reports of earlier runs are removed before the parity step, so a parity step that does not run
  leaves none and the gate fails. Every run of today's repetitions was checked for the line of the parity run:
  the others without it had been run again or were breaks caught in step 1 by a test of the module; the counts
  given so far stand. With the fix, CODATE01 3 of 3 (each by scenarios of the round).
- **A row given after another scenario was built from the sample** (M101): fixed in the harness, with its
  proof; then COACTUPC 3 of 3. Final run: proofs green, 1148 tests passed, 0 problems, 1216 scenarios, 128
  cannot be set up.
- So: **12 of 12** breaks of the four programs judged by scenarios now fail a scenario (before: none; 2 by a
  test of the module). With the executed programs: 23 of 24 (before 1, or 3 counting the module test); the one
  left is the READ error branch of CBACT03C, declared.
- Pull request #228 (`method`): closes #216 to #219; #208 and #210 stay open for the other programs (only
  COTRTLIC's texts and CODATE01's five scenarios were done).
- Owed to the method: `Failed to obtain JDBC Connection` in a `load` of a data-access test spoiled four runs
  today, once with a single run active on the host (`Dbpautp0IT.load`, `AccountFilesIT.load`): not only load;
  cause not looked for. The `parity-tests-2-java` skill should carry the three rules of the harness given to
  the other model in this round, and the rule of M101.
- Codex in this round: 483448 tokens, not attached to a metrics file yet.

## 2026-12-03, 17:48 UTC: #228 merged

- #228 merged on the first green of `tests-conformance-parity`; #216 to #219 closed by it. #208 and #210
  commented with what was done and what stays open.
- Findings of step 9: 17 issues (#205 to #219, #224, #227); 14 closed (12 corrected, 2 declared), 3 open
  (#208, #210 for the programs outside the sample; #227 undecided).
- `paper/INSTRUCTIONS.md` (main copy, not committed: the paper session's file): new part "After the
  corrections" under the declaration, with both measures (as found: 1 of 24; after: 23 of 24) and the warning
  that the second is not a new sample.
- Owed: `adversarial-review/verification.md` and `totals.md` do not hold the afternoon yet (two agents, Codex's
  483448 tokens); `references/missing-coverage.*` after the cases added; the JDBC connection error; the count of
  cases written in a proof; the skill `parity-tests-2-java` with the rules given to the other model in the round.

## 2026-12-03, 20:20 UTC: the afternoon in the totals and in the verification; what the repetition left owed to the method

- `adversarial-review/verification.md`: new section "After the corrections", the 24 breaks program by program
  (1 of 24 before, 23 of 24 after), how they were run, the runs not valid, the two defects of the tools, the costs.
- The tokens of the other model in the review round (483448, 1913 s) recorded in
  `tests/ask-review-round.log.metrics.json`, written afterwards with `run_metrics.py` (its own duration is of the
  recording, 1 s: said in the verification file).
- `totals.md` regenerated: 255 metrics files, 815.07 USD; everything measured 1209.88 USD; calendar 5.1 days.
- Found while reading the totals: `tools/totals.py` read the tokens of external agents from a key the metrics
  files do not have, so the other model always showed "tokens not reported". Corrected in pull request #229
  (`method`), with: the number of cases taken out of the proof (M102); the rules of the harness given by hand
  to the other model in the review round, and M101, written in the prompt template of `parity-tests-2-java`;
  `adversarial-review`: two agents at a time, the diff of a break taken while in place, a run that fails
  outside the tests of the program run again. `totals.md` is regenerated once more after the merge.
- Still owed, not started (each is a run of its own, not a correction): the cause of `Failed to obtain JDBC
  Connection`; `references/missing-coverage.*` after the cases added today. Open: #208, #210, #227.

## 2026-12-03, 20:26 UTC: no replay from zero (M103); missing coverage regenerated

- The user decides: the replay from zero is not done (M103). The paper says so. What is left before the paper:
  pull request #229 and the coverage reports.
- `references/missing-coverage.md` and `.json` regenerated (`reference.py coverage`, 0.1 s: it reads the
  `coverage.json` of the cases): 9 sources with a reference; 1549 statements, 786 run by legacy data, 442 only
  by constructed cases, 321 not run, each with its reason; 10 programs without a reference by execution; exit 0.
  Before (35 cases, as in `references/commands.md`): 8 sources, 1255 statements, 594, 401, 260; 11 programs.
  `legacy-coverage.*` unchanged.

## 2026-12-03, 20:30 UTC: the clean repository: what the user wants, and two checks made (nothing changed)

- The user: the published repository holds no diary, no notes of his, no session files; it holds the skills, the
  Java and the Compose stack. Agreed with him: also `tools/` and the workflow, `CLAUDE.md` (cleaned), the outputs of
  every step, `decision-log.md`, every metrics file and the totals, `legacy/`, a README. The repository is kept
  (the paper cites issues and pull requests by number); files leave with a normal commit. Not started: it waits
  for #229 and for his word.
- Check 1, what points to the diary: 24 tracked files outside it name it (`CLAUDE.md`, `README.md`,
  `decision-log.md`, one skill, two workflows of `tools/`, the CI workflow, and reports and councils of the steps).
- Check 2, private data: every commit of every branch has the no-reply author; no e-mail address in any file or
  in the history. Local paths: 120 tracked files hold the path of the working folder (2103 occurrences, almost all
  in the logs of the other model under `tests/scenarios`), 10 hold the home folder; 8 commits of the history
  introduced such paths.

## 2026-12-03, 20:34 UTC: #229 merged; the totals closed

- #229 merged on the first green (16 min). `totals.md` regenerated with the corrected tool: 255 metrics files,
  815.07 USD; everything measured 1211.88 USD; 5.1 days of calendar; the other model 8985431 tokens in 14.9 h
  (not priced), its councils 226366.
- `paper/INSTRUCTIONS.md` (main copy, not committed): the line of the totals, the coverage with 62 cases and
  "no replay from zero" (M103) brought up to date.
- Nothing is running. Left for the user's word: the clean repository. Open: #208, #210, #227; the cause of the
  JDBC connection error not looked for.

## 2026-12-03, 22:03 UTC: a new repository for the paper (M104)

- Scan of this repository for what must not be public: no key or token (files and history of every branch), no
  e-mail address. Found: the working path (120 files), names of other folders of the user's disk in seven logs of
  the other model (it looked for `AGENTS.md` up the tree), its session ids (35 logs); also in the history.
- GitHub configuration, as found: one workflow (`checks.yml`), no secret, no webhook, `main` not protected, 58
  branches, no tag.
- The user decides (M104): a new repository `carddemo-cobol-to-java`, private for now, English throughout, with
  the key parts, the issues and pull requests exported as files, the labels created by a script. Being built
  in `.agents/clean-repo` (not tracked). This repository stays as it is.

## 2026-12-03, 22:10 UTC: `carddemo-cobol-to-java` created, private; its checks cannot run on GitHub while private

- The copy, built in `.agents/clean-repo` from `main` (`git archive`): out the diary and `paper/`; a sanitizer (kept
  outside the repository, since it holds the strings it removes) changed 132 text files: the working path to
  `<repo>` and `<workspace>`, other paths to `<disk>` and `<home>`, 101 lines listing `AGENTS.md` files elsewhere
  on the disk dropped, session ids of the other model removed, the user name in one `ls` listing. Two executables
  compiled on the host in a trial of the pre-analysis held paths: removed, with a note in their folder.
- Added: `tools/export_github.py` and its output `evidence/github/` (100 issues, 129 pull requests, one file
  each, `index.json`); `tools/github_setup.sh` (the seven labels of the queue and of the workflow; those of
  contexts and stages are made by step 7); a new head of `README.md` (how to run, how to check, what the run
  does not show, where the record is); the first lines of `CLAUDE.md`. The rules on the diary stay in
  `CLAUDE.md`: they are of the method; the README says this run's diary is not published.
- Scan of the result, every file, binaries included: none of the paths, names, addresses or key patterns.
  `totals.py` on the copy and on the original: the same table (255 files, 815.07 USD).
- One commit, no-reply author; repository created private, pushed, labels created.
- **The workflow did not start**: "recent account payments have failed or your spending limit needs to be
  increased". Hosted runners are not free for a private repository (the reason of M86). Not worked around on
  GitHub: `tools/ci.sh` is running on the copy on this host instead.
- Not decided, for the user: a licence for the repository (none at the top level; `legacy/` is Apache-2.0).

## 2026-12-03, 22:11 UTC: licence of the new repository (M105)

- Apache-2.0: `LICENSE`, `NOTICE` and a section of the README, second commit of `carddemo-cobol-to-java`.
  The local run of `tools/ci.sh` on the copy is still going.

## 2026-12-03, 22:22 UTC: the copy passes the full checks on this host

- `tools/ci.sh` on `.agents/clean-repo` (the content of the first commit of `carddemo-cobol-to-java`; the licence
  files came after and touch nothing that is built): `ci: OK`. Tests of every module, conformance, parity (gate:
  44 programs, 44 translated, 1150 tests passed, 0 problems), the images of the product build. About 12 minutes.
- Not run: the workflow on GitHub (private repository, spending limit of the account). It runs by itself when
  the repository becomes public.
- Left for the user: when to make it public; what becomes of the repository of origin; the copyright line of
  `NOTICE`. `paper/INSTRUCTIONS.md` still names the repository of origin: the paper session must cite the new one.
