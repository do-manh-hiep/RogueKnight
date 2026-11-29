package rogueknight.battle;


import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import rogueknight.board.Position;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BattleStateTest {

    private static PieceState knight() { return new PieceState("K1", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, 0, 0, 0); }
    private static PieceState enemy() { return new PieceState("E1", rogueknight.battle.PieceState.PieceType.ROOK, 2, 3, 4, 1); }
    private static Inventory loadout() { return Inventory.initial(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER); }

    @Test void ownsBoardPiecesAndInventoryAndBuildsSnapshot() {
        BattleState state = new BattleState(Set.of(Position.fromNotation("c4")), loadout());
        state.addPiece(knight(), Position.fromNotation("d4")); state.addPiece(enemy(), Position.fromNotation("h8"));
        BattleSnapshot snapshot = state.snapshot();
        assertEquals(1, snapshot.globalTurn());
        assertEquals(Position.fromNotation("d4"), snapshot.pieceById("K1").orElseThrow().position());
        assertEquals("E1", snapshot.pieceAt(Position.fromNotation("h8")).orElseThrow().id());
        assertTrue(snapshot.rocks().contains(Position.fromNotation("c4")));
        assertEquals(loadout(), snapshot.inventory());
    }
    @Test void movingPieceUpdatesBoardButNotPieceStats() {
        BattleState state = new BattleState(Set.of(), loadout()); state.addPiece(knight(), Position.fromNotation("d4"));
        state.movePiece("K1", Position.fromNotation("e6"));
        assertTrue(state.pieceAt(Position.fromNotation("d4")).isEmpty());
        assertEquals("K1", state.pieceAt(Position.fromNotation("e6")).orElseThrow());
        assertEquals(5, state.pieceState("K1").orElseThrow().hp());
    }
    @Test void rejectsDuplicateIdsAndOverlappingPiecesAtomically() {
        BattleState state = new BattleState(Set.of(), loadout()); state.addPiece(knight(), Position.fromNotation("d4"));
        assertThrows(IllegalArgumentException.class, () -> state.addPiece(knight(), Position.fromNotation("e4")));
        assertThrows(IllegalArgumentException.class, () -> state.addPiece(enemy(), Position.fromNotation("d4")));
        assertEquals(1, state.snapshot().pieces().size()); assertTrue(state.pieceState("E1").isEmpty());
    }
    @Test void rejectsUnknownPieceMutation() {
        BattleState state = new BattleState(Set.of(), loadout());
        assertThrows(IllegalArgumentException.class, () -> state.movePiece("missing", Position.fromNotation("a1")));
        assertThrows(IllegalArgumentException.class, () -> state.removePiece("missing"));
        assertThrows(IllegalArgumentException.class, () -> state.replacePiece(new PieceState("missing", rogueknight.battle.PieceState.PieceType.PAWN, 1, 2, 2, 2)));
    }
    @Test void removingPieceRemovesBothStateAndOccupancy() {
        BattleState state = new BattleState(Set.of(), loadout()); Position d4 = Position.fromNotation("d4");
        state.addPiece(knight(), d4); state.removePiece("K1");
        assertTrue(state.pieceState("K1").isEmpty()); assertTrue(state.positionOf("K1").isEmpty()); assertTrue(state.isEmpty(d4));
    }
    @Test void replacingPiecePreservesIdentityAndUpdatesStats() {
        BattleState state = new BattleState(Set.of(), loadout()); state.addPiece(knight(), Position.fromNotation("d4"));
        state.replacePiece(knight().withHp(3));
        assertEquals(3, state.pieceState("K1").orElseThrow().hp());
        assertEquals(Position.fromNotation("d4"), state.positionOf("K1").orElseThrow());
    }
    @Test void rejectsZeroHpPieceInBattleAggregate() {
        BattleState state = new BattleState(Set.of(), loadout());
        assertThrows(IllegalArgumentException.class, () -> state.addPiece(knight().withHp(0), Position.fromNotation("d4")));
        state.addPiece(knight(), Position.fromNotation("d4"));
        assertThrows(IllegalArgumentException.class, () -> state.replacePiece(knight().withHp(0)));
        assertEquals(5, state.pieceState("K1").orElseThrow().hp());
        assertEquals(Position.fromNotation("d4"), state.positionOf("K1").orElseThrow());
    }
    @Test void snapshotIsDetachedAndCollectionsAreImmutable() {
        BattleState state = new BattleState(Set.of(Position.fromNotation("c4")), loadout());
        state.addPiece(knight(), Position.fromNotation("d4")); BattleSnapshot before = state.snapshot();
        state.movePiece("K1", Position.fromNotation("e6")); state.replacePiece(knight().withHp(2));
        state.consumeEquipment(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT);
        assertEquals(Position.fromNotation("d4"), before.pieceById("K1").orElseThrow().position());
        assertEquals(5, before.pieceById("K1").orElseThrow().hp());
        assertEquals(1, before.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT));
        assertThrows(UnsupportedOperationException.class, () -> before.pieces().clear());
        assertThrows(UnsupportedOperationException.class, () -> before.rocks().clear());
        assertThrows(UnsupportedOperationException.class, () -> before.inventory().equipment().clear());
    }
    @Test void snapshotsCompareByValueAndHaveDeterministicPieceOrder() {
        BattleState a = new BattleState(Set.of(), loadout()); a.addPiece(enemy(), Position.fromNotation("h8")); a.addPiece(knight(), Position.fromNotation("d4"));
        BattleState b = new BattleState(Set.of(), loadout()); b.addPiece(knight(), Position.fromNotation("d4")); b.addPiece(enemy(), Position.fromNotation("h8"));
        assertEquals(a.snapshot(), b.snapshot()); assertEquals("K1", a.snapshot().pieces().get(0).id());
    }
    @Test void replacePieceCannotChangeStableSpawnOrder() {
        BattleState state = new BattleState(Set.of(), loadout());
        state.addPiece(knight(), Position.fromNotation("d4"));
        assertThrows(IllegalArgumentException.class, () -> state.replacePiece(
                new PieceState("K1", rogueknight.battle.PieceState.PieceType.KNIGHT, 4, 0, 0, 99)));
        assertEquals(0, state.pieceState("K1").orElseThrow().spawnOrder());
    }
    @Test void readOnlyQueriesDoNotMutateBattle() {
        BattleState state = new BattleState(Set.of(Position.fromNotation("c4")), loadout());
        state.addPiece(knight(), Position.fromNotation("d4"));
        BattleSnapshot before = state.snapshot();
        assertEquals("K1", state.pieceAt(Position.fromNotation("d4")).orElseThrow());
        assertEquals(Position.fromNotation("d4"), state.positionOf("K1").orElseThrow());
        assertFalse(state.isEmpty(Position.fromNotation("d4")));
        assertFalse(state.isEmpty(Position.fromNotation("c4")));
        assertTrue(state.isEmpty(Position.fromNotation("e4")));
        assertEquals(before, state.snapshot());
    }
    @Test void globalTurnStartsAtOne() { assertEquals(1, new BattleState(Set.of(), loadout()).globalTurn()); }
    @Test void startsOngoingInPlayerSelectAndFinishMovesToFinished() {
        BattleState state = new BattleState(Set.of(), loadout());
        assertEquals(rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT, state.snapshot().phase());
        assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.ONGOING, state.snapshot().result());
        assertThrows(IllegalArgumentException.class, () -> state.finish(rogueknight.battle.BattleSnapshot.BattleResult.ONGOING));
        state.finish(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT);
        assertEquals(rogueknight.battle.BattleSnapshot.BattlePhase.FINISHED, state.phase());
        assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT, state.snapshot().result());
    }
    @Test void advanceTurnIsReflectedOnlyInLaterSnapshots() {
        BattleState state = new BattleState(Set.of(), loadout());
        BattleSnapshot first = state.snapshot();
        state.advanceTurn();
        assertEquals(1, first.globalTurn());
        assertEquals(2, state.snapshot().globalTurn());
    }

    @Nested
    class PieceValueContracts {
        
        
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
}
