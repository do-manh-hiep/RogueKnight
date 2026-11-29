package rogueknight.ai;

import java.util.Optional;
import rogueknight.action.ActionRequest;
import rogueknight.action.EnemyPolicy;
import rogueknight.battle.EnemyRules;
import rogueknight.battle.PieceState;
import rogueknight.board.Position;
import rogueknight.battle.StateView;

/*
 * EnemyAI.java  |  T-03.01-T-03.03  |  TD: 3.1 (ai), 4.7 (C-03), 6.1, 6.6
 *
 * Chọn policy theo loại quân hiện tại rồi gọi choose; không tự sửa state.
 * Pawn -> PawnPolicy; Rook/Bishop/King/Queen -> GenericEnemyPolicy (Queen phong cấp dùng policy generic
 * từ activation sau, vì EnemyTurnRunner hỏi lại loại quân mỗi activation).
 * BattleFactory inject policy này vào BattleController; runner nội bộ thực thi activation.
 */
public final class EnemyAI implements EnemyPolicy {

    private final EnemyPolicy pawnPolicy = new PawnPolicy();
    private final EnemyPolicy genericPolicy = new GenericEnemyPolicy();

    @Override
    public rogueknight.action.EnemyPolicy.EnemyDecision choose(StateView view, String enemyId) {
        boolean isPawn = view.pieceState(enemyId).map(piece -> piece.type() == rogueknight.battle.PieceState.PieceType.PAWN).orElse(false);
        return isPawn ? pawnPolicy.choose(view, enemyId) : genericPolicy.choose(view, enemyId);
    }
    private static final class PawnPolicy implements EnemyPolicy {

    @Override
    public rogueknight.action.EnemyPolicy.EnemyDecision choose(StateView view, String pawnId) {
        Optional<PieceState> pawn = view.pieceState(pawnId);
        if (pawn.isEmpty() || pawn.get().type() != rogueknight.battle.PieceState.PieceType.PAWN) return rogueknight.action.EnemyPolicy.EnemyDecision.skip("NOT_A_PAWN");
        Optional<Position> knight = EnemyRules.knightPosition(view);
        if (knight.isEmpty()) return rogueknight.action.EnemyPolicy.EnemyDecision.skip("NO_KNIGHT");

        if (EnemyRules.canAttackKnight(view, pawnId)) {
            return rogueknight.action.EnemyPolicy.EnemyDecision.act(ActionRequest.attack(pawnId, knight.get()));
        }
        return PawnPathfinder.findNextMove(view, pawnId)
                .map(target -> rogueknight.action.EnemyPolicy.EnemyDecision.act(ActionRequest.move(pawnId, target)))
                .orElseGet(() -> rogueknight.action.EnemyPolicy.EnemyDecision.skip("NO_STEP_TOWARD_PROMOTION"));
    }
}
}
