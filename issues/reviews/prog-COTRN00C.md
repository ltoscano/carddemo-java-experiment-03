# Review of #37 `prog-COTRN00C`: stopped, a defect of its scenarios; a change of the method is owed

- **Checked**: `tools/queue.py review 37` (no pull request; branch `prog-COTRN00C` at `2b02e81`, 4 files: `Cotrn00c.java`, its registration, the metrics note); the agent's comment in full; `COTRN00C.cbl:383-397`; `tests/scenarios/COTRN00C/codex-answer.md:3`; the `given.data` of `scenarios.json` by script; `Records.java:109`; `scenarios.py defaults` (M66); the first lines of every `codex-answer.md`.
- **Found**: the stop is right. The scenarios give 87 TRANSACT records without some or all of TRAN-DESC, TRAN-AMT, TRAN-ORIG-TS (254 values: the agent's number), which the author states in prose and the harness builds as spaces and zeros. The translation copies no scenario value. LR1 had classed this convention as one about screens only.
- **Kind**: a defect of what judges the unit (its scenarios). Scope: only COTRN00C states non-blank defaults for data records.
- **Decided**: TLR1. `scenarios.py defaults` is extended to `given.data` (a `data` section in `given-defaults.json`, checked by `--verify`), through a pull request labelled `method`. Not made here.
- **Done**: comment on #37 with the change, its options and the proof owed; #37 stays `needs-attention`.
- **Owed**: the `method` pull request. Its proof: `--verify` fails (254 missing) and then passes; with the branch on top, `tools/ci.sh COTRN00C` goes from 11 failed to 0 failed (39 passed, 2 cannot be set up); every translated program stays green. After that the branch is opened as it is, with `destination/translated/COTRN00C` added.
- **Agent's run**: 840 s; cost attached after the run (`RUN_METRICS_TOKENS=later`), not known here.
