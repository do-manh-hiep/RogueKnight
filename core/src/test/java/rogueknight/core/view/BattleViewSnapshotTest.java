package rogueknight.core.view;

import rogueknight.board.Position;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleViewSnapshotTest {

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
