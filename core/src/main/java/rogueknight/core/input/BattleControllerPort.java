package rogueknight.core.input;

import rogueknight.board.Position;
import rogueknight.core.view.BattleViewSnapshot;
import java.util.List;
import java.util.Set;

/** UI-facing port; production adapters and test doubles implement the complete contract. */
public interface BattleControllerPort {
    BattleViewSnapshot snapshot();
    List<ActionMode> availableModes();
    Set<Position> legalTargets(String actorId, ActionMode mode);
    UiActionResult submitAction(String actorId, ActionMode mode, Position target);
    UiActionResult submitWait(String actorId);

    /**
     * Read-only preview for the HUD: squares an Enemy could move to on its next activation and squares it could
     * attack from its current position or after a legal Move -> Attack. Pawns only show their current attack cone.
     * Never changes the battle. Empty when unknown.
     */
    default EnemyPreview enemyPreview(String enemyId) {
        return EnemyPreview.NONE;
    }

    record EnemyPreview(Set<Position> moves, Set<Position> attacks) {
        public static final EnemyPreview NONE = new EnemyPreview(Set.of(), Set.of());

        public EnemyPreview {
            moves = Set.copyOf(moves);
            attacks = Set.copyOf(attacks);
        }

        public boolean isEmpty() {
            return moves.isEmpty() && attacks.isEmpty();
        }
    }
}
