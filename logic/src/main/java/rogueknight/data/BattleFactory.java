package rogueknight.data;

import rogueknight.battle.BattleController;
import rogueknight.action.EnemyPolicy;
import rogueknight.battle.BattleSnapshot;
import rogueknight.battle.Inventory;
import rogueknight.board.Position;
import rogueknight.data.dto.BalanceData;
import rogueknight.data.dto.MapData;
import rogueknight.ai.PawnPathfinder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Public bootstrap facade. Only immutable setup data crosses into the battle package. */
public final class BattleFactory {
    public BattleController createMap01Controller(rogueknight.battle.EquipmentState.EquipmentType first,
            rogueknight.battle.EquipmentState.EquipmentType second, EnemyPolicy enemyPolicy) throws IOException {
        return createController("map01", first, second, BalanceData.Difficulty.NORMAL, enemyPolicy);
    }

    public BattleController createController(String mapId,
            rogueknight.battle.EquipmentState.EquipmentType first,
            rogueknight.battle.EquipmentState.EquipmentType second,
            EnemyPolicy enemyPolicy) throws IOException {
        return createController(mapId, first, second, BalanceData.Difficulty.NORMAL, enemyPolicy);
    }

    public BattleController createController(String mapId,
            rogueknight.battle.EquipmentState.EquipmentType first,
            rogueknight.battle.EquipmentState.EquipmentType second,
            BalanceData.Difficulty difficulty, EnemyPolicy enemyPolicy) throws IOException {
        return BattleController.fromSnapshot(createSetup(mapId, first, second, difficulty), enemyPolicy);
    }

    private BattleSnapshot createSetup(String mapId,
            rogueknight.battle.EquipmentState.EquipmentType first,
            rogueknight.battle.EquipmentState.EquipmentType second,
            BalanceData.Difficulty difficulty) throws IOException {
        MapData map = new MapLoader().loadMap(mapId);
        BalanceData balance = new BalanceLoader().load();
        BalanceData.DifficultyData profile = balance.difficulties().get(java.util.Objects.requireNonNull(difficulty, "difficulty").name());
        Inventory inventory = Inventory.initial(first, second);
        Set<Position> rocks = new HashSet<>();
        for (rogueknight.data.dto.MapData.PositionData rock : map.rocks()) rocks.add(new Position(rock.column(), rock.row()));

        List<BattleSnapshot.PieceView> pieces = new ArrayList<>();
        for (rogueknight.data.dto.MapData.PieceData piece : map.pieces()) {
            rogueknight.battle.PieceState.PieceType type = rogueknight.battle.PieceState.PieceType.valueOf(piece.type());
            rogueknight.data.dto.BalanceData.PieceStatsData stats = balance.pieces().get(piece.type());
            int cycle = type == rogueknight.battle.PieceState.PieceType.KNIGHT ? 0
                : Math.max(1, stats.cycle() + profile.enemyCycleModifier());
            int nextActivationTurn = type == rogueknight.battle.PieceState.PieceType.KNIGHT ? 0 : cycle;
            int baseHp = type == rogueknight.battle.PieceState.PieceType.KNIGHT ? profile.knightHp() : stats.hp();
            int initialHp = baseHp + (type == rogueknight.battle.PieceState.PieceType.KNIGHT
                && inventory.contains(rogueknight.battle.EquipmentState.EquipmentType.HP_BOOST) ? 2 : 0);
            pieces.add(new BattleSnapshot.PieceView(piece.id(), type, initialHp, cycle,
                nextActivationTurn, piece.spawnOrder(), new Position(piece.column(), piece.row()),
                type == rogueknight.battle.PieceState.PieceType.PAWN ? rogueknight.battle.PieceState.Direction.SOUTH : null));
        }

        BattleSnapshot initial = new BattleSnapshot(1, rogueknight.battle.BattleSnapshot.BattlePhase.PLAYER_SELECT, rogueknight.battle.BattleSnapshot.BattleResult.ONGOING,
            rocks, pieces, inventory);
        List<BattleSnapshot.PieceView> oriented = initial.pieces().stream().map(piece -> {
            if (piece.type() != rogueknight.battle.PieceState.PieceType.PAWN) return piece;
            rogueknight.battle.PieceState.Direction direction = PawnPathfinder.initialDirection(initial, piece.id());
            return new BattleSnapshot.PieceView(piece.id(), piece.type(), piece.hp(), piece.cycle(),
                piece.nextActivationTurn(), piece.spawnOrder(), piece.position(), direction);
        }).toList();
        return new BattleSnapshot(initial.globalTurn(), initial.phase(), initial.result(),
            initial.rocks(), oriented, initial.inventory());
    }
}
