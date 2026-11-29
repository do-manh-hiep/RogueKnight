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
