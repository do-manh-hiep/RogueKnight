package rogueknight.core.input;

import rogueknight.board.Position;
import rogueknight.action.BattleEvent;
import rogueknight.core.view.BattleViewSnapshot;
import rogueknight.core.view.BoardProjection;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Handles board input and delegates every gameplay decision to the controller port. */
public final class BoardInputHandler {
    private final BoardProjection projection;
    private final BattleControllerPort controller;
    private BattleViewSnapshot currentSnapshot;
    private String feedbackMessage;
    private boolean feedbackError;
    private final List<BattleEvent> pendingEvents = new ArrayList<>();
    // null is the transient Inspect state; it is not an action-menu entry.
    private ActionMode mode = ActionMode.MOVE;

    public BoardInputHandler(BoardProjection projection, BattleControllerPort controller) {
        this.projection = Objects.requireNonNull(projection, "projection must not be null");
        this.controller = Objects.requireNonNull(controller, "controller must not be null");
        currentSnapshot = controller.snapshot();
        feedbackMessage = "";
    }

    public boolean handleWorldClick(float worldX, float worldY) {
        Optional<Position> clicked = projection.worldToBoard(worldX, worldY);
        if (clicked.isEmpty()) {
            error("Outside the board");
            return false;
        }

        Position target = clicked.get();
        if (target.equals(currentSnapshot.knightPosition())) {
            info("Knight at " + target.toNotation());
            return true;
        }

        if (mode == null) {
            info("Inspect: select an action to act");
            return true;
        }

        UiActionResult result = controller.submitAction("knight", mode, target);
        if (result.accepted()) {
            currentSnapshot = result.after();
            pendingEvents.addAll(result.events());
            
            String defaultLabel = mode == ActionMode.MOVE ? "Move" : mode.label();

            String label = result.events().stream()
                .filter(BattleEvent.ActionPerformed.class::isInstance)
                .map(BattleEvent.ActionPerformed.class::cast)
                .findFirst()
                .map(action -> switch (action.kind()) {
                    case CAPTURE -> "Capture Move";
                    case SWORD -> "Sword Attack";
                    default -> defaultLabel;
                })
                .orElse(defaultLabel);
            info(label + ": " + result.before().knightPosition().toNotation() + " -> " + target.toNotation());
            mode = ActionMode.MOVE;
        } else {
            currentSnapshot = result.before();
            error("Can't target " + target.toNotation() + ": " + explain(result.errorReason()));
        }
        return true;
    }

    /** Wait executes immediately; selecting an active equipment action again returns to Move. */
    public void selectMode(ActionMode newMode) {
        if (newMode == null) {
            mode = null;
            info("Mode: Inspect");
            return;
        }
        List<ActionMode> availableModes = getAvailableModes();
        if (!availableModes.contains(newMode)) {
            error(newMode.label() + " is not available");
            return;
        }
        if (newMode == ActionMode.WAIT) {
            UiActionResult result = controller.submitWait("knight");
            if (result.accepted()) {
                currentSnapshot = result.after();
                pendingEvents.addAll(result.events());
                info("Wait: turn " + currentSnapshot.globalTurn());
            } else {
                currentSnapshot = result.before();
                error("Can't wait: " + explain(result.errorReason()));
            }
            mode = ActionMode.MOVE;
            return;
        }
        mode = newMode == mode ? null : newMode;
        info("Mode: " + (mode == null ? "Inspect" : mode.label()));
    }

    /** Selects an action by its current displayed/keyboard index. */
    public void selectAction(int index) {
        List<ActionMode> availableModes = getAvailableModes();
        if (index < 0 || index >= availableModes.size()) {
            error("Key " + index + " is not available");
            return;
        }
        selectMode(availableModes.get(index));
    }

    public List<ActionMode> getAvailableModes() {
        return controller.availableModes();
    }

    public int getActionIndex(ActionMode action) {
        return getAvailableModes().indexOf(action);
    }

    public ActionMode getMode() {
        return mode;
    }

    public Set<Position> getHighlightTargets() {
        if (mode == null || mode == ActionMode.WAIT) return Set.of();
        return controller.legalTargets("knight", mode);
    }

    /**
     * Possible next moves and attack squares of an Enemy, for hover previews. Cached per snapshot: the battle
     * only changes when an Action is submitted through this handler.
     */
    public BattleControllerPort.EnemyPreview enemyPreview(String enemyId) {
        if (enemyId == null) return BattleControllerPort.EnemyPreview.NONE;
        if (previewSnapshot != currentSnapshot) {
            previewCache.clear();
            previewSnapshot = currentSnapshot;
        }
        return previewCache.computeIfAbsent(enemyId, controller::enemyPreview);
    }

    private final java.util.Map<String, BattleControllerPort.EnemyPreview> previewCache = new java.util.HashMap<>();
    private BattleViewSnapshot previewSnapshot;

    public BattleViewSnapshot getCurrentSnapshot() {
        return currentSnapshot;
    }

    /** Returns and clears ordered domain events accumulated since the previous drain. */
    public List<BattleEvent> drainEvents() {
        List<BattleEvent> events = List.copyOf(pendingEvents);
        pendingEvents.clear();
        return events;
    }

    public String getFeedbackMessage() {
        return feedbackMessage;
    }

    /** True when the last message reports a mistake; the HUD only toasts these. */
    public boolean isFeedbackError() {
        return feedbackError;
    }

    private void info(String message) {
        feedbackMessage = message;
        feedbackError = false;
    }

    private void error(String message) {
        feedbackMessage = message;
        feedbackError = true;
    }

    /** Player-facing wording for rejection codes from the logic. */
    static String explain(String errorCode) {
        if (errorCode == null) return "not allowed";
        return switch (errorCode) {
            case "OUT_OF_BOUNDS" -> "outside the board";
            case "INVALID_GEOMETRY" -> "out of reach for this action";
            case "OCCUPIED_BY_ROCK" -> "a rock is in the way";
            case "OCCUPIED_BY_PIECE" -> "that square is taken";
            case "NO_TARGET_PIECE" -> "no enemy there";
            case "NOT_ENEMY_TARGET" -> "not an enemy";
            case "CAPTURE_TARGET_TOO_STRONG" -> "enemy has more than 2 HP";
            case "NO_EQUIPMENT_CHARGES" -> "no charges left";
            case "EQUIPMENT_NOT_OWNED" -> "item not equipped";
            case "BATTLE_FINISHED" -> "the battle is over";
            case "WRONG_PHASE" -> "enemies are still moving";
            default -> errorCode.toLowerCase().replace('_', ' ');
        };
    }

    public BoardProjection getProjection() {
        return projection;
    }
}
