package rogueknight.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rogueknight.board.Position;

class ResultEvaluatorTest {
    @Test
    void kinglessBattleContinuesUntilAllEnemyPiecesAreDefeated() {
        PieceState knight = new PieceState("knight", PieceState.PieceType.KNIGHT, 5, 0, 0, 0);
        PieceState rook = new PieceState("rook-1", PieceState.PieceType.ROOK, 2, 3, 3, 1);
        PieceState bishop = new PieceState("bishop-1", PieceState.PieceType.BISHOP, 2, 3, 3, 2);

        assertEquals(BattleSnapshot.BattleResult.ONGOING, ResultEvaluator.evaluate(view(false, knight, rook, bishop)));
        assertEquals(BattleSnapshot.BattleResult.ONGOING, ResultEvaluator.evaluate(view(false, knight, rook)));
        assertEquals(BattleSnapshot.BattleResult.VICTORY, ResultEvaluator.evaluate(view(false, knight)));
    }

    @Test
    void defeatingKingStillWinsEvenWhenOtherEnemiesRemain() {
        PieceState knight = new PieceState("knight", PieceState.PieceType.KNIGHT, 5, 0, 0, 0);
        PieceState rook = new PieceState("rook-1", PieceState.PieceType.ROOK, 2, 3, 3, 2);

        // King has been removed from the live pieces, but the battle still remembers its objective.
        assertEquals(BattleSnapshot.BattleResult.VICTORY, ResultEvaluator.evaluate(view(true, knight, rook)));
    }

    private static StateView view(boolean hasKingObjective, PieceState... pieces) {
        List<PieceState> live = List.of(pieces);
        return new StateView() {
            @Override public int globalTurn() { return 1; }
            @Override public boolean hasKingObjective() { return hasKingObjective; }
            @Override public Optional<PieceState> pieceState(String id) {
                return live.stream().filter(piece -> piece.id().equals(id)).findFirst();
            }
            @Override public Optional<Position> positionOf(String id) { return Optional.empty(); }
            @Override public Optional<String> pieceAt(Position position) { return Optional.empty(); }
            @Override public boolean isRock(Position position) { return false; }
            @Override public List<PieceState> livePieces() { return live; }
        };
    }
}