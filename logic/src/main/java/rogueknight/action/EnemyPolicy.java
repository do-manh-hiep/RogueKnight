package rogueknight.action;

import rogueknight.battle.StateView;

/*
 * EnemyPolicy.java  |  T-03.01/T-03.02  |  TD: 4.7 (C-03), 6.1, 6.6
 *
 * Chọn Action đầu tiên của một activation Enemy generic (Rook/Bishop/King/Queen).
 * - Thuần đọc: không sửa Board, HP, hướng, charge hay lịch.
 * - Cùng state cho cùng quyết định (deterministic).
 * - Không tự quyết post-Move Attack: EnemyTurnRunner tự xét Attack trên state sau Move.
 * Cài đặt thật: rogueknight.ai.GenericEnemyPolicy. Test lifecycle dùng stub để cô lập điều phối.
 */
@FunctionalInterface
public interface EnemyPolicy {
    sealed interface EnemyDecision permits EnemyDecision.Act, EnemyDecision.Skip {
        record Act(ActionRequest request) implements EnemyDecision {
            public Act { java.util.Objects.requireNonNull(request, "request"); }
        }
        record Skip(String reason) implements EnemyDecision {
            public Skip { java.util.Objects.requireNonNull(reason, "reason"); }
        }
        static EnemyDecision act(ActionRequest request) { return new Act(request); }
        static EnemyDecision skip(String reason) { return new Skip(reason); }
    }


    EnemyPolicy NONE = (view, enemyId) -> EnemyDecision.skip("DISABLED");

    EnemyDecision choose(StateView view, String enemyId);
}
