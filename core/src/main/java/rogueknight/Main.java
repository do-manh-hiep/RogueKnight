package rogueknight;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import rogueknight.action.BattleEvent;
import rogueknight.ai.EnemyAI;
import rogueknight.battle.EquipmentState.EquipmentType;
import rogueknight.core.input.BattleControllerAdapter;
import rogueknight.core.input.BattleControllerPort;
import rogueknight.core.input.BoardInputHandler;
import rogueknight.core.view.BattlePlayback;
import rogueknight.core.view.BattlePresentationModel;
import rogueknight.core.view.BoardProjection;
import rogueknight.core.view.BoardRenderer;
import rogueknight.core.view.NavigationManager;
import rogueknight.data.BattleFactory;
import java.io.IOException;
import java.util.List;

/** Desktop application entry point, screen navigation coordinator, and battle loop. */
public class Main extends ApplicationAdapter implements NavigationManager.Actions {
    public static final float VIRTUAL_WIDTH = 640f;
    public static final float VIRTUAL_HEIGHT = 480f;
    public static final float TILE_SIZE = 48f;
    public static final float BOARD_ORIGIN_X = 128f;
    public static final float BOARD_ORIGIN_Y = 48f;
    private OrthographicCamera camera;
    private Viewport viewport;
    private final Vector3 touchPoint = new Vector3();
    private BoardProjection projection;
    private BattleControllerPort controller;
    private BoardInputHandler inputHandler;
    private BoardRenderer renderer;
    private BattlePlayback playback;
    private CrtPostProcessor crt;
    private NavigationManager navigation;
    private String runtimeFailure;
    private String setupFailure;
    private EquipmentType equippedFirst = EquipmentType.CANNON_MOVEMENT;
    private EquipmentType equippedSecond = EquipmentType.DIAGONAL_SKEWER;

    private NavigationManager navigation;
    private ShapeRenderer navShapeRenderer;
    private SpriteBatch navBatch;
    private BitmapFont navFont;

    private EquipmentType equippedFirst = EquipmentType.CANNON_MOVEMENT;
    private EquipmentType equippedSecond = EquipmentType.DIAGONAL_SKEWER;

    @Override
    public void create() {
        camera = new OrthographicCamera();
        viewport = new FitViewport(VIRTUAL_WIDTH, VIRTUAL_HEIGHT, camera);
        camera.position.set(VIRTUAL_WIDTH / 2f, VIRTUAL_HEIGHT / 2f, 0f);
        projection = new BoardProjection(BOARD_ORIGIN_X, BOARD_ORIGIN_Y, TILE_SIZE);
        renderer = new BoardRenderer();
        navigation = new NavigationManager();
        navShapeRenderer = new ShapeRenderer();
        navBatch = new SpriteBatch();
        navFont = new BitmapFont();

        initBattle(equippedFirst, equippedSecond);

        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.ESCAPE) {
                    navigation.togglePauseMenu();
                    return true;
                }
                if (navigation.isBlockingBattleInput()) {
                    return false;
                }
                if (keycode == Input.Keys.EQUALS
                    || keycode == Input.Keys.PLUS
                    || keycode == Input.Keys.NUMPAD_ADD) {
                    playback.faster();
                    navigation.syncPlaybackSpeed(playback.speed());
                    return true;
                }
                if (keycode == Input.Keys.MINUS || keycode == Input.Keys.NUMPAD_SUBTRACT) {
                    playback.slower();
                    navigation.syncPlaybackSpeed(playback.speed());
                    return true;
                }
                return false;
            }
        });
    }

    private void initBattle(EquipmentType first, EquipmentType second) {
        this.equippedFirst = first;
        this.equippedSecond = second;
        this.runtimeFailure = null;
        try {
            controller = new BattleControllerAdapter(
                new BattleFactory().createMap01Controller(first, second, new EnemyAI())
            );
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalStateException("Khong the khoi tao tran tren Map01", exception);
        }

        inputHandler = new BoardInputHandler(projection, controller);
        playback = new BattlePlayback(
            BattlePresentationModel.from(inputHandler.getCurrentSnapshot()),
            0.18f
        );
        playback.setSpeed(navigation.playbackSpeed());
    }

    @Override
    public void startBattle(EquipmentType first, EquipmentType second) {
        initBattle(first, second);
    }

    @Override
    public void restartBattle() {
        initBattle(equippedFirst, equippedSecond);
    }

    @Override
    public void applyPlaybackSpeed(BattlePlayback.Speed speed) {
        if (playback != null && speed != null) {
            playback.setSpeed(speed);
        }
    }

    @Override
    public void exitGame() {
        Gdx.app.exit();
    }

    @Override
    public void startBattle(EquipmentType first, EquipmentType second) {
        try {
            BattleControllerPort nextController = new BattleControllerAdapter(
                new BattleFactory().createMap01Controller(first, second, new EnemyAI()));
            BoardInputHandler nextInput = new BoardInputHandler(projection, nextController);
            BattlePlayback nextPlayback = new BattlePlayback(
                BattlePresentationModel.from(nextInput.getCurrentSnapshot()),
                navigation.playbackStepSeconds());
            // Replace the battle only after initialization succeeds.
            if (playback != null) playback.stop();
            controller = nextController;
            inputHandler = nextInput;
            playback = nextPlayback;
            equippedFirst = first;
            equippedSecond = second;
            runtimeFailure = null;
            setupFailure = null;
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalStateException("Không thể khởi tạo Map01: "
                + exception.getMessage(), exception);
        }
    }

    @Override
    public void restartBattle() {
        startBattle(equippedFirst, equippedSecond);
    }

    @Override
    public void applyPlaybackSpeed(float stepSeconds) {
        if (playback != null) playback.setNormalInterval(stepSeconds);
    }

    @Override
    public void exitGame() {
        Gdx.app.exit();
    }

    @Override
    public void render() {
        touchPoint.set(Gdx.input.getX(), Gdx.input.getY(), 0);
        viewport.unproject(touchPoint);
        float hoverX = touchPoint.x;
        float hoverY = touchPoint.y;

        if (navigation.currentScreen() == NavigationManager.Screen.BATTLE) {
            if (runtimeFailure == null && !navigation.isBlockingBattleInput()) {
                try {
                    if (!playback.isPlaying()) {
                        processKeyboardInput();
                        processMouseInput();
                        List<rogueknight.action.BattleEvent> events = inputHandler.drainEvents();
                        playback.enqueue(events);
                    }
                    playback.update(Gdx.graphics.getDeltaTime());
                    if (!playback.isPlaying()) {
                        playback.model().result().ifPresent(navigation::notifyBattleOutcome);
                    }
                } catch (RuntimeException failure) {
                    runtimeFailure = failure.getClass().getSimpleName() + ": "
                        + (failure.getMessage() == null ? "Unexpected battle runtime failure" : failure.getMessage());
                    playback.stop();
                    Gdx.app.error("RogueKnight", "Battle stopped after runtime failure", failure);
                }
            } else if (navigation.isBlockingBattleInput() && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
                navigation.handleClick(hoverX, hoverY, this);
            }
        } else if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            navigation.handleClick(hoverX, hoverY, this);
        }

        ScreenUtils.clear(0.08f, 0.09f, 0.13f, 1f);
        viewport.apply();
        camera.update();

        if (navigation.currentScreen() == NavigationManager.Screen.BATTLE) {
            renderer.render(camera, inputHandler, playback, hoverX, hoverY, navigation.showBoardCoords());
            if (runtimeFailure != null) renderer.renderRuntimeFailure(camera, runtimeFailure);
        }
        navigation.render(camera, navShapeRenderer, navBatch, navFont, hoverX, hoverY);
    }

    private void processKeyboardInput() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
            || Gdx.input.isKeyJustPressed(Input.Keys.W)) {
            inputHandler.selectAction(0);
            return;
        }
        for (int index = 0; index <= 9; index++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_0 + index)
                || Gdx.input.isKeyJustPressed(Input.Keys.NUMPAD_0 + index)) {
                inputHandler.selectAction(index);
                break;
            }
        }
    }

    private void processMouseInput() {
        if (!Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) return;
        touchPoint.set(Gdx.input.getX(), Gdx.input.getY(), 0);
        viewport.unproject(touchPoint);
        String hudAction = renderer.handleHudClickAction(touchPoint.x, touchPoint.y, inputHandler);
        if ("HUD_MENU".equals(hudAction)) {
            navigation.togglePauseMenu();
            return;
        }
        if ("HUD_ACTION".equals(hudAction)) {
            return;
        }
        inputHandler.handleWorldClick(touchPoint.x, touchPoint.y);
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        Gdx.input.setInputProcessor(null);
        if (renderer != null) renderer.dispose();
        if (navShapeRenderer != null) navShapeRenderer.dispose();
        if (navBatch != null) navBatch.dispose();
        if (navFont != null) navFont.dispose();
    }
}