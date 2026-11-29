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
import rogueknight.core.input.BattleControllerAdapter;
import rogueknight.core.input.BattleControllerPort;
import rogueknight.core.input.BoardInputHandler;
import rogueknight.core.view.BattlePlayback;
import rogueknight.core.view.BattlePresentationModel;
import rogueknight.core.view.BoardProjection;
import rogueknight.core.view.BoardRenderer;
import rogueknight.core.view.CrtPostProcessor;
import rogueknight.data.BattleFactory;

import java.io.IOException;
import java.util.List;

/** Desktop application entry point and presentation playback coordinator. */
public class Main extends ApplicationAdapter {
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
    private String runtimeFailure;

    @Override
    public void create() {
        camera = new OrthographicCamera();
        viewport = new FitViewport(
            VIRTUAL_WIDTH,
            VIRTUAL_HEIGHT,
            camera
        );

        camera.position.set(
            VIRTUAL_WIDTH / 2f,
            VIRTUAL_HEIGHT / 2f,
            0f
        );

        projection = new BoardProjection(
            BOARD_ORIGIN_X,
            BOARD_ORIGIN_Y,
            TILE_SIZE
        );

        try {
            controller = new BattleControllerAdapter(
                new BattleFactory().createMap01Controller(
                    rogueknight.battle.EquipmentState.EquipmentType.CANNON_MOVEMENT,
                    rogueknight.battle.EquipmentState.EquipmentType.DIAGONAL_SKEWER,
                    new EnemyAI()
                )
            );
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalStateException(
                "Không thể khởi tạo trận Map01",
                exception
            );
        }

        inputHandler = new BoardInputHandler(projection, controller);

        playback = new BattlePlayback(
            BattlePresentationModel.from(
                inputHandler.getCurrentSnapshot()
            ),
            0.18f
        );

        renderer = new BoardRenderer();

        crt = new CrtPostProcessor(
            (int) VIRTUAL_WIDTH,
            (int) VIRTUAL_HEIGHT
        );

        viewport.update(
            Gdx.graphics.getWidth(),
            Gdx.graphics.getHeight(),
            true
        );

        Gdx.graphics.setTitle("RogueKnight");

        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.EQUALS
                    || keycode == Input.Keys.PLUS
                    || keycode == Input.Keys.NUMPAD_ADD) {
                    playback.faster();
                    return true;
                }

                if (keycode == Input.Keys.MINUS
                    || keycode == Input.Keys.NUMPAD_SUBTRACT) {
                    playback.slower();
                    return true;
                }

                return false;
            }
        });
    }

    @Override
    public void render() {
        if (Gdx.graphics.getWidth() <= 0
            || Gdx.graphics.getHeight() <= 0) {
            return;
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.F6)) {
            crt.toggle();
        }

        if (runtimeFailure == null) {
            try {
                // Chỉ nhận action mới khi playback trước đã kết thúc.
                if (!playback.isPlaying()) {
                    processKeyboardInput();
                    processMouseInput();

                    List<BattleEvent> events =
                        inputHandler.drainEvents();

                    playback.enqueue(events);
                }

                playback.update(Gdx.graphics.getDeltaTime());
            } catch (RuntimeException failure) {
                // Dừng vòng xử lý trận, giữ lại các action đã hợp lệ.
                runtimeFailure =
                    failure.getClass().getSimpleName()
                    + ": "
                    + (failure.getMessage() == null
                        ? "Unexpected battle runtime failure"
                        : failure.getMessage());

                playback.stop();

                Gdx.app.error(
                    "RogueKnight",
                    "Battle stopped after runtime failure",
                    failure
                );
            }
        }

        camera.update();

        // Vẽ cả trận và thông báo lỗi vào framebuffer của CRT.
        crt.begin();
        try {
            renderer.render(camera, inputHandler, playback);

            if (runtimeFailure != null) {
                renderer.renderRuntimeFailure(
                    camera,
                    runtimeFailure
                );
            }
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
                || Gdx.input.isKeyJustPressed(
                    Input.Keys.NUMPAD_0 + index
                )) {
                inputHandler.selectAction(index);
                break;
            }
        }
    }

    private void processMouseInput() {
        if (!Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            return;
        }

        touchPoint.set(
            Gdx.input.getX(),
            Gdx.input.getY(),
            0f
        );

        viewport.unproject(touchPoint);

        inputHandler.handleWorldClick(
            touchPoint.x,
            touchPoint.y
        );
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        Gdx.input.setInputProcessor(null);

        if (renderer != null) {
            renderer.dispose();
        }

        if (crt != null) {
            crt.dispose();
        }
    }
}