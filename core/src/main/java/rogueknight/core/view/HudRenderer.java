package rogueknight.core.view;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import rogueknight.board.Position;
import rogueknight.core.input.ActionMode;
import rogueknight.core.input.BoardInputHandler;

/** Renders the tactical battle HUD panels, health bar, clickable action cards, and enemy intel. */
public final class HudRenderer {
    private static final float SCREEN_W = 640f;
    private static final float SCREEN_H = 480f;
    private static final int KNIGHT_MAX_HP = 3;

    // Layout regions around the central 384x384 board (x: 128..512, y: 48..432)
    private static final Rectangle TOP_BAR = new Rectangle(6f, 438f, SCREEN_W - 12f, 36f);
    private static final Rectangle BOTTOM_BAR = new Rectangle(6f, 4f, SCREEN_W - 12f, 36f);
    private static final Rectangle LEFT_PANEL = new Rectangle(6f, 46f, 114f, 386f);
    private static final Rectangle RIGHT_PANEL = new Rectangle(520f, 46f, 114f, 386f);
    private static final Rectangle TOP_SETTINGS_BTN = new Rectangle(552f, 443f, 38f, 26f);
    private static final Rectangle TOP_MENU_BTN = new Rectangle(594f, 443f, 38f, 26f);

    private final Color panelBg = new Color(0.10f, 0.12f, 0.17f, 0.92f);
    private final Color panelBorder = new Color(0.32f, 0.38f, 0.50f, 1f);
    private final Color cardBg = new Color(0.16f, 0.19f, 0.26f, 1f);
    private final Color cardActiveBg = new Color(0.22f, 0.34f, 0.52f, 1f);
    private final Color cardActiveBorder = new Color(0.98f, 0.82f, 0.25f, 1f);
    private final Color hpBgColor = new Color(0.25f, 0.10f, 0.12f, 1f);
    private final Color hpFillHigh = new Color(0.20f, 0.80f, 0.40f, 1f);
    private final Color hpFillLow = new Color(0.90f, 0.25f, 0.25f, 1f);
    private final Color accentGold = new Color(0.98f, 0.82f, 0.25f, 1f);
    private final Color accentCyan = new Color(0.35f, 0.88f, 0.96f, 1f);
    private final Color mutedText = new Color(0.72f, 0.76f, 0.84f, 1f);

    private final List<ActionButtonSlot> actionButtons = new ArrayList<>();

    private record ActionButtonSlot(int index, ActionMode mode, Rectangle bounds) { }

    /** Handles HUD clicks. Returns "HUD_SETTINGS", "HUD_MENU", "HUD_ACTION", or null if not consumed. */
    public String handleClickAction(float worldX, float worldY, BoardInputHandler inputHandler) {
        if (TOP_SETTINGS_BTN.contains(worldX, worldY)) {
            return "HUD_SETTINGS";
        }
        if (TOP_MENU_BTN.contains(worldX, worldY)) {
            return "HUD_MENU";
        }
        if (inputHandler != null) {
            for (ActionButtonSlot slot : actionButtons) {
                if (slot.bounds.contains(worldX, worldY)) {
                    inputHandler.selectAction(slot.index);
                    return "HUD_ACTION";
                }
            }
        }
        return null;
    }

    public boolean handleClick(float worldX, float worldY, BoardInputHandler inputHandler) {
        return handleClickAction(worldX, worldY, inputHandler) != null;
    }

    public void render(
        OrthographicCamera camera,
        ShapeRenderer shapeRenderer,
        SpriteBatch batch,
        BitmapFont font,
        BoardInputHandler inputHandler,
        BattlePlayback playback,
        float hoverWorldX,
        float hoverWorldY
    ) {
        BattlePresentationModel presentation = playback.model();
        BattleViewSnapshot snapshot = inputHandler.getCurrentSnapshot();
        BattleViewSnapshot.PresentationPiece knight = presentation.piece("knight").orElse(null);
        int knightHp = knight != null ? Math.max(0, knight.hp()) : 0;
        Position knightPos = knight != null ? knight.position() : snapshot.knightPosition();

        rebuildActionButtons(inputHandler.getAvailableModes());

        // 1. Draw HUD panel backgrounds and bars
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapeRenderer.setProjectionMatrix(camera.combined);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        drawPanelFill(shapeRenderer, TOP_BAR);
        drawPanelFill(shapeRenderer, BOTTOM_BAR);
        drawPanelFill(shapeRenderer, LEFT_PANEL);
        drawPanelFill(shapeRenderer, RIGHT_PANEL);

        // Top Bar action buttons
        shapeRenderer.setColor(cardBg);
        shapeRenderer.rect(TOP_SETTINGS_BTN.x, TOP_SETTINGS_BTN.y, TOP_SETTINGS_BTN.width, TOP_SETTINGS_BTN.height);
        shapeRenderer.rect(TOP_MENU_BTN.x, TOP_MENU_BTN.y, TOP_MENU_BTN.width, TOP_MENU_BTN.height);

        // Knight HP bar inside Top Bar
        float hpBarX = 210f;
        float hpBarY = TOP_BAR.y + 11f;
        float hpBarW = 110f;
        float hpBarH = 14f;
        shapeRenderer.setColor(hpBgColor);
        shapeRenderer.rect(hpBarX, hpBarY, hpBarW, hpBarH);
        float hpRatio = Math.min(1f, (float) knightHp / KNIGHT_MAX_HP);
        shapeRenderer.setColor(knightHp <= 1 ? hpFillLow : hpFillHigh);
        shapeRenderer.rect(hpBarX, hpBarY, hpBarW * hpRatio, hpBarH);

        // Action cards inside Left Panel
        ActionMode currentMode = inputHandler.getMode();
        for (ActionButtonSlot slot : actionButtons) {
            boolean active = slot.mode == currentMode;
            shapeRenderer.setColor(active ? cardActiveBg : cardBg);
            shapeRenderer.rect(slot.bounds.x, slot.bounds.y, slot.bounds.width, slot.bounds.height);
        }

        // Enemy HP mini-bars inside Right Panel
        List<BattleViewSnapshot.PresentationPiece> enemies = collectEnemies(presentation);
        float enemyStartTop = RIGHT_PANEL.y + RIGHT_PANEL.height - 28f;
        for (int i = 0; i < Math.min(enemies.size(), 5); i++) {
            BattleViewSnapshot.PresentationPiece enemy = enemies.get(i);
            float rowTop = enemyStartTop - i * 42f;
            float barY = rowTop - 32f;
            shapeRenderer.setColor(hpBgColor);
            shapeRenderer.rect(RIGHT_PANEL.x + 8f, barY, RIGHT_PANEL.width - 16f, 4f);
            float eRatio = Math.min(1f, Math.max(0f, enemy.hp() / 5f));
            shapeRenderer.setColor(hpFillLow);
            shapeRenderer.rect(RIGHT_PANEL.x + 8f, barY, (RIGHT_PANEL.width - 16f) * eRatio, 4f);
        }
        shapeRenderer.end();

        // 2. Draw crisp HUD borders
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        drawPanelBorder(shapeRenderer, TOP_BAR, panelBorder);
        drawPanelBorder(shapeRenderer, BOTTOM_BAR, panelBorder);
        drawPanelBorder(shapeRenderer, LEFT_PANEL, panelBorder);
        drawPanelBorder(shapeRenderer, RIGHT_PANEL, panelBorder);
        drawPanelBorder(shapeRenderer, new Rectangle(hpBarX, hpBarY, hpBarW, hpBarH), Color.WHITE);
        drawPanelBorder(shapeRenderer, TOP_SETTINGS_BTN, accentCyan);
        drawPanelBorder(shapeRenderer, TOP_MENU_BTN, accentGold);

        for (ActionButtonSlot slot : actionButtons) {
            boolean active = slot.mode == currentMode;
            drawPanelBorder(shapeRenderer, slot.bounds, active ? cardActiveBorder : panelBorder);
        }
        shapeRenderer.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        // 3. Draw HUD text labels
        batch.setProjectionMatrix(camera.combined);
        batch.begin();

        // Top Bar text
        font.setColor(accentGold);
        font.draw(batch, "ROGUEKNIGHT", TOP_BAR.x + 10f, TOP_BAR.y + 24f);

        font.setColor(Color.WHITE);
        font.draw(batch, "TURN " + presentation.globalTurn(), TOP_BAR.x + 128f, TOP_BAR.y + 24f);
        font.draw(batch, "HP " + knightHp + "/" + KNIGHT_MAX_HP + " (" + knightPos.toNotation() + ")", hpBarX + hpBarW + 8f, TOP_BAR.y + 24f);

        String outcomeLabel = presentation.result().map(Enum::name).orElse(playback.speedLabel());
        font.setColor(presentation.result().isPresent() ? accentGold : accentCyan);
        font.draw(batch, outcomeLabel, TOP_BAR.x + 425f, TOP_BAR.y + 24f);

        font.setColor(accentCyan);
        font.draw(batch, "SET", TOP_SETTINGS_BTN.x + 7f, TOP_SETTINGS_BTN.y + 18f);
        font.setColor(accentGold);
        font.draw(batch, "MENU", TOP_MENU_BTN.x + 3f, TOP_MENU_BTN.y + 18f);

        // Left Panel: Clickable Actions & Equipment
        font.setColor(accentGold);
        font.draw(batch, "ACTIONS", LEFT_PANEL.x + 10f, LEFT_PANEL.y + LEFT_PANEL.height - 10f);

        for (ActionButtonSlot slot : actionButtons) {
            boolean active = slot.mode == currentMode;
            font.setColor(active ? accentGold : Color.WHITE);
            font.draw(batch, "[" + slot.index + "] " + shortModeName(slot.mode), slot.bounds.x + 6f, slot.bounds.y + 34f);
            font.setColor(active ? accentCyan : mutedText);
            font.draw(batch, active ? "> SELECTED" : "Click / Key " + slot.index, slot.bounds.x + 6f, slot.bounds.y + 16f);
        }

        // Right Panel: Enemy Roster + Hover Tile Inspector
        font.setColor(accentGold);
        font.draw(batch, "ENEMIES (" + enemies.size() + ")", RIGHT_PANEL.x + 8f, RIGHT_PANEL.y + RIGHT_PANEL.height - 10f);

        for (int i = 0; i < Math.min(enemies.size(), 5); i++) {
            BattleViewSnapshot.PresentationPiece enemy = enemies.get(i);
            float rowTop = RIGHT_PANEL.y + RIGHT_PANEL.height - 28f - i * 42f;
            font.setColor(Color.WHITE);
            font.draw(batch, enemy.type().name() + " @" + enemy.position().toNotation(), RIGHT_PANEL.x + 8f, rowTop);
            font.setColor(mutedText);
            font.draw(batch, "HP: " + enemy.hp(), RIGHT_PANEL.x + 8f, rowTop - 13f);
        }

        // Tile Inspector at bottom of Right Panel
        float inspectTop = RIGHT_PANEL.y + 115f;
        font.setColor(accentCyan);
        font.draw(batch, "TILE INSPECT", RIGHT_PANEL.x + 8f, inspectTop);
        renderTileInspector(batch, font, inputHandler.getProjection(), presentation, snapshot, hoverWorldX, hoverWorldY, inspectTop - 18f);

        // Bottom Bar: Feedback & Controls
        String safeFeedback = toAscii(inputHandler.getFeedbackMessage());
        font.setColor(accentCyan);
        font.draw(batch, "STATUS: " + safeFeedback, BOTTOM_BAR.x + 10f, BOTTOM_BAR.y + 25f);
        font.setColor(mutedText);
        font.draw(batch, "Click Action Card or [0-9] | Click Board Tile | [ESC] Menu", BOTTOM_BAR.x + 10f, BOTTOM_BAR.y + 11f);

        batch.end();
    }

    private void renderTileInspector(
        SpriteBatch batch,
        BitmapFont font,
        BoardProjection projection,
        BattlePresentationModel presentation,
        BattleViewSnapshot snapshot,
        float hoverWorldX,
        float hoverWorldY,
        float startY
    ) {
        Optional<Position> hovered = projection.worldToBoard(hoverWorldX, hoverWorldY);
        if (hovered.isEmpty()) {
            font.setColor(mutedText);
            font.draw(batch, "Hover board", RIGHT_PANEL.x + 8f, startY);
            font.draw(batch, "for tile info", RIGHT_PANEL.x + 8f, startY - 15f);
            return;
        }
        Position pos = hovered.get();
        font.setColor(Color.WHITE);
        font.draw(batch, "Tile: " + pos.toNotation(), RIGHT_PANEL.x + 8f, startY);

        if (snapshot.rocks().contains(pos)) {
            font.setColor(mutedText);
            font.draw(batch, "ROCK (Obstacle)", RIGHT_PANEL.x + 8f, startY - 16f);
            return;
        }
        Optional<BattleViewSnapshot.PresentationPiece> occupant = presentation.piecesById().values().stream()
            .filter(p -> p.position().equals(pos))
            .findFirst();
        if (occupant.isPresent()) {
            BattleViewSnapshot.PresentationPiece piece = occupant.get();
            font.setColor(accentGold);
            font.draw(batch, piece.type().name(), RIGHT_PANEL.x + 8f, startY - 16f);
            font.setColor(Color.WHITE);
            font.draw(batch, "HP: " + piece.hp(), RIGHT_PANEL.x + 8f, startY - 32f);
        } else {
            font.setColor(mutedText);
            font.draw(batch, "Empty Square", RIGHT_PANEL.x + 8f, startY - 16f);
        }
    }

    private void rebuildActionButtons(List<ActionMode> modes) {
        actionButtons.clear();
        float btnW = LEFT_PANEL.width - 12f;
        float btnH = 44f;
        float startY = LEFT_PANEL.y + LEFT_PANEL.height - 72f;
        for (int i = 0; i < modes.size(); i++) {
            float y = startY - i * (btnH + 8f);
            actionButtons.add(new ActionButtonSlot(i, modes.get(i), new Rectangle(LEFT_PANEL.x + 6f, y, btnW, btnH)));
        }
    }

    private static List<BattleViewSnapshot.PresentationPiece> collectEnemies(BattlePresentationModel presentation) {
        List<BattleViewSnapshot.PresentationPiece> list = new ArrayList<>();
        for (BattleViewSnapshot.PresentationPiece piece : presentation.piecesById().values()) {
            if (!"knight".equals(piece.id()) && piece.hp() > 0) {
                list.add(piece);
            }
        }
        return list;
    }

    private static String shortModeName(ActionMode mode) {
        return switch (mode) {
            case WAIT -> "Wait";
            case MOVE -> "Move/Atk";
            case CANNON_MOVEMENT -> "CannonMv";
            case CANNON_ATTACK -> "CannonAtk";
            case DIAGONAL_SKEWER -> "Skewer";
        };
    }

    private static String toAscii(String input) {
        if (input == null) return "";
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
            .replace('đ', 'd')
            .replace('Đ', 'D');
        return normalized.replaceAll("[^\\x20-\\x7E]", "");
    }

    private void drawPanelFill(ShapeRenderer sr, Rectangle r) {
        sr.setColor(panelBg);
        sr.rect(r.x, r.y, r.width, r.height);
    }

    private void drawPanelBorder(ShapeRenderer sr, Rectangle r, Color color) {
        sr.setColor(color);
        sr.rect(r.x, r.y, r.width, r.height);
    }
}