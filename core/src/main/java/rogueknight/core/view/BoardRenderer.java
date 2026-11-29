package rogueknight.core.view;

import rogueknight.board.Position;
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

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

<<<<<<< HEAD
/**
 * Vẽ bàn cờ, quân cờ, highlight, tọa độ và thông tin trận đấu.
 */
=======
/** Renders the board, the playback projection, highlights, coordinates and HUD. */
>>>>>>> origin/main
public final class BoardRenderer {
    private final ShapeRenderer shapeRenderer = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final GlyphLayout glyphLayout = new GlyphLayout();

<<<<<<< HEAD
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
=======
    private final Color lightSquareColor = new Color(0.82f, 0.77f, 0.69f, 1f);
    private final Color darkSquareColor = new Color(0.48f, 0.40f, 0.33f, 1f);
    private final Color legalHighlightColor = new Color(0.2f, 0.85f, 0.35f, 0.45f);
    private final Color legalBorderColor = new Color(0.1f, 0.7f, 0.25f, 0.9f);
    private final Color selectedKnightColor = new Color(0.2f, 0.6f, 0.95f, 0.55f);
    private final Color rockTextColor = new Color(0.9f, 0.9f, 0.95f, 1f);
    private final Color enemyColor = new Color(0.85f, 0.25f, 0.25f, 0.95f);
    private final Color fallenKnightColor = new Color(0.8f, 0.2f, 0.2f, 1f);
    private final Color knightColor = new Color(0.1f, 0.95f, 1.0f, 1f);

    public BoardRenderer() {
        font.getData().setScale(1.0f);
    }

    public void render(
        OrthographicCamera camera,
        BoardInputHandler inputHandler,
        BattlePlayback playback
>>>>>>> origin/main
    ) {
        Objects.requireNonNull(camera, "camera must not be null");
        Objects.requireNonNull(inputHandler, "inputHandler must not be null");
        Objects.requireNonNull(playback, "playback must not be null");
        BattlePresentationModel presentation = playback.model();

        BoardProjection projection = inputHandler.getProjection();
        BattleViewSnapshot snapshot = inputHandler.getCurrentSnapshot();
<<<<<<< HEAD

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
=======
        Set<Position> legalMoves = playback.isPlaying()
            ? Set.of()
            : inputHandler.getHighlightTargets();
        rogueknight.core.view.BattleViewSnapshot.PresentationPiece knight = presentation.piece("knight").orElse(null);
        Position knightPos = knight != null ? knight.position() : snapshot.knightPosition();
        boolean knightAlive = knight != null && knight.hp() > 0;
        int knightHp = knight != null ? knight.hp() : 0;
        float tileSize = projection.getTileSize();

        shapeRenderer.setProjectionMatrix(camera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        for (int col = 0; col < Position.BOARD_SIZE; col++) {
            for (int row = 0; row < Position.BOARD_SIZE; row++) {
                shapeRenderer.setColor((col + row) % 2 != 0 ? lightSquareColor : darkSquareColor);
                shapeRenderer.rect(
                    projection.getCellLeft(col), projection.getCellBottom(row), tileSize, tileSize
>>>>>>> origin/main
                );
            }
        }

<<<<<<< HEAD
        batch.end();

        // 2. Vẽ highlight phía trên nền bàn cờ.
        shapeRenderer.setProjectionMatrix(camera.combined);

=======
>>>>>>> origin/main
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(
                GL20.GL_SRC_ALPHA,
                GL20.GL_ONE_MINUS_SRC_ALPHA
        );

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
<<<<<<< HEAD

        shapeRenderer.setColor(legalHighlightColor);
        for (BoardPosition position : legalMoves) {
=======
        shapeRenderer.setColor(legalHighlightColor);
        for (Position legalPos : legalMoves) {
>>>>>>> origin/main
            shapeRenderer.rect(
                    projection.getCellLeft(position.column()),
                    projection.getCellBottom(position.row()),
                    tileSize,
                    tileSize
            );
        }
<<<<<<< HEAD

        shapeRenderer.setColor(selectedKnightColor);
        shapeRenderer.rect(
=======
        shapeRenderer.setColor(selectedKnightColor);
        if (knightAlive) {
            shapeRenderer.rect(
>>>>>>> origin/main
                projection.getCellLeft(knightPos.column()),
                projection.getCellBottom(knightPos.row()),
                tileSize,
                tileSize
<<<<<<< HEAD
        );

        shapeRenderer.end();

        // Viền các ô hợp lệ và viền bàn cờ.
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(legalBorderColor);

        for (BoardPosition position : legalMoves) {
=======
            );
        }
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(legalBorderColor);
        for (Position legalPos : legalMoves) {
>>>>>>> origin/main
            shapeRenderer.rect(
                    projection.getCellLeft(position.column()) + 1,
                    projection.getCellBottom(position.row()) + 1,
                    tileSize - 2,
                    tileSize - 2
            );
        }
<<<<<<< HEAD

        shapeRenderer.setColor(Color.WHITE);
        shapeRenderer.rect(
                projection.getOriginX(),
                projection.getOriginY(),
                projection.getBoardWidth(),
                projection.getBoardHeight()
=======
        shapeRenderer.setColor(Color.WHITE);
        shapeRenderer.rect(
            projection.getOriginX(), projection.getOriginY(),
            projection.getBoardWidth(), projection.getBoardHeight()
>>>>>>> origin/main
        );
        shapeRenderer.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

<<<<<<< HEAD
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
=======
        batch.setProjectionMatrix(camera.combined);
        batch.begin();

        font.setColor(Color.WHITE);
        for (int col = 0; col < Position.BOARD_SIZE; col++) {
            String label = String.valueOf((char) ('a' + col));
            float x = projection.getCellCenterX(col) - 4;
            font.draw(batch, label, x, projection.getOriginY() - 8);
            font.draw(batch, label, x, projection.getOriginY() + projection.getBoardHeight() + 18);
        }
        for (int row = 0; row < Position.BOARD_SIZE; row++) {
            String label = String.valueOf(row + 1);
            float y = projection.getCellCenterY(row) + 5;
            font.draw(batch, label, projection.getOriginX() - 18, y);
            font.draw(batch, label, projection.getOriginX() + projection.getBoardWidth() + 8, y);
        }

        font.setColor(rockTextColor);
        for (Position rockPos : snapshot.rocks()) {
            drawCenteredText("[ROCK]", projection.getCellCenterX(rockPos.column()), projection.getCellCenterY(rockPos.row()));
        }

        for (rogueknight.core.view.BattleViewSnapshot.PresentationPiece piece : presentation.piecesById().values()) {
            Position position = piece.position();
            float centerX = projection.getCellCenterX(position.column());
            float centerY = projection.getCellCenterY(position.row());
            if ("knight".equals(piece.id())) {
                if (piece.hp() > 0) {
                    font.setColor(knightColor);
                    drawCenteredText(">>> KNIGHT <<<", centerX, centerY + 8);
                    drawCenteredText("(" + position.toNotation() + ")", centerX, centerY - 8);
                } else {
                    font.setColor(fallenKnightColor);
                    drawCenteredText("[FALLEN]", centerX, centerY);
                }
            } else {
                font.setColor(enemyColor);
                String label = "[" + piece.type().name() + " " + piece.hp() + "HP]";
                drawCenteredText(label, centerX, centerY);
            }
        }
        if (!knightAlive && knight == null) {
            font.setColor(fallenKnightColor);
            drawCenteredText("[FALLEN]", projection.getCellCenterX(knightPos.column()), projection.getCellCenterY(knightPos.row()));
            drawCenteredText("(" + knightPos.toNotation() + ")", projection.getCellCenterX(knightPos.column()), projection.getCellCenterY(knightPos.row()) - 8);
        }

        font.setColor(Color.YELLOW);
        font.draw(batch, "RogueKnight", 20, 465);

        font.setColor(Color.WHITE);
        String headerInfo = "Turn " + presentation.globalTurn()
            + " | Knight: " + (knightAlive ? knightPos.toNotation() : "DEAD")
            + " | Knight HP: " + knightHp
            + " | " + presentation.result().map(result -> result.name()).orElse("ONGOING")
            + " | Playback: " + playback.speedLabel() + " (- / +)";
        font.draw(batch, headerInfo, 20, 425);


        font.setColor(Color.CYAN);
        font.draw(batch, "Thông báo: " + inputHandler.getFeedbackMessage(), 20, 35);
        font.setColor(Color.LIGHT_GRAY);
        font.draw(batch, "[0] Wait | [1] Move / Attack | [2+] Equipment | Bấm lại để bỏ chọn | Click ô hợp lệ để thực hiện", 20, 18);

>>>>>>> origin/main
        float cardY = 400f;

        font.setColor(Color.WHITE);
<<<<<<< HEAD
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
=======
        font.draw(batch, "ACTIONS", 8, cardY);
        java.util.List<ActionMode> availableActions = inputHandler.getAvailableModes();
        for (int index = 0; index < availableActions.size(); index++) {
            ActionMode available = availableActions.get(index);
            cardY -= 20f;
            font.setColor(available == inputHandler.getMode() ? Color.YELLOW : Color.LIGHT_GRAY);
            font.draw(batch, "[" + index + "] " + available.label(), 8, cardY);
>>>>>>> origin/main
        }

        batch.end();
    }

<<<<<<< HEAD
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
=======
    /** Displays a fail-stop runtime state; no further battle input or playback is accepted. */
    public void renderRuntimeFailure(OrthographicCamera camera, String message) {
        Objects.requireNonNull(camera, "camera must not be null");
        Objects.requireNonNull(message, "message must not be null");
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        font.setColor(Color.RED);
        font.draw(batch, "BATTLE STOPPED - RUNTIME ERROR", 20, 95);
        font.setColor(Color.WHITE);
        font.draw(batch, message, 20, 75, 600, 1, true);
        font.setColor(Color.LIGHT_GRAY);
        font.draw(batch, "Completed valid actions are retained. Restart or return to menu.", 20, 55);
        batch.end();
    }

    private void drawCenteredText(String text, float centerX, float centerY) {
>>>>>>> origin/main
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