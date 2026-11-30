# COCRDSLC: translate (online, 887 lines)

*Unit `prog-COCRDSLC` · context `cards` · module `destination/cards` · stage 1, place 4 in its context*

## What to do

Translate the legacy program **COCRDSLC** (`legacy/app/cbl/COCRDSLC.cbl`, 887 lines, online) into the module `destination/cards`, so that it does what the original does. Nothing else: no improvement, no refactoring of other code.

## From what

- Source: `legacy/app/cbl/COCRDSLC.cbl`
- Copybooks: `legacy/app/cpy/COCOM01Y.cpy`, `legacy/app/cpy-bms/COCRDSL.CPY`, `legacy/app/cpy/COTTL01Y.cpy`, `legacy/app/cpy/CSDAT01Y.cpy`, `legacy/app/cpy/CSMSG01Y.cpy`, `legacy/app/cpy/CSMSG02Y.cpy`, `legacy/app/cpy/CSSTRPFY.cpy`, `legacy/app/cpy/CSUSR01Y.cpy`, `legacy/app/cpy/CVACT02Y.cpy`, `legacy/app/cpy/CVCRD01Y.cpy`, `legacy/app/cpy/CVCUS01Y.cpy`
- Started by: transactions CCDL
- Screens: LIT-THISMAP (`data/screens/LIT-THISMAP.txt`)
- Calls: no program of the application
- Uses data of other contexts: none
- Program card: `program-cards/cards/COCRDSLC.json`

## Depends on

- `data-cards`: cards: data access and the interfaces offered to other contexts
- `shared-online-pieces`: shared core: what every online program needs (COMMAREA, RESP, symbolic map, region)

Do not start before these are merged.

## Tests

The tests exist already and are red with `COCRDSLC is not translated yet`. They rest on **scenarios read from the source by another model: not verified by execution**.
- Recorded cases: 0
- Scenarios: 28 (`tests/scenarios/COCRDSLC/scenarios.json`), of which 25 can be run; the others cannot be set up and are not asked of you: given.platform: a condition of the platform that no test can create (At the pre-copy test in COCRDSLC.cbl:268-270, uninitialised CARDDEMO-COMMAREA working storage contains CDEMO-FROM-PROGRAM="        " and CDEMO-PGM-CONTEXT="0"; these are not values retained from an earlier call.); given.platform: a condition of the platform that no test can create (At the pre-copy test in COCRDSLC.cbl:268-270, uninitialised CARDDEMO-COMMAREA working storage contains CDEMO-FROM-PROGRAM="COMEN01C" and CDEMO-PGM-CONTEXT="0"; these are not values retained from an earlier call.)

## Done when

```bash
tools/ci.sh COCRDSLC
```

exits 0, on a clean checkout of your branch. For a program, add its name to
`destination/translated-programs.txt` in the same pull request: from then on its tests must stay green.

## What is known

- Decisions that name this program (`decision-log.md`): P8, PC10, K8

- Before writing, read `destination/cards/CONTEXT.md`, the contracts in
  `destination/shared-core/src/main/java/org/carddemo/sharedcore/program/`, and the rows of `decision-log.md`
  listed above. The legacy behaviour is the specification, oddities included: do not improve it.

## Rules for whoever takes this issue

1. One issue, one branch (`prog-COCRDSLC`), one pull request that says `Closes #<this issue>`. Do not merge it.
2. Write only under `destination/cards/` and `destination/translated-programs.txt`. If the build needs a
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
