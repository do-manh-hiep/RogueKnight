package rogueknight.core.view;

import org.junit.jupiter.api.Test;
import rogueknight.action.BattleEvent;
import rogueknight.board.Position;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BattlePresentationModelTest {

    @Test
    void bootstrapsAllPiecesByStableId() {
        BattlePresentationModel model = BattlePresentationModel.from(snapshot());

        assertEquals(1, model.globalTurn());
        assertEquals(Position.fromNotation("d4"),
            model.piece("knight").orElseThrow().position());
        assertEquals(rogueknight.battle.PieceState.PieceType.ROOK, model.piece("rook-17").orElseThrow().type());
        assertEquals(2, model.piecesById().size());
    }

    @Test
    void moveUpdatesPositionByPieceIdNotByTypeOrSquare() {
        BattlePresentationModel model = BattlePresentationModel.from(snapshot());

        model.apply(new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.MOVE, "rook-17"));
        model.apply(new BattleEvent.PieceMoved(
            "rook-17", Position.fromNotation("e4"), Position.fromNotation("e5")));

        assertEquals(Position.fromNotation("e5"),
            model.piece("rook-17").orElseThrow().position());
        assertEquals(Position.fromNotation("d4"),
            model.piece("knight").orElseThrow().position());
    }

    @Test
    void damageThenRemovalDeletesOnlyTheIdentifiedPiece() {
        BattlePresentationModel model = BattlePresentationModel.from(snapshot());

        model.apply(new BattleEvent.PieceDamaged("rook-17", 2, 0));
        assertEquals(0, model.piece("rook-17").orElseThrow().hp(),
            "zero-HP piece remains present until PieceRemoved is consumed");

        model.apply(new BattleEvent.PieceRemoved("rook-17", Position.fromNotation("e4")));

        assertTrue(model.piece("rook-17").isEmpty());
        assertTrue(model.piece("knight").isPresent());
    }

    @Test
    void promotionChangesTypeAndPreservesPieceId() {
        BattlePresentationModel model = BattlePresentationModel.from(snapshot());

        model.apply(new BattleEvent.PiecePromoted(
            "rook-17", rogueknight.battle.PieceState.PieceType.ROOK, rogueknight.battle.PieceState.PieceType.QUEEN, Position.fromNotation("e4")));

        var promoted = model.piece("rook-17").orElseThrow();
        assertEquals("rook-17", promoted.id());
        assertEquals(rogueknight.battle.PieceState.PieceType.QUEEN, promoted.type());
    }

    @Test
    void advancesTurnAndRecordsTerminalResult() {
        BattlePresentationModel model = BattlePresentationModel.from(snapshot());

        model.apply(new BattleEvent.TurnAdvanced(1, 2));
        model.apply(new BattleEvent.BattleEnded(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT));

        assertEquals(2, model.globalTurn());
        assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT, model.result().orElseThrow());
        assertThrows(IllegalStateException.class,
            () -> model.apply(new BattleEvent.ActorActivated("rook-17", Position.fromNotation("e4"), 2)));
    }

    @Test
    void rejectsOutOfOrderMovementInsteadOfGuessingPieceIdentity() {
        BattlePresentationModel model = BattlePresentationModel.from(snapshot());

        assertThrows(IllegalStateException.class, () -> model.apply(new BattleEvent.PieceMoved(
            "rook-17", Position.fromNotation("a1"), Position.fromNotation("a2"))));
    }

    private static BattleViewSnapshot snapshot() {
        Position knightPosition = Position.fromNotation("d4");
        rogueknight.core.view.BattleViewSnapshot.PresentationPiece knight = new rogueknight.core.view.BattleViewSnapshot.PresentationPiece("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, knightPosition);
        rogueknight.core.view.BattleViewSnapshot.PresentationPiece rook = new rogueknight.core.view.BattleViewSnapshot.PresentationPiece(
            "rook-17", rogueknight.battle.PieceState.PieceType.ROOK, 3, Position.fromNotation("e4"));

        return new BattleViewSnapshot(
            1, knightPosition, Set.of(),
            Map.of("knight", knight, "rook-17", rook)
        );
    }
}
