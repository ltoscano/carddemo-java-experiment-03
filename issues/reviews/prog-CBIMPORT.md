# Review of #41 `prog-CBIMPORT`: stopped, a `method` pull request is owed

- **Checked**: `tools/queue.py review 41` found branch `prog-CBIMPORT` (`2296800`), no pull request, and the issue labelled `needs-attention`. The agent's stop comment was read in full.
- **Verified**: `CBIMPORT.cbl:205, 212` (OPEN OUTPUT of CUSTOUT and ACCTOUT). Scenario `first-entry-empty-input-replaces-output` expects a DELETE on both. `ScenarioHarness.java:923-930`: the `SeqFile` branch ignores the operation and judges a DELETE as a WRITE. The `KeyedTable` and `SqlTable` branches honour it (`:914-915`, `:938`).
- **Found**: a defect of what judges the unit, not of the translation. The agent is right and did not bend the code. Reach: 18 DELETE rows in all scenarios, and only these 2 are on sequential files.
- **Decided**: CBIR1. Correct the harness through a `method` pull request; do not rewrite the scenario. The pull request was not made here.
- **Owed**: a `method` pull request. In it, the `SeqFile` branch honours DELETE: no record with the stated fields remains, or the file is empty when no fields are given. It carries a proof in `ScenarioHarnessProofIT` that fails without the correction. It is tried with `2296800` on top: `tools/ci.sh CBIMPORT` gives 22 passed, 2 that cannot be set up and 0 failed. Then "May go on" and `ready`.
- **Left to the agent**: rebase, add `destination/translated/CBIMPORT`, and open the pull request with CBI1-CBI5. CBI1-CBI5 are on the issue and are copied to the log when that pull request is merged.
- **Agent's run**: 1451 s, 985 s of it translating (`issues/metrics/prog-CBIMPORT.md.metrics.json` on the branch). Its cost is attached later from the transcript.
- **Not re-run in the review**: the agent's experiment with the corrected harness. Its result is reported as the agent's, and the `method` pull request must reproduce it.
