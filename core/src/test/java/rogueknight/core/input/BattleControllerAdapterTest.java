package rogueknight.core.input;

import org.junit.jupiter.api.Test;
import rogueknight.action.BattleController;
import rogueknight.action.EnemyTurnRunner;
import rogueknight.ai.EnemyAI;
import rogueknight.battle.BattleState;
import rogueknight.battle.EquipmentType;
import rogueknight.board.Position;
import rogueknight.core.view.BattleViewSnapshot;
import rogueknight.core.view.BoardPosition;
import rogueknight.core.view.BoardProjection;
import rogueknight.data.BattleFactory;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleControllerAdapterTest {

    @Test
    void handlesKnightDeathGracefullyWithoutCrashing()
            throws IOException {
        BattleState battle = new BattleFactory().createMap01(
                EquipmentType.CANNON_MOVEMENT,
                EquipmentType.DIAGONAL_SKEWER
        );

        battle.replacePiece(
                battle.pieceState("knight").orElseThrow().withHp(1)
        );

        // Fixture: Pawn tại e4, hướng SOUTH.
        // Knight đi d1 -> e3; tới lượt 2, Pawn đánh Knight tại e3.
        battle.movePiece(
                "pawn-2",
                Position.fromNotation("e4")
        );

        BattleController controller = new BattleController(
                battle,
                new EnemyTurnRunner(new EnemyAI())
        );
        BattleControllerAdapter adapter =
                new BattleControllerAdapter(controller);

        MoveResult result = adapter.submitMove(
                "knight",
                BoardPosition.fromNotation("e3")
        );

        assertTrue(result.accepted());

        BattleViewSnapshot snapshot = adapter.snapshot();

        assertTrue(battle.pieceState("knight").isEmpty());
        assertEquals(
                BoardPosition.fromNotation("e3"),
                snapshot.knightPosition(),
                "UI phải giữ đúng ô Knight bị đánh chết"
        );
        assertTrue(snapshot.statusMessage().contains("DEAD"));
        assertTrue(snapshot.statusMessage().contains("DEFEAT"));
        assertTrue(snapshot.legalMoves().isEmpty());
        assertEquals(result.after(), snapshot);
    }

    private BattleControllerAdapter createAdapter()
            throws IOException {
        BattleState battle = new BattleFactory().createMap01(
                EquipmentType.CANNON_MOVEMENT,
                EquipmentType.DIAGONAL_SKEWER
        );

        // Các test Equipment chỉ kiểm tra luật Player,
        // nên dùng controller không chạy lượt Enemy.
        return new BattleControllerAdapter(
                new BattleController(battle)
        );
    }

    @Test
    void cannonMovementTargetsOnMap01_matchOpening()
            throws IOException {
        BattleControllerAdapter adapter = createAdapter();

        assertEquals(
                Set.of(
                        BoardPosition.fromNotation("d4"),
                        BoardPosition.fromNotation("d5"),
                        BoardPosition.fromNotation("d6"),
                        BoardPosition.fromNotation("d7")
                ),
                adapter.legalTargets(
                        "knight",
                        ActionMode.CANNON_MOVEMENT
                )
        );
    }

    @Test
    void cannonCaptureOnD7_acceptedAndConsumesChargeOnce()
            throws IOException {
        BattleControllerAdapter adapter = createAdapter();

        MoveResult result = adapter.submitAction(
                "knight",
                ActionMode.CANNON_MOVEMENT,
                BoardPosition.fromNotation("d7")
        );

        assertTrue(result.accepted());
        assertEquals(
                BoardPosition.fromNotation("d7"),
                result.after().knightPosition()
        );
        assertTrue(
                adapter.legalTargets(
                        "knight",
                        ActionMode.CANNON_MOVEMENT
                ).isEmpty()
        );
    }

    @Test
    void invalidCannonTargetD8_rejectedAndStateUnchanged()
            throws IOException {
        BattleControllerAdapter adapter = createAdapter();
        BattleViewSnapshot before = adapter.snapshot();

        MoveResult result = adapter.submitAction(
                "knight",
                ActionMode.CANNON_MOVEMENT,
                BoardPosition.fromNotation("d8")
        );

        assertFalse(result.accepted());
        assertEquals(before, adapter.snapshot());
    }

    @Test
    void unownedCannonAttack_rejectedWithEquipmentNotOwned()
            throws IOException {
        BattleControllerAdapter adapter = createAdapter();

        MoveResult result = adapter.submitAction(
                "knight",
                ActionMode.CANNON_ATTACK,
                BoardPosition.fromNotation("d7")
        );

        assertFalse(result.accepted());
        assertEquals("EQUIPMENT_NOT_OWNED", result.errorReason());
    }

    @Test
    void handlerHighlightsFollowSelectedMode_andResetAfterAcceptedAction()
            throws IOException {
        BattleControllerAdapter adapter = createAdapter();
        BoardProjection projection =
                new BoardProjection(0f, 0f, 48f);
        BoardInputHandler handler =
                new BoardInputHandler(projection, adapter);

        handler.selectMode(ActionMode.CANNON_MOVEMENT);

        assertEquals(
                adapter.legalTargets(
                        "knight",
                        ActionMode.CANNON_MOVEMENT
                ),
                handler.getHighlightTargets()
        );
        assertNotEquals(
                handler.getCurrentSnapshot().legalMoves(),
                handler.getHighlightTargets()
        );

        // Click d4.
        handler.handleWorldClick(
                projection.getCellCenterX(3),
                projection.getCellCenterY(3)
        );

        assertEquals(ActionMode.MOVE, handler.getMode());
        assertEquals(
                BoardPosition.fromNotation("d4"),
                handler.getCurrentSnapshot().knightPosition()
        );
    }

    @Test
    void availableModes_listOwnedEquipment_andDropUsedOnes()
            throws IOException {
        BattleControllerAdapter adapter = createAdapter();

        assertEquals(
                List.of(
                        ActionMode.MOVE,
                        ActionMode.CANNON_MOVEMENT,
                        ActionMode.DIAGONAL_SKEWER
                ),
                adapter.availableModes()
        );

        adapter.submitAction(
                "knight",
                ActionMode.CANNON_MOVEMENT,
                BoardPosition.fromNotation("d4")
        );

        assertEquals(
                List.of(
                        ActionMode.MOVE,
                        ActionMode.DIAGONAL_SKEWER
                ),
                adapter.availableModes()
        );
    }

    @Test
    void handlerIgnoresUsedOrUnownedMode()
            throws IOException {
        BattleControllerAdapter adapter = createAdapter();
        BoardProjection projection =
                new BoardProjection(0f, 0f, 48f);
        BoardInputHandler handler =
                new BoardInputHandler(projection, adapter);

        handler.selectMode(ActionMode.CANNON_ATTACK);
        assertEquals(ActionMode.MOVE, handler.getMode());

        handler.selectMode(ActionMode.CANNON_MOVEMENT);

        // Dùng Cannon Movement đi tới d4.
        handler.handleWorldClick(
                projection.getCellCenterX(3),
                projection.getCellCenterY(3)
        );

        // Trang bị đã hết charge nên không chọn lại được.
        handler.selectMode(ActionMode.CANNON_MOVEMENT);
        assertEquals(ActionMode.MOVE, handler.getMode());
    }
}