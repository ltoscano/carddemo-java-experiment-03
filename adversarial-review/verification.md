# Adversarial review: what the orchestration session repeated

Every break of every `review.json` and every invented case that differed was run again by the orchestration
session, in the clone of its review, with `tools/ci.sh --quick <module> <PROGRAM>` (2026-12-03). 31 runs.

| What | Recorded by the agent | Repeated |
| --- | --- | --- |
| 21 breaks recorded as survived | green with the break | green with the break, 21 of 21 |
| CBACT03C break 3 (alternate index order) | caught | red: `FAIL CBACT03C: readxref-step05 (recording)` |
| CODATE01 breaks 2 and 3 (date separator, reply identity) | caught, by `QueueEdgesIT` of module online only | green under `--quick no-shared-data CODATE01`; red under `--quick online CODATE01` (`QueueEdgesIT`: 5 tests, 3 failures) |
| CBACT03C case `filler-not-spaces` | different | red: differences from the recording |
| CBCUS01C case `filler-not-spaces` | different | red: differences from the recording |
| CBACT03C case `cust-id-not-numeric` | different | red: the loader refuses the record (`XREF-CUST-ID: not a number`) |
| CBCUS01C case `fico-not-numeric` | different | red: the loader refuses the record (`CUST-FICO-CREDIT-SCORE: not a number`) |

So, with the run the skill prescribes (the tests of the program's module and every parity test): **1 break of 24
is caught by a parity test, 23 survive**. Counting the full run, which also holds the tests of module online, 3 of
24 are caught; the two more are caught by a test written by the unit `online-queue-edges`, not by a test written
before the translation. `REPORT.md` counts as the agents recorded (3 caught).

Read on the code, not run: the three holes of the scenario harness
(`destination/parity-tests/src/test/java/org/carddemo/paritytests/ScenarioHarness.java`): `compareDataChanges`
loops over the listed changes only, so `"data_changes": []` asserts nothing; `output` returns `Reading.none` for a
string of an online program; `sqlEquals` compares text after `strip()`. And `cannotSetUp` rejects every scenario
that has `given.platform`.

## Defects of the review records themselves

- `CBACT03C/review.json`: the `diff` of breaks 1 and 2 is a diff of `CBTRN02C.java` (the breaks of another
  review), not of the change the entry describes. The two breaks were made again by hand from their description
  (`applResult = 16` in place of `12` after a READ status other than 00 and 10; `(long) (int) x.accountId()` in
  `cardXrefRecord`) and both survive. The file is left as the agent wrote it.
- CBCUS01C break 1: the first repetition was red on a case (`key-zero-and-leading-spaces`) that is not among the
  recorded cases and was not in the working copy afterwards; run again, it is green (survived). The cause of the
  first result was not found.

## What the sample does not show

8 programs of 44 (18%), three breaks each, chosen by an agent that looked for the thinnest place: the share of
survived breaks measures how easily a determined reader defeats the tests, not the share of the translation that
is wrong. No break was run against the full `tools/ci.sh`, except through module online for CODATE01. For the 35
programs judged by scenarios only, no new input can be judged at all: the legacy cannot be run.
