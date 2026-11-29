# Refactoring Log

## Batch 1 — Enemy activation schedule ownership

- **Base:** `4c33ee1974afe051fa5a24ed57dd9605c5275c0d`
- **Scope:** logic/battle only; no gameplay rule or timing change intended.
- **TD contract:** DEC-04 and TD §§4.1–4.2 / 4.8 (C-05).

### Changes

- `EnemyTurnRunner` remains responsible for due-ID snapshot, sequential activation, policy invocation, action validation/resolution, terminal checks and queue order.
- `EnemyTurnRunner` no longer calls `TurnScheduler.completeActivation` or mutates the schedule after an activation.
- The runner reports completed/skipped activation to `BattleController` through a callback.
- `BattleController.completeEnemyActivation` now owns the schedule commit. It skips the commit if the actor was removed or changed type during activation, preserving Pawn→Queen promotion's explicit T+5 schedule.
- `TurnScheduler` remains the calculation/mutation primitive; it is invoked from the Controller-owned lifecycle.

### Behavior invariants to verify

- Normal Move/Attack activation advances `nextActivationTurn` by exactly one cycle.
- Skip advances `nextActivationTurn` by exactly one cycle.
- Promotion does not overwrite the explicit T+5 schedule.
- A terminal Enemy action stops the queue and does not advance that actor's schedule afterward.
- Queue snapshot/order, event order, globalTurn and Player selection timing remain unchanged.

Existing regression coverage relevant to this batch:
- `EnemyTurnRunnerTest.dueEnemiesActInFixedOrderAndEachSeesTheLatestState`
- `EnemyTurnRunnerTest.enemyWithoutLegalActionSkipsOnceAndWaitsForItsNextCycle`
- `EnemyTurnRunnerTest.promotionKeepsItsScheduleAndThePromotedQueenDoesNotAttackYet`
- `EnemyTurnIntegrationTest.rookMovesThenAttacksAndDefeatStopsTheQueue`
- `PawnTurnTest.promotionAtTurnSixThenQueenActsOnTurnsElevenAndFifteen`
- `TurnSchedulerTest.completeActivationAddsOneCycleWithoutTouchingTurn`

### Verification

- Source diff reviewed against base revision.
- Automated Gradle tests were **not run by the assistant**; this environment has repository write/read tools but no local checkout or Gradle execution.
- Awaiting user execution of the sync/test commands before treating this batch as verified.


## Batch 2 — Consolidate test ownership and names

- **Base:** `339a0324550fb7db857d46afb057f909ca3e0bfc`
- **Scope:** test sources only; production code and runtime behavior unchanged.

### Changes

- Merged the nine initial-direction tests from the stale `PawnDirectionResolverTest` into `PawnPathfinderTest`, where the implementation now lives; removed the obsolete test file.
- Kept `GenericEnemyPolicyRankingTest` as a separate test in package `rogueknight.ai`. Its package-private `Candidate` and `RANKING` are intentionally testable only from that package; merging it into the battle package breaks Java access control.
- Renamed the test class inside `BattleControllerAdapterTest.java` to match its filename.

### Intent

Keep tests adjacent to the production behavior they specify, avoid one-test files where the suite already has a natural owner, and eliminate stale names left by production moves.

### Verification

- The first consolidation commit had compile errors: the ranking test crossed a package-private boundary, and the merged Pawn suite lacked the `assertThrows` import. Both are corrected in the follow-up fix; all nine Pawn initial-direction cases remain in `PawnPathfinderTest`.
- Automated Gradle tests were **not run by the assistant**.
- This batch requires user-side `:logic:test` and `test` execution before it is considered verified.


## Closeout — documentation synchronization (commit 1 of 2)

- Base: `78f6b769c8a54915070e64f78dad79597f78a3a4`.
- Source inventory: 59 production Java, 36 test Java, 40 non-Java tracked files (135 total blobs); logic 45 / core 12 / lwjgl3 2.
- Applied the user's re-uploaded conversation attachment `Review-&-Refactor.txt` as scope guidance: 18-hour targeted audit/refactor, BR-01–BR-04; BR-05 UI/assets/integration excluded. This file is not tracked in the repository.
- Corrected stale audit statements: Controller now owns enemy activation schedule commit; Pawn fallback remains unresolved; Capture UI is BR-05; ranking test stays in its package; test fake is slated for removal.
- LOC at this base is not measured. Historical counts from f81332b are explicitly labeled historical.
- Verification at base: user invoked clean, :logic:test, test and build but did not capture success summaries/exit codes. Not recorded as PASS.
- Commit 2 will remove the rules-rich StubBattleController and exercise BoardInputHandler against the real BattleControllerAdapter; no gameplay behavior changes.


## Batch 3 — remove rules-rich UI test fake (commit 2 of 2)

- **Base:** documentation closeout commit `94655155b1dde70ca5cb69b58bb117bd8fd8b2fd`.
- **Change:** deleted `core/src/test/java/rogueknight/core/input/StubBattleController.java`.
- **Test migration:** `BoardInputHandlerTest` now constructs deterministic `BattleSnapshot` state and uses the production `BattleControllerAdapter` / `BattleController`. The only retained decorator counts calls; it does not emulate movement, occupancy, validation or turn behavior.
- **Coverage retained:** valid click and one submission, outside-board click does not submit, rock rejection preserves snapshot, Wait executes immediately, clicking Knight selects without action, current equipment index compaction, invalid action index, and event drain is ordered/one-shot.
- **Production behavior:** unchanged; no production Java files modified.
- **Final inventory:** 59 production Java, 35 test Java, 40 non-Java tracked files; 134 tracked files total.
- **Verification:** assistant did not run Gradle. User must run `clean`, `:logic:test`, `test`, `build` at final head before considering this batch verified.


## Consolidation pass — 2026-11-29 (exactly two commits)

### Commit 1 — `c31d1abfeb92182f281737b0502bbb962d075d1a`
- Removed the final redundant `BattleController.endIfTerminal` safety-net call after `EnemyTurnRunner.run`.
- Player terminal state is committed immediately after the Player Action; Enemy terminal state is committed immediately after each resolved Enemy Action. A Skip or schedule completion does not mutate terminal conditions.
- This keeps terminal checks at the action boundaries specified by TD C-02/C-04/C-06 and avoids an extra lifecycle check after the queue.
- No gameplay behavior intended to change.

### Commit 2 — `test: consolidate small DTO and piece-state suites`
- Consolidated four small DTO JSON mapping test classes into `DataDtoTest`, retaining the Balance, Map/Piece, Position and nullable-field mapping assertions.
- Consolidated `PieceStateTest` into `PieceDirectionStateTest`, retaining identity/value, HP, direction, constructor and snapshot-detachment assertions.
- No production API visibility changes.

### Verification
- Git object/tree inspection only; no Gradle execution by the assistant.
- Final inventory is 59 production Java, 31 test Java and 40 non-Java tracked files (130 total).
- File-count targets are not treated as correctness criteria. The production architecture boundaries and independent regression suites remain separate where the TD/GDD give them distinct responsibilities.


## Mandatory file-count consolidation — production pass (commit 1 of 2)

- Nested small types under their owning contracts/value records: action kinds/errors/decisions, battle phase/result, piece type/direction, equipment type, JSON child records and presentation piece.
- Moved package-private action plan and validation outcome declarations into `ActionResolver.java`.
- Grouped loader-specific validators and the shared JSON read boundary with the data loaders.
- Nested the Pawn strategy in `EnemyAI` and the hypothetical state view in `GenericEnemyPolicy`; both policy algorithms remain distinct Strategy implementations.
- Kept mutable state ownership and lifecycle boundaries intact: `BattleState`/ `Board`, `BattleController`, `ActionResolver`, `TurnScheduler`, `EnemyTurnRunner`.
- **Inventory after commit 1:** 40 production Java, 31 test Java, 40 non-Java files. Commit 2 must reduce test Java to 20–22 without deleting regression coverage.
- **Verification:** source/tree inspection only; no Gradle run by the assistant.


## Mandatory file-count consolidation — test pass (commit 2 of 2)

- Grouped nine closely related test classes into existing suites with JUnit 5 `@Nested` classes; all test methods and assertions were moved.
- Groupings: BalanceLoader + BalanceValidator; MapLoader + MapValidator; BattleControllerAdapter + adapter enemy-turn; BattlePresentationModel + BattleViewSnapshot; Board + Position; BattleController + ResultEvaluator; EnemyTurnRunner + EnemyTurnIntegration; PawnPathfinder + PawnTurn; BattleState + PieceDirectionState.
- Kept `GenericEnemyPolicyRankingTest` in `rogueknight.ai` because it intentionally tests package-private ranking members.
- **Final inventory:** 40 production Java, 22 test Java, 40 non-Java tracked files; 102 tracked files total.
- **Acceptance:** production target 35–40 and test target 20–22 are both met.
- **Verification:** repository tree/diff and test source structure inspected; assistant did not run Gradle. Run clean, logic tests, full tests and build after syncing this commit.
