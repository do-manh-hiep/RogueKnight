package rogueknight.core.input;

import org.junit.jupiter.api.Test;
import rogueknight.action.BattleEvent;
import rogueknight.ai.EnemyAI;
import rogueknight.battle.BattleController;
import rogueknight.battle.BattleSnapshot;
import rogueknight.battle.Inventory;
import rogueknight.board.Position;
import rogueknight.core.view.BattleViewSnapshot;
import rogueknight.core.view.BoardProjection;
import rogueknight.data.BattleFactory;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardInputHandlerTest {
    private final BoardProjection projection = new BoardProjection(128f, 48f, 48f);

    private static BattleController createController() {
        BattleSnapshot setup = new BattleSnapshot(
            1,
            rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT,
            rogueknight.battle.BattleSnapshot.BattleResult.ONGOING,
            Set.of(Position.fromNotation("e6")),
            List.of(
                new BattleSnapshot.PieceView(
                    "knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0, Position.fromNotation("d4")),
                new BattleSnapshot.PieceView(
                    "king", rogueknight.battle.PieceState.PieceType.KING, 5, 5, 5, 2, Position.fromNotation("h8")),
                new BattleSnapshot.PieceView(
                    "rook", rogueknight.battle.PieceState.PieceType.ROOK, 3, 3, 2, 1, Position.fromNotation("e4"))
            ),
            Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER)
        );
        return BattleController.fromSnapshot(setup, new EnemyAI());
    }

    private CountingController createCountingController() {
        return new CountingController(new BattleControllerAdapter(createController()));
    }

    @Test
    void clickInsideValidSquareSubmitsExactlyOnceAndUpdatesState() {
        var controller = createCountingController();
        var handler = new BoardInputHandler(projection, controller);

        boolean handled = handler.handleWorldClick(
            projection.getCellCenterX(2),
            projection.getCellCenterY(5)
        );

        assertTrue(handled);
        assertEquals(1, controller.submissionCount());
        assertEquals(Position.fromNotation("c6"), handler.getCurrentSnapshot().knightPosition());
        assertEquals(2, handler.getCurrentSnapshot().globalTurn());
        assertTrue(
            handler.getFeedbackMessage().contains("Move: "),
            "Thông báo thực tế: [" + handler.getFeedbackMessage() + "]"
        );
    }

    @Test
    void clickOutsideBoardDoesNotSubmitAndUpdatesMessage() {
        var controller = createCountingController();
        var handler = new BoardInputHandler(projection, controller);
        var initialSnapshot = handler.getCurrentSnapshot();

        boolean handled = handler.handleWorldClick(10f, 10f);

        assertFalse(handled);
        assertEquals(0, controller.submissionCount());
        assertEquals(initialSnapshot, handler.getCurrentSnapshot());
        assertEquals("Outside the board", handler.getFeedbackMessage());
    }

    @Test
    void rejectedMovePreservesSnapshotAndDoesNotCreateFakeState() {
        var controller = createCountingController();
        var handler = new BoardInputHandler(projection, controller);
        var initialSnapshot = handler.getCurrentSnapshot();

        boolean handled = handler.handleWorldClick(
            projection.getCellCenterX(4),
            projection.getCellCenterY(5)
        );

        assertTrue(handled);
        assertEquals(1, controller.submissionCount());
        assertEquals(initialSnapshot, handler.getCurrentSnapshot());
        assertEquals(1, handler.getCurrentSnapshot().globalTurn());
        assertEquals(Position.fromNotation("d4"), handler.getCurrentSnapshot().knightPosition());
        assertTrue(handler.getFeedbackMessage().contains("Can't target"));
        assertTrue(handler.getFeedbackMessage().contains("a rock is in the way"));
    }

    @Test
    void waitActionExecutesImmediatelyWithoutBoardClick() {
        var controller = createCountingController();
        var handler = new BoardInputHandler(projection, controller);
        int beforeTurn = handler.getCurrentSnapshot().globalTurn();

        assertEquals(
            List.of(
                ActionMode.WAIT,
                ActionMode.MOVE,
                ActionMode.CANNON_MOVEMENT,
                ActionMode.DIAGONAL_SKEWER
            ),
            handler.getAvailableModes()
        );
        handler.selectMode(ActionMode.WAIT);

        assertEquals(beforeTurn + 1, handler.getCurrentSnapshot().globalTurn());
        assertEquals(ActionMode.MOVE, handler.getMode());
        assertEquals(1, controller.submissionCount());
    }

    @Test
    void clickingKnightItselfSelectsWithoutSubmittingMove() {
        var controller = createCountingController();
        var handler = new BoardInputHandler(projection, controller);

        boolean handled = handler.handleWorldClick(
            projection.getCellCenterX(3),
            projection.getCellCenterY(3)
        );

        assertTrue(handled);
        assertEquals(0, controller.submissionCount());
        assertEquals(Position.fromNotation("d4"), handler.getCurrentSnapshot().knightPosition());
        assertTrue(handler.getFeedbackMessage().contains("Knight at"));
    }

    @Test
    void selectingByCurrentIndexUsesCompactedEquipmentList() throws Exception {
        var controller = new BattleFactory().createMap01Controller(
            rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT,
            rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER,
            rogueknight.action.EnemyPolicy.NONE
        );
        var adapter = new BattleControllerAdapter(controller);
        var handler = new BoardInputHandler(projection, adapter);

        assertEquals(
            List.of(
                ActionMode.WAIT,
                ActionMode.MOVE,
                ActionMode.CANNON_MOVEMENT,
                ActionMode.DIAGONAL_SKEWER
            ),
            handler.getAvailableModes()
        );

        var cannonResult = adapter.submitAction(
            "knight", ActionMode.CANNON_MOVEMENT, Position.fromNotation("d4"));
        assertTrue(cannonResult.accepted());
        assertEquals(
            List.of(ActionMode.WAIT, ActionMode.MOVE, ActionMode.DIAGONAL_SKEWER),
            handler.getAvailableModes()
        );

        handler.selectAction(2);
        assertEquals(ActionMode.DIAGONAL_SKEWER, handler.getMode());
        handler.selectAction(2);
        assertEquals(null, handler.getMode(), "deselecting an action enters Inspect");
        assertTrue(handler.getHighlightTargets().isEmpty());
    }

    @Test
    void inspectHasNoActionTargetsAndAValidActionRestoresMoveDefault() {
        var handler = new BoardInputHandler(
            projection,
            new BattleControllerAdapter(createController())
        );

        handler.selectMode(null);
        assertEquals(null, handler.getMode());
        assertTrue(handler.getHighlightTargets().isEmpty());

        assertTrue(handler.handleWorldClick(
            projection.getCellCenterX(2),
            projection.getCellCenterY(5)
        ));
        assertEquals(null, handler.getMode(), "Inspect cannot submit an action");

        handler.selectMode(ActionMode.MOVE);
        handler.handleWorldClick(
            projection.getCellCenterX(2),
            projection.getCellCenterY(5)
        );
        assertEquals(ActionMode.MOVE, handler.getMode(),
            "a successful action restores Move as the selected default");
    }

    @Test
    void selectingOutOfRangeActionIndexDoesNotChangeSelectedMode() {
        var handler = new BoardInputHandler(
            projection,
            new BattleControllerAdapter(createController())
        );

        handler.selectAction(4);

        assertEquals(ActionMode.MOVE, handler.getMode());
        assertTrue(handler.getFeedbackMessage().contains("not available"));
    }

    @Test
    void waitEventsCanBeDrainedOnceInDomainOrder() {
        var handler = new BoardInputHandler(
            projection,
            new BattleControllerAdapter(createController())
        );

        handler.selectMode(ActionMode.WAIT);

        var events = handler.drainEvents();
        assertTrue(events.stream().anyMatch(event ->
            event instanceof BattleEvent.ActorActivated activated
                && activated.actorId().equals("rook")));
        assertTrue(events.stream().anyMatch(event ->
            event instanceof BattleEvent.PieceDamaged damaged
                && damaged.pieceId().equals("knight")));
        assertTrue(handler.drainEvents().isEmpty());
    }

    private static final class CountingController implements BattleControllerPort {
        private final BattleControllerPort delegate;
        private int submissions;

        private CountingController(BattleControllerPort delegate) {
            this.delegate = delegate;
        }

        int submissionCount() {
            return submissions;
        }

        @Override
        public BattleViewSnapshot snapshot() {
            return delegate.snapshot();
        }

        @Override
        public List<ActionMode> availableModes() {
            return delegate.availableModes();
        }

        @Override
        public Set<Position> legalTargets(String actorId, ActionMode mode) {
            return delegate.legalTargets(actorId, mode);
        }

        @Override
        public UiActionResult submitAction(String actorId, ActionMode mode, Position target) {
            submissions++;
            return delegate.submitAction(actorId, mode, target);
        }

        @Override
        public UiActionResult submitWait(String actorId) {
            submissions++;
            return delegate.submitWait(actorId);
        }
    }
}
