package rogueknight.battle;

import rogueknight.action.ActionRequest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import rogueknight.board.Position;

/** Read-only validation and legal-target generation for the player's Knight. */
public final class KnightRules {
    /** DEC-03: Skewer must hit at least one Enemy; Cannon Movement may land on any empty tile after the screen. */
    public static final boolean ALLOW_EMPTY_SKEWER = false;
    /** Default Capture deals 2 damage, so it only targets Enemies with HP <= 2 (R-K05). */
    public static final int CAPTURE_MAX_TARGET_HP = 2;

    private KnightRules() { }

    /**
     * Whether a Knight at {@code knight} could default-Capture an Enemy with {@code targetHp} at {@code target}.
     * Enemy AI uses this same rule to judge capture safety (R-E07), so the HP condition is never skipped.
     */
    public static boolean canDefaultCapture(Position knight, Position target, int targetHp) {
        return isCaptureGeometry(knight, target) && targetHp <= CAPTURE_MAX_TARGET_HP;
    }

    public static boolean isMoveGeometry(Position from, Position to) {
        return isCaptureGeometry(from, to) || isSwordGeometry(from, to);
    }

    public static boolean isCaptureGeometry(Position from, Position to) {
        int dx = Math.abs(to.column() - from.column());
        int dy = Math.abs(to.row() - from.row());
        return (dx == 1 && dy == 2) || (dx == 2 && dy == 1);
    }

    public static boolean isSwordGeometry(Position from, Position to) {
        int dx = Math.abs(to.column() - from.column());
        int dy = Math.abs(to.row() - from.row());
        return Math.max(dx, dy) == 1;
    }

    /** Legal target squares for MOVE, SWORD, CAPTURE, or equipped items. WAIT has no target square. */
    static Set<Position> legalTargets(BattleState state, String actorId, rogueknight.action.ActionRequest.ActionKind kind) {
        if (state == null || kind == null || kind == rogueknight.action.ActionRequest.ActionKind.WAIT) return Set.of();
        Optional<Position> from = knightPosition(state, actorId);
        if (from.isEmpty()) return Set.of();

        Set<Position> targets = new HashSet<>();
        for (int row = 0; row < Position.BOARD_SIZE; row++) {
            for (int column = 0; column < Position.BOARD_SIZE; column++) {
                Position target = new Position(column, row);
                ActionRequest request = new ActionRequest(actorId, kind, column, row);
                if (validate(state, request).isValid()) targets.add(target);
            }
        }
        return Set.copyOf(targets);
    }

    static ValidationOutcome validate(BattleState state, ActionRequest request) {
        if (request == null || request.actorId() == null || request.kind() == null) {
            return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.INVALID_PAYLOAD);
        }
        Optional<PieceState> actor = state.pieceState(request.actorId());
        if (actor.isEmpty()) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.UNKNOWN_ACTOR);
        if (actor.get().type() != rogueknight.battle.PieceState.PieceType.KNIGHT) {
            return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.NOT_PLAYER_ACTOR);
        }
        Position from = state.positionOf(request.actorId()).orElseThrow();

        return switch (request.kind()) {
            case MOVE -> validateMove(state, request, from);
            case SWORD -> validateSword(state, request, from);
            case CAPTURE -> validateCapture(state, request, from);
            case WAIT -> ValidationOutcome.valid(ActionPlan.waitPlan(request.actorId(), from));
            case CANNON_MOVEMENT -> validateCannonMovement(state, request, from);
            case CANNON_ATTACK -> validateCannonAttack(state, request, from);
            case DIAGONAL_SKEWER -> validateDiagonalSkewer(state, request, from);
            case ATTACK -> ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.UNSUPPORTED_ACTION); // Enemy-only kind
        };
    }

    private static ValidationOutcome validateMove(BattleState state, ActionRequest request, Position from) {
        if (!request.targetInBounds()) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.OUT_OF_BOUNDS);
        Position to = request.target();
        if (!isMoveGeometry(from, to)) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.INVALID_GEOMETRY);
        Optional<rogueknight.action.ActionResult.ActionError> occupied = emptyTargetError(state, to);
        if (occupied.isPresent()) return ValidationOutcome.invalid(occupied.get());
        return ValidationOutcome.valid(new ActionPlan(rogueknight.action.ActionRequest.ActionKind.MOVE, request.actorId(), from, to, null));
    }

    private static ValidationOutcome validateSword(BattleState state, ActionRequest request, Position from) {
        return validateAdjacentEnemyTarget(state, request, from, rogueknight.action.ActionRequest.ActionKind.SWORD, false);
    }

    private static ValidationOutcome validateCapture(BattleState state, ActionRequest request, Position from) {
        return validateAdjacentEnemyTarget(state, request, from, rogueknight.action.ActionRequest.ActionKind.CAPTURE, true);
    }

    private static ValidationOutcome validateAdjacentEnemyTarget(
            BattleState state, ActionRequest request, Position from, rogueknight.action.ActionRequest.ActionKind kind, boolean capture) {
        if (!request.targetInBounds()) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.OUT_OF_BOUNDS);
        Position target = request.target();
        boolean validGeometry = capture ? isCaptureGeometry(from, target) : isSwordGeometry(from, target);
        if (!validGeometry) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.INVALID_GEOMETRY);
        if (state.isRock(target)) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.OCCUPIED_BY_ROCK);

        Optional<String> targetId = state.pieceAt(target);
        if (targetId.isEmpty()) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.NO_TARGET_PIECE);
        PieceState victim = state.pieceState(targetId.get()).orElseThrow();
        if (victim.type() == rogueknight.battle.PieceState.PieceType.KNIGHT) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.NOT_ENEMY_TARGET);
        if (capture && victim.hp() > CAPTURE_MAX_TARGET_HP) {
            return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.CAPTURE_TARGET_TOO_STRONG);
        }
        return ValidationOutcome.valid(new ActionPlan(kind, request.actorId(), from, target, victim.id()));
    }

    private static ValidationOutcome validateCannonMovement(
            BattleState state, ActionRequest request, Position from) {
        return validateCannonRay(state, request, from, rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT, true);
    }

    private static ValidationOutcome validateCannonAttack(
            BattleState state, ActionRequest request, Position from) {
        return validateCannonRay(state, request, from, rogueknight.battle.EquipmentState.EquipmentType.CANNON_ATTACK, false);
    }

    private static ValidationOutcome validateCannonRay(
            BattleState state, ActionRequest request, Position from, rogueknight.battle.EquipmentState.EquipmentType equipment, boolean allowEmpty) {
        Optional<rogueknight.action.ActionResult.ActionError> equipmentError = checkEquipmentReady(state, equipment);
        if (equipmentError.isPresent()) return ValidationOutcome.invalid(equipmentError.get());
        if (!request.targetInBounds()) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.OUT_OF_BOUNDS);

        Position target = request.target();
        RayScanResult scan = scanOrthogonalRay(state, from, target);
        if (!scan.orthogonal() || scan.obstaclesBeforeTarget() != 1) {
            return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.INVALID_GEOMETRY);
        }
        if (state.isRock(target)) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.OCCUPIED_BY_ROCK);

        Optional<String> targetId = state.pieceAt(target);
        if (targetId.isEmpty()) {
            if (!allowEmpty) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.NO_TARGET_PIECE);
            return ValidationOutcome.valid(new ActionPlan(
                    rogueknight.action.ActionRequest.ActionKind.CANNON_MOVEMENT, request.actorId(), from, target, equipment, List.of()));
        }

        PieceState victim = state.pieceState(targetId.get()).orElseThrow();
        if (victim.type() == rogueknight.battle.PieceState.PieceType.KNIGHT) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.NOT_ENEMY_TARGET);
        if (allowEmpty && victim.hp() > CAPTURE_MAX_TARGET_HP) {
            return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.CAPTURE_TARGET_TOO_STRONG);
        }
        return ValidationOutcome.valid(new ActionPlan(
                allowEmpty ? rogueknight.action.ActionRequest.ActionKind.CANNON_MOVEMENT : rogueknight.action.ActionRequest.ActionKind.CANNON_ATTACK,
                request.actorId(), from, target, equipment, List.of(victim.id())));
    }

    private static ValidationOutcome validateDiagonalSkewer(BattleState state, ActionRequest request, Position from) {
        Optional<rogueknight.action.ActionResult.ActionError> eqErr = checkEquipmentReady(state, rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER);
        if (eqErr.isPresent()) return ValidationOutcome.invalid(eqErr.get());
        if (!request.targetInBounds()) return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.OUT_OF_BOUNDS);

        Position target = request.target();
        int dx = target.column() - from.column();
        int dy = target.row() - from.row();
        if (Math.abs(dx) != Math.abs(dy) || (Math.abs(dx) != 1 && Math.abs(dx) != 2)) {
            return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.INVALID_GEOMETRY);
        }

        // Skewer never moves the Knight (GDD s6) and requires at least one hit (DEC-03).
        int stepCol = Integer.signum(dx);
        int stepRow = Integer.signum(dy);
        List<Position> traversed = new ArrayList<>(2);
        List<String> hitIds = new ArrayList<>(2);

        for (int step = 1; step <= 2; step++) {
            int col = from.column() + step * stepCol;
            int row = from.row() + step * stepRow;
            if (!Position.isInBounds(col, row)) break;
            Position cur = new Position(col, row);
            if (state.isRock(cur)) break;

            traversed.add(cur);
            Optional<String> occupantId = state.pieceAt(cur);
            if (occupantId.isPresent()) {
                PieceState victim = state.pieceState(occupantId.get()).orElseThrow();
                if (victim.type() == rogueknight.battle.PieceState.PieceType.KNIGHT) {
                    return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.NOT_ENEMY_TARGET);
                }
                hitIds.add(victim.id());
            }
        }

        if (!traversed.contains(target)) {
            return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.OCCUPIED_BY_ROCK);
        }
        if (!ALLOW_EMPTY_SKEWER && hitIds.isEmpty()) {
            return ValidationOutcome.invalid(rogueknight.action.ActionResult.ActionError.NO_TARGET_PIECE);
        }

        return ValidationOutcome.valid(new ActionPlan(
            rogueknight.action.ActionRequest.ActionKind.DIAGONAL_SKEWER, request.actorId(), from, target,
            rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER, hitIds
        ));
    }

    private record RayScanResult(boolean orthogonal, int obstaclesBeforeTarget) { }

    private static RayScanResult scanOrthogonalRay(BattleState state, Position from, Position target) {
        int dx = target.column() - from.column();
        int dy = target.row() - from.row();
        if ((dx == 0 && dy == 0) || (dx != 0 && dy != 0)) {
            return new RayScanResult(false, 0);
        }
        int stepCol = Integer.signum(dx);
        int stepRow = Integer.signum(dy);
        int obstaclesBefore = 0;

        int col = from.column() + stepCol;
        int row = from.row() + stepRow;
        while (col != target.column() || row != target.row()) {
            Position cur = new Position(col, row);
            if (state.isRock(cur) || state.pieceAt(cur).isPresent()) {
                obstaclesBefore++;
            }
            col += stepCol;
            row += stepRow;
        }
        return new RayScanResult(true, obstaclesBefore);
    }

    private static Optional<rogueknight.action.ActionResult.ActionError> checkEquipmentReady(BattleState state, rogueknight.battle.EquipmentState.EquipmentType type) {
        if (!state.inventory().contains(type)) {
            return Optional.of(rogueknight.action.ActionResult.ActionError.EQUIPMENT_NOT_OWNED);
        }
        if (state.inventory().chargesOf(type) <= 0) {
            return Optional.of(rogueknight.action.ActionResult.ActionError.NO_EQUIPMENT_CHARGES);
        }
        return Optional.empty();
    }

    private static Optional<rogueknight.action.ActionResult.ActionError> emptyTargetError(BattleState state, Position target) {
        if (state.isRock(target)) return Optional.of(rogueknight.action.ActionResult.ActionError.OCCUPIED_BY_ROCK);
        if (state.pieceAt(target).isPresent()) return Optional.of(rogueknight.action.ActionResult.ActionError.OCCUPIED_BY_PIECE);
        return Optional.empty();
    }

    private static Optional<Position> knightPosition(BattleState state, String actorId) {
        if (actorId == null) return Optional.empty();
        return state.pieceState(actorId)
                .filter(piece -> piece.type() == rogueknight.battle.PieceState.PieceType.KNIGHT)
                .flatMap(piece -> state.positionOf(actorId));
    }
}
