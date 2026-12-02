# Review of #44 `batch-job-runner`: stopped, a missing shared part

- **Checked**: `tools/queue.py review 44` (no pull request; branch `batch-job-runner` at `9ed3303` with the agent's metrics only, no code); the issue and the agent's stop comment in full.
- **Verified on `main` `213d34f`**: `loader` is an application module (`destination/conformance/modules/stack.json`); `ArchitectureTest.java:96-97` refuses any use of one; `TableMap` (84), `RecordCodec` (167), `KeyedFileLoader` (147) exist only in the loader; the shared core has no raw-record view of a table and no JSON reader; the cited JCL steps (`TRANREPT.jcl:23-27`, `CREASTMT.JCL:45, 57-61`, `COMBTRAN.jcl:44-48`) do REPRO and SORT on KSDS. The agent is right.
- **Corrected**: `Dataset` does keep the allocated flag (`Dataset.java:27, 71-83`), per object only; where it lives between steps is the runner's decision.
- **Decided**: a missing shared part (JRR1), owed to `next-wave`: move the loader's table codec into the shared core (agent's option (a)), `also: [loader, parity-tests]`. Needed by #44, `batch-dataset-jobs` (#58), `batch-internal-reader`, `batch-external-edges`, `end-to-end`. Not a change of the method.
- **Done**: comment on #44; label `needs-attention` kept; JRR1 in `decision-log.md`. Nothing merged, no code changed.
- **Agent's run**: 208.9 s up to the stop (`issues/metrics/batch-job-runner.md.metrics.json` on its branch); tokens and cost attached later from its transcript.
- **Owed**: the shared unit of JRR1 (next-wave), with #44 depending on it; then #44 "May go on", `ready`, resumed on its branch.
- `main` not checked here: the loop checks it after the last review of the wave.
