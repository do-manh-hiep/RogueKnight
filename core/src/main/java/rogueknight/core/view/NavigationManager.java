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
    /** Lobby hover hints sit between BACK and START, below the equipment cards (issue #28). */
    private static final Rectangle LOBBY_CAPTION = new Rectangle(214f, 50f, 212f, 40f);
    private static final Rectangle GUIDE_PANEL = new Rectangle(32f, 28f, 576f, 424f);
    /** Scrollable list area of the battle guide (clipped). */
    private static final Rectangle GUIDE_LIST = new Rectangle(44f, 74f, 552f, 306f);
    private static final float GUIDE_LINE = 16f;
    private static final float GUIDE_PARAGRAPH_GAP = 5f;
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
    private float guideScroll;
    private float guideMaxScroll;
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
            guideScroll = 0f;
        }
        activeOverlay = Overlay.TUTORIAL;
    }

    /** Scrolls the battle guide list; positive = further down. Ignored when the guide is closed. */
    public void scrollGuide(float amount) {
        if (activeOverlay != Overlay.TUTORIAL || !Float.isFinite(amount)) return;
        guideScroll = Math.max(0f, Math.min(guideMaxScroll, guideScroll + amount));
    }

    public float guideScroll() {
        return guideScroll;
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
                actions.startBattle(equipmentAt(0), equipmentAt(1), difficulty);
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
        if (activeOverlay == Overlay.NONE && currentScreen == Screen.LOBBY) {
            Rectangle box = LOBBY_CAPTION;
            skin.button.draw(batch, box.x, box.y, box.width, box.height);
            skin.body.setColor(UiSkin.MUTED);
            int lines = skin.wrapLines(skin.body, text, box.width - 20f).size() > 1 ? 2 : 1;
            float top = box.y + box.height / 2f + (lines == 2 ? 13f : 5f);
            skin.drawWrappedClamped(batch, skin.body, text, box.x + 10f, top, box.width - 20f, 15f, 2, Align.center);
            return;
        }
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
            if (!btn.id.startsWith("EQ_")) continue;
            EquipmentType type = EquipmentType.valueOf(btn.id.substring(3));
            Rectangle card = btn.bounds;
            boolean hovered = card.contains(hoverX, hoverY);
            NinePatch frame = btn.selected ? skin.buttonSelected : hovered ? skin.buttonHover : skin.button;
            frame.draw(batch, card.x, card.y, card.width, card.height);
            skin.drawIcon(batch, skin.icon(type), card.x + card.width / 2f, card.y + card.height - 30f, 1.5f);
            skin.pixel.setColor(btn.selected ? UiSkin.GOLD : UiSkin.CREAM);
            skin.drawCentered(batch, skin.pixel, btn.title.toUpperCase(), card.x + card.width / 2f, card.y + card.height - 54f);
            // Description fills the space between the title and the footer label, never more (issue #28).
            float descTop = card.y + card.height - 76f;
            int maxLines = (int) ((descTop - (card.y + 34f)) / 16f) + 1;
            skin.body.setColor(UiSkin.MUTED);
            skin.drawWrappedClamped(batch, skin.body, btn.subtitle, card.x + 10f, descTop, card.width - 20f, 16f,
                maxLines, Align.center);
            skin.pixelSmall.setColor(btn.selected ? UiSkin.GOLD : UiSkin.LAVENDER);
            skin.drawCentered(batch, skin.pixelSmall, btn.selected ? "CLICK TO REMOVE" : "EQUIP",
                card.x + card.width / 2f, card.y + 18f);
        }
    }

    private void renderModal(SpriteBatch batch, UiSkin skin, float time) {
        Rectangle panel = activeOverlay == Overlay.TUTORIAL ? GUIDE_PANEL : MODAL;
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

    /** One block of the battle guide: a section header (title only) or a card with an icon and full text. */
    private record GuideEntry(boolean header, String title, PieceType piece, String icon, List<String> lines) {
        static GuideEntry header(String title) {
            return new GuideEntry(true, title, null, null, List.of());
        }
    }

    /** Guide content: turn flow, Move + Attack rules, equipped items, then the pieces in this battle. */
    private List<GuideEntry> guideEntries() {
        List<GuideEntry> entries = new ArrayList<>();
        entries.add(GuideEntry.header("TURN FLOW"));
        entries.add(new GuideEntry(false, "ONE ACTION PER TURN", null, "hourglass_small", List.of(
            "Each turn the Knight takes one action: Move, Wait or an item.",
            "After it, every enemy whose counter runs out activates, in the order of the list on the right.",
            "The number beside each enemy counts the turns until it acts. A red ! marks enemies about to act.")));
        entries.add(new GuideEntry(false, "PREVIEW A THREAT", null, "warn", List.of(
            "Hover an enemy on the board or in the list: lavender squares are where it can move, gold squares are "
                + "what it attacks.")));

        entries.add(GuideEntry.header("MOVE + ATTACK"));
        entries.add(new GuideEntry(false, "KNIGHT (YOU)", PieceType.KNIGHT, null, List.of(
            "Move: 1 step in any of the 8 directions, or an L-jump, onto an empty square.",
            "Sword: click an adjacent enemy. It takes " + pieceTooltip.attackDamage(PieceType.KNIGHT)
                + " damage and the Knight stays in place.",
            "Capture: click an enemy on an L-square with " + rogueknight.battle.KnightRules.CAPTURE_MAX_TARGET_HP
                + " HP or less. It is removed and the Knight lands on its square.",
            "Wait: skip your action; enemies still count down.")));
        entries.add(new GuideEntry(false, "ENEMY MOVE + ATTACK", null, "sword", List.of(
            "When an enemy activates with the Knight in its attack range, it attacks for "
                + rogueknight.battle.EnemyRules.ENEMY_DAMAGE + " damage.",
            "Otherwise it moves. A Rook, Bishop, Queen or King that ends its move with the Knight in range attacks "
                + "in the same activation (Move + Attack).",
            "A Pawn either attacks or steps. It never attacks after moving.",
            "Enemies prefer squares that allow a Move + Attack, then squares where the Knight cannot Capture them.")));

        List<EquipmentType> items = loadout.stream().toList();
        if (!items.isEmpty()) {
            entries.add(GuideEntry.header("YOUR ITEMS"));
            for (EquipmentType item : items) {
                entries.add(new GuideEntry(false, shortLabel(item).toUpperCase(java.util.Locale.ROOT), null,
                    itemIconName(item), List.of(itemRule(item))));
            }
        }

        List<PieceType> enemies = guidePieces.stream().map(PresentationPiece::type)
            .filter(type -> type != PieceType.KNIGHT).distinct().sorted().toList();
        entries.add(GuideEntry.header("ENEMIES IN THIS BATTLE"));
        if (enemies.isEmpty()) {
            entries.add(new GuideEntry(false, "NO ENEMIES", null, "crown", List.of("No enemy is on the board.")));
        }
        for (PieceType type : enemies) {
            entries.add(new GuideEntry(false, type.name(), type, null, pieceTooltip.guideLines(type)));
        }
        return entries;
    }

    private static String itemIconName(EquipmentType item) {
        return switch (item) {
            case CANNON_MOVEMENT -> "cannon_move";
            case CANNON_ATTACK -> "cannon_attack";
            case DIAGONAL_SKEWER -> "skewer";
            case HP_BOOST -> "heart";
        };
    }

    private static String itemRule(EquipmentType item) {
        return switch (item) {
            case CANNON_MOVEMENT -> "Leap along a row or column over exactly one blocker. Landing on an enemy with 2 HP "
                + "or less captures it. One charge.";
            case CANNON_ATTACK -> "Shoot along a row or column over exactly one blocker: 1 damage to the enemy behind it. "
                + "The Knight does not move. One charge.";
            case DIAGONAL_SKEWER -> "Pierce the two squares along one diagonal: 1 damage to each enemy hit. One charge.";
            case HP_BOOST -> "Passive: the Knight starts every map with 2 extra HP.";
        };
    }

    private void renderPieceGuide(SpriteBatch batch, UiSkin skin, float cx, float top) {
        skin.pixelLarge.setColor(UiSkin.GOLD);
        skin.drawCentered(batch, skin.pixelLarge, "BATTLE FIELD GUIDE", cx, top - 16f);
        skin.body.setColor(UiSkin.MUTED);
        skin.drawCentered(batch, skin.body, "Rules for this battle", cx, top - 52f);

        // Lay out the whole list once, then draw only what is inside the clipped list area.
        Rectangle list = GUIDE_LIST;
        float cardWidth = list.width - 14f;
        float textX = 48f;
        float textWidth = cardWidth - textX - 10f;
        List<GuideEntry> entries = guideEntries();
        List<List<String>> wrapped = new ArrayList<>();
        List<Float> heights = new ArrayList<>();
        float contentHeight = 0f;
        for (GuideEntry entry : entries) {
            // null marks a paragraph break: a small gap keeps each rule readable on its own.
            List<String> lines = new ArrayList<>();
            float textHeight = 0f;
            for (String paragraph : entry.lines()) {
                if (!lines.isEmpty()) {
                    lines.add(null);
                    textHeight += GUIDE_PARAGRAPH_GAP;
                }
                List<String> paragraphLines = skin.wrapLines(skin.body, paragraph, textWidth);
                lines.addAll(paragraphLines);
                textHeight += paragraphLines.size() * GUIDE_LINE;
            }
            wrapped.add(lines);
            float height = entry.header() ? 24f : Math.max(52f, 30f + textHeight + 8f);
            heights.add(height);
            contentHeight += height + 6f;
        }
        guideMaxScroll = Math.max(0f, contentHeight - list.height);
        guideScroll = Math.max(0f, Math.min(guideMaxScroll, guideScroll));

        batch.flush();
        int s = UiSkin.TEXT_SUPERSAMPLE; // the UI renders into a 2x framebuffer: world units x2 = pixels
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glScissor(Math.round(list.x * s), Math.round(list.y * s), Math.round(list.width * s),
            Math.round(list.height * s));
        float cursor = list.y + list.height + guideScroll;
        for (int i = 0; i < entries.size(); i++) {
            GuideEntry entry = entries.get(i);
            float height = heights.get(i);
            float y = cursor - height;
            cursor = y - 6f;
            if (y > list.y + list.height || y + height < list.y) continue; // outside the visible window
            float x = list.x;
            if (entry.header()) {
                skin.pixel.setColor(UiSkin.LAVENDER);
                skin.pixel.draw(batch, entry.title(), x + 2f, y + height - 2f);
                batch.setColor(UiSkin.LAVENDER.r, UiSkin.LAVENDER.g, UiSkin.LAVENDER.b, 0.45f);
                batch.draw(skin.white(), x + 2f, y + 2f, cardWidth - 4f, 2f);
                batch.setColor(1f, 1f, 1f, 1f);
                continue;
            }
            skin.button.draw(batch, x, y, cardWidth, height);
            if (entry.piece() != null) {
                batch.draw(skin.piece(entry.piece()), x + 8f, y + height - 46f, 32f, 40f);
            } else if (entry.icon() != null) {
                skin.drawIcon(batch, skin.icon(entry.icon()), x + 24f, y + height - 24f, 1f);
            }
            skin.pixel.setColor(entry.piece() == PieceType.KNIGHT ? UiSkin.LAVENDER : UiSkin.GOLD);
            skin.drawFit(batch, skin.pixel, entry.title(), x + textX, y + height - 6f, textWidth, Align.left);
            skin.body.setColor(UiSkin.CREAM);
            float lineY = y + height - 30f;
            for (String line : wrapped.get(i)) {
                if (line == null) {
                    lineY -= GUIDE_PARAGRAPH_GAP;
                    continue;
                }
                skin.body.draw(batch, line, x + textX, lineY);
                lineY -= GUIDE_LINE;
            }
        }
        batch.flush();
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);

        // Scroll bar and hint, only when the list is longer than its window.
        if (guideMaxScroll > 0f) {
            float trackX = list.x + list.width - 6f;
            batch.setColor(UiSkin.NAVY2.r, UiSkin.NAVY2.g, UiSkin.NAVY2.b, 1f);
            batch.draw(skin.white(), trackX, list.y, 4f, list.height);
            float thumbHeight = Math.max(24f, list.height * list.height / contentHeight);
            float thumbY = list.y + (list.height - thumbHeight) * (1f - guideScroll / guideMaxScroll);
            batch.setColor(UiSkin.GOLD.r, UiSkin.GOLD.g, UiSkin.GOLD.b, 1f);
            batch.draw(skin.white(), trackX, thumbY, 4f, thumbHeight);
            batch.setColor(1f, 1f, 1f, 1f);
            skin.pixelSmall.setColor(UiSkin.MUTED);
            skin.drawFit(batch, skin.pixelSmall, "WHEEL / UP-DOWN: SCROLL", 404f, 56f, 188f, Align.right);
        }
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
            buttons.add(new NavButton("OVERLAY_CLOSE", "CLOSE", null, "back",
                new Rectangle(250f, 36f, 140f, 30f), false));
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
                "Leap over one blocker. Captures a foe with 2 HP or less.", null,
                new Rectangle(32f, 112f, 138f, 174f), isEquipped(EquipmentType.CANNON_MOVEMENT)));
            buttons.add(new NavButton("EQ_CANNON_ATTACK", "Cannon Attack",
                "Shoot over one blocker for 1 damage. No move.", null,
                new Rectangle(178f, 112f, 138f, 174f), isEquipped(EquipmentType.CANNON_ATTACK)));
            buttons.add(new NavButton("EQ_DIAGONAL_SKEWER", "Skewer",
                "Hit 2 diagonal squares: 1 damage to each enemy.", null,
                new Rectangle(324f, 112f, 138f, 174f), isEquipped(EquipmentType.DIAGONAL_SKEWER)));
            buttons.add(new NavButton("EQ_HP_BOOST", "Vitality +2",
                "Start every map with +2 Knight HP.", null,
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
