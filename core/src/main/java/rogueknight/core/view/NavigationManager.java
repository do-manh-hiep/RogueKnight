package rogueknight.core.view;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import java.util.ArrayList;
import java.util.List;
import rogueknight.battle.BattleSnapshot.BattleResult;
import rogueknight.battle.EquipmentState.EquipmentType;

/** Manages Main Menu, Lobby loadout selection, Settings overlay, and Pause/Restart/End-Game menus. */
public final class NavigationManager {
    public enum Screen {
        MAIN_MENU,
        LOBBY,
        BATTLE
    }

    public enum Overlay {
        NONE,
        SETTINGS,
        PAUSE_RESTART,
        BATTLE_OVER
    }

    public interface Actions {
        void startBattle(EquipmentType first, EquipmentType second);
        void restartBattle();
        void applyPlaybackSpeed(float stepSeconds);
        void exitGame();
    }

    private static final float SCREEN_W = 640f;
    private static final float SCREEN_H = 480f;

    private Screen currentScreen = Screen.MAIN_MENU;
    private Overlay activeOverlay = Overlay.NONE;
    private Overlay overlayBeforeSettings = Overlay.NONE;

    // Lobby loadout state (always 2 distinct items)
    private EquipmentType slotOne = EquipmentType.CANNON_MOVEMENT;
    private EquipmentType slotTwo = EquipmentType.DIAGONAL_SKEWER;

    // Settings state
    private int speedPresetIndex = 1; // 0 = Slow (0.30s), 1 = Normal (0.18s), 2 = Fast (0.08s)
    private boolean showBoardCoords = true;

    // End-game state
    private BattleResult terminalResult;

    private final List<NavButton> buttons = new ArrayList<>();
    private final GlyphLayout glyphLayout = new GlyphLayout();

    private final Color backdropColor = new Color(0.06f, 0.07f, 0.11f, 0.94f);
    private final Color modalBgColor = new Color(0.11f, 0.13f, 0.19f, 0.98f);
    private final Color btnBgColor = new Color(0.17f, 0.21f, 0.30f, 1f);
    private final Color btnHoverColor = new Color(0.24f, 0.32f, 0.46f, 1f);
    private final Color btnSelectedColor = new Color(0.20f, 0.38f, 0.56f, 1f);
    private final Color borderNormal = new Color(0.36f, 0.43f, 0.56f, 1f);
    private final Color borderGold = new Color(0.98f, 0.82f, 0.25f, 1f);
    private final Color accentGold = new Color(0.98f, 0.82f, 0.25f, 1f);
    private final Color accentCyan = new Color(0.35f, 0.88f, 0.96f, 1f);
    private final Color mutedText = new Color(0.72f, 0.76f, 0.84f, 1f);

    private record NavButton(String id, String title, String subtitle, Rectangle bounds, boolean selected) { }

    public Screen currentScreen() {
        return currentScreen;
    }

    public boolean isBlockingBattleInput() {
        return currentScreen != Screen.BATTLE || activeOverlay != Overlay.NONE;
    }

    public boolean showBoardCoords() {
        return showBoardCoords;
    }

    public void restartCurrentBattle(Actions actions) {
        if (currentScreen == Screen.BATTLE && activeOverlay == Overlay.BATTLE_OVER) {
            executeButton("BATTLE_RESTART", actions);
        }
    }

    public float playbackStepSeconds() {
        return switch (speedPresetIndex) {
            case 0 -> 0.30f;
            case 2 -> 0.08f;
            default -> 0.18f;
        };
    }

    public void openSettings() {
        if (activeOverlay != Overlay.SETTINGS) {
            overlayBeforeSettings = activeOverlay;
            activeOverlay = Overlay.SETTINGS;
        }
    }

    public void togglePauseMenu() {
        if (activeOverlay == Overlay.SETTINGS) {
            activeOverlay = overlayBeforeSettings;
            return;
        }
        if (currentScreen != Screen.BATTLE) return;
        if (activeOverlay == Overlay.BATTLE_OVER) return;
        activeOverlay = (activeOverlay == Overlay.PAUSE_RESTART) ? Overlay.NONE : Overlay.PAUSE_RESTART;
    }

    public void notifyBattleOutcome(BattleResult result) {
        if (currentScreen == Screen.BATTLE && result != null && result != BattleResult.ONGOING) {
            terminalResult = result;
            activeOverlay = Overlay.BATTLE_OVER;
        }
    }

    public boolean handleClick(float worldX, float worldY, Actions actions) {
        rebuildButtons();
        for (NavButton btn : buttons) {
            if (btn.bounds.contains(worldX, worldY)) {
                executeButton(btn.id, actions);
                return true;
            }
        }
        return isBlockingBattleInput();
    }

    private void executeButton(String id, Actions actions) {
        switch (id) {
            case "MENU_PLAY" -> {
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.LOBBY;
            }
            case "MENU_SETTINGS", "HUD_SETTINGS" -> openSettings();
            case "MENU_EXIT" -> actions.exitGame();
            case "OVERLAY_CLOSE" -> activeOverlay = overlayBeforeSettings;
            case "PAUSE_RESUME" -> activeOverlay = Overlay.NONE;
            case "SPEED_CYCLE" -> {
                speedPresetIndex = (speedPresetIndex + 1) % 3;
                actions.applyPlaybackSpeed(playbackStepSeconds());
            }
            case "COORDS_TOGGLE" -> showBoardCoords = !showBoardCoords;
            case "LOBBY_BACK" -> {
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.MAIN_MENU;
            }
            case "LOBBY_START" -> {
                actions.startBattle(slotOne, slotTwo);
                terminalResult = null;
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.BATTLE;
            }
            case "EQ_CANNON_MOVEMENT" -> toggleEquipment(EquipmentType.CANNON_MOVEMENT);
            case "EQ_CANNON_ATTACK" -> toggleEquipment(EquipmentType.CANNON_ATTACK);
            case "EQ_DIAGONAL_SKEWER" -> toggleEquipment(EquipmentType.DIAGONAL_SKEWER);
            case "BATTLE_RESTART" -> {
                actions.restartBattle();
                terminalResult = null;
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.BATTLE;
            }
            case "GOTO_LOBBY" -> {
                terminalResult = null;
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.LOBBY;
            }
            case "GOTO_MAIN_MENU" -> {
                terminalResult = null;
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.MAIN_MENU;
            }
            default -> { }
        }
    }

    private void toggleEquipment(EquipmentType clicked) {
        if (clicked == slotOne || clicked == slotTwo) {
            return; // Keep 2 distinct items equipped at all times
        }
        slotOne = slotTwo;
        slotTwo = clicked;
    }

    public void render(
        OrthographicCamera camera,
        ShapeRenderer shapeRenderer,
        SpriteBatch batch,
        BitmapFont font,
        float hoverWorldX,
        float hoverWorldY
    ) {
        rebuildButtons();
        if (buttons.isEmpty() && currentScreen == Screen.BATTLE && activeOverlay == Overlay.NONE) {
            return;
        }

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapeRenderer.setProjectionMatrix(camera.combined);

        // 1. Backgrounds
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        if (currentScreen != Screen.BATTLE || activeOverlay != Overlay.NONE) {
            shapeRenderer.setColor(backdropColor);
            shapeRenderer.rect(0f, 0f, SCREEN_W, SCREEN_H);
        }
        if (activeOverlay != Overlay.NONE) {
            shapeRenderer.setColor(modalBgColor);
            shapeRenderer.rect(140f, 80f, 360f, 320f);
        } else if (currentScreen == Screen.LOBBY) {
            shapeRenderer.setColor(modalBgColor);
            shapeRenderer.rect(40f, 40f, 560f, 400f);
        }

        for (NavButton btn : buttons) {
            boolean hovered = btn.bounds.contains(hoverWorldX, hoverWorldY);
            if (btn.selected) {
                shapeRenderer.setColor(btnSelectedColor);
            } else if (hovered) {
                shapeRenderer.setColor(btnHoverColor);
            } else {
                shapeRenderer.setColor(btnBgColor);
            }
            shapeRenderer.rect(btn.bounds.x, btn.bounds.y, btn.bounds.width, btn.bounds.height);
        }
        shapeRenderer.end();

        // 2. Borders
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        if (activeOverlay != Overlay.NONE) {
            shapeRenderer.setColor(borderGold);
            shapeRenderer.rect(140f, 80f, 360f, 320f);
        } else if (currentScreen == Screen.LOBBY) {
            shapeRenderer.setColor(borderNormal);
            shapeRenderer.rect(40f, 40f, 560f, 400f);
        }
        for (NavButton btn : buttons) {
            boolean hovered = btn.bounds.contains(hoverWorldX, hoverWorldY);
            shapeRenderer.setColor((btn.selected || hovered) ? borderGold : borderNormal);
            shapeRenderer.rect(btn.bounds.x, btn.bounds.y, btn.bounds.width, btn.bounds.height);
        }
        shapeRenderer.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        // 3. Text
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        renderHeaders(batch, font);
        for (NavButton btn : buttons) {
            renderButtonText(batch, font, btn, btn.bounds.contains(hoverWorldX, hoverWorldY));
        }
        batch.end();
    }

    private void rebuildButtons() {
        buttons.clear();
        if (activeOverlay == Overlay.SETTINGS) {
            String speedText = switch (speedPresetIndex) {
                case 0 -> "Animation Speed: SLOW (0.30s)";
                case 2 -> "Animation Speed: FAST (0.08s)";
                default -> "Animation Speed: NORMAL (0.18s)";
            };
            buttons.add(new NavButton("SPEED_CYCLE", speedText, "Click to cycle playback speed", new Rectangle(175f, 265f, 290f, 46f), false));
            buttons.add(new NavButton("COORDS_TOGGLE", "Board Coordinates: " + (showBoardCoords ? "ON" : "OFF"), "Show a-h / 1-8 labels around board", new Rectangle(175f, 205f, 290f, 46f), showBoardCoords));
            buttons.add(new NavButton("OVERLAY_CLOSE", "DONE / BACK", "Return to previous screen", new Rectangle(215f, 105f, 210f, 42f), false));
            return;
        }

        if (activeOverlay == Overlay.PAUSE_RESTART) {
            buttons.add(new NavButton("PAUSE_RESUME", "RESUME BATTLE", "Continue current match", new Rectangle(185f, 275f, 270f, 42f), false));
            buttons.add(new NavButton("BATTLE_RESTART", "RESTART MATCH", "Reset board with current loadout", new Rectangle(185f, 223f, 270f, 42f), false));
            buttons.add(new NavButton("GOTO_LOBBY", "CHANGE LOADOUT (LOBBY)", "Pick different equipment", new Rectangle(185f, 171f, 270f, 42f), false));
            buttons.add(new NavButton("GOTO_MAIN_MENU", "MAIN MENU", "Leave current battle", new Rectangle(185f, 119f, 270f, 42f), false));
            return;
        }

        if (activeOverlay == Overlay.BATTLE_OVER) {
            buttons.add(new NavButton("BATTLE_RESTART", "PLAY AGAIN (RESTART)", "Retry Map 01 immediately", new Rectangle(185f, 245f, 270f, 44f), true));
            buttons.add(new NavButton("GOTO_LOBBY", "LOBBY (LOADOUT)", "Adjust 2 equipped items", new Rectangle(185f, 188f, 270f, 44f), false));
            buttons.add(new NavButton("GOTO_MAIN_MENU", "MAIN MENU", "Return to title screen", new Rectangle(185f, 131f, 270f, 44f), false));
            return;
        }

        if (currentScreen == Screen.MAIN_MENU) {
            buttons.add(new NavButton("MENU_PLAY", "PLAY", "Enter Lobby & select equipment", new Rectangle(200f, 235f, 240f, 48f), true));
            buttons.add(new NavButton("MENU_SETTINGS", "SETTINGS", "Configure speed & board display", new Rectangle(200f, 173f, 240f, 48f), false));
            buttons.add(new NavButton("MENU_EXIT", "EXIT", "Close RogueKnight", new Rectangle(200f, 111f, 240f, 48f), false));
        } else if (currentScreen == Screen.LOBBY) {
            buttons.add(new NavButton(
                "EQ_CANNON_MOVEMENT",
                "1. Cannon Movement",
                "Jump orthogonally over 1 blocker",
                new Rectangle(65f, 255f, 510f, 46f),
                isEquipped(EquipmentType.CANNON_MOVEMENT)
            ));
            buttons.add(new NavButton(
                "EQ_CANNON_ATTACK",
                "2. Cannon Attack",
                "Ranged orthogonal shot over 1 blocker",
                new Rectangle(65f, 199f, 510f, 46f),
                isEquipped(EquipmentType.CANNON_ATTACK)
            ));
            buttons.add(new NavButton(
                "EQ_DIAGONAL_SKEWER",
                "3. Diagonal Skewer",
                "Strike up to 2 diagonal tiles; stay in place",
                new Rectangle(65f, 143f, 510f, 46f),
                isEquipped(EquipmentType.DIAGONAL_SKEWER)
            ));
            buttons.add(new NavButton("LOBBY_BACK", "BACK", "Return to Main Menu", new Rectangle(65f, 62f, 160f, 44f), false));
            buttons.add(new NavButton("LOBBY_START", "START BATTLE ->", "Deploy on Map 01", new Rectangle(355f, 62f, 220f, 44f), true));
        }
    }

    private void renderHeaders(SpriteBatch batch, BitmapFont font) {
        if (activeOverlay == Overlay.SETTINGS) {
            font.setColor(accentGold);
            drawCentered(batch, font, "SETTINGS", SCREEN_W / 2f, 378f);
            font.setColor(mutedText);
            drawCentered(batch, font, "Gameplay & Display Preferences", SCREEN_W / 2f, 355f);
            return;
        }
        if (activeOverlay == Overlay.PAUSE_RESTART) {
            font.setColor(accentGold);
            drawCentered(batch, font, "BATTLE PAUSED", SCREEN_W / 2f, 378f);
            font.setColor(mutedText);
            drawCentered(batch, font, "Press ESC or Resume to continue", SCREEN_W / 2f, 355f);
            return;
        }
        if (activeOverlay == Overlay.BATTLE_OVER) {
            boolean victory = terminalResult == BattleResult.VICTORY;
            font.setColor(victory ? accentGold : Color.SALMON);
            drawCentered(batch, font, victory ? "VICTORY!" : "DEFEAT", SCREEN_W / 2f, 375f);
            font.setColor(Color.WHITE);
            drawCentered(
                batch,
                font,
                victory ? "Enemy King defeated on Map 01!" : "The Knight has fallen in battle.",
                SCREEN_W / 2f,
                345f
            );
            return;
        }

        if (currentScreen == Screen.MAIN_MENU) {
            font.setColor(accentGold);
            drawCentered(batch, font, "ROGUEKNIGHT", SCREEN_W / 2f, 390f);
            font.setColor(accentCyan);
            drawCentered(batch, font, "Tactical Chess Roguelike", SCREEN_W / 2f, 362f);
            font.setColor(mutedText);
            drawCentered(batch, font, "Select PLAY to prepare your Knight loadout", SCREEN_W / 2f, 325f);
        } else if (currentScreen == Screen.LOBBY) {
            font.setColor(accentGold);
            drawCentered(batch, font, "BATTLE LOBBY - MAP 01", SCREEN_W / 2f, 422f);
            font.setColor(accentCyan);
            drawCentered(
                batch,
                font,
                "Equipped (2/2): " + shortLabel(slotOne) + "  +  " + shortLabel(slotTwo),
                SCREEN_W / 2f,
                396f
            );
            font.setColor(mutedText);
            drawCentered(batch, font, "Click any item below to swap into your 2-slot loadout:", SCREEN_W / 2f, 332f);
        }
    }

    private void renderButtonText(SpriteBatch batch, BitmapFont font, NavButton btn, boolean hovered) {
        if (btn.subtitle == null || btn.subtitle.isEmpty()) {
            font.setColor((btn.selected || hovered) ? accentGold : Color.WHITE);
            drawCentered(batch, font, btn.title, btn.bounds.x + btn.bounds.width / 2f, btn.bounds.y + btn.bounds.height / 2f + 5f);
            return;
        }
        float leftX = btn.bounds.x + 14f;
        font.setColor((btn.selected || hovered) ? accentGold : Color.WHITE);
        String prefix = (currentScreen == Screen.LOBBY && btn.id.startsWith("EQ_"))
            ? (btn.selected ? "[EQUIPPED] " : "[SELECT]   ")
            : "";
        font.draw(batch, prefix + btn.title, leftX, btn.bounds.y + btn.bounds.height - 10f);
        font.setColor(btn.selected ? accentCyan : mutedText);
        font.draw(batch, btn.subtitle, leftX, btn.bounds.y + 16f);
    }

    private boolean isEquipped(EquipmentType type) {
        return slotOne == type || slotTwo == type;
    }

    private static String shortLabel(EquipmentType type) {
        return switch (type) {
            case CANNON_MOVEMENT -> "Cannon Movement";
            case CANNON_ATTACK -> "Cannon Attack";
            case DIAGONAL_SKEWER -> "Diagonal Skewer";
        };
    }

    private void drawCentered(SpriteBatch batch, BitmapFont font, String text, float centerX, float baselineY) {
        glyphLayout.setText(font, text);
        font.draw(batch, text, centerX - glyphLayout.width / 2f, baselineY);
    }
}