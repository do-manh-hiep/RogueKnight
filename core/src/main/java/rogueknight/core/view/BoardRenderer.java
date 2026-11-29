package rogueknight.core.view;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

import rogueknight.board.Position;
import rogueknight.core.input.ActionMode;
import rogueknight.core.input.BoardInputHandler;
import rogueknight.core.view.BattleViewSnapshot.PresentationPiece;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Vẽ assets, highlight, HUD và trạng thái quân trong playback. */
public final class BoardRenderer {
    private final ShapeRenderer shapeRenderer;
    private final SpriteBatch batch;
    private final BitmapFont font;
    private final GlyphLayout glyphLayout = new GlyphLayout();

    private final Texture lightTile;
    private final Texture darkTile;
    private final Texture knightTexture;
    private final Texture rockTexture;
    private final Map<String, Texture> enemyTextures;

    private final Color legalHighlightColor =
        new Color(0.2f, 0.85f, 0.35f, 0.45f);

    private final Color legalBorderColor =
        new Color(0.1f, 0.7f, 0.25f, 0.9f);

    private final Color selectedKnightColor =
        new Color(0.2f, 0.6f, 0.95f, 0.55f);

    public BoardRenderer() {
        shapeRenderer = new ShapeRenderer();
        batch = new SpriteBatch();

        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(
            Gdx.files.internal("fonts/BeVietnamPro-Regular.ttf")
        );

        try {
            FreeTypeFontGenerator.FreeTypeFontParameter parameter =
                new FreeTypeFontGenerator.FreeTypeFontParameter();

            parameter.size = 14;
            parameter.characters = FreeTypeFontGenerator.DEFAULT_CHARS
                + "àáảãạăằắẳẵặâầấẩẫậ"
                + "èéẻẽẹêềếểễệ"
                + "ìíỉĩị"
                + "òóỏõọôồốổỗộơờớởỡợ"
                + "ùúủũụưừứửữự"
                + "ỳýỷỹỵđ"
                + "ÀÁẢÃẠĂẰẮẲẴẶÂẦẤẨẪẬ"
                + "ÈÉẺẼẸÊỀẾỂỄỆ"
                + "ÌÍỈĨỊ"
                + "ÒÓỎÕỌÔỒỐỔỖỘƠỜỚỞỠỢ"
                + "ÙÚỦŨỤƯỪỨỬỮỰ"
                + "ỲÝỶỸỴĐ"
                + "–—…→";

            parameter.minFilter = Texture.TextureFilter.Linear;
            parameter.magFilter = Texture.TextureFilter.Linear;

            font = generator.generateFont(parameter);
        } finally {
            generator.dispose();
        }

        lightTile = loadTexture("images/board/tile_light.png");
        darkTile = loadTexture("images/board/tile_dark.png");
        knightTexture = loadTexture("images/pieces/knight_black.png");
        rockTexture = loadTexture("images/rocks/wall.png");

        enemyTextures = Map.of(
            "PAWN", loadTexture("images/pieces/pawn.png"),
            "ROOK", loadTexture("images/pieces/rook.png"),
            "BISHOP", loadTexture("images/pieces/bishop.png"),
            "KING", loadTexture("images/pieces/king.png"),
            "QUEEN", loadTexture("images/pieces/queen.png")
        );
    }

    private Texture loadTexture(String path) {
        Texture texture = new Texture(Gdx.files.internal(path));

        texture.setFilter(
            Texture.TextureFilter.Nearest,
            Texture.TextureFilter.Nearest
        );

        return texture;
    }

    public void render(
        OrthographicCamera camera,
        BoardInputHandler inputHandler,
        BattlePlayback playback
    ) {
        Objects.requireNonNull(camera, "camera must not be null");
        Objects.requireNonNull(inputHandler, "inputHandler must not be null");
        Objects.requireNonNull(playback, "playback must not be null");

        BattlePresentationModel presentation = playback.model();
        BoardProjection projection = inputHandler.getProjection();
        BattleViewSnapshot snapshot = inputHandler.getCurrentSnapshot();

        Set<Position> legalMoves = playback.isPlaying()
            ? Set.of()
            : inputHandler.getHighlightTargets();

        PresentationPiece knight =
            presentation.piece("knight").orElse(null);

        Position knightPos = knight != null
            ? knight.position()
            : snapshot.knightPosition();

        boolean knightAlive = knight != null && knight.hp() > 0;
        int knightHp = knight != null ? knight.hp() : 0;
        float tileSize = projection.getTileSize();

        // 1. Nền bàn cờ bằng assets hiện tại.
        batch.setProjectionMatrix(camera.combined);
        batch.setColor(Color.WHITE);
        batch.enableBlending();
        batch.begin();

        for (int col = 0; col < Position.BOARD_SIZE; col++) {
            for (int row = 0; row < Position.BOARD_SIZE; row++) {
                Texture tile = (col + row) % 2 != 0
                    ? lightTile
                    : darkTile;

                batch.draw(
                    tile,
                    projection.getCellLeft(col),
                    projection.getCellBottom(row),
                    tileSize,
                    tileSize
                );
            }
        }

        batch.end();

        // 2. Highlight; ẩn mục tiêu trong lúc playback chạy.
        shapeRenderer.setProjectionMatrix(camera.combined);

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(
            GL20.GL_SRC_ALPHA,
            GL20.GL_ONE_MINUS_SRC_ALPHA
        );

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(legalHighlightColor);

        for (Position position : legalMoves) {
            shapeRenderer.rect(
                projection.getCellLeft(position.column()),
                projection.getCellBottom(position.row()),
                tileSize,
                tileSize
            );
        }

        if (knightAlive) {
            shapeRenderer.setColor(selectedKnightColor);
            shapeRenderer.rect(
                projection.getCellLeft(knightPos.column()),
                projection.getCellBottom(knightPos.row()),
                tileSize,
                tileSize
            );
        }

        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(legalBorderColor);

        for (Position position : legalMoves) {
            shapeRenderer.rect(
                projection.getCellLeft(position.column()) + 1f,
                projection.getCellBottom(position.row()) + 1f,
                tileSize - 2f,
                tileSize - 2f
            );
        }

        shapeRenderer.setColor(Color.WHITE);
        shapeRenderer.rect(
            projection.getOriginX(),
            projection.getOriginY(),
            projection.getBoardWidth(),
            projection.getBoardHeight()
        );

        shapeRenderer.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        // 3. Tọa độ, wall và quân cờ.
        batch.setColor(Color.WHITE);
        batch.begin();

        font.setColor(Color.WHITE);

        for (int col = 0; col < Position.BOARD_SIZE; col++) {
            String label = String.valueOf((char) ('a' + col));
            float x = projection.getCellCenterX(col) - 4f;

            font.draw(
                batch, label, x,
                projection.getOriginY() - 8f
            );
            font.draw(
                batch, label, x,
                projection.getOriginY()
                    + projection.getBoardHeight() + 18f
            );
        }

        for (int row = 0; row < Position.BOARD_SIZE; row++) {
            String label = String.valueOf(row + 1);
            float y = projection.getCellCenterY(row) + 5f;

            font.draw(
                batch, label,
                projection.getOriginX() - 18f, y
            );
            font.draw(
                batch, label,
                projection.getOriginX()
                    + projection.getBoardWidth() + 8f,
                y
            );
        }

        for (Position position : snapshot.rocks()) {
            float width = tileSize * 1.2f;
            float height = tileSize * 1.2f;

            batch.draw(
                rockTexture,
                projection.getCellLeft(position.column())
                    + (tileSize - width) / 2f,
                projection.getCellBottom(position.row())
                    + (tileSize - height) / 2f,
                width,
                height
            );
        }

        // Dùng trạng thái playback thay vì nhảy ngay tới snapshot cuối.
        for (PresentationPiece piece
            : presentation.piecesById().values()) {
            if ("knight".equals(piece.id())) {
                continue;
            }

            Texture texture = enemyTextures.get(piece.type().name());

            if (texture != null) {
                drawPiece(texture, piece.position(), projection);
            } else {
                font.setColor(Color.RED);
                drawCenteredText(
                    "[" + piece.type().name() + "]",
                    projection.getCellCenterX(piece.position().column()),
                    projection.getCellCenterY(piece.position().row())
                );
            }
        }

        if (knightAlive) {
            drawPiece(knightTexture, knightPos, projection);
        } else {
            font.setColor(Color.RED);
            drawCenteredText(
                "[FALLEN]",
                projection.getCellCenterX(knightPos.column()),
                projection.getCellCenterY(knightPos.row())
            );
        }

        // 4. HUD theo dữ liệu playback mới.
        font.setColor(Color.YELLOW);
        font.draw(batch, "RogueKnight", 20f, 465f);

        String headerInfo =
            "Turn " + presentation.globalTurn()
            + " | Knight: "
            + (knightAlive ? knightPos.toNotation() : "DEAD")
            + " | Knight HP: " + knightHp
            + " | "
            + presentation.result()
                .map(result -> result.name())
                .orElse("ONGOING")
            + " | Playback: " + playback.speedLabel() + " (- / +)";

        font.setColor(Color.WHITE);
        font.draw(batch, headerInfo, 20f, 425f);

        font.setColor(Color.CYAN);
        font.draw(
            batch,
            "Thông báo: " + inputHandler.getFeedbackMessage(),
            20f,
            35f
        );

        font.setColor(Color.LIGHT_GRAY);
        font.draw(
            batch,
            "[0] Wait | [1] Move / Attack | [2+] Equipment"
                + " | Bấm lại để bỏ chọn | Click ô hợp lệ",
            20f,
            18f
        );

        float cardY = 400f;
        font.setColor(Color.WHITE);
        font.draw(batch, "THẺ HIỆN CÓ", 8f, cardY);

        List<ActionMode> availableActions =
            inputHandler.getAvailableModes();

        for (int index = 0; index < availableActions.size(); index++) {
            ActionMode available = availableActions.get(index);
            cardY -= 20f;

            font.setColor(
                available == inputHandler.getMode()
                    ? Color.YELLOW
                    : Color.LIGHT_GRAY
            );

            // Phím chọn theo chỉ số danh sách của phiên bản mới.
            font.draw(
                batch,
                "[" + index + "] " + available.label(),
                8f,
                cardY
            );
        }

        batch.end();
    }

    /** Giữ chiều rộng một ô, chiều cao theo đúng tỷ lệ ảnh. */
    private void drawPiece(
        Texture texture,
        Position position,
        BoardProjection projection
    ) {
        float width = projection.getTileSize();
        float height =
            width * texture.getHeight() / (float) texture.getWidth();

        batch.draw(
            texture,
            projection.getCellLeft(position.column()),
            projection.getCellBottom(position.row()),
            width,
            height
        );
    }

    public void renderRuntimeFailure(
        OrthographicCamera camera,
        String message
    ) {
        Objects.requireNonNull(camera, "camera must not be null");
        Objects.requireNonNull(message, "message must not be null");

        batch.setProjectionMatrix(camera.combined);
        batch.setColor(Color.WHITE);
        batch.begin();

        font.setColor(Color.RED);
        font.draw(
            batch,
            "BATTLE STOPPED - RUNTIME ERROR",
            20f,
            95f
        );

        font.setColor(Color.WHITE);
        font.draw(batch, message, 20f, 75f, 600f, 1, true);

        font.setColor(Color.LIGHT_GRAY);
        font.draw(
            batch,
            "Completed valid actions are retained. Restart or return to menu.",
            20f,
            55f
        );

        batch.end();
    }

    private void drawCenteredText(
        String text,
        float centerX,
        float centerY
    ) {
        glyphLayout.setText(font, text);

        font.draw(
            batch,
            text,
            centerX - glyphLayout.width / 2f,
            centerY + glyphLayout.height / 2f
        );
    }

    public void dispose() {
        lightTile.dispose();
        darkTile.dispose();
        knightTexture.dispose();
        rockTexture.dispose();
        enemyTextures.values().forEach(Texture::dispose);

        shapeRenderer.dispose();
        batch.dispose();
        font.dispose();
    }
}