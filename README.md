# experiment-03

Third attempt at a replicable, scalable method for migrating a legacy application, run step by step.

| Path | Content |
| --- | --- |
| `legacy/` | The application to migrate: AWS CardDemo, `aws-samples/aws-mainframe-modernization-carddemo`, commit `59cc6c2fd7ebd7ef7925cad552a01a4b8b6e4d5e` (Apache-2.0), exported with `git archive`. Read-only: file permissions are set to non-writable. |
| `collaterals/` | Parsers, graph builders and helpers from the two earlier attempts, to reuse or judge. Index: `collaterals/README.md`. |
| `.claude/skills/pre-analysis-2-java/` | Step 0 of the method: destination stack and tools to build. |
| `.claude/skills/program-cards/` | Step 1 of the method: one card per program, dependency graph, data stores with readers and writers. |
| `.claude/skills/bounded-contexts/` | Step 2 of the method: programs grouped into contexts by data ownership, interfaces between contexts, order for parallel work. |
| `.claude/skills/foundation-2-java/` | Step 3 of the method: the Java project with one module per context, the containers of the stack, conformance checks proven able to fail, the shared core, the interfaces between contexts. |
| `.claude/skills/data-2-java/` | Step 4 of the method: record layouts, data stores, screen inventory, tables of the keyed files and a loader proven by a byte-identical round trip. Output in `data/` and `destination/loader/` |
| `.claude/skills/legacy-references/` | Step 5 of the method: batch programs run in the reference container, their outputs recorded, and what the runs cover (`legacy-coverage.md`, `missing-coverage.md`). Output in `references/` |
| `.claude/skills/parity-tests-2-java/` | Step 6 of the method: the tests the translation must pass, written before it. Recordings replayed by one harness; for programs that could not be run, scenarios written by another model (Codex), checked against the legacy. Output in `tests/` and `destination/parity-tests/` |
| `.claude/skills/issues-2-java/` | Step 7 of the method: the migration as a queue of issues, one per program and per context's data access, each closed by a command; a manifest that covers every file of the legacy. Output in `issues/` and on GitHub |
| `.claude/skills/implement-issue-2-java/` | Step 8 of the method: one agent takes one issue, translates inside one module in its own clone, and opens a pull request. It never merges |
| `.claude/skills/adversarial-review/` | Step 9 of the method, the last: on a sample of the translated programs, deliberate breaks that the tests must catch and, where the legacy can be run, inputs nobody thought of; then the totals of time and cost (`tools/totals.py`). It corrects nothing: what it finds becomes an issue |
| `.claude/skills/review-unit/` | Orchestration: review one pull request or one stopped issue, merge, copy the agent's decisions into the log |
| `.claude/skills/next-wave/` | Orchestration: from what the last wave taught, add shared units, pathfinders and holds, then open the next issues |
| `tools/queue.py` | The state of the queue, what can be opened next, and the mechanical part of a review |
| `tools/workflows/migration-loop.js` | The loop: a workflow script of Claude Code that runs waves (open, implement, review and merge) until a stop condition |
| `tools/ci.sh`, `tools/parity_gate.py`, `tools/protected_paths.py` | What every change must pass, the judge of the parity tests program by program, and the check that a translation did not touch what judges it |
| `decision-log.md` | Every decision taken by a skill, by the assistant or by the user: question, options considered, choice, reason, status. |
| `tools/inventory.py` | Independent, deterministic census of a legacy tree, used by both skills. |
| `tools/run_metrics.py`, `tools/pricing.json` | Every skill output is accompanied by `<output>.metrics.json`: duration, tokens per model, cost at API list prices. |

## Step 0: pre-analysis to Java

Start a Claude Code session **in this folder** and run `/pre-analysis-2-java`. The destination is a modern Java stack in
containers; the skill asks for your constraints, surveys `legacy/`, tries the collaterals, and writes:

- `suggested-destination-stack.md`: legacy inventory, component-by-component destination stack
  (containerized), tools to build for analysis and dependency graphs, conformance rules for the next step,
  open questions;
- `suggested-destination-stack.md.metrics.json`: how long the step took and what it cost;
- `pre-analysis/`: the evidence (`inventory.json`, outputs of the tools tried, commands run).

The deterministic part can be run alone:
`python3 tools/inventory.py legacy --out pre-analysis/inventory.json`

## Step 1: program cards

After the document of step 0 has been read and accepted, start a new session in this folder and run
`/program-cards`. It reads `suggested-destination-stack.md`, extracts the facts of every program with the
extractor in `collaterals/`, reconciles them with the independent census, fixes the extractor where it is
wrong (with tests), and writes under `program-cards/`:

- `cards/<PROGRAM>.json` and `.md`: how the program starts, what it receives, what it produces, what it
  calls, its copybooks, each fact with file and line;
- `graph.json`, `data-stores.md`, `index.md`;
- `REPORT.md` and `REPORT.md.metrics.json`.

The order of the steps and their status are in `diary-experiment-03.md`.

## Step 2: bounded contexts

After the cards have been read, run `/bounded-contexts` in a new session. It works only on the cards, computes
the partition with fixed rules, and writes under `bounded-contexts/`: `contexts.md` and `contexts.json`,
`interfaces.md`, `decisions.json` (what a person decided, with reasons) and a short `REPORT.md` with its
metrics. Where the result raises a question it chooses, applies the choice and records it; the user reviews.

## Step 3: foundation

Run `/foundation-2-java` in a new session. It builds `destination/`: a Maven project with one module per
context, Dockerfiles and `compose.yaml` for the approved stack, the conformance checks with a planted
violation for each rule, the shared core with expected values produced by running COBOL in a container, and
the interfaces between contexts as Java types. No business logic. It downloads container images (it says
which and how to remove them) and takes much longer than the earlier steps. Report: `foundation/REPORT.md`.

## Step 4: data

Run `/data-2-java` in a new session. Four scripts produce the record layouts (checked against the compiler),
the list of data stores with keys and sample data, the inventory of the screens and the tables of the keyed
files; the skill decides what the scripts list as open, writes one loader and proves it with a round trip:
legacy file, table, file again, identical byte for byte.

## Step 5: references

Run `/legacy-references` in a new session. Every batch program that can run off the mainframe is compiled
and run in the reference container, first on the data of the legacy, then on inputs constructed for what
that data does not reach. `references/legacy-coverage.md` says what the legacy data exercises;
`references/missing-coverage.md` says, for every other statement, which constructed case runs it or why
nothing does, and which programs have no reference by execution.

## Step 6: parity tests

Run `/parity-tests-2-java` in a new session; it needs the Codex command line signed in. For the programs
that were run, one harness replays every recorded case against the Java program and compares exit status,
job log and files byte for byte. For the others, Codex writes scenarios from the source, a script checks
them against the legacy and says which paragraphs they reach, and the session reads a sample itself. Every
test ends red for one reason: the program is not translated yet. `data/screens/index.html` shows every
screen of the legacy, drawn from the maps.

## Steps 7 and 8: issues, and agents that implement them

Run `/issues-2-java` in a new session: it plans the units of work, decides what the rules cannot see, proves
that every file of the legacy is covered, and publishes the issues on GitHub, a pilot `ready` and the rest
`blocked`. Then, for each ready issue, a new session runs `/implement-issue-2-java <number>`: it works in its
own clone under `.agents/`, translates inside one module until `tools/ci.sh <PROGRAM>` exits 0, and opens a
pull request. Sessions on issues of different contexts can run at the same time. The pull requests are
checked by the workflow in `.github/workflows/` and merged by the orchestration session.

## Step 9: adversarial review on a sample, and the totals

When the queue is empty, the orchestration session runs `/adversarial-review`: it draws a sample of the
translated programs in two strata (those the legacy can run for, those judged by scenarios only) and starts one
agent per program (`tools/workflows/adversarial-review.js`). Each agent, which did not translate the program,
makes three deliberate breaks and checks whether the tests turn red, and where the legacy runs it invents new
inputs and compares. Report: `adversarial-review/REPORT.md`; what the orchestration session repeated:
`adversarial-review/verification.md`; totals of the whole migration: `totals.md`. The review is a sample: what it
does not look at is not proven, and the report says so.

The steps are numbered 0 to 9 everywhere: in this file, in the description of each skill, in the diary and in the
decision log.

## Two sessions, two roles

The method is run with two Claude Code sessions in this folder. An **execution session**, new for every
step, runs one skill from start to finish and stops. An **orchestration session**, kept open, writes and
fixes the skills between runs, reviews each run, and keeps `diary-experiment-03.md` and `decision-log.md`.
The execution session never changes the method's tools; the orchestration session never runs a skill. Only
the execution sessions are measured. The first section of the diary says why, and what a third party needs.

