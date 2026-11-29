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
import rogueknight.core.input.ActionMode;
import rogueknight.core.input.BoardInputHandler;
import rogueknight.core.input.FixtureBattleController;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Vẽ bàn cờ, quân cờ, highlight, tọa độ và thông tin trận đấu.
 */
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
            BoardInputHandler inputHandler
    ) {
        Objects.requireNonNull(camera, "camera must not be null");
        Objects.requireNonNull(inputHandler, "inputHandler must not be null");

        BoardProjection projection = inputHandler.getProjection();
        BattleViewSnapshot snapshot = inputHandler.getCurrentSnapshot();

        // Theo repo: highlight mục tiêu của chế độ đang chọn.
        Set<BoardPosition> legalMoves = inputHandler.getHighlightTargets();

        BoardPosition knightPos = snapshot.knightPosition();
        float tileSize = projection.getTileSize();

        // 1. Vẽ nền bàn cờ bằng hai ảnh tile.
        batch.setProjectionMatrix(camera.combined);
        batch.setColor(Color.WHITE);
        batch.begin();

        for (int col = 0; col < BoardPosition.BOARD_SIZE; col++) {
            for (int row = 0; row < BoardPosition.BOARD_SIZE; row++) {
                boolean isLight = (col + row) % 2 != 0;
                Texture tile = isLight ? lightTile : darkTile;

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

        // 2. Vẽ highlight phía trên nền bàn cờ.
        shapeRenderer.setProjectionMatrix(camera.combined);

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(
                GL20.GL_SRC_ALPHA,
                GL20.GL_ONE_MINUS_SRC_ALPHA
        );

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);

        shapeRenderer.setColor(legalHighlightColor);
        for (BoardPosition position : legalMoves) {
            shapeRenderer.rect(
                    projection.getCellLeft(position.column()),
                    projection.getCellBottom(position.row()),
                    tileSize,
                    tileSize
            );
        }

        shapeRenderer.setColor(selectedKnightColor);
        shapeRenderer.rect(
                projection.getCellLeft(knightPos.column()),
                projection.getCellBottom(knightPos.row()),
                tileSize,
                tileSize
        );

        shapeRenderer.end();

        // Viền các ô hợp lệ và viền bàn cờ.
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(legalBorderColor);

        for (BoardPosition position : legalMoves) {
            shapeRenderer.rect(
                    projection.getCellLeft(position.column()) + 1,
                    projection.getCellBottom(position.row()) + 1,
                    tileSize - 2,
                    tileSize - 2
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

        // 3. Vẽ quân cờ, tọa độ và thông tin.
        batch.setColor(Color.WHITE);
        batch.begin();

        font.setColor(Color.WHITE);

        for (int col = 0; col < BoardPosition.BOARD_SIZE; col++) {
            String label = String.valueOf((char) ('a' + col));
            float x = projection.getCellCenterX(col) - 4;

            font.draw(batch, label, x, projection.getOriginY() - 8);
            font.draw(
                    batch,
                    label,
                    x,
                    projection.getOriginY()
                            + projection.getBoardHeight() + 18
            );
        }

        for (int row = 0; row < BoardPosition.BOARD_SIZE; row++) {
            String label = String.valueOf(row + 1);
            float y = projection.getCellCenterY(row) + 5;

            font.draw(batch, label, projection.getOriginX() - 18, y);
            font.draw(
                    batch,
                    label,
                    projection.getOriginX()
                            + projection.getBoardWidth() + 8,
                    y
            );
        }

        for (BoardPosition position : snapshot.rocks()) {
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

        snapshot.enemyPieces().forEach((position, name) -> {
            Texture texture = enemyTextures.get(
                    name.toUpperCase(Locale.ROOT)
            );

            if (texture != null) {
                drawPiece(texture, position, projection);
            } else {
                font.setColor(Color.RED);
                drawCenteredText(
                        "[" + name + "]",
                        projection.getCellCenterX(position.column()),
                        projection.getCellCenterY(position.row())
                );
            }
        });

        boolean isKnightDead = snapshot.statusMessage().contains("DEAD");

        if (isKnightDead) {
            font.setColor(Color.RED);
            drawCenteredText(
                    "[FALLEN]",
                    projection.getCellCenterX(knightPos.column()),
                    projection.getCellCenterY(knightPos.row())
            );
        } else {
            drawPiece(knightTexture, knightPos, projection);
        }

        font.setColor(Color.YELLOW);
        font.draw(
                batch,
                "RogueKnight - T-02.02: Click và thấy Knight di chuyển",
                20,
                465
        );

        if (snapshot.isFixtureDemo()) {
            font.setColor(Color.ORANGE);
            font.draw(
                    batch,
                    FixtureBattleController.DEMO_LABEL,
                    20,
                    445
            );
        }

        font.setColor(Color.WHITE);
        String headerInfo = !snapshot.statusMessage().isBlank()
                ? snapshot.statusMessage()
                : "Turn: " + snapshot.globalTurn()
                        + "  |  Vị trí Knight: " + knightPos.notation();

        font.draw(batch, headerInfo, 20, 425);

        font.setColor(Color.CYAN);
        font.draw(
                batch,
                "Thông báo: " + inputHandler.getFeedbackMessage(),
                20,
                35
        );

        font.setColor(Color.LIGHT_GRAY);
        font.draw(
                batch,
                "Bấm phím số của thẻ để chọn, bấm lại để hủy"
                        + " | Click ô viền xanh lá để thực hiện",
                20,
                18
        );

        // Theo repo: hiển thị các chế độ hiện có.
        // Trang bị chỉ xuất hiện khi đang sở hữu và còn charge.
        float cardY = 400f;

        font.setColor(Color.WHITE);
        font.draw(batch, "THẺ HIỆN CÓ", 8f, cardY);

        for (ActionMode available : inputHandler.getAvailableModes()) {
            cardY -= 20f;

            font.setColor(
                    available == inputHandler.getMode()
                            ? Color.YELLOW
                            : Color.LIGHT_GRAY
            );

            font.draw(
                    batch,
                    "[" + available.key() + "] " + available.label(),
                    8f,
                    cardY
            );
        }

        batch.end();
    }

    private void drawPiece(
            Texture texture,
            BoardPosition position,
            BoardProjection projection
    ) {
        float width = projection.getTileSize();
        float height = width * texture.getHeight()
                / (float) texture.getWidth();

        batch.draw(
                texture,
                projection.getCellLeft(position.column()),
                projection.getCellBottom(position.row()),
                width,
                height
        );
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