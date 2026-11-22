package rogueknight.core.input;

import java.util.List;
import rogueknight.action.BattleEvent;
import rogueknight.core.view.BattleViewSnapshot;

/**
 * Kết quả hành động dành cho UI.
 * events giữ thứ tự diễn biến do logic cung cấp.
 */
public record MoveResult(
        boolean accepted,
        String errorReason,
        BattleViewSnapshot before,
        BattleViewSnapshot after,
        List<BattleEvent> events
) {
    public MoveResult {
        events = List.copyOf(events);
    }

    // Giữ tương thích với những nơi đang dùng constructor cũ.
    public MoveResult(
            boolean accepted,
            String errorReason,
            BattleViewSnapshot before,
            BattleViewSnapshot after
    ) {
        this(accepted, errorReason, before, after, List.of());
    }

    public static MoveResult success(
            BattleViewSnapshot before,
            BattleViewSnapshot after
    ) {
        return success(before, after, List.of());
    }

    public static MoveResult success(
            BattleViewSnapshot before,
            BattleViewSnapshot after,
            List<BattleEvent> events
    ) {
        return new MoveResult(true, null, before, after, events);
    }

    public static MoveResult rejected(
            String errorReason,
            BattleViewSnapshot before
    ) {
        return new MoveResult(
                false,
                errorReason,
                before,
                before,
                List.of()
        );
    }
}