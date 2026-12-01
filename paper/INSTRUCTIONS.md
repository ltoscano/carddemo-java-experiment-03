# Writing the paper: instructions for a session that continues it

Read this file first. It says what the paper is, how it is built, what is written, what comes next and the rules
of style. The rules of the experiment in `../CLAUDE.md` hold here too, with one exception stated below.

## What the paper is

A preprint for Zenodo that documents a complete migration of a legacy application (AWS CardDemo, COBOL and its
ecosystem) to Java in containers, and the method that was engineered to do it. The reader is a professional who
wants to repeat the path on a system of their own. The repository is the proof of every claim.

The position of the paper, as the author stated it on 1 December 2026: other approaches indicate a path and test
some pieces; this work is a total migration, actually carried out and replicable. The focus is on COBOL and its
ecosystem.

**The purpose, as the author restated it on 2 December 2026**: through this paper, to give a method that is
**replicable, scalable and proven** for migrating legacy COBOL. The method is what the reader takes away; the
migration of CardDemo is its proof. Write every section for a reader who will apply the method to another system:
what to do, why, and how to know it worked, with what happened here as the evidence. The three adjectives are
claims and each needs its evidence: where one is not shown yet (a replay from zero, a size beyond 44 programs), say
so in the text.

## Language

The paper is written **in Italian first** (decision M76 in `../decision-log.md`). This is the one exception to
"everything on disk is in English": the text of the chapters and the titles in `build.js` are Italian. Comments in
the scripts, this file, commit messages and file names stay in English. An English version comes later.

## How it is built

```bash
cd paper && npm install      # once: the docx library, in paper/node_modules (git-ignored)
node build.js                # writes paper-it.docx
```

- `build.js` holds the layout (A4, one column, the look of a preprint), the front matter and the list of chapters
  (`CHAPTERS`). It numbers sections and tables itself.
- `chapters/NN-name.js` exports a list of blocks: `{h1}`, `{h2}`, `{p}`, `{bullets}`, `{quote}`, `{table}`.
  Inline marks: `` `code` ``, `**bold**`, `*italic*`. To add a chapter, write its file and add it to `CHAPTERS`.
- `chapters/references.js` is the numbered list of references; a chapter cites one as `[n]`.
- `paper-it.docx` is generated: never edit it by hand, change the chapter and build again.
- To look at the result without Word: `qlmanage -t -s 1400 -o <a scratch folder> paper-it.docx` renders the first
  page; `pandoc -t plain paper-it.docx` gives the text.

## Rules of style (from the author)

- Do not overuse the em-dash: in practice, do not use it.
- Do not overuse the colon. Prefer two sentences, or "cioè", "perciò", "mentre". A colon is fine in a table cell
  and before a list.
- Use bullet points only where they are needed: a real list of parallel items. Reasoning goes in prose.
- Plain prose for someone who did not follow the work. Every mainframe or agent term is explained where it first
  appears. No jargon of the sessions (ids of decisions, names of branches) in the running text.
- **The abstract (`Sintesi`) is not written yet**: the author asked to leave it for the end. Keep the placeholder.
- The author's e-mail address is private and never appears. Title and affiliation in `build.js` are provisional.

## Rules of content

- **Only measured facts.** Every number has a source in the repository, named in the text or in the caption: a
  file (`pre-analysis/inventory.json`, `issues/manifest.json`, the `*.metrics.json` files, `decision-log.md`,
  `diary-experiment-03.md`) or a command a reader can run. What is an estimate is called an estimate. What was not
  measured is said to be not measured (the orchestration session and Codex are not priced).
- **Do not claim what is not done.** The migration is in progress. Sections on results are written from the
  files of measure at the time of writing, with the date, and updated at the end.
- **Failures are part of the text**, inside the step where they happened: stops of agents, defects of the tests,
  corrections of the method.
- **Nothing falls from the sky.** A tool, file or term is introduced before it is used.
- `../legacy/` is read-only. Archives are listed (`unzip -l`), not extracted into the repository.
- The comparison with the `code-modernization` plugin of Anthropic (reference [2]) is stated fairly: it is
  stronger on the proof of one module (inputs invented after the build, a deliberate break that must turn tests
  red); this method is stronger on a whole estate worked by parallel agents. The limit of our proof on inputs
  nobody thought of is declared until step 9 of the method has run.
- Before publication: local paths must be removed from the repository, and publishing on Zenodo needs the
  author's explicit confirmation.

## Outline (hypothesis, to be confirmed by the author chapter by chapter)

| # | Section | State | Main sources |
| --- | --- | --- | --- |
| - | Sintesi (abstract) | placeholder, by the author's choice | - |
| 1 | Il problema e il caso | **draft written** (`chapters/01-problema-e-caso.js`) | `program-cards/evidence/inventory.json` (the corrected census; `pre-analysis/inventory.json` is the evidence of the first run and miscounts), `issues/manifest.json`, `legacy/README.md` |
| 2 | I principi del metodo | **draft written** (`chapters/02-principi-del-metodo.js`), waits for the author's review | `../CLAUDE.md`, decisions M47, M54, M55 |
| 3 | La preparazione, passo per passo (steps 0 to 7) | **draft written** (`chapters/03-preparazione.js`), waits for the author's review | each skill under `../.claude/skills/`, the `REPORT.md` of each step and its metrics file |
| 4 | Il pilota | to write | diary, decisions M48 to M58 |
| 5 | L'industrializzazione (waves, review, stop protocol, the loop, quick and full run) | to write | `review-unit`, `next-wave`, `tools/queue.py`, `tools/workflows/migration-loop.js`, decisions M56 to M74, `issues/waves/` |
| 6 | Risultati misurati | at the end; tables generated from the metrics files | `issues/metrics/`, `issues/reviews/`, `issues/waves/` |
| 7 | L'applicazione in esecuzione | at the end | `../destination/`, `docker compose` |
| 8 | Che cosa si trasferisce e che cosa no; limiti | to write | diary, the "not there" sections of the reports |
| 9 | Come rifarlo (prerequisites, order of the skills, checklist) | to write | `../README.md` |
| A | Le procedure (skills), with links to the commit | appendix | `../.claude/skills/` |
| B | Il registro delle decisioni | appendix | `../decision-log.md` |
| C | I dati di misura e come rigenerare tabelle e figure | appendix | metrics files |
| D | Glossario (mainframe and agents) | appendix | - |

The order follows the method, not the chronology: what went wrong is told inside each step, and the diary in the
repository is the chronicle. Sections 1 to 5 can be written now; 6 and 7 hold numbers that move until the
migration ends.

## What section 1 contains, so that later sections do not repeat it

The objective (complete, actual, replicable, each with a criterion); CardDemo and its functions; the programs by
module and family; copybooks, screens, assembler; batch jobs, utilities, schedulers and definitions; the data
dumps with record lengths and counts; the two archives packaged for other runtimes; the technologies and what each
asks of a migration; the peculiarities; and a closing part on how to organise what must be migrated (the classes
of the manifest and seven recommendations).

## What section 2 contains, so that later sections do not repeat it

The terms (agent, session, procedure for *skill*, work card for *issue*, integration request for *pull request*, the
second model); ten principles, each with the failure it came from and the measure that supports it (the two
sessions; scripts against the model; tests before the translation and protected; a check must be seen to fail;
what is common is written once, with the pathfinder; stopping is a result; the decision log and the delegation;
duration and cost; containers and the read-only legacy; criteria fixed before the results); and Table 5, principle
by mechanism. Section 3 describes the steps and does not explain these again. Numbers used: 9 programs with
recordings and 35 without, 43 cases and 1,144 scenarios, the blind sample of 139, 22 rules and 30 planted
violations, 86 copybook records checked against the compiler.

## What section 3 contains, so that later sections do not repeat it

One subsection per step, 0 to 7: what the step does, how it is verified, what went wrong, its duration. Table 6
(the steps, what each produces, how it is verified) and Table 7 (duration, cost and Codex tokens of the ten runs:
6 h 1 min, 98.59 USD, 8.46 million tokens, from the `*.metrics.json` files), with four caveats (waits inside a run,
the interrupted first run, the orchestration not measured, list prices). The stack is named here (Java 25, Spring
Boot and Batch, PostgreSQL, Artemis, Angular, Compose). Section 4 starts from the state at the end of step 7:
1,187 red tests, 64 issues, four open for the pilot.

**The census has two files.** `pre-analysis/inventory.json` is the evidence of the first run of step 0 and counts
207 CICS commands; the script was corrected the same day and its current output (240 commands, 17 batch programs,
2 subprograms) is `program-cards/evidence/inventory.json`, identical to a rerun of `tools/inventory.py legacy`.
Section 1 was first written from the old file and was corrected on 2 December: use the second file.

## Notes for section 5 (given by the author on 2 December 2026, from the orchestration session)

Why two waves are not run at the same time, and what was changed instead. To be told in section 5, after checking
each fact on its source (`decision-log.md` rows M72 and M74 for the six units and the 8 GB, the diary for wave 8
onwards, `tools/workflows/migration-loop.js` for the stop condition).

- **Two waves together do not pay, for two reasons.**
  - *Memory*: six agents that build and test at the same time already fill the 8 GB of the Docker machine. Twelve
    would make it fail.
  - *Same base*: two parallel waves would start from the same `main` and would want the same units. The second
    would not see the shared parts the first is creating.
- **What changed, so that the night is not lost**: from wave 8 the loop is launched with up to three waves in a
  row. If a wave ends without a stop that needs a correction by the orchestration session, the next one starts by
  itself. If a correction is needed the loop stops, the orchestration session makes it and launches again.
- **Each wave stays at six units, two programs per context.**

## Working rules for the session

- Work one section at a time and stop for the author's review.
- Write an entry in `../diary-experiment-03.md` before replying, if you are the orchestration session; otherwise
  say in your hand-over what you wrote.
- Commit only the files you wrote, by name, and rebase before pushing: other sessions write in this repository.
- Check every number against its source before writing it; after building, read the text back
  (`pandoc -t plain`) and look at the first page.
