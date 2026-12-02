# Review of #28 `prog-COACTUPC`: stopped, a missing shared part (no pull request)

- **Checked**: `tools/queue.py review 28`: branch `prog-COACTUPC` exists, no pull request, issue `needs-attention`. The branch holds only the agent's metrics note (`c322e11`).
- **Read**: the agent's comment on #28 in full; verified each fact on the sources: `COACTUPC.cbl:4232` (COPY CSUTLDPY), `CSUTLDPY.cpy:284-329` (CALL 'CSUTLDTC' at `:293`, inside the THRU range), `COACTUPC.cbl:1480, 1492, 1505, 1536`; `destination/accounts/pom.xml`; `destination/conformance/modules/modules.py:47-49`; `rules.yaml:153-168`; the imports of `Csutldtc.java` and `Ceedays.java` (shared core and JDK only); `program-cards/cards/COACTUPC.json` (`calls: []`).
- **Found**: the agent is right. `accounts` may reach neither `transactions` nor `no-shared-data`; the shared core is the only module both callers of CSUTLDTC reach. The inventory misses CALLs in copybooks: two in the application, CSUTLDPY (this one) and CSDB2RPY (`DSNTIAC`, COTRTLIC only, answered there).
- **Decided**: AUPR1, a missing shared part: a shared unit moves `Csutldtc` and `Ceedays` to the shared core, no test changed, acceptance `tools/ci.sh CSUTLDTC CORPT00C`; #28 depends on it. AUPR2, the inventory gap is recorded, not a method change (as TPR2).
- **Done**: comment on #28 with the decision; label `needs-attention` kept. No decision of the agent to copy (it wrote no code).
- **Owed**: to `next-wave`, the shared unit of AUPR1 and the dependency of #28 (and #39 COTRN02C) on it. No method change owed.
- **Agent's run**: 227 s from start to the stop (`issues/metrics/prog-COACTUPC.md.metrics.json` on branch `prog-COACTUPC`); its tokens and cost are attached after the run.
- **Not run here**: nothing was built or run; the stop was settled by reading.
