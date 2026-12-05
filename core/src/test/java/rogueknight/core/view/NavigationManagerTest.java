package rogueknight.core.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import rogueknight.battle.BattleSnapshot.BattleResult;
import rogueknight.battle.EquipmentState.EquipmentType;
import rogueknight.data.dto.BalanceData.Difficulty;

/** Click routing of the redesigned navigation layout (no rendering; centres of the button rectangles). */
class NavigationManagerTest {

    private static final class RecordingActions implements NavigationManager.Actions {
        final List<String> calls = new ArrayList<>();

        @Override public void startBattle(EquipmentType first, EquipmentType second, Difficulty difficulty) { calls.add("start " + first + " " + second + " " + difficulty); }
        @Override public void restartBattle() { calls.add("restart"); }
        @Override public void applyOperationsSpeed(BattlePlayback.Speed speed) { calls.add("speed " + speed); }
        @Override public void exitGame() { calls.add("exit"); }
    }

    @Test
    void playThenStartUsesTheSelectedLoadout() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();

        navigation.handleClick(320f, 242f, actions);              // PLAY
        assertEquals(NavigationManager.Screen.LOBBY, navigation.currentScreen());
        navigation.handleClick(100f, 217f, actions);              // Remove equipped Cannon Move
        navigation.handleClick(245f, 217f, actions);              // Add Cannon Attack
        navigation.handleClick(509f, 70f, actions);               // START

        assertEquals(List.of("start DIAGONAL_SKEWER CANNON_ATTACK NORMAL"), actions.calls);
        assertEquals(NavigationManager.Screen.BATTLE, navigation.currentScreen());
        assertFalse(navigation.isBlockingBattleInput());
    }

    @Test
    void selectedDifficultyIsForwardedAndRetainedForPlayAgain() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);
        navigation.handleClick(428f, 309f, actions); // HARD
        assertEquals(Difficulty.HARD, navigation.difficulty());
        navigation.handleClick(509f, 70f, actions); // START
        assertEquals(List.of("start CANNON_MOVEMENT DIAGONAL_SKEWER HARD"), actions.calls);
        navigation.notifyBattleOutcome(BattleResult.DEFEAT);
        navigation.handleClick(320f, 233f, actions); // PLAY AGAIN
        assertEquals("start CANNON_MOVEMENT DIAGONAL_SKEWER HARD", actions.calls.get(1));
    }

    @Test
    void clickingAnEquippedCardRemovesItFromTheLoadout() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);
        navigation.handleClick(100f, 217f, actions);              // Cannon Move: already equipped
        navigation.handleClick(509f, 70f, actions);

        assertEquals(List.of("start DIAGONAL_SKEWER null NORMAL"), actions.calls);
    }

    @Test
    void lobbyAllowsStartingWithNoEquipment() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);
        navigation.handleClick(100f, 217f, actions);              // Remove Cannon Move
        navigation.handleClick(390f, 217f, actions);              // Remove Diagonal Skewer
        navigation.handleClick(509f, 70f, actions);               // START

        assertEquals(List.of("start null null NORMAL"), actions.calls);
        assertEquals(NavigationManager.Screen.BATTLE, navigation.currentScreen());
    }

    @Test
    void vitalityCanBeSelectedAsOneOfTheTwoLoadoutItems() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);              // PLAY
        navigation.handleClick(100f, 217f, actions);              // Remove Cannon Move
        navigation.handleClick(540f, 217f, actions);              // Equip Vitality
        navigation.handleClick(509f, 70f, actions);               // START

        assertEquals(List.of("start DIAGONAL_SKEWER HP_BOOST NORMAL"), actions.calls);
    }

    @Test
    void settingsCycleSpeedAndCloseBackToTheMenu() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 194f, actions);              // SETTINGS
        assertEquals(NavigationManager.Overlay.SETTINGS, navigation.activeOverlay());
        navigation.handleClick(320f, 274f, actions);              // OPERATIONS SPEED
        navigation.handleClick(320f, 224f, actions);              // COORDINATES
        navigation.handleClick(320f, 140f, actions);              // DONE

        assertEquals(List.of("speed FAST"), actions.calls);
        assertEquals(BattlePlayback.Speed.FAST, navigation.operationsSpeed());
        assertFalse(navigation.showBoardCoords());
        assertEquals(NavigationManager.Overlay.NONE, navigation.activeOverlay());
        assertEquals(NavigationManager.Screen.MAIN_MENU, navigation.currentScreen());
    }

    @Test
    void settingsToggleMusicAndSoundEffectsIndependently() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 194f, actions);              // SETTINGS
        assertTrue(navigation.musicEnabled());
        assertTrue(navigation.soundEffectsEnabled());

        navigation.handleClick(241f, 174f, actions);              // MUSIC
        assertFalse(navigation.musicEnabled());
        assertTrue(navigation.soundEffectsEnabled());
        navigation.handleClick(399f, 174f, actions);              // SFX
        assertFalse(navigation.soundEffectsEnabled());
        navigation.handleClick(241f, 174f, actions);
        assertTrue(navigation.musicEnabled(), "toggles back on");

        navigation.handleClick(320f, 128f, actions);              // DONE
        assertEquals(NavigationManager.Overlay.NONE, navigation.activeOverlay());
        assertTrue(actions.calls.isEmpty(), "audio toggles never touch the battle");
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
        assertEquals("start CANNON_MOVEMENT DIAGONAL_SKEWER NORMAL", actions.calls.get(actions.calls.size() - 1));
        assertTrue(navigation.currentScreen() == NavigationManager.Screen.BATTLE);
        assertEquals(NavigationManager.Overlay.NONE, navigation.activeOverlay());
    }

    @Test
    void operationsSpeedCyclesNormalFastInstantFromTheBattleHud() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);
        navigation.handleClick(509f, 70f, actions);                // START
        assertEquals(BattlePlayback.Speed.NORMAL, navigation.operationsSpeed());

        float x = NavigationManager.HUD_SPEED_BUTTON.x + 10f;
        float y = NavigationManager.HUD_SPEED_BUTTON.y + 10f;
        assertTrue(navigation.handleClick(x, y, actions));
        assertTrue(navigation.handleClick(x, y, actions));
        assertTrue(navigation.handleClick(x, y, actions));
        assertEquals(List.of("start CANNON_MOVEMENT DIAGONAL_SKEWER NORMAL", "speed FAST", "speed INSTANT", "speed NORMAL"),
            actions.calls);
        assertFalse(navigation.handleClick(320f, 240f, actions), "a board click is not a navigation click");
    }

    @Test
    void helpButtonOpensTheTutorialAndEscapeReturnsToTheBattle() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);
        navigation.handleClick(509f, 70f, actions);

        navigation.handleClick(NavigationManager.HUD_HELP_BUTTON.x + 14f, NavigationManager.HUD_HELP_BUTTON.y + 14f,
            actions);
        assertEquals(NavigationManager.Overlay.TUTORIAL, navigation.activeOverlay());
        assertTrue(navigation.isBlockingBattleInput());
        navigation.togglePauseMenu();                              // ESC closes it
        assertEquals(NavigationManager.Overlay.NONE, navigation.activeOverlay());

        navigation.handleClick(NavigationManager.HUD_HELP_BUTTON.x + 14f, NavigationManager.HUD_HELP_BUTTON.y + 14f,
            actions);
        navigation.handleClick(320f, 48f, actions);                // CLOSE
        assertEquals(NavigationManager.Overlay.NONE, navigation.activeOverlay());
    }

    @Test
    void guideScrollIsClampedAndOnlyActiveWhileTheGuideIsOpen() {
        NavigationManager navigation = new NavigationManager();
        RecordingActions actions = new RecordingActions();
        navigation.handleClick(320f, 242f, actions);
        navigation.handleClick(509f, 70f, actions);

        navigation.scrollGuide(100f);
        assertEquals(0f, navigation.guideScroll(), "no scrolling while the guide is closed");

        navigation.openTutorial();
        navigation.scrollGuide(-500f);
        assertEquals(0f, navigation.guideScroll(), "never above the first entry");
        navigation.scrollGuide(Float.NaN);
        assertEquals(0f, navigation.guideScroll());
        assertTrue(navigation.handleClick(320f, 51f, actions), "CLOSE stays clickable below the list");
        assertEquals(NavigationManager.Overlay.NONE, navigation.activeOverlay());
    }
}
