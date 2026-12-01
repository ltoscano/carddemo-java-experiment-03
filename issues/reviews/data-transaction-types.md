# Review of #11 `data-transaction-types`: stopped, a missing shared part

- **Checked**: `tools/queue.py review 11` (no pull request; branch `data-transaction-types` at `75f1bff` holds only the metrics note); the agent's comment in full; the cited lines of `COBTUPDT.cbl`, `COTRTUPC.cbl`, `COTRTLIC.cbl`, `COPAUS2C.cbl`; `uow/UnitOfWorkPolicy.java:19-33`; the shared core for any SQL statement or SQLCODE mapping; `issues/common.json` (`SQLCA`, `sql`).
- **Found**: the stop is right. The programs go on after a failed SQL statement and test SQLCODE 0, +100, -532, -803, -911 with SQLERRM and SQLSTATE; PostgreSQL aborts the whole transaction after a failed statement, and the shared core offers nothing to run a statement with DB2's statement atomicity. U5's `ON CONFLICT DO NOTHING` (in `KeyedTable`) does not cover a DELETE refused by a foreign key. The agent's PostgreSQL probe was not repeated here.
- **Kind**: a missing shared part. Two units need it directly: #11 and `data-authorizations` (#48); through them COBTUPDT, COTRTUPC, COTRTLIC, COPAUS2C and `batch-jobs-ims-db2`. Not a change of the method: S13 and F9 stay.
- **Decided**: TTR1. A shared unit in the shared core, opened by `next-wave`; #11 and #48 wait on it by dependency. Its issue must settle -911, which in DB2 rolls back the whole unit of work.
- **Done**: comment on #11 (what is owed), note on #48; #11 stays `needs-attention`.
- **Owed**: the shared SQL statement unit (to `next-wave`); then #11 relabelled `ready`, resumes on its branch.
- **Agent's run**: 238.8 s; cost attached after the run (`RUN_METRICS_TOKENS=later`), not known here.
