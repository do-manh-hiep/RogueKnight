package rogueknight;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.OrthographicCamera;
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
import rogueknight.core.view.CrtPostProcessor;
import rogueknight.core.view.NavigationManager;
import rogueknight.data.BattleFactory;
import java.io.IOException;
import java.util.List;

/** Coordinates navigation, battle playback and CRT rendering. */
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

    @Override
    public void create() {
        camera = new OrthographicCamera();
        viewport = new FitViewport(VIRTUAL_WIDTH, VIRTUAL_HEIGHT, camera);
        camera.position.set(VIRTUAL_WIDTH / 2f, VIRTUAL_HEIGHT / 2f, 0f);
        projection = new BoardProjection(BOARD_ORIGIN_X, BOARD_ORIGIN_Y, TILE_SIZE);
        renderer = new BoardRenderer();
        navigation = new NavigationManager();
        crt = new CrtPostProcessor((int) VIRTUAL_WIDTH, (int) VIRTUAL_HEIGHT);
        viewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
        Gdx.graphics.setTitle("RogueKnight");
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.ESCAPE) {
                    navigation.togglePauseMenu();
                    return true;
                }
                if (keycode == Input.Keys.F1) {
                    navigation.openSettings();
                    return true;
                }
                if (navigation.isBlockingBattleInput() || playback == null
                    || runtimeFailure != null) return false;
                if (keycode == Input.Keys.EQUALS || keycode == Input.Keys.PLUS
                    || keycode == Input.Keys.NUMPAD_ADD) {
                    playback.faster();
                    return true;
                }
                if (keycode == Input.Keys.MINUS || keycode == Input.Keys.NUMPAD_SUBTRACT) {
                    playback.slower();
                    return true;
                }
                return false;
            }
        });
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
        if (Gdx.graphics.getWidth() <= 0 || Gdx.graphics.getHeight() <= 0) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.F6)) crt.toggle();
        touchPoint.set(Gdx.input.getX(), Gdx.input.getY(), 0f);
        viewport.unproject(touchPoint);
        float hoverX = touchPoint.x;
        float hoverY = touchPoint.y;
        if (navigation.isBlockingBattleInput()) {
            // A menu click must not also become a board action.
            try {
                if (playback != null && !playback.isPlaying()
                    && playback.model().result().isPresent()
                    && Gdx.input.isKeyJustPressed(Input.Keys.R)) {
                    navigation.restartCurrentBattle(this);
                } else if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
                    navigation.handleClick(hoverX, hoverY, this);
                }
            } catch (RuntimeException failure) {
                setupFailure = failure.getMessage() == null
                    ? "Không thể bắt đầu trận đấu." : failure.getMessage();
                Gdx.app.error("RogueKnight", "Battle setup failed", failure);
            }
        } else if (runtimeFailure == null && playback != null) {
            try {
                if (!playback.isPlaying()) {
                    processKeyboardInput();
                    processMouseInput(hoverX, hoverY);
                    List<BattleEvent> events = inputHandler.drainEvents();
                    playback.enqueue(events);
                }
                playback.update(Gdx.graphics.getDeltaTime());
                if (!playback.isPlaying()) {
                    playback.model().result().ifPresent(navigation::notifyBattleOutcome);
                }
            } catch (RuntimeException failure) {
                runtimeFailure = failure.getClass().getSimpleName() + ": "
                    + (failure.getMessage() == null
                        ? "Unexpected battle runtime failure" : failure.getMessage());
                playback.stop();
                Gdx.app.error("RogueKnight", "Battle stopped after runtime failure", failure);
            }
        }
        camera.update();
        crt.begin();
        try {
            if (navigation.currentScreen() == NavigationManager.Screen.BATTLE
                && inputHandler != null && playback != null) {
                renderer.setShowBoardCoordinates(navigation.showBoardCoords());
                renderer.render(camera, inputHandler, playback);
                if (!navigation.isBlockingBattleInput() && runtimeFailure == null) {
                    renderer.renderHover(camera, inputHandler, playback, hoverX, hoverY);
                }
                if (runtimeFailure != null && !navigation.isBlockingBattleInput()) {
                    renderer.renderRuntimeFailure(camera, runtimeFailure);
                }
            }
            renderer.renderNavigation(camera, navigation, hoverX, hoverY);
            if (setupFailure != null) renderer.renderSetupFailure(camera, setupFailure);
        } finally {
            crt.end(viewport);
        }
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

    private void processMouseInput(float worldX, float worldY) {
        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            inputHandler.handleWorldClick(worldX, worldY);
        }
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        Gdx.input.setInputProcessor(null);
        if (renderer != null) renderer.dispose();
        if (crt != null) crt.dispose();
    }
}
