package rogueknight.data;

import org.junit.jupiter.api.Test;
import rogueknight.action.ActionRequest;
import rogueknight.battle.BattleController;
import rogueknight.action.EnemyPolicy;
import rogueknight.battle.BattleSnapshot;
import rogueknight.board.Position;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class BattleFactoryTest {
    private BattleController create(rogueknight.battle.EquipmentState.EquipmentType first, rogueknight.battle.EquipmentState.EquipmentType second) throws IOException {
        return new BattleFactory().createMap01Controller(first, second, EnemyPolicy.NONE);
    }

    @Test
    void createsMap01WithInitialState() throws IOException {
        BattleSnapshot snapshot = create(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER).snapshot();
        assertEquals(1, snapshot.globalTurn());
        assertEquals(rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT, snapshot.phase());
        assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.ONGOING, snapshot.result());
        assertEquals(6, snapshot.rocks().size());
        assertEquals(6, snapshot.pieces().size());
        BattleSnapshot.PieceView knight = snapshot.pieceById("knight").orElseThrow();
        assertEquals(rogueknight.battle.PieceState.PieceType.KNIGHT, knight.type());
        assertEquals(new Position(3, 0), knight.position());
        assertEquals(4, knight.hp());
        assertEquals(0, knight.cycle());
        assertEquals(0, knight.nextActivationTurn());
        BattleSnapshot.PieceView pawn1 = snapshot.pieceById("pawn-1").orElseThrow();
        assertEquals(rogueknight.battle.PieceState.PieceType.PAWN, pawn1.type());
        assertEquals(new Position(2, 6), pawn1.position());
        assertEquals(1, pawn1.hp());
        assertEquals(1, pawn1.cycle());
        assertEquals(1, pawn1.nextActivationTurn());
        assertEquals(rogueknight.battle.PieceState.Direction.SOUTH, pawn1.currentDirection());
        assertEquals(1, snapshot.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT));
        assertEquals(1, snapshot.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
    }

    @Test
    void createsRocksAtCorrectPositions() throws IOException {
        assertEquals(java.util.Set.of(new Position(2,3), new Position(2,4), new Position(3,2),
            new Position(4,5), new Position(5,3), new Position(5,4)),
            create(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER).snapshot().rocks());
    }

    @Test
    void preservesSpawnOrderFromMap01() throws IOException {
        BattleSnapshot snapshot = create(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER).snapshot();
        assertEquals(0, snapshot.pieceById("knight").orElseThrow().spawnOrder());
        assertEquals(1, snapshot.pieceById("pawn-1").orElseThrow().spawnOrder());
        assertEquals(2, snapshot.pieceById("pawn-2").orElseThrow().spawnOrder());
        assertEquals(3, snapshot.pieceById("rook-1").orElseThrow().spawnOrder());
        assertEquals(4, snapshot.pieceById("bishop-1").orElseThrow().spawnOrder());
        assertEquals(5, snapshot.pieceById("king-1").orElseThrow().spawnOrder());
    }

    @Test
    void createsBattleWithAnotherEquipmentSelection() throws IOException {
        BattleSnapshot snapshot = create(rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER).snapshot();
        assertEquals(1, snapshot.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK));
        assertEquals(1, snapshot.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER));
    }

    @Test
    void createsBattleWithZeroOrOneEquipmentItem() throws IOException {
        BattleSnapshot empty = new BattleFactory().createMap01Controller(null, null, EnemyPolicy.NONE).snapshot();
        assertTrue(empty.inventory().equipment().isEmpty());

        BattleSnapshot oneItem = new BattleFactory().createMap01Controller(
            rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK, null, EnemyPolicy.NONE
        ).snapshot();
        assertEquals(1, oneItem.inventory().equipment().size());
        assertEquals(1, oneItem.inventory().chargesOf(
            rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK
        ));
    }

    @Test
    void createsRequestedMapAndAppliesPassiveHpBoost() throws IOException {
        BattleSnapshot boosted = new BattleFactory().createController(
            "map01",
            rogueknight.battle.EquipmentState.EquipmentType.HP_BOOST,
            null,
            EnemyPolicy.NONE
        ).snapshot();
        assertEquals(6, boosted.pieceById("knight").orElseThrow().hp());
        assertTrue(boosted.inventory().contains(rogueknight.battle.EquipmentState.EquipmentType.HP_BOOST));
        assertEquals(0, boosted.inventory().chargesOf(rogueknight.battle.EquipmentState.EquipmentType.HP_BOOST));

        BattleSnapshot garden = new BattleFactory().createController("map04", null, null, EnemyPolicy.NONE).snapshot();
        assertEquals(10, garden.pieces().size());
        assertTrue(garden.pieceById("king-1").isPresent());
        assertEquals(3, garden.pieces().stream()
            .filter(piece -> piece.type() == rogueknight.battle.PieceState.PieceType.ROOK).count());
        assertEquals(4, garden.pieces().stream()
            .filter(piece -> piece.type() == rogueknight.battle.PieceState.PieceType.BISHOP).count());
        assertEquals(0, garden.rocks().size());

        BattleSnapshot endgame = new BattleFactory().createController("map05", null, null, EnemyPolicy.NONE).snapshot();
        assertEquals(7, endgame.pieces().stream()
            .filter(piece -> piece.type() == rogueknight.battle.PieceState.PieceType.PAWN).count());
    }

    @Test
    void difficultyProfilesSetKnightHpAndEnemyCycles() throws IOException {
        BattleFactory factory = new BattleFactory();
        BattleSnapshot easy = factory.createController("map01", null, null,
            rogueknight.data.dto.BalanceData.Difficulty.EASY, EnemyPolicy.NONE).snapshot();
        BattleSnapshot normal = factory.createController("map01", null, null,
            rogueknight.data.dto.BalanceData.Difficulty.NORMAL, EnemyPolicy.NONE).snapshot();
        BattleSnapshot hard = factory.createController("map01", null, null,
            rogueknight.data.dto.BalanceData.Difficulty.HARD, EnemyPolicy.NONE).snapshot();
        assertEquals(5, easy.pieceById("knight").orElseThrow().hp());
        assertEquals(4, normal.pieceById("knight").orElseThrow().hp());
        assertEquals(2, hard.pieceById("knight").orElseThrow().hp());
        assertEquals(1, normal.pieceById("pawn-1").orElseThrow().cycle());
        assertEquals(1, hard.pieceById("pawn-1").orElseThrow().cycle());
        assertEquals(2, easy.pieceById("pawn-1").orElseThrow().cycle());
        BattleSnapshot hardVitality = factory.createController("map01",
            rogueknight.battle.EquipmentState.EquipmentType.HP_BOOST, null,
            rogueknight.data.dto.BalanceData.Difficulty.HARD, EnemyPolicy.NONE).snapshot();
        assertEquals(4, hardVitality.pieceById("knight").orElseThrow().hp());
    }

    @Test
    void rejectsDuplicateEquipment() {
        assertThrows(IllegalArgumentException.class,
            () -> new BattleFactory().createMap01Controller(
                rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, EnemyPolicy.NONE));
    }

    @Test
    void createsIndependentBattlesAndKeepsSnapshotsDetached() throws IOException {
        BattleController first = create(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER);
        BattleController second = create(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER);
        BattleSnapshot secondBefore = second.snapshot();
        BattleSnapshot firstBefore = first.snapshot();
        assertTrue(first.submit(ActionRequest.move("knight", 4, 2)).accepted());
        assertEquals(new Position(3,0), firstBefore.pieceById("knight").orElseThrow().position());
        assertEquals(new Position(4,2), first.snapshot().pieceById("knight").orElseThrow().position());
        assertEquals(secondBefore, second.snapshot());
    }

    @Test
    void createdBattleWorksWithController() throws IOException {
        BattleController controller = create(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER);
        assertTrue(controller.submit(ActionRequest.move("knight", 4, 2)).accepted());
        BattleSnapshot afterMove = controller.snapshot();
        assertEquals(new Position(4,2), afterMove.pieceById("knight").orElseThrow().position());
        assertEquals(2, afterMove.globalTurn());
        assertEquals(rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT, afterMove.phase());
        assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.ONGOING, afterMove.result());
        assertFalse(controller.submit(ActionRequest.move("knight", 3, 2)).accepted());
        assertEquals(afterMove, controller.snapshot());
    }

    @Test
    void initializesPawnDirectionsFromCompleteMap() throws IOException {
        BattleSnapshot snapshot = create(rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER).snapshot();
        assertEquals(rogueknight.battle.PieceState.Direction.SOUTH, snapshot.pieceById("pawn-1").orElseThrow().currentDirection());
        assertEquals(rogueknight.battle.PieceState.Direction.SOUTH, snapshot.pieceById("pawn-2").orElseThrow().currentDirection());
        assertEquals(new Position(2,6), snapshot.pieceById("pawn-1").orElseThrow().position());
        assertEquals(new Position(3,6), snapshot.pieceById("pawn-2").orElseThrow().position());
        assertEquals(1, snapshot.globalTurn());
        for (BattleSnapshot.PieceView piece : snapshot.pieces()) {
            if (piece.type() != rogueknight.battle.PieceState.PieceType.PAWN) assertNull(piece.currentDirection(), piece.id());
        }
    }
}
