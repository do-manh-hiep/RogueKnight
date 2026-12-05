package rogueknight.core.view;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import rogueknight.battle.EquipmentState.EquipmentType;
import rogueknight.core.input.ActionMode;

/**
 * Shared look of the game: palette, fonts, nine-patch frames and icons.
 * Art comes from tools/art/generate_ui_assets.py (assets/images/ui). Fonts (OFL): Pixelify Sans for text,
 * VT323 for titles and numbers. Fonts are rasterised at 2x and drawn at half scale, matching the 2x
 * framebuffer of CrtPostProcessor, so text stays sharp while layout stays in 640x480 world units.
 */
public final class UiSkin implements Disposable {
    // Palette shared with the generated assets.
    public static final Color INK = rgb(0x18142C);
    public static final Color CREAM = rgb(0xFFEECB);
    public static final Color LAVENDER = rgb(0x9684B2);
    public static final Color RED = rgb(0xFF1F5A);
    public static final Color GOLD = rgb(0xFFC857);
    public static final Color NAVY0 = rgb(0x0E1328);
    public static final Color NAVY1 = rgb(0x141A3A);
    public static final Color NAVY2 = rgb(0x1F2650);
    public static final Color NAVY3 = rgb(0x2B3466);
    public static final Color MUTED = rgb(0xB9AED0);

    /** UI text (Pixelify Sans). */
    public final BitmapFont body;
    /** Pixel font for labels and numbers. */
    public final BitmapFont pixel;
    /** Small pixel font for board coordinates and badges. */
    public final BitmapFont pixelSmall;
    /** Large pixel font for headings and banners. */
    public final BitmapFont pixelLarge;

    public final Texture boardLight;
    public final Texture boardDark;
    public final Texture playerKnight;
    private final Map<rogueknight.battle.PieceState.PieceType, Texture> pieces =
        new java.util.EnumMap<>(rogueknight.battle.PieceState.PieceType.class);

    public final NinePatch panel;
    public final NinePatch button;
    public final NinePatch buttonHover;
    public final NinePatch buttonSelected;
    public final NinePatch buttonDisabled;

    public final Texture menuBackground;
    public final Texture titleLogo;
    public final Texture markerMove;
    public final Texture markerAttack;
    public final Texture markerSelect;
    public final TextureRegion[] slashFrames;
    public final Texture scorch;

    private final Map<String, Texture> icons = new HashMap<>();
    private final List<Disposable> owned = new ArrayList<>();
    private final GlyphLayout layout = new GlyphLayout();

    public UiSkin() {
        body = font("fonts/PixelifySans.ttf", 14, true);
        pixel = font("fonts/VT323-Regular.ttf", 20, false);
        pixelSmall = font("fonts/VT323-Regular.ttf", 16, false);
        pixelLarge = font("fonts/VT323-Regular.ttf", 40, false);

        boardLight = texture("images/ui/board_light.png");
        boardDark = texture("images/ui/board_dark.png");
        playerKnight = texture("images/pieces/v2/knight.png");
        pieces.put(rogueknight.battle.PieceState.PieceType.KNIGHT, playerKnight);
        pieces.put(rogueknight.battle.PieceState.PieceType.PAWN, texture("images/pieces/v2/pawn.png"));
        pieces.put(rogueknight.battle.PieceState.PieceType.ROOK, texture("images/pieces/v2/rook.png"));
        pieces.put(rogueknight.battle.PieceState.PieceType.BISHOP, texture("images/pieces/v2/bishop.png"));
        pieces.put(rogueknight.battle.PieceState.PieceType.KING, texture("images/pieces/v2/king.png"));
        pieces.put(rogueknight.battle.PieceState.PieceType.QUEEN, texture("images/pieces/v2/queen.png"));

        panel = nine("images/ui/panel.png", 8);
        button = nine("images/ui/button.png", 6);
        buttonHover = nine("images/ui/button_hover.png", 6);
        buttonSelected = nine("images/ui/button_selected.png", 6);
        buttonDisabled = nine("images/ui/button_disabled.png", 6);

        rock = texture("images/ui/rock.png");
        white = texture("images/ui/white.png");
        menuBackground = texture("images/ui/menu_bg.png");
        titleLogo = texture("images/ui/title_logo.png");
        markerMove = texture("images/ui/marker_move.png");
        markerAttack = texture("images/ui/marker_attack.png");
        markerSelect = texture("images/ui/marker_select.png");
        scorch = texture("images/ui/fx_scorch.png");
        Texture slash = texture("images/ui/fx_slash.png");
        slashFrames = new TextureRegion[] {
            new TextureRegion(slash, 0, 0, 16, 16),
            new TextureRegion(slash, 16, 0, 16, 16),
            new TextureRegion(slash, 32, 0, 16, 16)
        };
        for (String name : List.of("wait", "move", "sword", "cannon_move", "cannon_attack", "skewer",
                "gear", "exit", "restart", "back", "play", "shield", "speed", "grid", "crown",
                "skull", "heart", "heart_empty", "pip", "pip_empty", "hourglass_small", "warn", "cannonball")) {
            icons.put(name, texture("images/ui/icons/" + name + ".png"));
        }
    }

    public Texture piece(rogueknight.battle.PieceState.PieceType type) {
        return pieces.get(type);
    }

    /** Rock squares keep the crisp existing rock sprite. */
    public Texture rock() {
        return rock;
    }

    private Texture rock;
    private Texture white;

    /** 1x1 white pixel for particles and tinted rectangles drawn inside a SpriteBatch pass. */
    public Texture white() {
        return white;
    }

    public Texture icon(String name) {
        Texture icon = icons.get(name);
        if (icon == null) throw new IllegalArgumentException("Unknown UI icon: " + name);
        return icon;
    }

    public Texture icon(ActionMode mode) {
        return icon(switch (mode) {
            case WAIT -> "wait";
            case MOVE -> "sword";
            case CANNON_MOVEMENT -> "cannon_move";
            case CANNON_ATTACK -> "cannon_attack";
            case DIAGONAL_SKEWER -> "skewer";
        });
    }

    public Texture icon(EquipmentType type) {
        return icon(switch (type) {
            case CANNON_MOVEMENT -> "cannon_move";
            case CANNON_ATTACK -> "cannon_attack";
            case DIAGONAL_SKEWER -> "skewer";
            case HP_BOOST -> "heart";
        });
    }

    /** Draws an icon at its native pixel size times {@code scale}, centred on (cx, cy). */
    public void drawIcon(SpriteBatch batch, Texture icon, float cx, float cy, float scale) {
        float w = icon.getWidth() * scale;
        float h = icon.getHeight() * scale;
        // Half-unit snap = one framebuffer pixel (2x supersampling): crisp, yet smooth when moving.
        batch.draw(icon, Math.round((cx - w / 2f) * TEXT_SUPERSAMPLE) / (float) TEXT_SUPERSAMPLE,
            Math.round((cy - h / 2f) * TEXT_SUPERSAMPLE) / (float) TEXT_SUPERSAMPLE, w, h);
    }

    public void drawCentered(SpriteBatch batch, BitmapFont font, String text, float cx, float baseline) {
        layout.setText(font, text);
        font.draw(batch, text, Math.round(cx - layout.width / 2f), Math.round(baseline));
    }

    public float textWidth(BitmapFont font, String text) {
        layout.setText(font, text);
        return layout.width;
    }

    public void drawWrapped(SpriteBatch batch, BitmapFont font, String text, float x, float top, float width) {
        font.draw(batch, text, x, top, width, Align.left, true);
    }

    /** Word-wraps {@code text} into lines no wider than {@code width} (a single over-long word keeps its own line). */
    public java.util.List<String> wrapLines(BitmapFont font, String text, float width) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && textWidth(font, candidate) > width) {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(candidate);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }

    /**
     * Wrapped text limited to {@code maxLines}; the last visible line ends with "..." when text is left over, so
     * nothing ever spills out of its box.
     */
    public float drawWrappedClamped(SpriteBatch batch, BitmapFont font, String text, float x, float top, float width,
                                    float lineHeight, int maxLines, int align) {
        java.util.List<String> lines = wrapLines(font, text, width);
        int shown = Math.min(lines.size(), Math.max(0, maxLines));
        for (int i = 0; i < shown; i++) {
            String line = lines.get(i);
            if (i == shown - 1 && shown < lines.size()) {
                line = String.join(" ", lines.subList(i, lines.size()));
            }
            drawFit(batch, font, line, x, top - i * lineHeight, width, align);
        }
        return shown * lineHeight;
    }

    /** One line that never leaves its box: longer text is cut with an ellipsis. */
    public void drawFit(SpriteBatch batch, BitmapFont font, String text, float x, float baseline, float width, int align) {
        font.draw(batch, text, x, baseline, 0, text.length(), width, align, false, "...");
    }

    @Override
    public void dispose() {
        owned.forEach(Disposable::dispose);
        owned.clear();
        icons.clear();
    }

    private Texture texture(String path) {
        Texture texture = new Texture(Gdx.files.internal(path));
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        owned.add(texture);
        return texture;
    }

    private NinePatch nine(String path, int split) {
        return new NinePatch(texture(path), split, split, split, split);
    }

    private BitmapFont font(String path, int size, boolean smooth) {
        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.internal(path));
        try {
            FreeTypeFontGenerator.FreeTypeFontParameter parameter =
                new FreeTypeFontGenerator.FreeTypeFontParameter();
            parameter.size = size * TEXT_SUPERSAMPLE;
            parameter.characters = FreeTypeFontGenerator.DEFAULT_CHARS + "–—…·×";
            parameter.minFilter = Texture.TextureFilter.Linear;
            parameter.magFilter = smooth ? Texture.TextureFilter.Linear : Texture.TextureFilter.Nearest;
            parameter.mono = !smooth;
            BitmapFont font = generator.generateFont(parameter);
            font.getData().setScale(1f / TEXT_SUPERSAMPLE);
            font.setUseIntegerPositions(false);
            owned.add(font);
            return font;
        } finally {
            generator.dispose();
        }
    }

    private static Color rgb(int hex) {
        return new Color(((hex >> 16) & 0xFF) / 255f, ((hex >> 8) & 0xFF) / 255f, (hex & 0xFF) / 255f, 1f);
    }

    /** Fonts are rasterised at this multiple of their world size (matches the CRT framebuffer). */
    public static final int TEXT_SUPERSAMPLE = 2;
}
