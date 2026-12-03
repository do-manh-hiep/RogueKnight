package rogueknight.core.view;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.List;
import rogueknight.battle.BattleSnapshot.BattleResult;
import rogueknight.data.dto.BalanceData.Difficulty;
import rogueknight.battle.EquipmentState.EquipmentType;
import rogueknight.battle.Inventory;
import rogueknight.battle.PieceState.PieceType;
import rogueknight.core.view.BattleViewSnapshot.PresentationPiece;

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
        BATTLE_OVER,
        TUTORIAL
    }

    public interface Actions {
        void startBattle(EquipmentType first, EquipmentType second, Difficulty difficulty);
        void restartBattle();
        void applyOperationsSpeed(BattlePlayback.Speed speed);
        void exitGame();
    }

    private static final float SCREEN_W = 640f;
    private static final float SCREEN_H = 480f;
    private static final Rectangle MODAL = new Rectangle(150f, 78f, 340f, 320f);
    private static final Rectangle LOBBY_PANEL = new Rectangle(30f, 30f, 580f, 420f);
    /** Battle HUD buttons in the top bar, left of the pause (gear) button; drawn by BoardRenderer. */
    public static final Rectangle HUD_HELP_BUTTON = new Rectangle(571f, 447f, 28f, 28f);
    public static final Rectangle HUD_SPEED_BUTTON = new Rectangle(375f, 447f, 192f, 28f);
    /** Seconds between events at Normal operations speed: unhurried, every beat reads clearly. */
    private static final float NORMAL_STEP_SECONDS = 0.26f;

    private Screen currentScreen = Screen.MAIN_MENU;
    private Overlay activeOverlay = Overlay.NONE;
    private Overlay overlayBeforeSettings = Overlay.NONE;

    // Lobby loadout state (0–2 distinct items, preserving selection order).
    private final List<EquipmentType> loadout = new ArrayList<>(
        List.of(EquipmentType.CANNON_MOVEMENT, EquipmentType.DIAGONAL_SKEWER)
    );

    // Difficulty is selected once in the Lobby and retained for the whole run.
    private Difficulty difficulty = Difficulty.NORMAL;

    public Difficulty difficulty() { return difficulty; }

    // Settings state
    private BattlePlayback.Speed operationsSpeed = BattlePlayback.Speed.NORMAL;
    private boolean showBoardCoords = true;

    // End-game state
    private BattleResult terminalResult;

    // Audio settings (applied by Main every frame)
    private boolean musicEnabled = true;
    private boolean soundEffectsEnabled = true;

    private final List<NavButton> buttons = new ArrayList<>();
    private List<PresentationPiece> guidePieces = List.of();
    private final PieceTooltip pieceTooltip = new PieceTooltip();

    private record NavButton(String id, String title, String subtitle, String icon, Rectangle bounds, boolean selected) { }

    public Screen currentScreen() {
        return currentScreen;
    }

    public Overlay activeOverlay() {
        return activeOverlay;
    }

    /** Supplies the live battle pieces used to build the contextual guide. */
    public void setGuidePieces(List<PresentationPiece> pieces) {
        guidePieces = pieces == null ? List.of() : List.copyOf(pieces);
    }

    public boolean isBlockingBattleInput() {
        return currentScreen != Screen.BATTLE || activeOverlay != Overlay.NONE;
    }

    public boolean showBoardCoords() {
        return showBoardCoords;
    }

    public boolean musicEnabled() {
        return musicEnabled;
    }

    public boolean soundEffectsEnabled() {
        return soundEffectsEnabled;
    }

    public void restartCurrentBattle(Actions actions) {
        if (currentScreen == Screen.BATTLE && activeOverlay == Overlay.BATTLE_OVER) {
            executeButton("RUN_RESTART", actions);
        }
    }

    /** Event interval of the Normal operations speed (Fast and Instant are defined by BattlePlayback). */
    public float playbackStepSeconds() {
        return NORMAL_STEP_SECONDS;
    }

    /** How fast enemy operations play out: Normal, Fast or Instant. */
    public BattlePlayback.Speed operationsSpeed() {
        return operationsSpeed;
    }

    /** Keeps the setting in step when the speed is changed with the +/- keys. */
    public void setOperationsSpeed(BattlePlayback.Speed speed) {
        operationsSpeed = java.util.Objects.requireNonNull(speed, "speed");
    }

    public static String operationsSpeedLabel(BattlePlayback.Speed speed) {
        return speed.label().toUpperCase(java.util.Locale.ROOT);
    }

    private void cycleOperationsSpeed(Actions actions) {
        operationsSpeed = switch (operationsSpeed) {
            case NORMAL -> BattlePlayback.Speed.FAST;
            case FAST -> BattlePlayback.Speed.INSTANT;
            case INSTANT -> BattlePlayback.Speed.NORMAL;
        };
        actions.applyOperationsSpeed(operationsSpeed);
    }

    /** Opens the (placeholder) tutorial over whatever is showing; Close or Esc returns to it. */
    public void openTutorial() {
        if (activeOverlay != Overlay.TUTORIAL && activeOverlay != Overlay.SETTINGS) {
            overlayBeforeSettings = activeOverlay;
        }
        activeOverlay = Overlay.TUTORIAL;
    }

    public void openSettings() {
        if (activeOverlay != Overlay.SETTINGS) {
            overlayBeforeSettings = activeOverlay;
            activeOverlay = Overlay.SETTINGS;
        }
    }

    public void togglePauseMenu() {
        if (activeOverlay == Overlay.SETTINGS || activeOverlay == Overlay.TUTORIAL) {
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

    private Runnable onButtonClick = () -> {};

    public void setOnButtonClick(Runnable callback) {
        onButtonClick = java.util.Objects.requireNonNull(callback, "callback");
    }

    public boolean handleClick(float worldX, float worldY, Actions actions) {
        rebuildButtons();
        for (NavButton btn : buttons) {
            if (btn.bounds.contains(worldX, worldY)) {
                executeButton(btn.id, actions);
                onButtonClick.run();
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
            case "MUSIC_TOGGLE" -> musicEnabled = !musicEnabled;
            case "SFX_TOGGLE" -> soundEffectsEnabled = !soundEffectsEnabled;
            case "OVERLAY_CLOSE" -> activeOverlay = overlayBeforeSettings;
            case "PAUSE_RESUME" -> activeOverlay = Overlay.NONE;
            case "SPEED_CYCLE", "HUD_SPEED" -> cycleOperationsSpeed(actions);
            case "HUD_HELP" -> openTutorial();
            case "COORDS_TOGGLE" -> showBoardCoords = !showBoardCoords;
            case "LOBBY_BACK" -> {
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.MAIN_MENU;
            }
            case "LOBBY_START" -> {
                actions.startBattle(equipmentAt(0), equipmentAt(1), difficulty);
                terminalResult = null;
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.BATTLE;
            }
            case "DIFFICULTY_EASY" -> difficulty = Difficulty.EASY;
            case "DIFFICULTY_NORMAL" -> difficulty = Difficulty.NORMAL;
            case "DIFFICULTY_HARD" -> difficulty = Difficulty.HARD;
            case "EQ_CANNON_MOVEMENT" -> toggleEquipment(EquipmentType.CANNON_MOVEMENT);
            case "EQ_CANNON_ATTACK" -> toggleEquipment(EquipmentType.CANNON_ATTACK);
            case "EQ_DIAGONAL_SKEWER" -> toggleEquipment(EquipmentType.DIAGONAL_SKEWER);
            case "EQ_HP_BOOST" -> toggleEquipment(EquipmentType.HP_BOOST);
            case "RUN_RESTART" -> {
                actions.startBattle(equipmentAt(0), equipmentAt(1));
                terminalResult = null;
                activeOverlay = Overlay.NONE;
                currentScreen = Screen.BATTLE;
            }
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
        if (loadout.remove(clicked)) return;
        if (loadout.size() < Inventory.MAX_LOADOUT_SIZE) loadout.add(clicked);
    }

    private EquipmentType equipmentAt(int index) {
        return index < loadout.size() ? loadout.get(index) : null;
    }

    // ------------------------------------------------------------------------------------------ rendering

    public void render(
        OrthographicCamera camera,
        ShapeRenderer shapeRenderer,
        SpriteBatch batch,
        UiSkin skin,
        float time,
        float hoverWorldX,
        float hoverWorldY
    ) {
        rebuildButtons();
        if (currentScreen == Screen.BATTLE && activeOverlay == Overlay.NONE) {
            return;
        }
        batch.setProjectionMatrix(camera.combined);
        shapeRenderer.setProjectionMatrix(camera.combined);

        if (currentScreen != Screen.BATTLE) {
            batch.begin();
            batch.setColor(1f, 1f, 1f, 1f);
            batch.draw(skin.menuBackground, 0f, 0f, SCREEN_W, SCREEN_H);
            batch.end();
        }
        if (activeOverlay != Overlay.NONE) {
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            shapeRenderer.setColor(UiSkin.NAVY0.r, UiSkin.NAVY0.g, UiSkin.NAVY0.b, 0.78f);
            shapeRenderer.rect(0f, 0f, SCREEN_W, SCREEN_H);
            shapeRenderer.end();
            Gdx.gl.glDisable(GL20.GL_BLEND);
        }

        batch.begin();
        NavButton hovered = null;
        for (NavButton btn : buttons) {
            if (btn.bounds.contains(hoverWorldX, hoverWorldY)) hovered = btn;
        }
        if (activeOverlay != Overlay.NONE) {
            renderModal(batch, skin, time);
        } else if (currentScreen == Screen.MAIN_MENU) {
            renderMainMenu(batch, skin, time);
        } else if (currentScreen == Screen.LOBBY) {
            renderLobby(batch, skin, hoverWorldX, hoverWorldY);
        }
        for (NavButton btn : buttons) {
            if (btn.id.startsWith("EQ_")) continue; // lobby cards are drawn by renderLobby
            renderButton(batch, skin, btn, btn == hovered);
        }
        if (hovered != null && hovered.subtitle != null && !hovered.id.startsWith("EQ_")) {
            renderCaption(batch, skin, hovered.subtitle);
        }
        batch.end();
    }

    /** Hover hint in a small framed box: inside the modal, or under the menu buttons. */
    private void renderCaption(SpriteBatch batch, UiSkin skin, String text) {
        float width = Math.min(320f, skin.textWidth(skin.body, text) + 28f);
        float y = activeOverlay != Overlay.NONE ? MODAL.y + 12f
            : currentScreen == Screen.LOBBY ? 98f : 88f;
        float x = SCREEN_W / 2f - width / 2f;
        if (activeOverlay == Overlay.NONE) skin.button.draw(batch, x, y, width, 24f);
        skin.body.setColor(UiSkin.MUTED);
        skin.drawFit(batch, skin.body, text, x + 14f, y + 16f, width - 28f, com.badlogic.gdx.utils.Align.center);
    }

    private void renderMainMenu(SpriteBatch batch, UiSkin skin, float time) {
        float bob = Math.round((float) Math.sin(time * 2f) * 3f);
        Texture logo = skin.titleLogo;
        batch.draw(logo, Math.round(SCREEN_W / 2f - logo.getWidth() / 2f), 330f + bob);
        skin.pixel.setColor(UiSkin.LAVENDER);
        skin.drawCentered(batch, skin.pixel, "A TACTICAL CHESS ROGUELIKE", SCREEN_W / 2f, 318f);

        // Hero piece on the left, the enemy King waiting on the right.
        float heroBob = Math.round((float) Math.sin(time * 3f) * 2f);
        batch.draw(skin.playerKnight, 92f, 138f + heroBob, 80f, 100f);
        batch.draw(skin.piece(PieceType.KING), 468f, 138f, 80f, 100f);
        skin.pixelSmall.setColor(UiSkin.LAVENDER);
        skin.drawCentered(batch, skin.pixelSmall, "5 MAP RUN  ·  v0.1", SCREEN_W / 2f, 22f);
    }

    private void renderLobby(SpriteBatch batch, UiSkin skin, float hoverX, float hoverY) {
        skin.panel.draw(batch, LOBBY_PANEL.x, LOBBY_PANEL.y, LOBBY_PANEL.width, LOBBY_PANEL.height);
        skin.pixelLarge.setColor(UiSkin.GOLD);
        skin.drawCentered(batch, skin.pixelLarge, "LOADOUT", SCREEN_W / 2f, 432f);
        skin.body.setColor(UiSkin.MUTED);
        skin.drawCentered(batch, skin.body, "Pick up to 2 items for the run. Vitality adds +2 starting HP.", SCREEN_W / 2f, 394f);

        // Equipped slots; empty slots make the 0–2 item capacity explicit.
        float slotY = 340f;
        for (int i = 0; i < Inventory.MAX_LOADOUT_SIZE; i++) {
            EquipmentType type = equipmentAt(i);
            float x = 176f + i * 152f;
            (type == null ? skin.button : skin.buttonSelected).draw(batch, x, slotY, 136f, 34f);
            if (type != null) skin.drawIcon(batch, skin.icon(type), x + 18f, slotY + 17f, 1f);
            skin.pixelSmall.setColor(type == null ? UiSkin.MUTED : UiSkin.GOLD);
            skin.pixelSmall.draw(batch, "SLOT " + (i + 1), x + 36f, slotY + 30f);
            skin.body.setColor(type == null ? UiSkin.MUTED : UiSkin.CREAM);
            skin.drawFit(batch, skin.body, type == null ? "EMPTY" : shortLabel(type),
                x + 36f, slotY + 15f, 94f, com.badlogic.gdx.utils.Align.left);
        }

        skin.pixelSmall.setColor(UiSkin.LAVENDER);
        skin.drawCentered(batch, skin.pixelSmall, "DIFFICULTY", SCREEN_W / 2f, 316f);
        for (NavButton btn : buttons) {
            if (btn.id.startsWith("DIFFICULTY_")) {
                renderButton(batch, skin, btn, btn.bounds.contains(hoverX, hoverY));
                continue;
            }
            if (!btn.id.startsWith("EQ_")) continue;
            EquipmentType type = EquipmentType.valueOf(btn.id.substring(3));
            Rectangle card = btn.bounds;
            boolean hovered = card.contains(hoverX, hoverY);
            NinePatch frame = btn.selected ? skin.buttonSelected : hovered ? skin.buttonHover : skin.button;
            frame.draw(batch, card.x, card.y, card.width, card.height);
            skin.drawIcon(batch, skin.icon(type), card.x + card.width / 2f, card.y + card.height - 42f, 2f);
            skin.pixel.setColor(btn.selected ? UiSkin.GOLD : UiSkin.CREAM);
            skin.drawCentered(batch, skin.pixel, btn.title.toUpperCase(), card.x + card.width / 2f, card.y + card.height - 76f);
            skin.body.setColor(UiSkin.MUTED);
            skin.drawWrapped(batch, skin.body, btn.subtitle, card.x + 12f, card.y + card.height - 92f, card.width - 24f);
            skin.pixelSmall.setColor(btn.selected ? UiSkin.GOLD : UiSkin.LAVENDER);
            skin.drawCentered(batch, skin.pixelSmall, btn.selected ? "CLICK TO REMOVE" : "EQUIP",
                card.x + card.width / 2f, card.y + 18f);
        }
    }

    private void renderModal(SpriteBatch batch, UiSkin skin, float time) {
        Rectangle panel = activeOverlay == Overlay.TUTORIAL
            ? new Rectangle(32f, 28f, 576f, 424f) : MODAL;
        skin.panel.draw(batch, panel.x, panel.y, panel.width, panel.height);
        float cx = panel.x + panel.width / 2f;
        float top = panel.y + panel.height;
        switch (activeOverlay) {
            case SETTINGS -> {
                skin.drawIcon(batch, skin.icon("gear"), cx, top - 28f, 1f);
                skin.pixelLarge.setColor(UiSkin.GOLD);
                skin.drawCentered(batch, skin.pixelLarge, "SETTINGS", cx, top - 54f);
            }
            case PAUSE_RESTART -> {
                skin.drawIcon(batch, skin.icon("wait"), cx, top - 28f, 1f);
                skin.pixelLarge.setColor(UiSkin.GOLD);
                skin.drawCentered(batch, skin.pixelLarge, "PAUSED", cx, top - 54f);
            }
            case TUTORIAL -> renderPieceGuide(batch, skin, cx, top);
            case BATTLE_OVER -> {
                boolean victory = terminalResult == BattleResult.VICTORY;
                float bob = Math.round((float) Math.sin(time * 3f) * 2f);
                skin.drawIcon(batch, skin.icon(victory ? "crown" : "skull"), cx, top - 30f + bob, 1.5f);
                skin.pixelLarge.setColor(victory ? UiSkin.GOLD : UiSkin.RED);
                skin.drawCentered(batch, skin.pixelLarge, victory ? "VICTORY" : "DEFEAT", cx, top - 56f);
                skin.body.setColor(UiSkin.CREAM);
                skin.drawCentered(batch, skin.body, victory ? "The enemy forces have been defeated." : "Your Knight has fallen.",
                    cx, top - 92f);
            }
            default -> { }
        }
    }

    private void renderPieceGuide(SpriteBatch batch, UiSkin skin, float cx, float top) {
        skin.pixelLarge.setColor(UiSkin.GOLD);
        skin.drawCentered(batch, skin.pixelLarge, "BATTLE FIELD GUIDE", cx, top - 26f);
        skin.body.setColor(UiSkin.MUTED);
        skin.drawCentered(batch, skin.body, "Rules for the pieces currently present in this battle", cx, top - 47f);

        List<PieceType> types = guidePieces.stream().map(PresentationPiece::type).distinct().sorted().toList();
        if (types.isEmpty()) {
            skin.body.setColor(UiSkin.CREAM);
            skin.drawCentered(batch, skin.body, "No pieces are currently on the board.", cx, top - 120f);
        }
        float cardWidth = 264f, cardHeight = 96f;
        float startX = 48f, startY = top - 166f;
        for (int i = 0; i < types.size(); i++) {
            PieceType type = types.get(i);
            int column = i % 2, row = i / 2;
            float x = startX + column * 280f, y = startY - row * 104f;
            skin.button.draw(batch, x, y, cardWidth, cardHeight);
            batch.draw(skin.piece(type), x + 8f, y + 54f, 32f, 40f);
            skin.pixel.setColor(type == PieceType.KNIGHT ? UiSkin.LAVENDER : UiSkin.GOLD);
            skin.pixel.draw(batch, type.name(), x + 48f, y + 84f);
            float lineY = y + 63f;
            skin.body.setColor(UiSkin.CREAM);
            for (String line : pieceTooltip.guideLines(type)) {
                skin.drawFit(batch, skin.body, line, x + 48f, lineY, cardWidth - 56f, Align.left);
                lineY -= 17f;
            }
        }
        skin.pixelSmall.setColor(UiSkin.MUTED);
        skin.drawCentered(batch, skin.pixelSmall, "MOVE / ATTACK RULES  •  HOVER AN ENEMY TO PREVIEW ITS THREAT", cx, 66f);
    }

    private void renderButton(SpriteBatch batch, UiSkin skin, NavButton btn, boolean hovered) {
        NinePatch frame = btn.selected ? skin.buttonSelected : hovered ? skin.buttonHover : skin.button;
        float nudge = hovered ? 2f : 0f;
        frame.draw(batch, btn.bounds.x, btn.bounds.y, btn.bounds.width, btn.bounds.height);
        float cy = btn.bounds.y + btn.bounds.height / 2f;
        if (btn.icon != null) skin.drawIcon(batch, skin.icon(btn.icon), btn.bounds.x + 22f + nudge, cy, 1f);
        skin.pixel.setColor(btn.selected || hovered ? UiSkin.GOLD : UiSkin.CREAM);
        skin.pixel.draw(batch, btn.title, btn.bounds.x + 42f + nudge, cy + 7f);
    }

    private void rebuildButtons() {
        buttons.clear();
        if (activeOverlay == Overlay.SETTINGS) {
            buttons.add(new NavButton("SPEED_CYCLE", "OPERATIONS SPEED: " + operationsSpeedLabel(operationsSpeed),
                "Enemy turns: Normal, Fast or Instant", "speed",
                new Rectangle(166f, 254f, 308f, 40f), false));
            buttons.add(new NavButton("COORDS_TOGGLE", "COORDINATES: " + (showBoardCoords ? "ON" : "OFF"),
                "Show a-h / 1-8 on the board", "grid", new Rectangle(180f, 204f, 280f, 40f), showBoardCoords));
            buttons.add(new NavButton("MUSIC_TOGGLE", "MUSIC: " + (musicEnabled ? "ON" : "OFF"),
                "Background music", "play", new Rectangle(166f, 154f, 150f, 40f), musicEnabled));
            buttons.add(new NavButton("SFX_TOGGLE", "SFX: " + (soundEffectsEnabled ? "ON" : "OFF"),
                "Sound effects for actions and buttons", "sword", new Rectangle(324f, 154f, 150f, 40f),
                soundEffectsEnabled));
            buttons.add(new NavButton("OVERLAY_CLOSE", "DONE", "Back", "back",
                new Rectangle(240f, 110f, 160f, 36f), false));
            return;
        }

        if (activeOverlay == Overlay.TUTORIAL) {
            buttons.add(new NavButton("OVERLAY_CLOSE", "CLOSE", "Back", "back",
                new Rectangle(250f, 34f, 140f, 28f), false));
            return;
        }

        if (activeOverlay == Overlay.PAUSE_RESTART) {
            buttons.add(new NavButton("PAUSE_RESUME", "RESUME", "Back to the battle", "play",
                new Rectangle(190f, 262f, 260f, 38f), false));
            buttons.add(new NavButton("BATTLE_RESTART", "RESTART", "Same loadout, fresh board", "restart",
                new Rectangle(190f, 216f, 260f, 38f), false));
            buttons.add(new NavButton("GOTO_LOBBY", "CHANGE LOADOUT", "Pick different items", "shield",
                new Rectangle(190f, 170f, 260f, 38f), false));
            buttons.add(new NavButton("GOTO_MAIN_MENU", "MAIN MENU", "Leave this battle", "exit",
                new Rectangle(190f, 124f, 260f, 38f), false));
            return;
        }

        if (activeOverlay == Overlay.BATTLE_OVER) {
            buttons.add(new NavButton("RUN_RESTART", "PLAY AGAIN", "Restart the run from Map 01", "restart",
                new Rectangle(190f, 214f, 260f, 38f), true));
            buttons.add(new NavButton("GOTO_LOBBY", "CHANGE LOADOUT", "Pick different items", "shield",
                new Rectangle(190f, 168f, 260f, 38f), false));
            buttons.add(new NavButton("GOTO_MAIN_MENU", "MAIN MENU", "Back to the title screen", "exit",
                new Rectangle(190f, 122f, 260f, 38f), false));
            return;
        }

        if (currentScreen == Screen.MAIN_MENU) {
            buttons.add(new NavButton("MENU_PLAY", "PLAY", "Choose your loadout", "sword",
                new Rectangle(230f, 222f, 180f, 40f), true));
            buttons.add(new NavButton("MENU_SETTINGS", "SETTINGS", "Speed, board display and sound", "gear",
                new Rectangle(230f, 174f, 180f, 40f), false));
            buttons.add(new NavButton("MENU_EXIT", "EXIT", "Quit the game", "exit",
                new Rectangle(230f, 126f, 180f, 40f), false));
        } else if (currentScreen == Screen.LOBBY) {
            buttons.add(new NavButton("EQ_CANNON_MOVEMENT", "Cannon Move",
                "Leap straight over one blocker. Captures an enemy with 2 HP or less.", null,
                new Rectangle(32f, 112f, 138f, 174f), isEquipped(EquipmentType.CANNON_MOVEMENT)));
            buttons.add(new NavButton("EQ_CANNON_ATTACK", "Cannon Attack",
                "Shoot over one blocker for 1 damage. The Knight stays put.", null,
                new Rectangle(178f, 112f, 138f, 174f), isEquipped(EquipmentType.CANNON_ATTACK)));
            buttons.add(new NavButton("EQ_DIAGONAL_SKEWER", "Skewer",
                "Pierce two diagonal squares: 1 damage to each enemy hit.", null,
                new Rectangle(324f, 112f, 138f, 174f), isEquipped(EquipmentType.DIAGONAL_SKEWER)));
            buttons.add(new NavButton("EQ_HP_BOOST", "Vitality +2",
                "Start every map with 2 additional Knight HP.", null,
                new Rectangle(470f, 112f, 138f, 174f), isEquipped(EquipmentType.HP_BOOST)));
            buttons.add(new NavButton("DIFFICULTY_EASY", "EASY", "Knight 5 HP · enemy cycles unchanged", null,
                new Rectangle(164f, 294f, 96f, 30f), difficulty == Difficulty.EASY));
            buttons.add(new NavButton("DIFFICULTY_NORMAL", "NORMAL", "Knight 4 HP · enemies act 1 cycle sooner", null,
                new Rectangle(272f, 294f, 96f, 30f), difficulty == Difficulty.NORMAL));
            buttons.add(new NavButton("DIFFICULTY_HARD", "HARD", "Knight 2 HP · enemies act 1 cycle sooner", null,
                new Rectangle(380f, 294f, 96f, 30f), difficulty == Difficulty.HARD));
            buttons.add(new NavButton("LOBBY_BACK", "BACK", "Back to the title screen", "back",
                new Rectangle(56f, 50f, 150f, 40f), false));
            buttons.add(new NavButton("LOBBY_START", "START", "Start the five-map run", "play",
                new Rectangle(434f, 50f, 150f, 40f), true));
        } else if (currentScreen == Screen.BATTLE) {
            // Hit areas only: BoardRenderer draws these in the battle top bar.
            buttons.add(new NavButton("HUD_SPEED", "OPERATIONS SPEED", "Change how fast enemy turns play out",
                "speed", HUD_SPEED_BUTTON, false));
            buttons.add(new NavButton("HUD_HELP", "?", "How to play", null, HUD_HELP_BUTTON, false));
        }
    }

    private boolean isEquipped(EquipmentType type) {
        return loadout.contains(type);
    }

    private static String shortLabel(EquipmentType type) {
        return switch (type) {
            case CANNON_MOVEMENT -> "Cannon Move";
            case CANNON_ATTACK -> "Cannon Attack";
            case DIAGONAL_SKEWER -> "Skewer";
            case HP_BOOST -> "Vitality +2 HP";
        };
    }
}
