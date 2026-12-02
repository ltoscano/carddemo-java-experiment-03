# Review of #62 `online-queue-edges`: stopped, a change of the method is owed

- **Checked**: `tools/queue.py review 62` (no pull request; branch `online-queue-edges` at `fec8245` with the agent's metrics note only, nothing in `destination/`); the issue and the agent's stop comment in full.
- **Verified on `main`**: the MQ options of the three programs (`CODATE01.cbl:296-299, 379-381`; `COACCT01.cbl:347-350, 475-477`; `COPAUA0C.cbl:389-391, 753-754`); `MqCalls` ignores `Mqgmo`/`Mqpmo`; COPAUA0C replies before 8000 and a first-request decline is a program check (`:821`, AAD3); `COPAUA0C.handle` re-throws only `Abend`; `Region` keeps no message on ASRA nor from `Abend.before()` (`Region.java:176-181`). The agent is right.
- **Found in the review**: each program issues EXEC CICS SYNCPOINT inside its loop (`CODATE01.cbl:276`, `COACCT01.cbl:327`, `COPAUA0C.cbl:335`), already translated as `task.unitOfWork().commit()`; per-message flags alone (the stop's proposal) would not tell the deliverer that a put was committed mid-task.
- **Decided**: QER1, a change of the method: MQ work joins the task's unit of work (`MqCalls` hands each put and the get, with their syncpoint option, to it as the call happens). No program changes; `Reply.messages()` and the harness unchanged.
- **Done**: comment on #62 (options, choice, proofs owed, what is left to the unit); label `needs-attention` kept; QER1 in `decision-log.md`. Nothing merged, no code changed.
- **Agent's run**: 239.7 s up to the stop (`issues/metrics/online-queue-edges.md.metrics.json` on its branch); tokens and cost attached later from its transcript.
- **Owed**: a pull request labelled `method` (shared core), with the proofs listed in QER1; then #62 "May go on", `ready`, resumed on its branch.
- `main` not checked here: the loop checks it after the last review of the wave.
