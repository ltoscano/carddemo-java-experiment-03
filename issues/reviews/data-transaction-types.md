# Review of #11 `data-transaction-types`: sent back

- **Checked**: `tools/queue.py review 11` (both checks green on head `1fecc08`, mergeable, 9 files, 0 outside the unit, "0 missing"); the description in full; the closing reference (`gh pr view 110 --json closingIssuesReferences`); the agent's note `issues/metrics/data-transaction-types-resumed.md` on the branch; the first part of the diff (lock and `pom.xml`).
- **Found**: the body of pull request #110 is that of #111 (`shared-mq-time-display`), word for word. It says `Closes #108`, GitHub links #110 to #108, and it describes `sharedcore.mq`, `CicsTime`, `Display` and Codate01, none of which is in the diff. The decisions TT1-TT8 the note says are in the pull request are nowhere.
- **Why the script missed it**: `tools/queue.py` checks only that `Closes #` appears, not the number (`tools/queue.py:26`).
- **Not read**: the Java of `TransactionTypeTable`, `DclTransactionType` and `TransactionTypeTableIT`, nor the tests' failing proofs; left for the next review, once the description says what to read.
- **Done**: comment on #110 with what is owed; issue #11 relabelled `needs-attention` and pointed to it. Not merged.
- **Decisions**: TTR2 (send back), TTR3 (method correction owed: body file inside the agent's clone; `queue.py review` checks the issue closed).
- **Agent's run**: 1104.9 s for the resumed run (`issues/metrics/data-transaction-types-resumed.md.metrics.json` on the branch: reading 236 s, implementation 304 s, proof 542 s); cost attached later from the transcript. Only the "Duration and cost" section of the body is #11's own, the rest is #111's: one file written by two agents, which supports the cause given in TTR3.
- **Owed**: by the agent of #11, the unit's own description (`Closes #11`, TT1-TT8, the lock change explained), then relabel `in-review`; by the method, a pull request labelled `method` (TTR3).
