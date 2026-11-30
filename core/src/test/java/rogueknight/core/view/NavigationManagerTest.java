package rogueknight.core.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import rogueknight.battle.BattleSnapshot.BattleResult;
import rogueknight.battle.EquipmentState.EquipmentType;

/** Click routing of the redesigned navigation layout (no rendering; centres of the button rectangles). */
class NavigationManagerTest {

    private static final class RecordingActions implements NavigationManager.Actions {
        final List<String> calls = new ArrayList<>();

        @Override public void startBattle(EquipmentType first, EquipmentType second) { calls.add("start " + first + " " + second); }
        @Override public void restartBattle() { calls.add("restart"); }
        @Override public void applyPlaybackSpeed(float stepSeconds) { calls.add("speed " + stepSeconds); }
        @Override public void exitGame() { calls.add("exit"); }
    }

    @Test
    void playThenStartUsesTheSelectedLoadout() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();

        navigation.handleClick(320f, 242f, actions);              // PLAY
        assertEquals(NavigationManager.Screen.LOBBY, navigation.currentScreen());
        navigation.handleClick(320f, 217f, actions);              // Cannon Attack card
        navigation.handleClick(509f, 70f, actions);               // START

        assertEquals(List.of("start DIAGONAL_SKEWER CANNON_ATTACK"), actions.calls);
        assertEquals(NavigationManager.Screen.BATTLE, navigation.currentScreen());
        assertFalse(navigation.isBlockingBattleInput());
    }

    @Test
    void clickingAnEquippedCardKeepsTwoDistinctItems() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);
        navigation.handleClick(138f, 217f, actions);              // Cannon Move: already equipped
        navigation.handleClick(509f, 70f, actions);

        assertEquals(List.of("start CANNON_MOVEMENT DIAGONAL_SKEWER"), actions.calls);
    }

    @Test
    void settingsCycleSpeedAndCloseBackToTheMenu() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 194f, actions);              // SETTINGS
        assertEquals(NavigationManager.Overlay.SETTINGS, navigation.activeOverlay());
        navigation.handleClick(320f, 274f, actions);              // SPEED
        navigation.handleClick(320f, 224f, actions);              // COORDINATES
        navigation.handleClick(320f, 140f, actions);              // DONE

        assertEquals(List.of("speed 0.14"), actions.calls);
        assertFalse(navigation.showBoardCoords());
        assertEquals(NavigationManager.Overlay.NONE, navigation.activeOverlay());
        assertEquals(NavigationManager.Screen.MAIN_MENU, navigation.currentScreen());
    }

    @Test
    void battleOverOffersRestartAndPauseIsBlockedThere() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);
        navigation.handleClick(509f, 70f, actions);
        navigation.notifyBattleOutcome(BattleResult.DEFEAT);
        navigation.togglePauseMenu();                              // ESC must not hide the result

        assertEquals(NavigationManager.Overlay.BATTLE_OVER, navigation.activeOverlay());
        navigation.handleClick(320f, 233f, actions);               // PLAY AGAIN
        assertEquals("restart", actions.calls.get(actions.calls.size() - 1));
        assertTrue(navigation.currentScreen() == NavigationManager.Screen.BATTLE);
        assertEquals(NavigationManager.Overlay.NONE, navigation.activeOverlay());
    }
}
