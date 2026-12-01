# Review of #23 `prog-CBSTM03B`: stopped, a missing shared part

- **Checked**: `tools/queue.py review 23` (no pull request; branch `prog-CBSTM03B` at `1816593` holds only the metrics note); the agent's comment in full; `CBSTM03B.CBL:31-53, 159-179`; `cards/api/CardCrossReferences.java:33`; `sharedcore/batch/IndexedFile.java:67-127`; `sharedcore/file/KeyedFile.java:16-49`; the rule `context-api-only` (`ArchitectureTest.java:107-122`); every INDEXED SELECT with SEQUENTIAL or DYNAMIC access in `legacy/app`.
- **Found**: the stop is right. XREFFILE belongs to `cards` and `accounts` may read it only as an `api` browse; `IndexedFile` (FILE STATUS, forced answers) takes only a `KeyedFile` of nine operations, of which a sequential input file uses two. Nothing in the shared core bridges them.
- **Kind**: a missing shared part. Two units need it: #23 (XREFFILE) and CBEXPORT #42 (five files of three contexts); the other ten sequential indexed reads of the legacy are of the program's own context. Not a change of the method.
- **Decided**: SBR1. A small shared unit in the shared core (a SEQUENTIAL `IndexedFile` built from a DD name and an `api` browse), opened by `next-wave`; #23 and #42 wait on it by dependency.
- **Done**: comment on #23 (what is owed), note on #42; #23 stays `needs-attention`.
- **Owed**: the shared unit (to `next-wave`); then #23 relabelled `ready`, resumes on its branch with the agent's notes (Task-to-JobStep bridge specific to the unit, `RecordLayout` for the record images).
- **Agent's run**: 193.1 s; cost attached after the run (`RUN_METRICS_TOKENS=later`), not known here.
