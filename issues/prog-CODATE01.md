# CODATE01: translate (online, 524 lines)

*Unit `prog-CODATE01` · context `no-shared-data` · module `destination/no-shared-data` · stage 1, place 4 in its context*

## What to do

Translate the legacy program **CODATE01** (`legacy/app/app-vsam-mq/cbl/CODATE01.cbl`, 524 lines, online) into the module `destination/no-shared-data`, so that it does what the original does. Nothing else: no improvement, no refactoring of other code.

## From what

- Source: `legacy/app/app-vsam-mq/cbl/CODATE01.cbl`
- Copybooks: none
- Started by: transactions CDRD
- Screens: none
- Calls: no program of the application
- Uses data of other contexts: none
- Program card: `program-cards/cards/CODATE01.json`

## Depends on

- `shared-online-pieces`: shared core: what every online program needs (COMMAREA, RESP, symbolic map, region)

Do not start before these are merged.

## Tests

The tests exist already and are red with `CODATE01 is not translated yet`. They rest on **scenarios read from the source by another model: not verified by execution**.
- Recorded cases: 0
- Scenarios: 15 (`tests/scenarios/CODATE01/scenarios.json`), of which 10 can be run; the others cannot be set up and are not asked of you: given.platform: a condition of the platform that no test can create (At entry, uninitialised MQ-MSG-COUNT contains the nine display digits 000000000.); when.message.body: not text ({"character":"X","repeat":1001}), a form the format does not define

## Done when

```bash
tools/ci.sh CODATE01
```

exits 0, on a clean checkout of your branch. For a program, the checks of your pull request run it in full and
decide; while working use the quick run, `tools/ci.sh --quick no-shared-data <PROGRAM>` (your module only). For a program, add an empty file
`destination/translated/<PROGRAM>` in the same pull request: from then on its tests must stay green.

## What is known

- Decisions that name this program (`decision-log.md`): M64, S1, S14, PC9, PC10, I7, I14, G14

- Before writing, read `destination/no-shared-data/CONTEXT.md`, the contracts in
  `destination/shared-core/src/main/java/org/carddemo/sharedcore/program/`, and the rows of `decision-log.md`
  listed above. The legacy behaviour is the specification, oddities included: do not improve it.

## Rules for whoever takes this issue

1. One issue, one branch (`prog-CODATE01`), one pull request that says `Closes #<this issue>`. Do not merge it.
2. Write only under `destination/no-shared-data/` and `destination/translated/<PROGRAM>`. If the build needs a
   new dependency, also `destination/lock/` through `./conformance/check.sh --write-lock`, and say so.
3. **Never change what judges you**: `legacy/`, `references/`, `tests/`, `data/`, `destination/parity-tests/`,
   `destination/conformance/`, `tools/`. The checks refuse a pull request that does.
4. Do not change `destination/shared-core/` or another context's module. Before writing anything that is not
   specific to this unit (another unit would need the same), look for it in the shared core and in your
   module. If it is missing, **do not write your own copy**: stop, comment on this issue with what is missing
   and why, label it `needs-attention`.
5. If the source contradicts a test, do not bend the code to the test nor the test to the code: stop, comment
   with the lines of the source and the name of the test, label `needs-attention`.
6. Amounts are `BigDecimal` with the scale of the picture; keys compare through the comparators of the shared
   core; no access to another context's tables.
7. In the pull request say: what you translated, the last lines of the acceptance command, every decision
   you took with its alternatives, what you wrote that is not specific to this unit (or "nothing"), and anything of the legacy behaviour that surprised you.
