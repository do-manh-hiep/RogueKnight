package rogueknight.battle;

import org.junit.jupiter.api.Test;
import rogueknight.board.Position;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PieceDirectionStateTest {

    @Test
    void validatesIdentityAndNonNegativeValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new PieceState(" ", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new PieceState("K1", null, 5, 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new PieceState("K1", rogueknight.battle.PieceState.PieceType.KNIGHT, -1, 0, 0, 0));
    }

    @Test
    void hpUpdateReturnsNewValueAndClampsAtZero() {
        PieceState original = new PieceState("K1", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0);

        assertEquals(2, original.withHp(2).hp());
        assertEquals(0, original.withHp(-10).hp());
        assertEquals(5, original.hp());
    }

    @Test
    void oldConstructorsRemainUsable() {
        PieceState pawn = new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1);
        PieceState knight = new PieceState("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0);

        assertEquals(rogueknight.battle.PieceState.Direction.SOUTH, pawn.currentDirection());
        assertNull(knight.currentDirection());

        BattleSnapshot.PieceView view = new BattleSnapshot.PieceView(
                "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, new Position(2, 6));

        assertEquals(rogueknight.battle.PieceState.Direction.SOUTH, view.currentDirection());
    }

    @Test
    void changingHpPreservesDirection() {
        PieceState pawn = new PieceState(
                "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 2, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH_WEST);

        PieceState damaged = pawn.withHp(1);

        assertEquals(new PieceState(
                "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH_WEST), damaged);
        assertEquals(2, pawn.hp());
        assertEquals(rogueknight.battle.PieceState.Direction.SOUTH_WEST, pawn.currentDirection());
    }

    @Test
    void snapshotPreservesDirectionAndRemainsDetached() {
        BattleState battle = new BattleState(
                Set.of(), Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
        PieceState pawn = new PieceState(
                "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.SOUTH_WEST);
        battle.addPiece(pawn, new Position(2, 6));

        BattleSnapshot before = battle.snapshot();
        assertEquals(rogueknight.battle.PieceState.Direction.SOUTH_WEST, before.pieceById("pawn-1").orElseThrow().currentDirection());

        battle.replacePiece(pawn.withDirection(rogueknight.battle.PieceState.Direction.EAST));

        assertEquals(new PieceState(
                "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, rogueknight.battle.PieceState.Direction.EAST),
                battle.pieceState("pawn-1").orElseThrow());
        assertEquals(rogueknight.battle.PieceState.Direction.EAST, battle.snapshot().pieceById("pawn-1").orElseThrow().currentDirection());
        assertEquals(rogueknight.battle.PieceState.Direction.SOUTH_WEST, before.pieceById("pawn-1").orElseThrow().currentDirection());
        assertEquals(new Position(2, 6), battle.positionOf("pawn-1").orElseThrow());
    }

    @Test
    void rejectsInvalidDirections() {
        assertThrows(IllegalArgumentException.class,
                () -> new PieceState("pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, null));
        assertThrows(IllegalArgumentException.class,
                () -> new PieceState("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0, rogueknight.battle.PieceState.Direction.SOUTH));

        PieceState knight = new PieceState("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0);
        assertThrows(IllegalStateException.class, () -> knight.withDirection(rogueknight.battle.PieceState.Direction.SOUTH));
        assertThrows(IllegalArgumentException.class,
                () -> new BattleSnapshot.PieceView(
                        "pawn-1", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 1, new Position(2, 6), null));
    }
}
