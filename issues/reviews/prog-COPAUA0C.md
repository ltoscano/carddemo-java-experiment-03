# Review of #55 `prog-COPAUA0C`: stopped after translating; a `method` pull request is owed first

- **Checked**: `tools/queue.py review 55` found no pull request. Branch `prog-COPAUA0C` (`04ffcf8`) holds the translation (943 lines) and the agent's metrics note, and the issue is `needs-attention`. So this review was of a stop (step 4 of the skill).
- **Verified, by reading**: every fact the agent gave holds. `PENDING-AUTH-SUMMARY` has no VALUE (`COPAUA0C.cbl:192-193`), and INITIALIZE sets only its numeric items (`:802-803`). `STATUS-OK` is `'  ', 'FW'` (`:86`). Rule (1) of `Dbpautp0.java:35-38` performs no forced non-blank status. `CommandInterface.RETURNABLE` holds FW and not DA. Nothing is missing from the shared core.
- **Found besides**: DCSR1 misread `tests/cannot-set-up.json`. It lists every scenario, and `"reasons": []` means runnable. All eight GP/DA scenarios that DCSR1 deferred are runnable (CBPAUP0C 1, COPAUS1C 6, COPAUA0C 1).
- **Counted**: 3 scenarios depend on undefined initial storage, all of them COPAUA0C's. 5 online scenarios read a forced FW as performed (COPAUA0C 1, COPAUS0C 3, COPAUS1C 1). The batch FW scenarios expect nothing performed, including those of PAUDBLOD and DBUNLDGS, which are merged and green.
- **Decided**: AAR1 classes the stop as a defect of what judges the unit, in three items. AAR2 drops the two undefined fields from 3 expectations. AAR3 keeps rule (1) and restates the 5 online FW scenarios, and FW stays judged on one visible call. AAR4 restates the 8 GP/DA scenarios to the abend the command interface gives, as AUR3 did.
- **Done**: a comment on #55 with the options, the choices and the proofs owed. The issue stays `needs-attention`. Nothing was merged, and the method was not changed here.
- **Owed**: one `method` pull request that carries AAR2-AAR4. Its proofs, each shown failing once:
  - a script check that only the named scenarios and fields change;
  - `tools/ci.sh COPAUA0C` with the branch on top, green except for the marker;
  - PAUDBLOD and DBUNLDGS still green;
  - COPAUS0C, COPAUS1C and CBPAUP0C red only with `not translated yet`.

  It overlaps PUR2's pull request on `tests/scenarios/CBPAUP0C/scenarios.json`. After the merge, #55 gets "May go on".
- **Agent's run**: 800.1 s from start to the stop (`issues/metrics/prog-COPAUA0C.md.metrics.json` on the branch). Its cost is attached after the run and is not known here.
- **Not run here**: the agent's quick run (14 passed, 11 cannot be set up, 5 failed) was not repeated. The defects were read in the source, the data access and the scenario files.
