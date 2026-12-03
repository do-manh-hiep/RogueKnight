package rogueknight.core.input;

import rogueknight.action.ActionRequest;
import rogueknight.action.ActionRequest.ActionKind;
import rogueknight.action.ActionResult;
import rogueknight.action.BattleEvent;
import rogueknight.battle.BattleController;
import rogueknight.battle.BattleSnapshot;
import rogueknight.battle.EquipmentState;
import rogueknight.battle.EquipmentState.EquipmentType;
import rogueknight.ai.PawnPathfinder;
import rogueknight.ai.GenericEnemyPolicy;
import rogueknight.battle.EnemyRules;
import rogueknight.battle.PieceState;
import rogueknight.battle.StateView;
import rogueknight.board.Position;
import rogueknight.core.view.BattleViewSnapshot;
import rogueknight.core.view.BattleViewSnapshot.PresentationPiece;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Adapts the domain battle controller to the UI-facing controller port. */
public final class BattleControllerAdapter implements BattleControllerPort {

    private final BattleController controller;

    // Knight bị loại khỏi board khi thua; UI giữ lại vị trí cuối.
    private Position lastKnownKnightPosition;
    private final int knightMaxHp;

    public BattleControllerAdapter(BattleController controller) {
        this.controller = Objects.requireNonNull(
            controller,
            "controller must not be null"
        );
        this.knightMaxHp = controller.snapshot().pieceById("knight")
            .map(BattleSnapshot.PieceView::hp).orElse(5);
    }

    @Override
    public BattleViewSnapshot snapshot() {
        return toViewSnapshot(controller.snapshot());
    }

    @Override
    public List<ActionMode> availableModes() {
        BattleSnapshot snapshot = controller.snapshot();

        if (!controller.canWait("knight")) {
            return List.of();
        }

        List<ActionMode> modes = new ArrayList<>();
        modes.add(ActionMode.WAIT);
        modes.add(ActionMode.MOVE);

        for (EquipmentState item : snapshot.inventory().equipment()) {
            if (item.charges() > 0 && item.type() != EquipmentType.HP_BOOST) {
                modes.add(toMode(item.type()));
            }
        }

        return List.copyOf(modes);
    }

    @Override
    public Set<Position> legalTargets(String actorId, ActionMode mode) {
        if (mode == null || mode == ActionMode.WAIT) {
            return Set.of();
        }

        Set<Position> positions = new HashSet<>();

        if (mode == ActionMode.MOVE) {
            positions.addAll(
                controller.legalTargets(actorId, ActionKind.MOVE)
            );

            positions.addAll(
                controller.legalTargets(actorId, ActionKind.SWORD)
            );
            positions.addAll(controller.legalTargets(actorId, ActionKind.CAPTURE));
        } else {
            positions.addAll(
                controller.legalTargets(actorId, toKind(mode))
            );
        }

        return Set.copyOf(positions);
    }

    @Override
    public UiActionResult submitAction(
        String actorId,
        ActionMode mode,
        Position target
    ) {
        BattleViewSnapshot before = snapshot();

        if (mode == null) {
            return UiActionResult.rejected(
                "UNSUPPORTED_ACTION",
                before
            );
        }

        if (mode == ActionMode.WAIT) {
            return submitWait(actorId);
        }

        if (target == null) {
            return UiActionResult.rejected(
                "OUT_OF_BOUNDS",
                before
            );
        }

        ActionKind kind = toKind(mode);
        if (mode == ActionMode.MOVE && before.hasEnemyAt(target)) {
            kind = controller.legalTargets(actorId, ActionKind.CAPTURE).contains(target)
                ? ActionKind.CAPTURE
                : ActionKind.SWORD;
        }

        ActionResult result = controller.submit(
            new ActionRequest(
                actorId,
                kind,
                target.column(),
                target.row()
            )
        );

        return toUiResult(result, before);
    }

    @Override
    public UiActionResult submitWait(String actorId) {
        BattleViewSnapshot before = snapshot();

        ActionResult result = controller.submit(
            ActionRequest.waitAction(actorId)
        );

        return toUiResult(result, before);
    }

    /**
     * Where an Enemy may go next and what it threatens, computed by the logic's own Enemy rules on a read-only
     * view of the current snapshot (the UI never re-derives piece geometry). A Pawn follows its path-finder, so
     * its single next step is shown; other Enemies show every reachable square.
     */
    @Override
    public EnemyPreview enemyPreview(String enemyId) {
        SnapshotView view = new SnapshotView(controller.snapshot());
        Optional<PieceState> enemy = view.pieceState(enemyId);
        if (enemy.isEmpty() || enemy.get().type() == PieceState.PieceType.KNIGHT) {
            return EnemyPreview.NONE;
        }
        Set<Position> moves = enemy.get().type() == PieceState.PieceType.PAWN
            ? PawnPathfinder.findNextMove(view, enemyId).map(Set::of).orElse(Set.of())
            : Set.copyOf(EnemyRules.moveDestinations(view, enemyId));

        // Include immediate attacks and every legal Move -> Attack threat for generic enemies.
        // Pawn is intentionally excluded: its GDD activation never attacks after moving.
        Set<Position> attacks = new HashSet<>(EnemyRules.attackCells(view, enemyId));
        if (EnemyRules.isGenericEnemy(enemy.get().type())) {
            for (Position destination : moves) {
                StateView afterMove = new GenericEnemyPolicy.HypotheticalView(view, enemyId, destination);
                attacks.addAll(EnemyRules.attackCells(afterMove, enemyId));
            }
        }
        return new EnemyPreview(moves, attacks);
    }

    /** Read-only StateView over an immutable BattleSnapshot, only for previews. */
    private static final class SnapshotView implements StateView {
        private final BattleSnapshot snapshot;
        private final Map<String, PieceState> states = new LinkedHashMap<>();
        private final Map<String, Position> positions = new HashMap<>();
        private final Map<Position, String> occupants = new HashMap<>();

        SnapshotView(BattleSnapshot snapshot) {
            this.snapshot = snapshot;
            for (BattleSnapshot.PieceView piece : snapshot.pieces()) {
                states.put(piece.id(), new PieceState(piece.id(), piece.type(), piece.hp(), piece.cycle(),
                    piece.nextActivationTurn(), piece.spawnOrder(), piece.currentDirection()));
                positions.put(piece.id(), piece.position());
                occupants.put(piece.position(), piece.id());
            }
        }

        @Override public int globalTurn() { return snapshot.globalTurn(); }
        @Override public Optional<PieceState> pieceState(String id) { return Optional.ofNullable(states.get(id)); }
        @Override public Optional<Position> positionOf(String id) { return Optional.ofNullable(positions.get(id)); }
        @Override public Optional<String> pieceAt(Position position) { return Optional.ofNullable(occupants.get(position)); }
        @Override public boolean isRock(Position position) { return snapshot.rocks().contains(position); }
        @Override public List<PieceState> livePieces() { return List.copyOf(states.values()); }
    }

    private UiActionResult toUiResult(
        ActionResult result,
        BattleViewSnapshot before
    ) {
        if (!result.accepted()) {
            return UiActionResult.rejected(
                result.error().toString(),
                before
            );
        }

        rememberRemovedKnight(result.events());

        return UiActionResult.success(
            before,
            toViewSnapshot(result.after()),
            result.events()
        );
    }

    private void rememberRemovedKnight(List<BattleEvent> events) {
        for (BattleEvent event : events) {
            if (event instanceof BattleEvent.PieceRemoved removed
                && removed.pieceId().equals("knight")) {
                lastKnownKnightPosition = removed.at();
            }
        }
    }

    private static ActionMode toMode(EquipmentType type) {
        return switch (type) {
            case CANNON_MOVEMENT -> ActionMode.CANNON_MOVEMENT;
            case CANNON_ATTACK -> ActionMode.CANNON_ATTACK;
            case DIAGONAL_SKEWER -> ActionMode.DIAGONAL_SKEWER;
            case HP_BOOST -> throw new IllegalArgumentException("HP_BOOST is a passive loadout item");
        };
    }

    private static ActionKind toKind(ActionMode mode) {
        return switch (mode) {
            case WAIT -> ActionKind.WAIT;
            case MOVE -> ActionKind.MOVE;
            case CANNON_MOVEMENT -> ActionKind.CANNON_MOVEMENT;
            case CANNON_ATTACK -> ActionKind.CANNON_ATTACK;
            case DIAGONAL_SKEWER -> ActionKind.DIAGONAL_SKEWER;
        };
    }

    private BattleViewSnapshot toViewSnapshot(
        BattleSnapshot snapshot
    ) {
        Optional<BattleSnapshot.PieceView> knight =
            snapshot.pieceById("knight");

        Position knightPosition;

        if (knight.isPresent()) {
            BattleSnapshot.PieceView piece = knight.get();
            knightPosition = piece.position();
            lastKnownKnightPosition = knightPosition;
        } else if (lastKnownKnightPosition != null) {
            knightPosition = lastKnownKnightPosition;
        } else {
            throw new IllegalStateException(
                "UI di chuyển hiện tại cần quân có ID knight"
            );
        }

        Set<Position> rocks = new HashSet<>();

        for (Position rock : snapshot.rocks()) {
            rocks.add(rock);
        }

        Map<String, PresentationPiece> piecesById = new HashMap<>();

        for (BattleSnapshot.PieceView piece : snapshot.pieces()) {
            piecesById.put(
                piece.id(),
                new PresentationPiece(
                    piece.id(),
                    piece.type(),
                    piece.hp(),
                    piece.position(),
                    piece.cycle(),
                    piece.nextActivationTurn()
                )
            );
        }

        return new BattleViewSnapshot(
            snapshot.globalTurn(),
            knightPosition,
            rocks,
            piecesById,
            knightMaxHp
        );
    }
}