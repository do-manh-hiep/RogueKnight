package rogueknight.core.view;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import rogueknight.battle.PieceState.PieceType;
import rogueknight.board.Position;
import rogueknight.core.input.ActionMode;
import rogueknight.core.input.BattleControllerPort.EnemyPreview;
import rogueknight.core.input.BoardInputHandler;
import rogueknight.core.view.BattleViewSnapshot.PresentationPiece;

/**
 * Battle screen: board, pieces, playback effects and a minimal HUD.
 * Top bar: hearts, turn, menu button. Left: action cards. Right: enemy turn order (portrait + countdown).
 * Details appear only on hover (floating card); messages appear as short toasts.
 */
public final class BoardRenderer {
    public static final Rectangle TOP_BAR = new Rectangle(4f, 444f, 632f, 34f);
    public static final Rectangle MENU_BUTTON = new Rectangle(603f, 447f, 28f, 28f);
    public static final Rectangle LEFT_PANEL = new Rectangle(4f, 8f, 96f, 432f);
    public static final Rectangle RIGHT_PANEL = new Rectangle(540f, 8f, 96f, 432f);
    private static final float CARD_HEIGHT = 58f;
    private static final float CARD_GAP = 6f;
    private static final float QUEUE_ROW = 46f;
    /** Pieces are 16x20 art drawn 2.5x (5x in the 2x framebuffer): smaller than a 52px square. */
    private static final float PIECE_WIDTH = 40f;
    private static final int KNIGHT_MAX_HP = 5;
    private static final float TOAST_SECONDS = 2.6f;

    private final ShapeRenderer shapeRenderer;
    private final SpriteBatch batch;
    private final UiSkin skin;
    private final PieceTooltip pieceTooltip = new PieceTooltip();
    private boolean showBoardCoordinates = true;
    private float time;
    private String lastFeedback = "";
    private float toastAge = TOAST_SECONDS;
    private static final float REFUSAL_WIGGLE_SECONDS = 0.4f;

    public BoardRenderer() {
        shapeRenderer = new ShapeRenderer();
        batch = new SpriteBatch();
        skin = new UiSkin();
    }

    public UiSkin skin() {
        return skin;
    }

    public void setShowBoardCoordinates(boolean show) {
        showBoardCoordinates = show;
    }

    /** Advances UI-only animation time (pulses, idle bobbing, toasts). */
    public void tick(float deltaSeconds) {
        time += deltaSeconds;
        toastAge += deltaSeconds;
    }

    /** Index of the action card under (worldX, worldY), or -1. */
    public int actionCardAt(BoardInputHandler inputHandler, float worldX, float worldY) {
        List<ActionMode> modes = inputHandler.getAvailableModes();
        for (int index = 0; index < modes.size(); index++) {
            if (cardBounds(index).contains(worldX, worldY)) return index;
        }
        return -1;
    }

    public boolean isMenuButton(float worldX, float worldY) {
        return MENU_BUTTON.contains(worldX, worldY);
    }

    public void render(OrthographicCamera camera, BoardInputHandler inputHandler, BattlePlayback playback,
                       float hoverX, float hoverY) {
        Objects.requireNonNull(camera, "camera");
        Objects.requireNonNull(inputHandler, "inputHandler");
        Objects.requireNonNull(playback, "playback");
        BattlePresentationModel presentation = playback.model();
        BattleAnimator animator = playback.animator();
        BoardProjection projection = inputHandler.getProjection();
        BattleViewSnapshot snapshot = inputHandler.getCurrentSnapshot();
        boolean busy = playback.isAnimating();
        boolean finished = presentation.result().isPresent();
        Position hoveredSquare = busy || finished ? null : projection.worldToBoard(hoverX, hoverY).orElse(null);
        List<PresentationPiece> order = turnOrder(snapshot, presentation);
        String queueHover = busy || finished ? null : queueEntryAt(order, hoverX, hoverY);
        trackFeedback(inputHandler.isFeedbackError() ? inputHandler.getFeedbackMessage() : "");
        String previewId = queueHover != null ? queueHover : enemyIdAt(snapshot, hoveredSquare);
        EnemyPreview preview = previewId == null ? EnemyPreview.NONE : inputHandler.enemyPreview(previewId);

        float tile = projection.getTileSize();
        float[] shake = animator.shakeOffset();
        float ox = snap(projection.getOriginX() + shake[0] * tile);
        float oy = snap(projection.getOriginY() + shake[1] * tile);

        shapeRenderer.setProjectionMatrix(camera.combined);
        batch.setProjectionMatrix(camera.combined);
        batch.setColor(Color.WHITE);
        batch.enableBlending();
        batch.begin();

        // 1. Board frame (shakes with the board), squares and subtle coordinates.
        skin.panel.draw(batch, ox - 8f, oy - 8f, projection.getBoardWidth() + 16f, projection.getBoardHeight() + 16f);
        for (int col = 0; col < Position.BOARD_SIZE; col++) {
            for (int row = 0; row < Position.BOARD_SIZE; row++) {
                boolean light = (col + row) % 2 != 0;
                batch.draw(light ? skin.boardLight : skin.boardDark, ox + col * tile, oy + row * tile, tile, tile);
            }
        }
        if (showBoardCoordinates) {
            for (int i = 0; i < Position.BOARD_SIZE; i++) {
                skin.pixelSmall.setColor(i % 2 != 0 ? UiSkin.LAVENDER : UiSkin.CREAM);
                skin.pixelSmall.draw(batch, String.valueOf((char) ('a' + i)), ox + i * tile + tile - 9f, oy + 10f);
                skin.pixelSmall.setColor(i % 2 != 0 ? UiSkin.LAVENDER : UiSkin.CREAM);
                skin.pixelSmall.draw(batch, String.valueOf(i + 1), ox + 3f, oy + i * tile + tile - 2f);
            }
        }

        // 2. Target markers (from the shared legality options), hover, selected Knight.
        if (!busy && !finished && !preview.isEmpty()) {
            renderEnemyPreview(preview, ox, oy, tile);
        }
        if (!busy && !finished) {
            float pulse = 0.7f + 0.3f * (float) Math.sin(time * 5f);
            Set<Position> targets = preview.isEmpty() ? inputHandler.getHighlightTargets() : Set.of();
            for (Position target : targets) {
                boolean attack = snapshot.hasEnemyAt(target);
                float size = target.equals(hoveredSquare) ? 52f : 48f;
                batch.setColor(1f, 1f, 1f, target.equals(hoveredSquare) ? 1f : pulse);
                batch.draw(attack ? skin.markerAttack : skin.markerMove, ox + target.column() * tile + (tile - size) / 2f,
                    oy + target.row() * tile + (tile - size) / 2f, size, size);
            }
            presentation.piece("knight").ifPresent(knight -> {
                batch.setColor(Color.WHITE);
                batch.draw(skin.markerSelect, ox + knight.position().column() * tile + 2f, oy + knight.position().row() * tile + 2f, 48f, 48f);
            });
        }
        batch.setColor(Color.WHITE);

        // 2b. Ground effects: scorch marks of heavy hits, struck squares lighting up.
        for (BattleAnimator.Decal decal : animator.decals()) {
            batch.setColor(1f, 1f, 1f, 0.6f * decal.alpha());
            batch.draw(skin.scorch, ox + decal.at().column() * tile + 2f, oy + decal.at().row() * tile + 2f, 48f, 48f);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (BattleAnimator.TileFlash flash : animator.tileFlashes()) {
            Color color = tint(flash.tint());
            batch.setColor(color.r, color.g, color.b, 0.55f * flash.alpha());
            batch.draw(skin.white(), ox + flash.at().column() * tile, oy + flash.at().row() * tile, tile, tile);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);

        // 3. Rocks, then shadows, pieces back-to-front, ghosts, slashes, particles, damage numbers.
        for (Position rock : snapshot.rocks()) {
            batch.draw(skin.rock(), ox + rock.column() * tile + 2f, oy + rock.row() * tile + 4f, 48f, 48f);
        }
        List<PresentationPiece> pieces = new ArrayList<>(presentation.piecesById().values());
        pieces.sort(Comparator.comparingInt((PresentationPiece p) -> -p.position().row()));
        List<BattleAnimator.Visual> visuals = new ArrayList<>(pieces.size());
        for (PresentationPiece piece : pieces) visuals.add(animator.visual(piece.id(), piece.position()));
        for (int i = 0; i < pieces.size(); i++) {
            BattleAnimator.Visual visual = visuals.get(i);
            float shrink = Math.max(0.45f, 1f - visual.lift() * 0.5f);
            float w = PIECE_WIDTH * 0.8f * shrink;
            batch.setColor(0.04f, 0.03f, 0.12f, 0.38f * shrink);
            batch.draw(skin.white(), ox + (visual.column() + 0.5f) * tile - w / 2f, oy + visual.row() * tile + 3f, w, 6f * shrink);
        }
        String highlighted = queueHover;
        for (int i = 0; i < pieces.size(); i++) {
            PresentationPiece piece = pieces.get(i);
            BattleAnimator.Visual visual = visuals.get(i);
            Texture texture = skin.piece(piece.type());
            float idle = !busy ? (float) Math.sin(time * 2.6f + piece.position().column()) * 0.012f : 0f;
            if (piece.id().equals(highlighted)) {
                batch.setColor(UiSkin.GOLD.r, UiSkin.GOLD.g, UiSkin.GOLD.b, 0.9f);
                batch.draw(skin.markerSelect, ox + piece.position().column() * tile + 2f, oy + piece.position().row() * tile + 2f, 48f, 48f);
            }
            batch.setColor(Color.WHITE);
            float column = visual.column() + (piece.type() == PieceType.KNIGHT ? refusalWiggle() : 0f);
            drawPiece(texture, column, visual.row(), visual.lift() + idle, visual.squash(), 0f, ox, oy, tile);
            float flash = animator.flash(piece.id());
            if (flash > 0f) {
                batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
                batch.setColor(1f, 0.85f, 0.85f, flash);
                drawPiece(texture, column, visual.row(), visual.lift(), visual.squash(), 0f, ox, oy, tile);
                batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            }
        }
        for (BattleAnimator.Ghost ghost : animator.ghosts()) {
            batch.setColor(1f, 1f, 1f, Math.max(0f, ghost.alpha()));
            drawPiece(skin.piece(ghost.type()), ghost.at().column() + ghost.dx(), ghost.at().row() + ghost.dy(),
                0f, 0f, ghost.rotation(), ox, oy, tile);
        }
        batch.setColor(Color.WHITE);
        for (BattleAnimator.Slash slash : animator.slashes()) {
            batch.draw(skin.slashFrames[slash.frame()], ox + slash.at().column() * tile - 6f,
                oy + slash.at().row() * tile - 2f, 64f, 64f);
        }
        for (BattleAnimator.Particle particle : animator.particles()) {
            Color color = tint(particle.tint());
            batch.setColor(color.r, color.g, color.b, particle.alpha());
            batch.draw(skin.white(), Math.round(ox + particle.column() * tile), Math.round(oy + particle.row() * tile),
                particle.size(), particle.size());
        }
        // Cannonballs: a ground shadow that tracks the arc, then the ball itself.
        for (BattleAnimator.Projectile projectile : animator.projectiles()) {
            float x = ox + projectile.column() * tile;
            float y = oy + projectile.row() * tile;
            batch.setColor(0.04f, 0.03f, 0.12f, 0.35f);
            batch.draw(skin.white(), snap(x - 6f), snap(y - 18f), 12f, 4f);
            batch.setColor(Color.WHITE);
            skin.drawIcon(batch, skin.icon("cannonball"), snap(x), snap(y + projectile.lift() * tile), 1f);
        }
        batch.setColor(Color.WHITE);
        for (BattleAnimator.Floater floater : animator.floaters()) {
            float x = ox + floater.column() * tile;
            float y = oy + floater.row() * tile + 10f;
            if (floater.icon() != null) {
                batch.setColor(1f, 1f, 1f, floater.alpha());
                skin.drawIcon(batch, skin.icon(floater.icon()), snap(x), snap(y), 1.5f);
                batch.setColor(Color.WHITE);
                continue;
            }
            skin.pixel.setColor(UiSkin.INK.r, UiSkin.INK.g, UiSkin.INK.b, floater.alpha());
            skin.drawCentered(batch, skin.pixel, floater.text(), x + 1f, y - 1f);
            Color color = tint(floater.tint());
            skin.pixel.setColor(color.r, color.g, color.b, floater.alpha());
            skin.drawCentered(batch, skin.pixel, floater.text(), x, y);
        }

        // 4. "!" above enemies that act after your next move.
        if (!busy && !finished) {
            float bounce = Math.round((float) Math.abs(Math.sin(time * 4f)) * 3f);
            for (PresentationPiece piece : pieces) {
                if (piece.type() == PieceType.KNIGHT || turnsLeft(snapshot, piece) > 1) continue;
                float x = ox + piece.position().column() * tile + tile - 8f;
                float y = oy + piece.position().row() * tile + tile - 12f + bounce;
                skin.drawIcon(batch, skin.icon("warn"), x, y, 1f);
            }
        }

        // 4b. Shockwave rings (dotted, pixel-sized), heavy-impact flash, red vignette when the Knight is hurt.
        for (BattleAnimator.Shockwave wave : animator.shockwaves()) {
            Color color = tint(wave.tint());
            float radius = wave.radius() * tile;
            int dots = Math.max(16, Math.round(radius * 0.7f));
            float cx = ox + wave.column() * tile;
            float cy = oy + wave.row() * tile;
            for (int ring = 0; ring < 2; ring++) {
                float r = ring == 0 ? radius : radius * 0.72f;
                float a = ring == 0 ? wave.alpha() : wave.alpha() * 0.45f;
                batch.setColor(color.r, color.g, color.b, a);
                for (int i = 0; i < dots; i++) {
                    double angle = Math.PI * 2.0 * i / dots + ring * 0.2;
                    float x = cx + (float) Math.cos(angle) * r;
                    float y = cy + (float) Math.sin(angle) * r * 0.82f;   // slight perspective squash
                    batch.draw(skin.white(), snap(x - 1.5f), snap(y - 1.5f), 3f, 3f);
                }
            }
        }
        float boardFlash = animator.screenFlash();
        if (boardFlash > 0f) {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 0.95f, 0.85f, 0.32f * boardFlash);
            batch.draw(skin.white(), ox, oy, projection.getBoardWidth(), projection.getBoardHeight());
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        float hurt = animator.damageVignette();
        if (hurt > 0f) {
            for (int layer = 0; layer < 4; layer++) {
                float inset = layer * 7f;
                float thickness = 7f;
                batch.setColor(UiSkin.RED.r, UiSkin.RED.g, UiSkin.RED.b, hurt * (0.42f - layer * 0.1f));
                batch.draw(skin.white(), inset, inset, 640f - 2f * inset, thickness);
                batch.draw(skin.white(), inset, 480f - inset - thickness, 640f - 2f * inset, thickness);
                batch.draw(skin.white(), inset, inset + thickness, thickness, 480f - 2f * inset - 2f * thickness);
                batch.draw(skin.white(), 640f - inset - thickness, inset + thickness, thickness,
                    480f - 2f * inset - 2f * thickness);
            }
        }
        batch.setColor(Color.WHITE);

        // 5. HUD (static, does not shake).
        renderTopBar(presentation, animator, playback.speed(), hoverX, hoverY);
        renderActionCards(inputHandler, busy || finished, hoverX, hoverY);
        renderTurnOrder(snapshot, order, queueHover);
        Position cardSquare = queueHover != null
            ? Optional.ofNullable(snapshot.piecesById().get(queueHover)).map(PresentationPiece::position).orElse(null)
            : hoveredSquare;
        if (cardSquare != null) renderHoverCard(snapshot, cardSquare, !preview.isEmpty(), queueIndex(order, queueHover), ox, oy, tile);
        renderToast();
        batch.end();
    }

    private void drawPiece(Texture texture, float column, float row, float lift, float squash, float rotation,
                           float ox, float oy, float tile) {
        float width = PIECE_WIDTH * (1f + squash);
        float height = PIECE_WIDTH * texture.getHeight() / (float) texture.getWidth() * (1f - squash);
        float x = ox + column * tile + (tile - width) / 2f;
        float y = oy + row * tile + 4f + lift * tile;
        // Snap to framebuffer pixels (half world units): crisp art, twice the motion resolution.
        batch.draw(texture, snap(x), snap(y), width / 2f, height / 3f, snap(width), snap(height),
            1f, 1f, rotation, 0, 0, texture.getWidth(), texture.getHeight(), false, false);
    }

    private static float snap(float value) {
        return Math.round(value * UiSkin.TEXT_SUPERSAMPLE) / (float) UiSkin.TEXT_SUPERSAMPLE;
    }

    private static Color tint(BattleAnimator.Tint tint) {
        return switch (tint) {
            case CREAM -> UiSkin.CREAM;
            case LAVENDER -> UiSkin.LAVENDER;
            case RED -> UiSkin.RED;
            case GOLD -> UiSkin.GOLD;
            case DUST -> UiSkin.MUTED;
        };
    }

    // ------------------------------------------------------------------------------------------ HUD

    private void renderTopBar(BattlePresentationModel presentation, BattleAnimator animator, BattlePlayback.Speed speed,
                              float hoverX, float hoverY) {
        skin.panel.draw(batch, TOP_BAR.x, TOP_BAR.y, TOP_BAR.width, TOP_BAR.height);
        int hp = presentation.piece("knight").map(PresentationPiece::hp).orElse(0);
        float pulse = animator.heartPulse();
        for (int i = 0; i < KNIGHT_MAX_HP; i++) {
            Texture heart = skin.icon(i < hp ? "heart" : "heart_empty");
            boolean justLost = pulse > 0f && i == hp;
            float jitter = justLost ? (float) Math.sin(time * 60f) * 2f * pulse : 0f;
            float scale = justLost ? 1f + 0.35f * pulse : i < hp && hp <= 2 ? 1f + 0.08f * (float) Math.sin(time * 8f) : 1f;
            skin.drawIcon(batch, heart, 26f + i * 26f + jitter, TOP_BAR.y + TOP_BAR.height / 2f, scale);
        }
        skin.drawIcon(batch, skin.icon("hourglass_small"), 292f, TOP_BAR.y + TOP_BAR.height / 2f, 1f);
        float turnPulse = animator.turnPulse();
        Color turnColor = turnPulse > 0f ? UiSkin.GOLD : UiSkin.CREAM;
        skin.pixel.setColor(turnColor);
        skin.pixel.draw(batch, "TURN " + presentation.globalTurn(), 306f, TOP_BAR.y + 25f + snap(turnPulse * 3f));

        // Operations speed: always visible, click (or +/-) to change.
        Rectangle chip = NavigationManager.HUD_SPEED_BUTTON;
        boolean chipHovered = chip.contains(hoverX, hoverY);
        (chipHovered ? skin.buttonHover : skin.button).draw(batch, chip.x, chip.y, chip.width, chip.height);
        skin.drawIcon(batch, skin.icon("speed"), chip.x + 13f, chip.y + chip.height / 2f, 1f);
        skin.pixelSmall.setColor(UiSkin.MUTED);
        skin.pixelSmall.draw(batch, "OPERATIONS SPEED", chip.x + 25f, chip.y + 19f);
        skin.pixel.setColor(chipHovered ? UiSkin.GOLD : speedColor(speed));
        String value = NavigationManager.operationsSpeedLabel(speed);
        skin.pixel.draw(batch, value, chip.x + chip.width - 7f - skin.textWidth(skin.pixel, value), chip.y + 21f);

        Rectangle help = NavigationManager.HUD_HELP_BUTTON;
        boolean helpHovered = help.contains(hoverX, hoverY);
        (helpHovered ? skin.buttonHover : skin.button).draw(batch, help.x, help.y, help.width, help.height);
        skin.pixel.setColor(helpHovered ? UiSkin.GOLD : UiSkin.CREAM);
        skin.drawCentered(batch, skin.pixel, "?", help.x + help.width / 2f, help.y + 21f);

        boolean hovered = MENU_BUTTON.contains(hoverX, hoverY);
        (hovered ? skin.buttonHover : skin.button).draw(batch, MENU_BUTTON.x, MENU_BUTTON.y, MENU_BUTTON.width, MENU_BUTTON.height);
        skin.drawIcon(batch, skin.icon("gear"), MENU_BUTTON.x + MENU_BUTTON.width / 2f, MENU_BUTTON.y + MENU_BUTTON.height / 2f, 1f);

        String hint = chipHovered ? "Operations speed: Normal > Fast > Instant (click or +/-)"
            : helpHovered ? "How to play" : hovered ? "Pause menu" : null;
        if (hint != null) {
            float width = Math.min(360f, skin.textWidth(skin.body, hint) + 24f);
            float x = Math.min(632f - width, Math.max(4f, chip.x + chip.width - width));
            skin.panel.draw(batch, x, TOP_BAR.y - 28f, width, 26f);
            skin.body.setColor(UiSkin.CREAM);
            skin.drawFit(batch, skin.body, hint, x + 12f, TOP_BAR.y - 10f, width - 24f, Align.left);
        }
    }

    private static Color speedColor(BattlePlayback.Speed speed) {
        return switch (speed) {
            case NORMAL -> UiSkin.CREAM;
            case FAST -> UiSkin.GOLD;
            case INSTANT -> UiSkin.RED;
        };
    }

    /** Squares the previewed Enemy may move to (lavender) and the squares it attacks (red). */
    private void renderEnemyPreview(EnemyPreview preview, float ox, float oy, float tile) {
        float pulse = 0.75f + 0.25f * (float) Math.sin(time * 4f);
        for (Position move : preview.moves()) {
            float x = ox + move.column() * tile;
            float y = oy + move.row() * tile;
            batch.setColor(UiSkin.LAVENDER.r, UiSkin.LAVENDER.g, UiSkin.LAVENDER.b, 0.32f);
            batch.draw(skin.white(), x + 2f, y + 2f, tile - 4f, tile - 4f);
            batch.setColor(UiSkin.LAVENDER.r, UiSkin.LAVENDER.g, UiSkin.LAVENDER.b, pulse);
            batch.draw(skin.markerMove, x + 2f, y + 2f, 48f, 48f);
        }
        for (Position attack : preview.attacks()) {
            float x = ox + attack.column() * tile;
            float y = oy + attack.row() * tile;
            batch.setColor(UiSkin.RED.r, UiSkin.RED.g, UiSkin.RED.b, 0.26f);
            batch.draw(skin.white(), x + 2f, y + 2f, tile - 4f, tile - 4f);
            batch.setColor(1f, 1f, 1f, pulse);
            batch.draw(skin.markerAttack, x + 2f, y + 2f, 48f, 48f);
        }
        batch.setColor(Color.WHITE);
    }

    private static String enemyIdAt(BattleViewSnapshot snapshot, Position square) {
        if (square == null) return null;
        for (PresentationPiece piece : snapshot.piecesById().values()) {
            if (piece.type() != PieceType.KNIGHT && piece.position().equals(square)) return piece.id();
        }
        return null;
    }

    private Rectangle cardBounds(int index) {
        float top = LEFT_PANEL.y + LEFT_PANEL.height - 8f;
        return new Rectangle(LEFT_PANEL.x + 8f, top - (index + 1) * CARD_HEIGHT - index * CARD_GAP,
            LEFT_PANEL.width - 16f, CARD_HEIGHT);
    }

    private void renderActionCards(BoardInputHandler inputHandler, boolean locked, float hoverX, float hoverY) {
        List<ActionMode> modes = inputHandler.getAvailableModes();
        // The panel wraps the cards it holds; no empty column below them.
        float bottom = cardBounds(Math.max(0, modes.size() - 1)).y - 8f;
        float top = LEFT_PANEL.y + LEFT_PANEL.height;
        skin.panel.draw(batch, LEFT_PANEL.x, bottom, LEFT_PANEL.width, top - bottom);
        for (int index = 0; index < modes.size(); index++) {
            ActionMode mode = modes.get(index);
            Rectangle card = cardBounds(index);
            boolean selected = mode == inputHandler.getMode();
            boolean hovered = !locked && card.contains(hoverX, hoverY);
            float lift = selected ? 2f : hovered ? 1f : 0f;
            (locked ? skin.buttonDisabled : selected ? skin.buttonSelected : hovered ? skin.buttonHover : skin.button)
                .draw(batch, card.x, card.y + lift, card.width, card.height);
            skin.drawIcon(batch, skin.icon(mode), card.x + card.width / 2f, card.y + 36f + lift, 1f);
            skin.pixelSmall.setColor(selected ? UiSkin.GOLD : UiSkin.LAVENDER);
            skin.pixelSmall.draw(batch, String.valueOf(index), card.x + 7f, card.y + card.height - 4f + lift);
            skin.body.setColor(selected ? UiSkin.GOLD : UiSkin.CREAM);
            skin.drawFit(batch, skin.body, shortLabel(mode), card.x + 4f, card.y + 15f + lift, card.width - 8f, Align.center);
        }
    }

    private List<PresentationPiece> turnOrder(BattleViewSnapshot snapshot, BattlePresentationModel presentation) {
        return presentation.piecesById().values().stream()
            .filter(p -> p.type() != PieceType.KNIGHT)
            .sorted(Comparator.comparingInt((PresentationPiece p) -> turnsLeft(snapshot, p)).thenComparing(PresentationPiece::id))
            .toList();
    }

    private Rectangle queueRow(int index) {
        float top = RIGHT_PANEL.y + RIGHT_PANEL.height - 30f;
        return new Rectangle(RIGHT_PANEL.x + 8f, top - (index + 1) * QUEUE_ROW, RIGHT_PANEL.width - 16f, QUEUE_ROW - 4f);
    }

    private static int queueIndex(List<PresentationPiece> order, String id) {
        if (id == null) return -1;
        for (int i = 0; i < order.size(); i++) if (order.get(i).id().equals(id)) return i;
        return -1;
    }

    private String queueEntryAt(List<PresentationPiece> order, float x, float y) {
        for (int i = 0; i < order.size(); i++) {
            if (queueRow(i).contains(x, y)) return order.get(i).id();
        }
        return null;
    }

    private void renderTurnOrder(BattleViewSnapshot snapshot, List<PresentationPiece> order, String hovered) {
        float bottom = Math.max(RIGHT_PANEL.y, queueRow(Math.max(0, order.size() - 1)).y - 8f);
        float top = RIGHT_PANEL.y + RIGHT_PANEL.height;
        skin.panel.draw(batch, RIGHT_PANEL.x, bottom, RIGHT_PANEL.width, top - bottom);
        skin.drawIcon(batch, skin.icon("hourglass_small"), RIGHT_PANEL.x + RIGHT_PANEL.width / 2f, top - 16f, 1f);
        for (int i = 0; i < order.size(); i++) {
            PresentationPiece enemy = order.get(i);
            Rectangle row = queueRow(i);
            if (row.y < RIGHT_PANEL.y + 4f) break;
            int turns = turnsLeft(snapshot, enemy);
            boolean soon = turns <= 1;
            (enemy.id().equals(hovered) ? skin.buttonHover : soon ? skin.buttonSelected : skin.button)
                .draw(batch, row.x, row.y, row.width, row.height);
            batch.draw(skin.piece(enemy.type()), row.x + 6f, row.y + 6f, 24f, 30f);
            for (int h = 0; h < enemy.hp(); h++) {
                batch.draw(skin.icon("heart"), row.x + 34f + (h % 3) * 9f, row.y + 6f + (h / 3) * 8f, 8f, 7f);
            }
            skin.pixelLarge.setColor(soon ? UiSkin.RED : UiSkin.CREAM);
            skin.drawCentered(batch, skin.pixelLarge, String.valueOf(turns), row.x + row.width - 14f, row.y + row.height - 3f);
        }
    }

    private void renderHoverCard(BattleViewSnapshot snapshot, Position square, boolean legend, int queueIndex,
                                 float ox, float oy, float tile) {
        Optional<PresentationPiece> hovered = snapshot.piecesById().values().stream()
            .filter(p -> p.position().equals(square)).findFirst();
        if (hovered.isEmpty()) return;
        PresentationPiece piece = hovered.get();
        List<String> lines = pieceTooltip.compactLines(piece, snapshot.globalTurn());
        float width = 204f;
        float height = 42f + lines.size() * 17f + (legend ? 20f : 0f);
        float x = ox + (square.column() + 1) * tile + 4f;
        if (x + width > 636f) x = ox + square.column() * tile - width - 4f;
        if (x < 4f) x = 4f;
        float y = Math.max(8f, Math.min(440f - height, oy + square.row() * tile + tile - height / 2f));
        if (queueIndex >= 0) {
            // Hovered in the turn-order list: sit beside the list, keep the board preview uncovered.
            Rectangle row = queueRow(queueIndex);
            x = RIGHT_PANEL.x - width - 4f;
            y = Math.max(8f, Math.min(440f - height, row.y + row.height - height));
        }
        skin.panel.draw(batch, x, y, width, height);
        boolean knight = piece.type() == PieceType.KNIGHT;
        skin.pixel.setColor(knight ? UiSkin.GOLD : UiSkin.RED);
        skin.pixel.draw(batch, piece.type().name(), x + 10f, y + height - 7f);
        for (int h = 0; h < piece.hp(); h++) {
            batch.draw(skin.icon("heart"), x + width - 14f - h * 13f, y + height - 22f, 11f, 10f);
        }
        skin.body.setColor(UiSkin.CREAM);
        float lineY = y + height - 31f;
        for (String line : lines) {
            skin.body.setColor(line.startsWith("Acts next") ? UiSkin.RED : UiSkin.CREAM);
            skin.drawFit(batch, skin.body, line, x + 10f, lineY, width - 20f, Align.left);
            lineY -= 17f;
        }
        if (legend) {
            float swatchY = y + 9f;
            batch.setColor(UiSkin.LAVENDER);
            batch.draw(skin.white(), x + 10f, swatchY, 10f, 10f);
            batch.setColor(UiSkin.RED);
            batch.draw(skin.white(), x + 104f, swatchY, 10f, 10f);
            batch.setColor(Color.WHITE);
            skin.body.setColor(UiSkin.MUTED);
            skin.body.draw(batch, "Can move", x + 25f, swatchY + 10f);
            skin.body.draw(batch, "Attacks", x + 119f, swatchY + 10f);
        }
    }

    private void trackFeedback(String message) {
        String current = message == null ? "" : message;
        if (!current.equals(lastFeedback)) {
            lastFeedback = current;
            toastAge = current.isBlank() ? TOAST_SECONDS : 0f;
        }
    }

    /** Small horizontal head-shake of the Knight (in tiles) right after a refused click. */
    private float refusalWiggle() {
        if (lastFeedback.isBlank() || toastAge >= REFUSAL_WIGGLE_SECONDS) return 0f;
        float fade = 1f - toastAge / REFUSAL_WIGGLE_SECONDS;
        return (float) Math.sin(toastAge * 42f) * 0.06f * fade;
    }

    private void renderToast() {
        if (toastAge >= TOAST_SECONDS || lastFeedback.isBlank()) return;
        float alpha = toastAge < TOAST_SECONDS - 0.4f ? 1f : (TOAST_SECONDS - toastAge) / 0.4f;
        float width = Math.min(360f, skin.textWidth(skin.body, lastFeedback) + 40f);
        float x = 320f - width / 2f;
        float slide = Math.min(1f, toastAge / 0.15f);
        float y = 26f + (1f - slide) * -10f;
        batch.setColor(1f, 1f, 1f, alpha);
        skin.panel.draw(batch, x, y, width, 28f);
        skin.drawIcon(batch, skin.icon("warn"), x + 14f, y + 14f, 0.75f);
        skin.body.setColor(UiSkin.CREAM.r, UiSkin.CREAM.g, UiSkin.CREAM.b, alpha);
        skin.drawFit(batch, skin.body, lastFeedback, x + 26f, y + 18f, width - 36f, Align.left);
        batch.setColor(Color.WHITE);
    }

    private static int turnsLeft(BattleViewSnapshot snapshot, PresentationPiece piece) {
        PresentationPiece logical = snapshot.piecesById().get(piece.id());
        int next = logical != null ? logical.nextActivationTurn() : piece.nextActivationTurn();
        return Math.max(0, next - snapshot.globalTurn());
    }

    private static String shortLabel(ActionMode mode) {
        return switch (mode) {
            case WAIT -> "Wait";
            case MOVE -> "Move";
            case CANNON_MOVEMENT -> "Cannon";
            case CANNON_ATTACK -> "Shoot";
            case DIAGONAL_SKEWER -> "Skewer";
        };
    }

    public void renderRuntimeFailure(OrthographicCamera camera, String message) {
        Objects.requireNonNull(message, "message");
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        skin.panel.draw(batch, 124f, 60f, 392f, 92f);
        skin.pixel.setColor(UiSkin.RED);
        skin.pixel.draw(batch, "BATTLE STOPPED", 136f, 140f);
        skin.body.setColor(UiSkin.CREAM);
        skin.drawWrapped(batch, skin.body, message, 136f, 118f, 368f);
        skin.body.setColor(UiSkin.MUTED);
        skin.body.draw(batch, "Press ESC to restart or return to the menu.", 136f, 78f);
        batch.end();
    }

    public void renderNavigation(OrthographicCamera camera, NavigationManager navigation, float hoverX, float hoverY) {
        batch.setColor(Color.WHITE);
        batch.enableBlending();
        navigation.render(camera, shapeRenderer, batch, skin, time, hoverX, hoverY);
    }

    /** Full-screen fade to the background colour; alpha 1 = fully covered. */
    public void renderFade(OrthographicCamera camera, float alpha) {
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        batch.setColor(UiSkin.NAVY0.r, UiSkin.NAVY0.g, UiSkin.NAVY0.b, Math.max(0f, Math.min(1f, alpha)));
        batch.draw(skin.white(), 0f, 0f, 640f, 480f);
        batch.setColor(Color.WHITE);
        batch.end();
    }

    public void renderSetupFailure(OrthographicCamera camera, String message) {
        batch.setProjectionMatrix(camera.combined);
        batch.setColor(Color.WHITE);
        batch.begin();
        skin.body.setColor(UiSkin.RED);
        skin.drawWrapped(batch, skin.body, message, 20f, 30f, 600f);
        batch.end();
    }

    public void dispose() {
        skin.dispose();
        shapeRenderer.dispose();
        batch.dispose();
    }
}
