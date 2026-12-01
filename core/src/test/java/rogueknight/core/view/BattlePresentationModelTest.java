package rogueknight.core.view;


import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import rogueknight.action.BattleEvent;
import rogueknight.board.Position;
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
    void promotedPawnCanTakeDamage() {
        var knightPosition = Position.fromNotation("d4");
        var pawnPosition = Position.fromNotation("a2");
        var promotionSquare = Position.fromNotation("a1");
        var knight = new BattleViewSnapshot.PresentationPiece(
            "knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, knightPosition);
        var pawn = new BattleViewSnapshot.PresentationPiece(
            "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, pawnPosition);

        var model = BattlePresentationModel.from(new BattleViewSnapshot(
            6, knightPosition, Set.of(), Map.of("knight", knight, "pawn-1", pawn)
        ));

        model.apply(new BattleEvent.PieceMoved("pawn-1", pawnPosition, promotionSquare));
        model.apply(new BattleEvent.PiecePromoted(
            "pawn-1",
            rogueknight.battle.PieceState.PieceType.PAWN,
            rogueknight.battle.PieceState.PieceType.QUEEN,
            promotionSquare,
            2, 4, 11
        ));

        var queen = model.piece("pawn-1").orElseThrow();
        assertEquals(rogueknight.battle.PieceState.PieceType.QUEEN, queen.type());
        assertEquals(2, queen.hp());
        assertEquals(4, queen.cycle());
        assertEquals(11, queen.nextActivationTurn());

        model.apply(new BattleEvent.PieceDamaged("pawn-1", 1, 1));

        assertEquals(1, model.piece("pawn-1").orElseThrow().hp());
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

    @Nested
    class SnapshotContracts {


            @Test
            void derivesKnightPresenceAndEnemyOccupancyFromCanonicalPieceMap() {
                Position knightPosition = Position.fromNotation("d4");
                Position enemyPosition = Position.fromNotation("h8");
                rogueknight.core.view.BattleViewSnapshot.PresentationPiece knight = new rogueknight.core.view.BattleViewSnapshot.PresentationPiece(
                    "knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, knightPosition);
                rogueknight.core.view.BattleViewSnapshot.PresentationPiece enemy = new rogueknight.core.view.BattleViewSnapshot.PresentationPiece(
                    "rook-1", rogueknight.battle.PieceState.PieceType.ROOK, 3, enemyPosition);

                BattleViewSnapshot alive = new BattleViewSnapshot(
                    1, knightPosition, Set.of(),
                    Map.of("knight", knight, "rook-1", enemy)
                );
                BattleViewSnapshot dead = new BattleViewSnapshot(
                    2, knightPosition, Set.of(),
                    Map.of("rook-1", enemy)
                );

                assertTrue(alive.piecesById().containsKey("knight"));
                assertFalse(dead.piecesById().containsKey("knight"));
                assertTrue(alive.rocks().isEmpty());
                assertTrue(alive.hasEnemyAt(enemyPosition));
                assertFalse(alive.hasEnemyAt(knightPosition));
                assertFalse(dead.hasEnemyAt(null));
            }

            @Test
            void constructorDefensivelyCopiesAndExposesImmutableCollections() {
                Position position = Position.fromNotation("d4");
                Position rock = Position.fromNotation("a1");
                rogueknight.core.view.BattleViewSnapshot.PresentationPiece knight = new rogueknight.core.view.BattleViewSnapshot.PresentationPiece(
                    "knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, position);
                Set<Position> rocks = new HashSet<>(Set.of(rock));
                Map<String, rogueknight.core.view.BattleViewSnapshot.PresentationPiece> pieces = new HashMap<>(Map.of("knight", knight));

                BattleViewSnapshot snapshot = new BattleViewSnapshot(
                    1, position, rocks, pieces
                );

                rocks.clear();
                pieces.clear();

                assertTrue(snapshot.rocks().contains(rock));
                assertTrue(snapshot.piecesById().containsKey("knight"));
                assertThrows(UnsupportedOperationException.class, () -> snapshot.rocks().clear());
                assertThrows(UnsupportedOperationException.class, () -> snapshot.piecesById().clear());
            }
    }
}
