package rogueknight.core.input;


import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import rogueknight.ai.EnemyAI;
import rogueknight.battle.BattleController;
import rogueknight.battle.BattleSnapshot;
import rogueknight.battle.Inventory;
import rogueknight.board.Position;
import rogueknight.core.view.BattleViewSnapshot;
import rogueknight.data.BattleFactory;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** T-04.01 / T-04.02 UI slice: equipment modes go through the same port and rules as Move. */
class BattleControllerAdapterTest {

 private static BattleController controller(BattleSnapshot.PieceView... pieces){return BattleController.fromSnapshot(new BattleSnapshot(1,rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT,rogueknight.battle.BattleSnapshot.BattleResult.ONGOING,Set.of(),List.of(pieces),Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT,rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER)),new EnemyAI());}


    @Test
    void enemyPreviewShowsTheRookRaysAndAttackSquaresWithoutChangingTheBattle() {
        BattleController controller = controller(
            new BattleSnapshot.PieceView("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0, Position.fromNotation("d4")),
            new BattleSnapshot.PieceView("rook-1", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 3, 1, Position.fromNotation("a8")),
            new BattleSnapshot.PieceView("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 2, Position.fromNotation("a6"), rogueknight.battle.PieceState.Direction.SOUTH),
            new BattleSnapshot.PieceView("king-1", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 5, 3, Position.fromNotation("h8")));
        BattleControllerAdapter adapter = new BattleControllerAdapter(controller);
        BattleViewSnapshot before = adapter.snapshot();

        BattleControllerPort.EnemyPreview rook = adapter.enemyPreview("rook-1");
        // Slides right along row 8 until the King, and down the a-file until the Pawn on a6.
        assertEquals(Set.of(Position.fromNotation("a7"), Position.fromNotation("b8"), Position.fromNotation("c8"),
            Position.fromNotation("d8"), Position.fromNotation("e8"), Position.fromNotation("f8"),
            Position.fromNotation("g8")), rook.moves());
        // Current attack cells plus the attack range after each legal Move -> Attack.
        // The union includes a8 (the rook's vacated origin) and h8 (the King's occupied square),
        // because EnemyRules.attackCells reports geometric attack range, not only empty cells.
        assertEquals(Set.of(
            Position.fromNotation("a6"), Position.fromNotation("a7"), Position.fromNotation("a8"),
            Position.fromNotation("b7"), Position.fromNotation("b8"),
            Position.fromNotation("c7"), Position.fromNotation("c8"),
            Position.fromNotation("d7"), Position.fromNotation("d8"),
            Position.fromNotation("e7"), Position.fromNotation("e8"),
            Position.fromNotation("f7"), Position.fromNotation("f8"),
            Position.fromNotation("g7"), Position.fromNotation("g8"),
            Position.fromNotation("h8")
        ), rook.attacks());

        BattleControllerPort.EnemyPreview pawn = adapter.enemyPreview("pawn-1");
        assertTrue(pawn.moves().size() <= 1, "a Pawn shows its single path-finder step");
        assertEquals(Set.of(Position.fromNotation("a5"), Position.fromNotation("b5")), pawn.attacks(),
            "the Pawn attack cone faces south (its south-west square is off the board)");
        assertTrue(adapter.enemyPreview("knight").isEmpty());
        assertTrue(adapter.enemyPreview("missing").isEmpty());
        assertEquals(before.piecesById(), adapter.snapshot().piecesById(), "a preview never changes the battle");
    }

    @Test
    void handlesKnightDeathGracefullyWithoutCrashing() throws IOException {
        BattleController controller = controller(new BattleSnapshot.PieceView("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 1, 0, 0, 0, Position.fromNotation("c1")),new BattleSnapshot.PieceView("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, Position.fromNotation("c7"), rogueknight.battle.PieceState.Direction.SOUTH),new BattleSnapshot.PieceView("king-1", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 5, 2, Position.fromNotation("h8")),new BattleSnapshot.PieceView("rook-1", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 2, 3, Position.fromNotation("d6")));
        BattleControllerAdapter adapter = new BattleControllerAdapter(controller);
        adapter.snapshot();
        UiActionResult action = adapter.submitAction("knight", ActionMode.MOVE, Position.fromNotation("d3"));
        assertTrue(action.accepted());

        BattleViewSnapshot snapshot = adapter.snapshot();
        assertFalse(snapshot.piecesById().containsKey("knight"));
        assertTrue(adapter.legalTargets("knight", ActionMode.MOVE).isEmpty());
    }

    private BattleControllerAdapter createAdapter() throws IOException {
        return new BattleControllerAdapter(new BattleFactory().createMap01Controller(
            rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER,
            rogueknight.action.EnemyPolicy.NONE));
    }

    @Test
    void vitalityAddsTwoHealthPipsToTheBattlePresentation() throws IOException {
        BattleControllerAdapter adapter = new BattleControllerAdapter(
            new BattleFactory().createMap01Controller(
                rogueknight.battle.EquipmentState.EquipmentType.HP_BOOST,
                null,
                rogueknight.action.EnemyPolicy.NONE
            )
        );

        // Normal difficulty starts at 4 HP; Vitality adds 2, so the presentation shows 6 pips.
        assertEquals(6, adapter.snapshot().knightMaxHp());
        assertEquals(6, rogueknight.core.view.BattlePresentationModel.from(adapter.snapshot()).knightMaxHp());
        assertEquals(List.of(ActionMode.WAIT, ActionMode.MOVE), adapter.availableModes(),
            "the passive HP item must not appear as a selectable action");
    }

    @Test
    void cannonMovementTargetsOnMap01_matchOpening() throws IOException {
        BattleControllerAdapter adapter = createAdapter();

        assertEquals(
            java.util.Set.of(
                Position.fromNotation("d4"),
                Position.fromNotation("d5"),
                Position.fromNotation("d6"),
                Position.fromNotation("d7")
            ),
            adapter.legalTargets("knight", ActionMode.CANNON_MOVEMENT)
        );
    }

    @Test
    void cannonCaptureOnD7_acceptedAndConsumesChargeOnce() throws IOException {
        BattleControllerAdapter adapter = createAdapter();

        UiActionResult result = adapter.submitAction(
            "knight", ActionMode.CANNON_MOVEMENT, Position.fromNotation("d7"));

        assertTrue(result.accepted());
        assertEquals(Position.fromNotation("d7"), result.after().knightPosition());
        assertTrue(adapter.legalTargets("knight", ActionMode.CANNON_MOVEMENT).isEmpty());
    }

    @Test
    void invalidCannonTargetD8_rejectedAndStateUnchanged() throws IOException {
        BattleControllerAdapter adapter = createAdapter();
        BattleViewSnapshot before = adapter.snapshot();

        UiActionResult result = adapter.submitAction(
            "knight", ActionMode.CANNON_MOVEMENT, Position.fromNotation("d8"));

        assertFalse(result.accepted());
        assertEquals(before, adapter.snapshot());
    }

    @Test
    void unownedCannonAttack_rejectedWithEquipmentNotOwned() throws IOException {
        BattleControllerAdapter adapter = createAdapter();

        UiActionResult result = adapter.submitAction(
            "knight", ActionMode.CANNON_ATTACK, Position.fromNotation("d7"));

        assertFalse(result.accepted());
        assertEquals("EQUIPMENT_NOT_OWNED", result.errorReason());
    }

    @Test
    void handlerHighlightsFollowSelectedMode_andResetAfterAcceptedAction() throws IOException {
        BattleControllerAdapter adapter = createAdapter();
        var projection = new rogueknight.core.view.BoardProjection(0f, 0f, 48f);
        BoardInputHandler handler = new BoardInputHandler(projection, adapter);

        handler.selectMode(ActionMode.CANNON_MOVEMENT);
        assertEquals(adapter.legalTargets("knight", ActionMode.CANNON_MOVEMENT), handler.getHighlightTargets());
        assertFalse(handler.getHighlightTargets().isEmpty());

        handler.handleWorldClick(projection.getCellCenterX(3), projection.getCellCenterY(3)); // d4
        assertEquals(ActionMode.MOVE, handler.getMode());
        assertEquals(Position.fromNotation("d4"), handler.getCurrentSnapshot().knightPosition());
    }

    @Test
    void availableModes_listOwnedEquipment_andDropUsedOnes() throws IOException {
        BattleControllerAdapter adapter = createAdapter();

        assertEquals(
            java.util.List.of(ActionMode.WAIT, ActionMode.MOVE, ActionMode.CANNON_MOVEMENT, ActionMode.DIAGONAL_SKEWER),
            adapter.availableModes()
        );

        adapter.submitAction("knight", ActionMode.CANNON_MOVEMENT, Position.fromNotation("d4"));

        assertEquals(
            java.util.List.of(ActionMode.WAIT, ActionMode.MOVE, ActionMode.DIAGONAL_SKEWER),
            adapter.availableModes()
        );
        assertEquals(ActionMode.DIAGONAL_SKEWER, adapter.availableModes().get(2));
    }

    @Test
    void waitIsAlwaysFirstAndSubmitsWithoutTarget() throws IOException {
        BattleControllerAdapter adapter = createAdapter();
        BattleViewSnapshot before = adapter.snapshot();

        assertEquals(ActionMode.WAIT, adapter.availableModes().get(0));
        UiActionResult result = adapter.submitWait("knight");

        assertTrue(result.accepted());
        assertEquals(before.globalTurn() + 1, result.after().globalTurn());
        assertEquals(before.knightPosition(), result.after().knightPosition());
    }

    @Test
    void defaultMoveAttackClickOnAdjacentEnemySubmitsSword() {
        BattleController controller = controller(new BattleSnapshot.PieceView("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 3, 0, 0, 0, Position.fromNotation("d4")),new BattleSnapshot.PieceView("rook", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 3, 1, Position.fromNotation("e5")),new BattleSnapshot.PieceView("king", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 5, 2, Position.fromNotation("h8")));
        BattleControllerAdapter adapter = new BattleControllerAdapter(controller);
        var projection = new rogueknight.core.view.BoardProjection(0f, 0f, 48f);
        BoardInputHandler handler = new BoardInputHandler(projection, adapter);

        assertTrue(handler.getHighlightTargets().contains(Position.fromNotation("e5")));
        handler.handleWorldClick(projection.getCellCenterX(4), projection.getCellCenterY(4));

        assertEquals(1, controller.snapshot().pieceById("rook").orElseThrow().hp());
        assertTrue(handler.getFeedbackMessage().contains("Sword Attack"));
        assertEquals(ActionMode.MOVE, handler.getMode());
    }

    @Test
    void defaultMovePrefersCaptureWhenEnemyIsOnKnightLAndCaptureIsLethal() {
        BattleController controller = controller(
            new BattleSnapshot.PieceView("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 3, 0, 0, 0, Position.fromNotation("d4")),
            new BattleSnapshot.PieceView("pawn", rogueknight.battle.PieceState.PieceType.PAWN, 2, 2, 2, 1, Position.fromNotation("c6")),
            new BattleSnapshot.PieceView("king", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 5, 2, Position.fromNotation("h8"))
        );
        BattleControllerAdapter adapter = new BattleControllerAdapter(controller);
        var projection = new rogueknight.core.view.BoardProjection(0f, 0f, 48f);
        BoardInputHandler handler = new BoardInputHandler(projection, adapter);

        assertTrue(handler.getHighlightTargets().contains(Position.fromNotation("c6")));
        handler.handleWorldClick(projection.getCellCenterX(2), projection.getCellCenterY(5));

        assertEquals(Position.fromNotation("c6"), handler.getCurrentSnapshot().knightPosition());
        assertFalse(handler.getCurrentSnapshot().piecesById().containsKey("pawn"));
        assertTrue(handler.getFeedbackMessage().contains("Capture Move"));
    }

    @Test
    void defaultMoveModeHighlightsAdjacentEnemySquaresForSwordAttack() {
        BattleController controller = controller(
            new BattleSnapshot.PieceView("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 3, 0, 0, 0, Position.fromNotation("d4")),
            new BattleSnapshot.PieceView("rook", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 3, 1, Position.fromNotation("e5")),
            new BattleSnapshot.PieceView("king", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 5, 2, Position.fromNotation("h8"))
        );
        BattleControllerAdapter adapter = new BattleControllerAdapter(controller);

        assertTrue(adapter.legalTargets("knight", ActionMode.MOVE).contains(Position.fromNotation("e5")));
    }

    @Test
    void handlerIgnoresUsedOrUnownedMode() throws IOException {
        BattleControllerAdapter adapter = createAdapter();
        var projection = new rogueknight.core.view.BoardProjection(0f, 0f, 48f);
        BoardInputHandler handler = new BoardInputHandler(projection, adapter);

        handler.selectMode(ActionMode.CANNON_ATTACK);
        assertEquals(ActionMode.MOVE, handler.getMode());

        handler.selectMode(ActionMode.CANNON_MOVEMENT);
        handler.handleWorldClick(projection.getCellCenterX(3), projection.getCellCenterY(3)); // d4
        handler.selectMode(ActionMode.CANNON_MOVEMENT);
        assertEquals(ActionMode.MOVE, handler.getMode());
    }

    @Test
    void waitResultExposesOrderedEnemyEventsToPresentationLayer() {
        BattleControllerAdapter adapter = new BattleControllerAdapter(controller(new BattleSnapshot.PieceView("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0, Position.fromNotation("d4")),new BattleSnapshot.PieceView("king", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 5, 2, Position.fromNotation("h8")),new BattleSnapshot.PieceView("rook", rogueknight.battle.PieceState.PieceType.ROOK, 3, 3, 2, 1, Position.fromNotation("e4"))));

        UiActionResult result = adapter.submitWait("knight");

        assertTrue(result.accepted());
        assertEquals(
            java.util.List.of(
                new rogueknight.action.BattleEvent.ActionPerformed(
                    rogueknight.action.ActionRequest.ActionKind.WAIT, "knight"),
                new rogueknight.action.BattleEvent.TurnAdvanced(1, 2),
                new rogueknight.action.BattleEvent.ActorActivated("rook", Position.fromNotation("e4"), 2),
                new rogueknight.action.BattleEvent.ActionPerformed(
                    rogueknight.action.ActionRequest.ActionKind.ATTACK, "rook"),
                new rogueknight.action.BattleEvent.PieceDamaged("knight", 1, 4)
            ),
            result.events()
        );
    }

    @Nested
    class EnemyTurnOutcome {

         @Test void knightKilledByEnemyTurnShowsDefeatWithoutCrashing(){
          BattleSnapshot setup=new BattleSnapshot(1,rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT,rogueknight.battle.BattleSnapshot.BattleResult.ONGOING,Set.of(),List.of(
           new BattleSnapshot.PieceView("knight",rogueknight.battle.PieceState.PieceType.KNIGHT,1,0,0,0,Position.fromNotation("d4")),
           new BattleSnapshot.PieceView("rook-1",rogueknight.battle.PieceState.PieceType.ROOK,2,3,2,1,Position.fromNotation("d6")),
           new BattleSnapshot.PieceView("king-1",rogueknight.battle.PieceState.PieceType.KING,5,5,5,2,Position.fromNotation("h8"))
          ),Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT,rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK));
          BattleControllerAdapter adapter=new BattleControllerAdapter(BattleController.fromSnapshot(setup,new EnemyAI()));
          UiActionResult result=adapter.submitAction("knight",ActionMode.MOVE,Position.fromNotation("d3"));
          assertTrue(result.accepted()); assertEquals(Position.fromNotation("d3"),result.after().knightPosition());
          assertFalse(result.after().piecesById().containsKey("knight"));
          assertTrue(result.events().stream().anyMatch(event -> event instanceof rogueknight.action.BattleEvent.BattleEnded ended && ended.result() == rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT));
          assertTrue(adapter.legalTargets("knight",ActionMode.MOVE).isEmpty()); assertDoesNotThrow(adapter::snapshot);
         }
    }
}
