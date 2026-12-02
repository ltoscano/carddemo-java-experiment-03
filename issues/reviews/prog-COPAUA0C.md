# Review of #55 `prog-COPAUA0C`: pull request #168 not merged; a `method` pull request on two scenarios is owed

- **Before**: the stop of the first run was reviewed as AAR1-AAR4, and #165 settled it (AAR5). That review is in this file's git history.
- **Checked**: `tools/queue.py review 55` found pull request #168 (head `d48909b`). It has 7 files, 0 outside the unit, 0 missing, and both checks green (run 46865388124, 10:51-11:08 UTC). That run predates #169, which changed what the harness compares and was merged at 11:13, and #170.
- **Ran**: I brought the branch up to date with `main` in `.agents/review-prog-COPAUA0C` (merge, no conflict, pushed as `3da3673`). `tools/ci.sh --quick authorizations COPAUA0C` gave COPAUA0C 30 tests: 18 passed, 11 cannot be set up, **1 failed** (`approve-account-boundary-and-insert-new-summary`, MQMD-CORRELID).
- **Cause**: the scenario gives a 25-character correlation id and expects all 25 on the reply. The field is X(24) (`COPAUA0C.cbl:45, :412, :745`; `Mqmd.java:34`). A sibling scenario already expects the first 24 characters. The translation is right.
- **Counted**: I checked every scenario file for MQ ids that are not 24 characters. COPAUA0C is the only program affected, in 2 scenarios (1 runnable).
- **Read**:
  - the whole description and the whole translation (943 lines), against `COPAUA0C.cbl:220-1026`;
  - no test is touched and no scenario value is in the code;
  - no shared-core helper is written a second time;
  - C1-C6 are stated with their cost.
- **Decided**: AAR6 (the scenario is wrong, so the pull request is not merged), AAR7 (a `method` pull request on the scenarios), AAR8 (re-run checks that predate a change of the harness; a rule for review-unit is owed).
- **Done**: comments on #55 and #168. #55 is relabelled `in-review` -> `needs-attention`. The branch now carries `main`. The new checks on `3da3673` were still running when this file was written.
- **Owed**:
  - the `method` pull request of AAR7, with its proofs;
  - after it is merged: update #168, wait for its checks, merge it, and copy C1-C6;
  - the review-unit rule of AAR8.
- **Agent's runs**: 800 s (first run) and 448 s (resumed), from `issues/metrics/prog-COPAUA0C*.md.metrics.json` on the branch. Their tokens and cost are attached after the workflow run.
