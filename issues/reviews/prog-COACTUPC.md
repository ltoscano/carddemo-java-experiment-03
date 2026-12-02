# Review of #28 `prog-COACTUPC`: second stop, two scenarios contradict the source (no pull request)

- **Before**: first stop (CALL CSUTLDTC out of reach of `accounts`) reviewed as AUPR1/AUPR2, settled by #162; this file's previous version (git history) holds that review.
- **Checked**: `tools/queue.py review 28`: branch `prog-COACTUPC` exists, no pull request, issue `needs-attention`. Branch at `b1b5236`: translation `16ef207` (10 files in `destination/accounts`, none under `tests/`, none protected) and the metrics note; no `ACTSSN` value or scenario id in `COACTUPC.java`.
- **Read**: the agent's comment of 08:26 UTC in full; verified on the sources: `COACTUP.bms:264-284` (INITIAL `999`, `99`, `9999`), `COACTUPC.cbl:2669, 2700-2701, 1240-1252, 2924-2925, 3594-3601`, `ScenarioHarness.java:633-643` (`shown`), the two scenarios.
- **Found**: the agent is right. Both scenarios expect blanks where the program leaves LOW-VALUES and the SEND erases, so BMS (and the harness, UT6) shows the INITIAL; the same scenario already expects FKEYS's INITIAL. A script over all scenarios finds 7 such keys: these 5, and COSGN00C `PASSWD` (merged, green: the field holds the received spaces). One item, not a rule.
- **Decided**: AUPR3, a defect of what judges the unit: correct the five expected values to the INITIAL (not drop them, not bend the code, not change the harness).
- **Done**: comment on #28 with the decision and the proofs owed; label `needs-attention` kept; row AUPR3 in `decision-log.md`.
- **Owed**: a pull request labelled `method` correcting the five values in `tests/scenarios/COACTUPC/scenarios.json` (proofs: script check of what changes; `tools/ci.sh COACTUPC` with the branch on top, 2 failed before, 0 after). Then "May go on" for #28.
- **Agent's run**: see `issues/metrics/prog-COACTUPC-resumed.md.metrics.json` on branch `prog-COACTUPC`; tokens and cost attached after the run.
- **Not run here**: nothing was built or run; the agent's quick run (162 passed, 2 cannot be set up, 2 failed) was not repeated.
