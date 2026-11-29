# RogueKnight — Cognitive Complexity & TD Compliance Audit

- **Audit revision:** 78f6b769c8a54915070e64f78dad79597f78a3a4
- **Branch:** refactor/architecture-cleanup-7119
- **Repository:** do-manh-hiep/RogueKnight
- **Audit date:** 2026-11-29
- **Scope:** logic, core, lwjgl3; BR-01–BR-04; production Java và test Java.
- **Status:** Living audit; updated at closeout commit. Refactoring authorization and remaining blockers are recorded in the closeout addendum.
- **Authority order:** GDD defines gameplay behavior; TD defines architecture/ownership/contracts; implementation guide supports workflow/testing; repository source describes actual implementation. Disagreements are recorded, not silently reconciled.

## Executive summary

The repository has a compact three-module dependency structure (lwjgl3 → core → logic), one authoritative mutable battle aggregate, immutable snapshots, read-only AI input, a centralized action resolver, deterministic enemy scheduling, and presentation-only event playback. Most architecture boundaries are already recognizable and should be preserved.

The largest current cognitive/contract risks are not excessive class count. They are:
1. Capture has no UI mode in core; this is a BR-05/UI integration gap and is not changed in this BR-01–BR-04 closeout.
2. Pawn no-promotion-path fallback remains unresolved across GDD, TD and DEC-01; no behavior change is authorized without reconciliation.
3. Queen promotion HP/cycle remain hard-coded in ActionResolver rather than flowing from the battle's immutable balance configuration.
4. Enemy activation schedule commit is now routed through BattleController; the earlier ownership finding is closed.
5. BoardInputHandlerTest still uses a rules-rich fake for several scenarios; this closeout removes that duplicate and tests through the production adapter.
6. Current file inventory and verification boundaries are recorded below.

## 1. Baseline and repository integrity

| Metric | Value | Evidence/status |
|---|---:|---|
| Branch | refactor/architecture-cleanup-7119 | PR #17 head ref |
| HEAD | 78f6b769c8a54915070e64f78dad79597f78a3a4 | Exact PR head and recursive Git tree inspected |
| Working tree | clean | User git status --short emitted no lines |
| Ahead/behind main | +182 / -0 | Remote compare at audit revision |
| Production Java | 59 files | User git ls-files inventory |
| Test Java | 36 files | Exact recursive Git tree at 78f6b76 |
| Total Java | 95 files | Derived from exact counts |
| Production Java LOC | Not remeasured at 78f6b76 | Historical 3,806 at f81332b only |
| Test Java LOC | Not remeasured at 78f6b76 | Historical 4,578 at f81332b only |
| Total Java LOC | Not remeasured at 78f6b76 | Do not reuse historical total |
| Gradle tasks | :logic:test, test, build invoked | User terminal returned to prompt without visible error text; no task summary/exit codes captured, so NOT recorded as verified PASS |
| CI | No status check/workflow run returned for audited SHA | Remote status lookup; absence of returned checks is not proof that no CI exists |
| Local uncommitted diff | None reported | git status --short empty |

Non-Java tracked inventory includes build scripts/wrapper, JSON balance/map data, one JSON test fixture, assets/icons/licenses, README, CODEBASE_OVERVIEW, LOGIC_AUDIT, decision records. The re-uploaded Review-&-Refactor.txt is a conversation attachment used as task guidance; it is not a tracked repository file.

## 2. Module and dependency compliance

| Module | Actual responsibility | Audit |
|---|---|---|
| logic | Pure Java domain state, board, rules, action resolution, scheduler, AI, loaders/validators/factory | KEEP |
| core | libGDX application, input, adapter, snapshots/events, presentation model/playback, projection/rendering | KEEP |
| lwjgl3 | Desktop launcher and backend configuration | KEEP |

Dependency direction is lwjgl3 → core → logic. No reverse dependency was found in the inspected source. logic has no libGDX imports in the audited domain paths. BoardProjection and Position are kept separate: Position is a domain coordinate; projection converts world coordinates.

The six logic subsystems in TD are packages/responsibilities, not separate Gradle modules. Do not split the logic Gradle module by package.

## 3. State ownership and mutation audit

### 3.1 Authoritative state

BattleState is the authoritative mutable aggregate. It owns Board, PieceState map, Inventory, globalTurn, phase and result. Board owns rock/occupancy/position indexes. PieceState owns HP/type/cycle/nextActivationTurn/currentDirection but not position. This avoids duplicate mutable position state.

BattleSnapshot is detached immutable data. StateView is the read-only query surface used by rules/AI. BattleViewSnapshot is a UI-facing projection; BattlePresentationModel is a separate mutable playback projection and is not a gameplay authority.

**Decision: KEEP this structure.** Do not merge BattleSnapshot with BattleViewSnapshot or BattlePresentationModel; their ownership and lifecycle differ.

### 3.2 Mutation points

| Mutation | Current owner/path | Audit |
|---|---|---|
| Board place/move/remove | Board via Factory/Resolver | Correct boundary |
| HP/type/direction/promotion | ActionResolver / BattleState | Centralized |
| Equipment charge | ActionResolver → BattleState/Inventory | Centralized |
| globalTurn | BattleController | Correct |
| phase/result | BattleController | Correct |
| nextActivationTurn after normal activation/Skip | BattleController completion callback → TurnScheduler.completeActivation → BattleState | Controller owns schedule commit; compliant with TD ownership |
| promotion schedule T+5 | ActionResolver | Correct timing, but stats source duplicated |

The schedule ownership correction is implemented in Batch 1 of the Refactoring Log: EnemyTurnRunner sequences activations and reports completion; BattleController commits the schedule through TurnScheduler. Keep the runner and scheduler separate.

### 3.3 Invariants

Existing protections include:
- Board prevents duplicate IDs, occupied tile and rock overlap.
- BattleState prevents missing/zero-HP piece mutation and preserves stable spawnOrder.
- Rules are read-only.
- Invalid Player requests return before ActionResolver.
- Resolver applies ordered action effects and returns immutable event lists.
- Controller advances Global Turn once after a valid non-terminal Player action.
- AI receives StateView and returns a decision; it does not mutate BattleState.
- Snapshot collections are defensive/immutable.

Keep these invariants and tests. Do not simplify by bypassing the aggregate or by merging Rules and Resolver.

## 4. Gameplay flow traces

### 4.1 Knight Move

BoardInputHandler converts world click to Position, then submits through BattleControllerAdapter. Adapter maps UI mode to ActionKind. BattleController checks result/phase/payload, KnightRules validates bounds, geometry and occupancy, then ActionResolver moves Knight and emits ActionPerformed + PieceMoved. Controller checks terminal. If ongoing, it advances globalTurn exactly once, emits TurnAdvanced, runs EnemyTurnRunner and restores PLAYER_SELECT if still ongoing. Adapter returns before/after snapshots and ordered events; input handler buffers events; playback updates presentation projection.

Invalid Move is rejected before Resolver; state and event stream remain unchanged.

### 4.2 Sword Attack

The UI Move/Attack mode inspects whether the clicked tile has an Enemy and maps that target to SWORD. KnightRules checks adjacent-8 geometry, target existence/type and occupancy. ActionResolver applies 1 damage; if HP reaches zero it removes the target. Controller performs terminal check and the normal Turn+1/Enemy phase if ongoing.

Risk: UI mode conflates Move and Sword Attack. It is locally understandable but should be expressed as a clear mapping rather than hidden in a mode label if more action types are exposed.

### 4.3 Capture

Logic supports ActionKind.CAPTURE. KnightRules validates L-shape geometry, Enemy target and HP ≤ 2; ActionResolver applies 2 damage, removes the target, then moves Knight into the target tile, emitting ordered damage/removal/move events.

**Integration gap:** ActionMode has no CAPTURE entry. BoardInputHandler's MOVE mode maps Enemy-occupied targets to SWORD, not CAPTURE. Thus Capture is implemented in logic but has no player input route through the current core adapter. GDD requires UI to distinguish Move / Attack / Capture / Equipment / Wait. P1 functional boundary gap; not an architecture-only concern.

### 4.4 Equipment

Cannon Movement and Cannon Attack share orthogonal ray scanning. Exactly one obstacle must precede the target; Movement may land on an empty tile after the screen or kill a weak Enemy, Attack requires an Enemy. Diagonal Skewer scans up to two diagonal tiles, stops at Rock, rejects Knight, requires at least one hit and damages each hit Enemy. Equipment ownership/charges are validated before resolution and consumed only in valid Resolver execution.

All three equipment validations live in KnightRules. This is cohesive with the single Knight action validation pipeline and does not justify adding EquipmentRule + three one-line strategy classes unless targeting behavior gains independent consumers. Keep grouped; extract only if class size/independent reuse materially increases.

### 4.5 Wait

BoardInputHandler submits Wait immediately. Controller validates the Knight/phase, ActionResolver emits ActionPerformed(WAIT) without board effects, then Controller advances Global Turn once and runs Enemy phase. Wait is not a target selection mode and remains available in current UI.

### 4.6 Invalid Action

Controller rejects terminal battle, wrong phase, null payload, unknown actor, non-Knight actor or Rules validation error before calling Resolver. Rejected ActionResult contains unchanged before/after snapshot and no events. UI displays reason and does not enqueue playback events. This is a strong contract; preserve it.

### 4.7 Enemy activation lifecycle

Controller increments Turn and enters ENEMY_RESOLVE. EnemyTurnRunner snapshots due IDs once from TurnScheduler, in deterministic type rank → spawnOrder → ID order. It re-reads each ID from current state; dead/removed IDs are skipped. ActorActivated is emitted before policy decision. EnemyPolicy returns Skip or Act. Act is validated by EnemyRules; invalid AI request throws IllegalStateException per DEC-12. ActionResolver applies the action; terminal is checked after each resolved action. Generic Enemy Move may be followed by Attack on post-Move state; Pawn and Pawn-promoted-to-Queen do not receive that follow-up. Skip advances schedule. Promotion schedule T+5 is not overwritten because type changed during activation.

**P2:** BattleController performs a second terminal check after runner returns. Runner already checks after each action and stops on terminal. The extra check is a safety net for injected test policies/alternate runners; retain unless the boundary contract is narrowed and test fixtures are adjusted.

### 4.8 Pawn path and promotion

PawnPolicy checks attack cone using currentDirection. If no attack, PawnPathfinder finds the next step along shortest route to promotion row, with deterministic tie-breaking. Knight is ignored while planning but cannot be occupied as the actual next tile; the pathfinder recalculates. ActionResolver updates direction after movement and promotes on row 0 in this implementation, preserving ID/spawnOrder and assigning Queen HP=2, cycle=4, nextActivationTurn=globalTurn+5. The GDD/TD row numbering must remain consistent with the code's zero-based row representation.

**P1 gameplay discrepancy:** GDD says if there is truly no promotion path, Pawn falls back to generic AI priority. Current PawnPolicy returns Skip when findNextMove is empty. TD §5.5 describes a fallback proposal (Pawn Move 1 tile and attack only by current direction, no post-Move Attack) and DEC-01 says the fallback geometry requires confirmation. The GDD is the gameplay baseline; current Skip does not implement the GDD fallback. Add a focused fixture where promotion path is impossible but legal Pawn moves remain, then implement the approved fallback. Do not treat the fully boxed-in Skip test as evidence against fallback.

## 5. TD compliance matrix

| TD/GDD area | Source status | Finding |
|---|---|---|
| 3.1–3.2 modules/dependency | Compliant | Three modules, correct direction |
| 3.3 UI legal options + submit revalidation | Partially compliant | Live legalTargets is queried and submit revalidates; TD also says read snapshot in §6.4, reconcile wording |
| 3.4 subsystem/file proposal | Partial | No EquipmentRule/targeting-rule classes, no PieceCatalog; DEC-15 permits avoiding unnecessary abstractions |
| 4.1 single state authority | Compliant | BattleState, Board, immutable snapshots |
| 4.2 mutation ownership | Compliant | Controller commits activation completion through TurnScheduler |
| 4.7–4.8 request/resolve/scheduler contracts | Mostly compliant | Capture UI gap; schedule commit ownership mismatch |
| 5.4 generic Enemy priority | Implemented | Candidate ranking and hypothetical state; add direct threat-specific test |
| 5.5 Pawn BFS/fallback | Partial | No-path fallback mismatch with GDD |
| 5.11 Player turn flow | Implemented | Valid non-terminal action advances once; invalid no mutation |
| 6.5–6.6 DEC-15 OOP direction | Decision made | Composition + Type Object + Strategy; no subclass hierarchy |
| DEC-12 fail-stop | Partial/implemented at desktop loop | Main catches RuntimeException, stops playback/input and displays failure; tests should prove queue stops and valid prior actions retained |

## 6. DEC-15 resolution

DEC-15 is resolved in docs/decisions/DEC-15-composition-strategy-type-object.md.

Chosen: Composition + Type Object + Strategy. PieceState + PieceType remain; EnemyPolicy, PawnPolicy, GenericEnemyPolicy, EnemyAI and HypotheticalView remain. No inheritance hierarchy. Do not add MovementRule/AttackPattern without a proven independent consumer. Do not restore PieceCatalog/PieceSpec merely as DTO wrappers.

One separate data defect remains: ActionResolver hard-codes Queen HP/cycle, while balance.json and BattleFactory already own PieceStatsData. Promotion must use the same immutable stats source as factory setup. This is not a reason to restore the old wrapper classes wholesale.

## 7. Cognitive complexity evidence

| Dimension | Evidence | Assessment |
|---|---|---|
| Trace depth | Player flow: InputHandler → Adapter → Controller → Rules → Resolver → Controller → EnemyRunner → Policy/Rules/Resolver → Adapter/UI Playback | Necessary boundary layers mostly justified; avoid adding more forwarding facades |
| Indirection | ActionRequest/ActionPlan/ValidationOutcome/ActionResult | Distinct contracts; keep |
| State ownership | BattleState + Board + PieceState + snapshot/read view | Clear; keep |
| Change locality | KnightRules holds Player validation including Equipment; ActionResolver holds mutation | Good local change points |
| AI responsibility | Policy chooses; Runner sequences; Rules validate; Resolver mutates | Good separation |
| Duplication | Queen promotion stats duplicated; snapshot rocks copied more than once in adapter | Fix |
| Data flow | DTO records → loader/validator → BalanceData/MapData → Factory | Mostly direct; no catalog wrapper needed except promotion stats access |
| UI flow | Adapter owns ActionKind/UI conversion; BoardInputHandler owns selection/feedback/event buffer | Appropriate but missing Capture mode |
| Test readability | Some test files have stale names/formatting; StubBattleController reimplements domain behavior | Needs cleanup |
| Debuggability | Ordered events and DEC-12 error context | Useful; AI invalid request exception should retain request, enemy, turn and error code |

### Indirection decisions

KEEP ActionPlan: validated execution contract distinct from raw ActionRequest.  
KEEP ValidationOutcome: typed valid/invalid result avoids exceptions for normal input rejection.  
KEEP EnemyDecision: Act/Skip is a real policy output.  
KEEP BattleControllerAdapter: owns domain/UI conversion, snapshot mapping and last-known Knight presentation data.  
KEEP BattlePlayback and BattlePresentationModel: separate queue timing from projection state.  
Do not merge BattleSnapshot and BattleViewSnapshot: one is domain read model, one is UI projection.  
Do not merge TurnScheduler and EnemyTurnRunner: due/order calculation differs from activation sequencing.

## 8. Production file-level decisions (59 files)

Decision labels: KEEP, SIMPLIFY, INVESTIGATE, REWRITE, MOVE, MERGE, REMOVE. These are audit recommendations, not edits.

| File | Actual responsibility | Decision | Finding / action |
|---|---|---|---|
| core/Main.java | Desktop lifecycle, input polling, playback, runtime failure boundary | SIMPLIFY | Responsibilities are application orchestration; retain, consider extracting input polling only if more screens are added |
| core/input/ActionMode.java | UI action modes/labels | REWRITE | Add explicit Capture route and make Move/Attack/Capture mapping unambiguous |
| core/input/BattleControllerAdapter.java | Domain/UI adapter, snapshots, events, action mapping | KEEP/SIMPLIFY | Preserve boundary; remove redundant copy and ensure Capture mapping |
| core/input/BattleControllerPort.java | UI-facing controller contract | KEEP | Stable port used by production adapter and test double |
| core/input/BoardInputHandler.java | Click/action selection, feedback, event buffering | SIMPLIFY | Keep UI-only; expose Capture; avoid hidden Move→Sword branch |
| core/input/UiActionResult.java | Immutable UI result with rejection invariants | KEEP | Distinct UI snapshot contract |
| core/view/BattlePlayback.java | FIFO event timing and playback speed | KEEP | Queue owned directly; no wrapper needed |
| core/view/BattlePresentationModel.java | Mutable presentation projection | KEEP | Separate from gameplay state |
| core/view/BattleViewSnapshot.java | Immutable UI-facing snapshot | KEEP | No legal-target cache; correct |
| core/view/BoardProjection.java | World/board coordinate conversion | KEEP | Domain-independent projection |
| core/view/BoardRenderer.java | Board, pieces, highlights, HUD, runtime error render | SIMPLIFY | Keep cohesive renderer; defer screen split until screen flow exists |
| core/view/PresentationPiece.java | Immutable UI piece record | KEEP | Stable identity and presentation state |
| logic/action/ActionError.java | Domain rejection codes | KEEP | Shared error contract |
| logic/action/ActionKind.java | Domain action kinds | KEEP | Includes Capture; UI currently fails to expose it |
| logic/action/ActionRequest.java | Immutable action input | KEEP | Public request contract |
| logic/action/ActionResult.java | Immutable domain result | KEEP | Preserves before/after/events |
| logic/action/BattleEvent.java | Ordered domain event schema | KEEP | Presentation consumes; preserve event ordering |
| logic/action/EnemyDecision.java | Act/Skip policy result | KEEP | Real semantic contract |
| logic/action/EnemyPolicy.java | Read-only AI strategy interface | KEEP | Strategy boundary |
| logic/ai/EnemyAI.java | Dispatches Pawn vs generic policy | KEEP | Thin but owns type-to-policy dispatch |
| logic/ai/GenericEnemyPolicy.java | Generic Enemy candidate generation/ranking | KEEP | Keep comparator and Candidate; add threat-focused test |
| logic/ai/HypotheticalView.java | Read-only hypothetical state for ranking | KEEP | Prevents temporary mutation of real state |
| logic/ai/PawnPathfinder.java | Initial direction and per-activation BFS | SIMPLIFY | Keep one pathfinding owner; implement no-path fallback contract |
| logic/ai/PawnPolicy.java | Pawn activation decision | REWRITE | Add GDD generic-priority fallback when no promotion path truly exists |
| logic/battle/ActionPlan.java | Validated execution plan | KEEP | Distinct from request; internal |
| logic/battle/ActionResolver.java | Applies mutation and emits events | SIMPLIFY | Replace hard-coded Queen stats with shared balance data; retain mutation-only scope |
| logic/battle/BattleController.java | Public facade, validation/lifecycle/turn/result | SIMPLIFY | Keep; route schedule commit through Controller; assess duplicate terminal safety check |
| logic/battle/BattlePhase.java | Lifecycle phase enum | KEEP | Small domain state |
| logic/battle/BattleResult.java | Victory/Defeat/ongoing enum | KEEP | Domain result contract |
| logic/battle/BattleSnapshot.java | Immutable domain snapshot | KEEP | Detached read model |
| logic/battle/BattleState.java | Mutable authoritative aggregate | KEEP | Package-private; do not expose |
| logic/battle/Board.java | Occupancy and position indexes | KEEP | Single source of position truth |
| logic/battle/Direction.java | Pawn direction/vector | KEEP | Shared geometry value |
| logic/battle/EnemyRules.java | Enemy move/attack geometry and validation | KEEP | Single rule source for AI and resolver validation |
| logic/battle/EnemyTurnRunner.java | Sequential activation orchestration | SIMPLIFY | Keep distinct from Scheduler; route schedule mutation through Controller-owned operation |
| logic/battle/EquipmentState.java | Equipment charge state | KEEP | Small value object |
| logic/battle/EquipmentType.java | Equipment identity | KEEP | Domain enum |
| logic/battle/Inventory.java | Selected equipment and charges | KEEP | Owns inventory invariants |
| logic/battle/KnightRules.java | Knight action validation/legal targets incl equipment | KEEP/SIMPLIFY | Cohesive validation pipeline; do not split into wrappers without reuse |
| logic/battle/PieceState.java | Runtime piece stats/type/schedule/direction | KEEP | Stable identity, immutable state replacement |
| logic/battle/PieceType.java | Type Object enum | KEEP | Chosen DEC-15 model |
| logic/battle/ResultEvaluator.java | Terminal result calculation | KEEP | Separate pure responsibility |
| logic/battle/StateView.java | Read-only domain view | KEEP | AI/rules boundary |
| logic/battle/TurnScheduler.java | Due IDs, ordering and schedule calculation | KEEP/SIMPLIFY | Keep calculation separate; mutation commit must follow Controller ownership |
| logic/battle/ValidationOutcome.java | Valid plan or error | KEEP | Typed validation contract |
| logic/board/Position.java | Immutable board coordinate | KEEP | Canonical coordinate type shared by logic/core |
| logic/data/BalanceLoader.java | Load/validate balance resource | KEEP | Domain-specific loader API |
| logic/data/BalanceValidator.java | Balance schema/invariant validation | KEEP | Separate from JSON decoding |
| logic/data/BattleFactory.java | Creates initial battle/controller | KEEP | Bootstrap boundary |
| logic/data/JsonResourceLoader.java | Shared JSON decode/validation wrapper | KEEP | Removes duplicate decoding code |
| logic/data/MapLoader.java | Load/validate map resource | KEEP | Domain-specific loader API |
| logic/data/MapValidator.java | Map schema/occupancy/identity validation | KEEP | Setup invariants |
| logic/data/dto/BalanceData.java | Immutable balance DTO record | KEEP | Direct configuration data |
| logic/data/dto/MapData.java | Immutable map DTO record | KEEP | Direct configuration data |
| logic/data/dto/PieceData.java | Immutable piece DTO record | KEEP | Direct configuration data |
| logic/data/dto/PieceStatsData.java | Immutable stats DTO record | KEEP | Source for configured stats |
| logic/data/dto/PositionData.java | Immutable coordinate DTO record | KEEP | Loader boundary |
| lwjgl3/desktop/Lwjgl3Launcher.java | LWJGL3 desktop bootstrap | KEEP | Module entry point |
| lwjgl3/desktop/StartupHelper.java | Platform startup helper | KEEP | Framework/platform utility; not gameplay abstraction |

## 9. Test file-level decisions (36 files at 78f6b76; 35 at closeout head)

| Test file | Responsibility | Decision | Action |
|---|---|---|---|
| core/input/BattleControllerAdapterEnemyTurnTest.java | Enemy event/snapshot conversion through adapter | KEEP | Preserve integration coverage |
| core/input/BattleControllerAdapterTest.java | Adapter equipment/result conversion | RENAME/SIMPLIFY | Test class name currently differs from file name; align names and format |
| core/input/BoardInputHandlerTest.java | UI selection, click, feedback, events | KEEP/ADD | Add Capture interaction and mode mapping tests |
| core/input/StubBattleController.java | Rules-rich fake UI port | REMOVE | Reimplementing Knight geometry/occupancy/turn changes duplicates production behavior; input tests should exercise BattleControllerAdapter |
| core/view/BattlePlaybackTest.java | FIFO timing/speed/stop behavior | KEEP | Preserve atomic enqueue and ordering tests |
| core/view/BattlePresentationModelTest.java | Event application to presentation state | KEEP | Preserve stable ID/promotion/removal cases |
| core/view/BattleViewSnapshotTest.java | Snapshot immutability/value behavior | KEEP | Preserve |
| core/view/BoardProjectionTest.java | Coordinate round-trip | KEEP | Preserve |
| logic/ai/GenericEnemyPolicyRankingTest.java | Comparator ordering | KEEP | Must remain in rogueknight.ai because it tests package-private Candidate/RANKING; do not widen production visibility for test consolidation |
| logic/battle/BattleControllerTest.java | Controller lifecycle/invalid atomicity/turn | KEEP | Strong contract suite |
| logic/battle/BattleStateTest.java | Aggregate invariants/snapshot detachment | KEEP | Strong invariant suite |
| logic/battle/BoardTest.java | Occupancy/index invariants | KEEP | Strong focused suite |
| logic/battle/EnemyRulesTest.java | Enemy geometry/validation | KEEP | Keep hand-authored expected sets |
| logic/battle/EnemyTurnIntegrationTest.java | Full enemy flow and event ordering | KEEP | Preserve end-to-end queue cases |
| logic/battle/EnemyTurnRunnerTest.java | Runner sequencing, skip, terminal, fail-stop | KEEP | Keep separate from policy tests |
| logic/battle/EquipmentActionIntegrationTest.java | Equipment validation/resolution/turn | KEEP | Add all invalid charge/target and event-order edges if missing |
| logic/battle/GenericEnemyPolicyTest.java | Generic policy behavior/determinism/purity | KEEP | Add isolated threat-positive/threat-negative tests |
| logic/battle/InventoryTest.java | Loadout/charge invariants | KEEP | Preserve |
| logic/battle/KnightMoveTest.java | Knight move geometry/options | KEEP | Rename to KnightRulesTest only if broadened to all Knight actions; otherwise retain |
| logic/battle/PawnPathfinderTest.java | BFS and initial-direction behavior | KEEP | Initial-direction cases are already consolidated into this cohesive suite |
| logic/battle/PawnPathfinderTest.java | Pawn next-step BFS | KEEP/MERGE | Merge with initial-direction tests only if one cohesive pathfinding suite remains readable |
| logic/battle/PawnTurnTest.java | Pawn policy/activation/promotion | KEEP/ADD | Add no-promotion-path fallback case with legal adjacent move remaining |
| logic/battle/PieceDirectionStateTest.java | Direction preservation/update | KEEP | Preserve |
| logic/battle/PieceStateTest.java | Piece immutable state invariants | KEEP | Preserve |
| logic/battle/ResultEvaluatorTest.java | Victory/Defeat evaluation | KEEP | Preserve precedence and terminal cases |
| logic/battle/TurnSchedulerTest.java | Due IDs/order/cycle schedule | KEEP | Add schedule mutation ownership test through Controller |
| logic/board/PositionTest.java | Coordinate notation/bounds | KEEP | Preserve |
| logic/data/BalanceLoaderTest.java | JSON balance loading | KEEP | Preserve valid/malformed resource cases |
| logic/data/BalanceValidatorTest.java | Balance schema checks | KEEP | Preserve null/missing/range cases |
| logic/data/BattleFactoryTest.java | Initial state/config/schedule construction | KEEP | Add promotion stats source parity assertion |
| logic/data/MapLoaderTest.java | Map JSON decoding | KEEP | Preserve |
| logic/data/MapValidatorTest.java | Map structural/occupancy validation | KEEP | Preserve null entries and error details |
| logic/data/dto/BalanceDataTest.java | Balance DTO mapping | KEEP/INVESTIGATE | Remove if it tests only generated record accessors; retain if it tests JSON schema mapping |
| logic/data/dto/MapDataTest.java | Map DTO mapping | KEEP/INVESTIGATE | Same criterion |
| logic/data/dto/PieceDataTest.java | Piece DTO mapping | KEEP/INVESTIGATE | Same criterion |
| logic/data/dto/PositionDataTest.java | Position DTO mapping | KEEP/INVESTIGATE | Same criterion |
| logic/logic/JsonInfrastructureTest.java | Shared JSON infrastructure | KEEP | Keep resource/decoder error contract |

## 10. Test architecture and invariant coverage

### Strong existing coverage

- Invalid Player requests preserve full snapshot and emit no events.
- Controller turn increments once after valid non-terminal Player action.
- Board occupancy and stable IDs are protected.
- Snapshot is detached and immutable.
- Generic AI ranking order and deterministic selection are tested.
- Hypothetical AI evaluation is checked for non-mutation.
- Enemy queue order, removed actors, Skip schedule and post-Move Attack are covered.
- Promotion stable identity and T+5 schedule have integration coverage.
- Equipment actions are tested through controller/resolver rather than isolated resolver calls.

### Gaps or weak protection

1. Capture has no core/input integration test and no ActionMode path.
2. Pawn no-path generic fallback lacks a test with legal moves still available.
3. Candidate.threat has no clearly isolated positive/negative test.
4. Schedule mutation ownership is not enforced by tests.
5. StubBattleController duplicates domain movement/occupancy logic, risking tests that validate the fake rather than production rules.
6. Test naming drift: PawnDirectionResolverTest no longer tests a resolver class; BattleControllerAdapterTest contains a differently named class.
7. Some tests have compressed formatting and duplicate imports/blank lines, reducing reviewability.
8. DTO record tests need a value check: generated record accessors/equality do not need hand-written tests unless they protect serialization/mapping contracts.

## 11. Refactoring plan — closeout decisions

### Completed in this two-commit closeout
- Synchronized the audit and refactoring log against branch source and the re-uploaded 18-hour scope guidance.
- Removed the rules-rich StubBattleController test fake and moved BoardInputHandler tests onto the production BattleControllerAdapter + BattleController path.
- Kept a small counting decorator only for asserting exactly-once submission; it contains no gameplay rules.
- Preserved all production Java files and gameplay behavior.

### Deliberately not changed
- Capture UI mode/input mapping: BR-05/UI integration, explicitly outside this task's BR-01–BR-04 scope.
- Pawn no-promotion-path fallback: behavior remains blocked until GDD, TD §5.5 and DEC-01/DEC-02 are reconciled. Do not change the currently shipped decision from Skip to another action without that decision.
- Queen promotion HP/cycle configuration: a correct fix requires battle-scoped immutable balance configuration; do not add a global mutable lookup or restore redundant PieceCatalog/PieceSpec wrappers.
- TD §6.4 snapshot/legal-target wording: reconcile with §3.3 before changing the live query contract.

### Closed earlier in this branch
- Enemy activation schedule mutation is committed by BattleController through TurnScheduler; EnemyTurnRunner remains the activation sequencer.
- Duplicate BoardPosition and other forwarding wrappers were removed in earlier commits and are recorded in the refactoring log.

These remaining items are technical debt, not silently accepted behavior changes. The two-commit limit is satisfied; further code changes require a separately scoped task.
- Risk: low if assertions and fixture semantics remain unchanged.

No minimum diff target. Changes should be coherent and justified; no padding.

## 12. Technical debt register

| ID | Debt | Priority | Why it matters |
|---|---|---|---|
| TD-01 | Capture unavailable from core UI | P1 | GDD action set not fully reachable |
| TD-02 | Pawn no-path fallback mismatch | P1 | Enemy behavior differs from GDD |
| TD-03 | Queen promotion stats duplicated | P1 | Balance changes can diverge after promotion |
| TD-04 | EnemyTurnRunner commits schedule mutation | CLOSED | Controller owns completion commit; runner sequences and reports activation |
| TD-05 | StubBattleController duplicates rules | P2 | Test double can hide production defects |
| TD-06 | Test naming/formatting drift | P2 | Harder navigation/review |
| TD-07 | DTO record tests may be redundant | P3 | Test count without meaningful contract |
| TD-08 | Docs drift | P2 | Historical audit statements conflict with current source |
| TD-09 | Generic threat ranking lacks focused test | P2 | Important ranking criterion under-protected |
| TD-10 | Core adapter duplicate snapshot/rocks copy | P3 | Avoidable allocation/copy layer |

## 13. TD traceability and acceptance mapping

| Requirement/contract | Source | Test evidence | Status |
|---|---|---|---|
| Single state owner / immutable snapshot | BattleState, Board, BattleSnapshot, StateView | BattleStateTest, BattleControllerTest | Implemented; preserve |
| Invalid action no mutation | Controller → KnightRules → Resolver gate | BattleControllerTest, KnightMoveTest | Implemented |
| Move/Sword/Capture | KnightRules, ActionResolver | KnightMoveTest, EquipmentActionIntegrationTest; Capture core test missing | Partial |
| Equipment ray/charge | KnightRules, Inventory, ActionResolver | EquipmentActionIntegrationTest, InventoryTest | Implemented; verify all edge cases |
| Turn +1 and Enemy queue | BattleController, EnemyTurnRunner, TurnScheduler | BattleControllerTest, EnemyTurnRunnerTest, EnemyTurnIntegrationTest | Implemented; schedule owner mismatch |
| Generic Enemy ranking | GenericEnemyPolicy, HypotheticalView | GenericEnemyPolicyTest, GenericEnemyPolicyRankingTest | Implemented; threat-focused gap |
| Pawn BFS/promotion | PawnPolicy, PawnPathfinder, ActionResolver | PawnPathfinderTest, PawnTurnTest, PawnDirectionResolverTest | Partial; fallback mismatch |
| Data validation | loaders/validators/DTOs/Factory | BalanceLoaderTest, MapLoaderTest, validators, BattleFactoryTest | Implemented; promotion stats source gap |
| UI snapshot/event playback | Adapter, BoardInputHandler, BattlePlayback, PresentationModel | core test suite | Implemented; Capture gap |
| Runtime fail-stop | EnemyTurnRunner, Main | EnemyTurnRunnerTest; runtime boundary needs integration test | Partial |

## 14. Final metrics

| Metric | Audit base 78f6b76 | Closeout head | Evidence / limitation |
|---|---:|---:|---|
| Production Java files | 59 | 59 | Exact recursive Git trees |
| Test Java files | 36 | 35 | Exact recursive Git trees; removed StubBattleController.java |
| Total Java files | 95 | 94 | Derived |
| Non-Java tracked files | 40 | 40 | Exact recursive Git trees |
| Total tracked files | 135 | 134 | Derived |
| Production LOC | Not measured | Not measured | Historical 3,806 at f81332b is not current |
| Test LOC | Not measured | Not measured | Historical 4,578 at f81332b is not current |
| Production source changes | — | 0 | Test-only simplification; no production Java changed |
| Test files removed | — | 1 | Rules-rich StubBattleController fixture |

File-count reduction is incidental. The value is that BoardInputHandler tests now exercise real validation, turn lifecycle, snapshot conversion and event behavior instead of a second implementation of Knight rules.

## 15. Verification report

- Audit and source were inspected on the PR head through GitHub repository APIs; assistant has no local checkout and did not run Gradle.
- User invoked clean, :logic:test, test and build at 78f6b76; the captured output had no visible failure text but omitted Gradle success summaries/exit codes. This is not recorded as a verified PASS.
- The closeout source change is test-only and leaves production Java unchanged.
- Gradle verification at final closeout head f727f80ea3cba076772aa022f54a3760b4ec1542 is pending user execution; do not treat it as passed until exit codes or BUILD SUCCESSFUL output are supplied.
- Desktop smoke test was not run as part of this closeout because no production input/presentation code changed.

## 16. Scope limitations and open decisions

- No course rubric was provided. DEC-15 is decided for repository architecture; reopen only if the official rubric contains a concrete conflicting requirement.
- Full UI screen flow (Main Menu, Map Preview, Equipment Selection, Result/Restart), Capture UI mode and asset integration are outside the BR-01–BR-04 audit scope.
- TD's legalOptions snapshot wording in §6.4 needs reconciliation with §3.3, which requires UI query plus submit revalidation. Current core asks live legalTargets from controller.
- Existing decision records DEC-01/DEC-02 and GDD/TD fallback details need to be made consistent before implementing Pawn fallback.
- Review-&-Refactor.txt has been re-added by the user and reviewed for its 18-hour timebox and targeted scope; it recommends BR-01–BR-04 focus and explicitly excludes BR-05 UI/assets/integration.

## 17. Closeout status

The user authorized completion within two commits: one audit/documentation update and one coherent source/test cleanup. Both commits are present on refactor/architecture-cleanup-7119. The source/test commit removes the rules-rich test fake and routes BoardInputHandler scenarios through the production BattleControllerAdapter and real BattleController. No production gameplay code or behavior was changed. The remaining blocked items (Pawn fallback semantics, Queen promotion configuration ownership, TD §6.4 wording, Capture UI outside BR-05) are explicitly recorded as technical debt rather than silently changed.


## Closeout addendum — source refresh and final scope (2026-11-29)

### Exact inventory at base 78f6b769

The recursive Git tree contains 135 tracked blobs: 59 production Java files, 36 test Java files and 40 non-Java files. Production distribution: logic 45, core 12, lwjgl3 2. The prior 3,806 production / 4,578 test LOC values belong to f81332b and were not remeasured at 78f6b76; they are not current metrics.

The user re-uploaded `Review-&-Refactor.txt` as a conversation attachment (not a tracked repository file). Its stated time budget is 3 days × 6 hours (18 hours), prioritizing module dependency, State/Board ownership, action validation/resolution, Controller/Enemy AI, and Equipment/Promotion. It explicitly excludes BR5 UI/assets/integration and recommends targeted refactoring rather than a whole-codebase rewrite. This closeout follows that scope and does not claim every class has been independently behavior-verified.

### Corrected decisions

- Enemy activation schedule ownership: CLOSED; BattleController commits completion through TurnScheduler.
- Capture UI mode: OUT OF SCOPE (BR-05). Domain Capture remains implemented; do not claim UI end-to-end support.
- Pawn no-promotion-path fallback: INVESTIGATE/BLOCKED. GDD generic-priority fallback, TD §5.5 fallback proposal and DEC-01's unresolved geometry must be reconciled before changing behavior. The fully blocked Pawn Skip test does not settle the case where another legal move exists.
- Queen promotion stats: INVESTIGATE. ActionResolver currently owns literals for promoted Queen HP/cycle. A correct fix needs battle-scoped immutable balance configuration; do not reintroduce PieceCatalog/PieceSpec as a redundant wrapper or a global mutable lookup.
- Input test fake: REMOVE. StubBattleController duplicates movement geometry, occupancy, turn advancement and sample-board behavior; test through BattleControllerAdapter + real BattleController.
- GenericEnemyPolicyRankingTest: KEEP in rogueknight.ai to preserve package-private test access without widening production API.
- DTO tests: KEEP pending individual assertion/serialization review; record-generated behavior alone may not justify a test, but no test is removed without inspecting its purpose.

### Two-commit completion result

Commit 1 synchronized this audit and the refactoring log. Commit 2 deleted StubBattleController and migrated BoardInputHandlerTest scenarios to the production BattleControllerAdapter backed by a deterministic BattleController snapshot. A small counting decorator remains only to assert exactly-once submission. No production gameplay behavior or public API changes were required.

### Verification boundary

At 78f6b76, user invoked `clean`, `:logic:test`, `test`, and `build`; terminal output returned to prompt without visible failure text but omitted Gradle success summaries/exit codes. Record as invoked/no visible error, not verified PASS. Assistant did not run Gradle or desktop smoke tests. Re-run the same tasks at the final closeout commit and capture exit status/output.


### Final source change — commit 2 of 2

- Deleted `core/src/test/java/rogueknight/core/input/StubBattleController.java` (rules-rich fake with duplicate Knight geometry, occupancy and turn advancement).
- Reworked `BoardInputHandlerTest` to use `BattleControllerAdapter` + `BattleController.fromSnapshot` with a deterministic BattleSnapshot. Tests now pass through real KnightRules, ActionResolver, controller turn lifecycle, adapter snapshot conversion and actual enemy events.
- Retained only a small counting decorator around the real adapter to assert exactly one submission; it contains no gameplay rules.
- The final Git tree has 59 production Java, 35 test Java and 40 non-Java files (134 tracked blobs). No production source file changed.
- Final Gradle verification is pending user execution; no PASS claim is made.


## 18. Consolidation pass — 2026-11-29

This pass is intentionally narrower than the approximate file-count target. The TD/GDD do not justify collapsing state owners, rules, policies, scheduler, resolver, or adapter boundaries merely to reduce the number of Java files.

### Commit 1 — `refactor: keep terminal checks at action boundaries`

- Removed the final post-queue `endIfTerminal` safety-net call from `BattleController.submit`.
- Terminal evaluation already occurs immediately after the resolved Player Action and after every resolved Enemy Action in `EnemyTurnRunner`; Skip and activation completion only update scheduling and do not alter terminal state.
- No lifecycle order, terminal timing, queue order, schedule ownership, or gameplay rule changes.

### Commit 2 — `test: consolidate small DTO and piece-state suites`

- Consolidated `BalanceDataTest`, `MapDataTest`, `PieceDataTest`, and `PositionDataTest` into `DataDtoTest`. JSON field mapping and nullable-field assertions remain covered; PieceData mapping is exercised as part of the map JSON contract.
- Consolidated `PieceStateTest` into `PieceDirectionStateTest`; identity/value validation, HP immutability/clamping, constructor compatibility, direction preservation, snapshot detachment, and invalid direction cases remain covered.
- No production API widened and no test assertions intentionally removed.

### Resulting inventory

At the new head, the recursive Git tree contains 130 tracked files: 59 production Java, 31 test Java, and 40 non-Java files. The production file-count target of approximately 40 was not pursued: reaching it would require merging distinct TD ownership boundaries or hiding public domain contracts. The test target of approximately 20 was also not pursued because the remaining suites protect independent gameplay and integration contracts.

### Verification boundary

The changes were reviewed against the current source and test contents through repository Git objects. The assistant did not run Gradle or desktop smoke tests. Run the sync and verification commands from the task closeout response before treating the branch as verified.


## 19. Mandatory file-count consolidation — production pass

This section supersedes the earlier section 18 inventory and the earlier decision not to consolidate production files. The explicit acceptance thresholds are 35–40 production Java files and 20–22 test Java files.

### Production consolidation
- Nested action vocabulary under its owning contracts: `ActionRequest.ActionKind`, `ActionResult.ActionError`, and `EnemyPolicy.EnemyDecision`.
- Nested battle value enums under state/snapshot owners: `BattleSnapshot.BattlePhase/BattleResult`, `PieceState.PieceType/Direction`, and `EquipmentState.EquipmentType`.
- Grouped balance/map JSON record types under `BalanceData` and `MapData`.
- Moved package-private `ActionPlan` and `ValidationOutcome` declarations into `ActionResolver.java`; both remain package-private and keep their validated-plan/result contracts.
- Moved map/balance validation into their respective loader-owned nested validators and folded the shared JSON read boundary into the data loader. The same decoding and validation error boundary is retained.
- Nested the Pawn-specific strategy under `EnemyAI`, the hypothetical read-only view under `GenericEnemyPolicy`, and presentation-piece value under `BattleViewSnapshot`.
- Kept the Strategy implementations distinct, the mutable BattleState/Board ownership split intact, and Controller/Resolver/Scheduler/EnemyTurnRunner responsibilities separate.

### Production inventory after this pass
- 40 production Java files.
- 31 test Java files before the second commit's test-suite consolidation.
- 40 non-Java tracked files.
- Production count target is met. Test count target remains to be completed in commit 2.


## 20. Mandatory file-count consolidation — test pass (commit 2 of 2)

### Test suite grouping
The remaining test classes were grouped into cohesive JUnit 5 `@Nested` suites. Test methods and assertions were moved, not deleted:

- `BalanceLoaderTest`: nested balance-validation contracts.
- `MapLoaderTest`: nested map-validation contracts.
- `BattleControllerAdapterTest`: nested enemy-turn/terminal UI outcome contracts.
- `BattlePresentationModelTest`: nested immutable view-snapshot contracts.
- `BoardTest`: nested `Position` coordinate/notation contracts.
- `BattleControllerTest`: nested terminal-result evaluation contracts.
- `EnemyTurnRunnerTest`: nested full enemy-turn integration contracts.
- `PawnPathfinderTest`: nested Pawn turn lifecycle contracts.
- `BattleStateTest`: nested PieceState value/direction/snapshot contracts.

The package-private AI ranking test remains in `rogueknight.ai` so it can inspect `GenericEnemyPolicy.Candidate` and `RANKING` without widening production visibility.

### Final inventory
- Production Java: **40**.
- Test Java: **22**.
- Non-Java tracked files: **40**.
- Total tracked files: **102**.

Both requested file-count ranges are met. The source and test trees were inspected through Git objects; Gradle was not run by the assistant. Final build/test verification remains required on the synchronized local checkout.
