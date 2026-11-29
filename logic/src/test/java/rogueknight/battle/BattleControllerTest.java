package rogueknight.battle;


import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import rogueknight.action.*;
import rogueknight.board.Position;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 * BattleControllerTest  |  T-02.01
 * Điều phối submit: actor, phase, result, invalid không mutate, turn tăng đúng một lần.
 * Fixture: Knight K1 (HP3) ở d4, King KG ở h8, Rook R1 ở a8; loadout đã dùng một charge.
 */
class BattleControllerTest {


    private static final String KNIGHT = "K1";

    private static Position at(String notation) {
        return Position.fromNotation(notation);
    }

    private static BattleState fixture() {
        BattleState state = new BattleState(Set.of(at("c4")),
                Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
        state.addPiece(new PieceState(KNIGHT, rogueknight.battle.PieceState.PieceType.KNIGHT, 3, 0, 0, 0), at("d4"));
        state.addPiece(new PieceState("KG", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 5, 1), at("h8"));
        state.addPiece(new PieceState("R1", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 3, 2), at("a8"));
        state.consumeEquipment(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT);
        return state;
    }

    private static void assertRejectedUnchanged(ActionResult result, rogueknight.action.ActionResult.ActionError expected,
                                                BattleSnapshot before, BattleController controller) {
        assertFalse(result.accepted());
        assertEquals(expected, result.error());
        assertEquals(before, controller.snapshot());
        assertTrue(result.events().isEmpty());
    }

    @Test
    void unknownActorIsRejectedWithoutMutation() {
        BattleController controller = new BattleController(fixture());
        BattleSnapshot before = controller.snapshot();

        assertRejectedUnchanged(controller.submit(ActionRequest.move("ghost", at("e6"))),
                rogueknight.action.ActionResult.ActionError.UNKNOWN_ACTOR, before, controller);
    }

    @Test
    void enemyActorIsNotAPlayerActor() {
        BattleController controller = new BattleController(fixture());
        BattleSnapshot before = controller.snapshot();

        // a8 -> b7 sẽ là ô kề hợp lệ nếu là Knight.
        assertRejectedUnchanged(controller.submit(ActionRequest.move("R1", at("b7"))),
                rogueknight.action.ActionResult.ActionError.NOT_PLAYER_ACTOR, before, controller);
    }

    @Test
    void missingPayloadIsRejected() {
        BattleController controller = new BattleController(fixture());
        BattleSnapshot before = controller.snapshot();

        assertRejectedUnchanged(controller.submit(null), rogueknight.action.ActionResult.ActionError.INVALID_PAYLOAD, before, controller);
        assertRejectedUnchanged(controller.submit(new ActionRequest(null, rogueknight.action.ActionRequest.ActionKind.MOVE, 4, 5)),
                rogueknight.action.ActionResult.ActionError.INVALID_PAYLOAD, before, controller);
        assertRejectedUnchanged(controller.submit(new ActionRequest(KNIGHT, null, 4, 5)),
                rogueknight.action.ActionResult.ActionError.INVALID_PAYLOAD, before, controller);
    }

    @Test
    void submitOutsidePlayerSelectIsRejected() {
        BattleState state = fixture();
        state.setPhase(rogueknight.battle.BattleSnapshot.BattlePhase.ENEMY_RESOLVE);
        BattleController controller = new BattleController(state);
        BattleSnapshot before = controller.snapshot();

        assertRejectedUnchanged(controller.submit(ActionRequest.move(KNIGHT, at("e6"))),
                rogueknight.action.ActionResult.ActionError.WRONG_PHASE, before, controller);
        assertTrue(controller.legalTargets(KNIGHT, rogueknight.action.ActionRequest.ActionKind.MOVE).isEmpty());
    }

    @Test
    void controllerTakesAnOwnedSnapshotAndDoesNotRetainCallerMutableAlias() {
        BattleState initial = fixture();
        BattleController controller = new BattleController(initial);

        initial.movePiece(KNIGHT, at("e6"));
        initial.replacePiece(initial.pieceState(KNIGHT).orElseThrow().withHp(1));
        initial.consumeEquipment(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER);

        BattleSnapshot owned = controller.snapshot();
        assertEquals(at("d4"), owned.pieceById(KNIGHT).orElseThrow().position());
        assertEquals(3, owned.pieceById(KNIGHT).orElseThrow().hp());
        assertEquals(1, owned.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
    }

    @Test
    void submitAfterBattleFinishedIsRejected() {
        BattleState state = fixture();
        state.finish(rogueknight.battle.BattleSnapshot.BattleResult.VICTORY);
        BattleController controller = new BattleController(state);
        BattleSnapshot before = controller.snapshot();

        assertRejectedUnchanged(controller.submit(ActionRequest.move(KNIGHT, at("e6"))),
                rogueknight.action.ActionResult.ActionError.BATTLE_FINISHED, before, controller);
        assertEquals(rogueknight.battle.BattleSnapshot.BattlePhase.FINISHED, controller.snapshot().phase());
        assertTrue(controller.legalTargets(KNIGHT, rogueknight.action.ActionRequest.ActionKind.MOVE).isEmpty());
    }

    @Test
    void invalidMoveKeepsHpChargeTurnAndSchedule() {
        BattleController controller = new BattleController(fixture());

        ActionResult result = controller.submit(ActionRequest.move(KNIGHT, at("d6")));

        BattleSnapshot after = controller.snapshot();
        assertFalse(result.accepted());
        assertEquals(1, after.globalTurn());
        assertEquals(rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT, after.phase());
        assertEquals(3, after.pieceById(KNIGHT).orElseThrow().hp());
        assertEquals(at("d4"), after.pieceById(KNIGHT).orElseThrow().position());
        assertEquals(0, after.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT));
        assertEquals(1, after.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
        assertEquals(5, after.pieceById("KG").orElseThrow().nextActivationTurn());
        assertEquals(3, after.pieceById("R1").orElseThrow().nextActivationTurn());
    }

    @Test
    void waitAdvancesTurnOnceWithoutMovingKnightOrChangingHp() {
        BattleController controller = new BattleController(fixture(), EnemyPolicy.NONE);
        BattleSnapshot before = controller.snapshot();

        ActionResult result = controller.submit(ActionRequest.waitAction(KNIGHT));

        assertTrue(result.accepted());
        assertEquals(2, result.after().globalTurn());
        assertEquals(at("d4"), result.after().pieceById(KNIGHT).orElseThrow().position());
        assertEquals(3, result.after().pieceById(KNIGHT).orElseThrow().hp());
        assertEquals(before.inventory(), result.after().inventory());
    }

    @Test
    void validMoveAdvancesTurnExactlyOnce() {
        BattleController controller = new BattleController(fixture());

        ActionResult first = controller.submit(ActionRequest.move(KNIGHT, at("e6")));
        ActionResult second = controller.submit(ActionRequest.move(KNIGHT, at("e5")));

        assertEquals(1, first.before().globalTurn());
        assertEquals(2, first.after().globalTurn());
        assertEquals(3, second.after().globalTurn());
        assertEquals(3, controller.snapshot().globalTurn());
    }

    @Test
    void validMoveKeepsUnrelatedStateUnchanged() {
        BattleController controller = new BattleController(fixture());
        BattleSnapshot before = controller.snapshot();

        controller.submit(ActionRequest.move(KNIGHT, at("e6")));

        BattleSnapshot after = controller.snapshot();
        assertEquals(before.inventory(), after.inventory());
        assertEquals(before.rocks(), after.rocks());
        assertEquals(before.pieceById("KG"), after.pieceById("KG"));
        assertEquals(before.pieceById("R1"), after.pieceById("R1"));
        assertEquals(3, after.pieceById(KNIGHT).orElseThrow().hp());
        assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.ONGOING, after.result());
    }

    @Test
    void earlierSnapshotIsNotAffectedByLaterMove() {
        BattleController controller = new BattleController(fixture());
        BattleSnapshot before = controller.snapshot();

        ActionResult result = controller.submit(ActionRequest.move(KNIGHT, at("e6")));

        assertEquals(at("d4"), before.pieceById(KNIGHT).orElseThrow().position());
        assertEquals(before, result.before());
        assertEquals(1, before.globalTurn());
    }

    @Test
    void enemyPhaseRunsOnceAfterTurnAdvanceAndSeesNewPosition() {
        List<String> trace = new ArrayList<>();
        EnemyPolicy stub = (view, enemyId) -> {
            trace.add(view.globalTurn() + ":" + view.positionOf(KNIGHT).orElseThrow());
            return rogueknight.action.EnemyPolicy.EnemyDecision.skip("TEST");
        };
        BattleState state = fixture();
        state.replacePiece(state.pieceState("R1").orElseThrow().withNextActivationTurn(2));
        BattleController controller = new BattleController(state, stub);

        controller.submit(ActionRequest.move(KNIGHT, at("d6")));
        assertTrue(trace.isEmpty(), "invalid request must not start the enemy phase");

        controller.submit(ActionRequest.move(KNIGHT, at("e6")));
        assertEquals(List.of("2:e6"), trace);
    }

    @Test
    void enemyPhaseEventsFollowPlayerEvents() {
        List<String> trace = new ArrayList<>();
        EnemyPolicy stub = (view, enemyId) -> {
            trace.add(enemyId + "@" + view.globalTurn());
            return rogueknight.action.EnemyPolicy.EnemyDecision.skip("READ_ONLY_TEST");
        };
        BattleState state = fixture();
        state.replacePiece(state.pieceState("R1").orElseThrow().withNextActivationTurn(2));
        BattleController controller = new BattleController(state, stub);

        ActionResult result = controller.submit(ActionRequest.move(KNIGHT, at("e6")));

        assertEquals(List.of(
                new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.MOVE, KNIGHT),
                new BattleEvent.PieceMoved(KNIGHT, at("d4"), at("e6")),
                new BattleEvent.TurnAdvanced(1, 2),
                new BattleEvent.ActorActivated("R1", at("a8"), 2)), result.events());
        assertEquals(List.of("R1@2"), trace);
        assertEquals(at("a8"), result.after().pieceById("R1").orElseThrow().position());
    }

    @Nested
    class TerminalEvaluation {
        
        
            private static Position at(String notation) {
                return Position.fromNotation(notation);
            }
        
            private static BattleState emptyBattle() {
                return new BattleState(Set.of(), Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK));
            }
        
            private static PieceState piece(String id, rogueknight.battle.PieceState.PieceType type, int spawnOrder) {
                return new PieceState(id, type, 2, 3, 3, spawnOrder);
            }
        
            @Test
            void knightKingAndNonKingEnemyAliveIsOngoing() {
                BattleState state = emptyBattle();
                state.addPiece(piece("K", rogueknight.battle.PieceState.PieceType.KNIGHT, 0), at("d1"));
                state.addPiece(piece("KG", rogueknight.battle.PieceState.PieceType.KING, 1), at("d8"));
                state.addPiece(piece("R", rogueknight.battle.PieceState.PieceType.ROOK, 2), at("h8"));
        
                assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.ONGOING, ResultEvaluator.evaluate(state));
            }
        
            @Test
            void kingDeadIsVictoryEvenWithRookAlive() {
                BattleState state = emptyBattle();
                state.addPiece(piece("K", rogueknight.battle.PieceState.PieceType.KNIGHT, 0), at("d1"));
                state.addPiece(piece("R", rogueknight.battle.PieceState.PieceType.ROOK, 2), at("h8"));
        
                assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.VICTORY, ResultEvaluator.evaluate(state));
            }
        
            @Test
            void onlyKingLeftIsVictory() {
                BattleState state = emptyBattle();
                state.addPiece(piece("K", rogueknight.battle.PieceState.PieceType.KNIGHT, 0), at("d1"));
                state.addPiece(piece("KG", rogueknight.battle.PieceState.PieceType.KING, 1), at("d8"));
        
                assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.VICTORY, ResultEvaluator.evaluate(state));
            }
        
            @Test
            void promotedQueenCountsAsNonKingEnemy() {
                BattleState state = emptyBattle();
                state.addPiece(piece("K", rogueknight.battle.PieceState.PieceType.KNIGHT, 0), at("d1"));
                state.addPiece(piece("KG", rogueknight.battle.PieceState.PieceType.KING, 1), at("d8"));
                state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.QUEEN, 2, 4, 11, 2, null), at("a1"));
        
                assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.ONGOING, ResultEvaluator.evaluate(state));
            }
        
            @Test
            void knightGoneIsDefeat() {
                BattleState state = emptyBattle();
                state.addPiece(piece("KG", rogueknight.battle.PieceState.PieceType.KING, 1), at("d8"));
                state.addPiece(piece("R", rogueknight.battle.PieceState.PieceType.ROOK, 2), at("h8"));
        
                assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT, ResultEvaluator.evaluate(state));
            }
        
            @Test
            void knightAndKingBothGoneIsDefeatByDec11() {
                BattleState state = emptyBattle();
                state.addPiece(piece("R", rogueknight.battle.PieceState.PieceType.ROOK, 2), at("h8"));
        
                assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT, ResultEvaluator.evaluate(state));
            }
        
            @Test
            void evaluateDoesNotMutateState() {
                BattleState state = emptyBattle();
                state.addPiece(piece("K", rogueknight.battle.PieceState.PieceType.KNIGHT, 0), at("d1"));
                state.addPiece(piece("R", rogueknight.battle.PieceState.PieceType.ROOK, 2), at("h8"));
                BattleSnapshot before = state.snapshot();
        
                ResultEvaluator.evaluate(state);
        
                assertEquals(before, state.snapshot());
            }
    }
}
