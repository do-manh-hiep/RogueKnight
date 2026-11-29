package rogueknight.battle;

import rogueknight.ai.PawnPathfinder;


import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import rogueknight.board.Position;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PawnPathfinderTest {

    private static Inventory loadout() {
        return Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER);
    }

    @Test
    @DisplayName("Pawn moves straight SOUTH when no obstacles are present")
    void movesStraightSouthWithoutObstacles() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 6)); // d7

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isPresent());
        assertEquals(new Position(3, 5), move.get()); // d6
    }

    @Test
    @DisplayName("Pawn sidesteps around Rock obstacle towards row 0")
    void sidestepsRockObstacle() {
        // Rock directly south of Pawn at d6 (3, 5)
        Set<Position> rocks = Set.of(new Position(3, 5));
        BattleState state = new BattleState(rocks, loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 6));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isPresent());
        // Can step diagonally down (c5: 2,5 or e5: 4,5). Tie-breaking column asc picks c5 (2, 5)
        assertEquals(new Position(2, 5), move.get());
    }

    @Test
    @DisplayName("Pawn sidesteps around another Enemy piece")
    void sidestepsEnemyPiece() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 6));
        // Another enemy at d6 (3, 5)
        state.addPiece(new PieceState("rook-1", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 3, 2), new Position(3, 5));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isPresent());
        assertEquals(new Position(2, 5), move.get());
    }

    @Test
    @DisplayName("Knight directly in front blocks first step, forcing Pawn to pick alternative path")
    void knightBlocksFirstStepForcingAlternative() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 6));
        // Knight at d6 (3, 5)
        state.addPiece(new PieceState("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0), new Position(3, 5));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isPresent());
        // Cannot land on Knight at (3, 5), picks diagonal down (2, 5)
        assertEquals(new Position(2, 5), move.get());
    }

    @Test
    @DisplayName("Pawn completely boxed in returns empty")
    void trappedPawnReturnsEmpty() {
        // Corner at (0, 7) boxed by rocks at (0, 6), (1, 6), (1, 7)
        Set<Position> rocks = Set.of(
                new Position(0, 6),
                new Position(1, 6),
                new Position(1, 7)
        );
        BattleState state = new BattleState(rocks, loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(0, 7));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isEmpty());
    }

    @Test
    @DisplayName("Pawn already at row 0 returns empty")
    void pawnAlreadyAtRow0ReturnsEmpty() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH), new Position(3, 0));

        Optional<Position> move = PawnPathfinder.findNextMove(state, "pawn-1");

        assertTrue(move.isEmpty());
    }
    @Test
    void targetsPromotionRowInsteadOfKnight() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(3, 7),
            Set.of()
        );

        BattleSnapshot before = battle.snapshot();

        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH,
            PawnPathfinder.initialDirection(before, "pawn-1")
        );

        assertEquals(before, battle.snapshot());
    }

    @Test
    void prefersStraightSouthAmongShortestPaths() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            Set.of()
        );

        // SOUTH, SOUTH_WEST và SOUTH_EAST đều có thể
        // bắt đầu đường dài ba bước tới row = 0.
        // Ưu tiên SOUTH.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void avoidsRockAndBreaksTieByColumnThenRow() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            Set.of(new Position(3, 2))
        );

        // SOUTH bị đá chặn.
        // Hai đường chéo ngắn bằng nhau: chọn bên trái.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH_WEST,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void avoidsOtherEnemyPieces() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            Set.of()
        );

        battle.addPiece(
            new PieceState(
                "rook-1", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 3, 2
            ),
            new Position(3, 2)
        );

        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH_WEST,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void ignoresKnightWhenCalculatingInitialPath() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(3, 2),
            Set.of()
        );

        BattleSnapshot before = battle.snapshot();

        // Theo TD, bỏ qua Knight khi tính đường ban đầu.
        // Đây chỉ là tính hướng, không Move vào ô Knight.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH,
            PawnPathfinder.initialDirection(before, "pawn-1")
        );

        assertEquals(before, battle.snapshot());
    }

    @Test
    void usesSouthWhenNoPromotionPathExists() {
        Set<Position> rocks = new HashSet<>();

        // Chặn toàn bộ row = 1, ngăn đường xuống row = 0.
        for (int column = 0; column < Position.BOARD_SIZE; column++) {
            rocks.add(new Position(column, 1));
        }

        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            rocks
        );

        BattleSnapshot before = battle.snapshot();

        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH,
            PawnPathfinder.initialDirection(before, "pawn-1")
        );

        assertEquals(before, battle.snapshot());
    }

    @Test
    void allowsDiagonalWithoutAdditionalCornerRule() {
        BattleState battle = createBattle(
            new Position(3, 1),
            new Position(7, 7),
            Set.of(
                new Position(3, 0),
                new Position(2, 1)
            )
        );

        // SOUTH bị chặn; ô chéo (2,0) vẫn hợp lệ cho BFS,
        // dù hai ô cạnh góc là đá.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH_WEST,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void choosesShortestPathBeforeStraightSouthPreference() {
        Set<Position> rocks = new HashSet<>();

        // Row = 1 chỉ còn lối đi tại column = 0.
        for (int column = 1; column < Position.BOARD_SIZE; column++) {
            rocks.add(new Position(column, 1));
        }

        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            rocks
        );

        // Đi chéo trái tới (2,2) cho đường ngắn hơn.
        // SOUTH không được ưu tiên nếu làm đường dài hơn.
        assertEquals(
            rogueknight.battle.PieceState.Direction.SOUTH_WEST,
            PawnPathfinder.initialDirection(battle.snapshot(), "pawn-1")
        );
    }

    @Test
    void rejectsUnknownPawnOrWrongPieceType() {
        BattleState battle = createBattle(
            new Position(3, 3),
            new Position(7, 7),
            Set.of()
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PawnPathfinder.initialDirection(battle.snapshot(), "missing")
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> PawnPathfinder.initialDirection(battle.snapshot(), "knight")
        );
    }


    private BattleState createBattle(
        Position pawnPosition,
        Position knightPosition,
        Set<Position> rocks
    ) {
        BattleState battle = new BattleState(
            rocks,
            Inventory.initial(
                rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT,
                rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER
            )
        );

        battle.addPiece(
            new PieceState(
                "knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0
            ),
            knightPosition
        );

        battle.addPiece(
            new PieceState(
                "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1
            ),
            pawnPosition
        );

        return battle;
    }

}
