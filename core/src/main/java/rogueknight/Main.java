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
import rogueknight.core.audio.GameAudio;
import rogueknight.ai.EnemyAI;
import rogueknight.battle.EquipmentState.EquipmentType;
import rogueknight.data.dto.BalanceData.Difficulty;
import rogueknight.core.input.BattleControllerAdapter;
import rogueknight.core.input.BattleControllerPort;
import rogueknight.core.input.BoardInputHandler;
import rogueknight.core.view.BattlePlayback;
import rogueknight.core.view.BattlePresentationModel;
import rogueknight.core.view.BoardProjection;
import rogueknight.core.view.BoardRenderer;
import rogueknight.core.view.CrtPostProcessor;
import rogueknight.core.view.NavigationManager;
import rogueknight.core.view.Screenshots;
import rogueknight.core.view.UiTour;
import rogueknight.data.BattleFactory;
import rogueknight.core.audio.BackgroundMusic;
import java.io.IOException;
import java.util.List;

/** Coordinates navigation, battle playback and CRT rendering. */
public class Main extends ApplicationAdapter implements NavigationManager.Actions, UiTour.Host {
    public static final float VIRTUAL_WIDTH = 640f;
    public static final float VIRTUAL_HEIGHT = 480f;
    public static final float TILE_SIZE = 52f;
    public static final float BOARD_ORIGIN_X = 112f;
    /** Leaves room above row 8 for piece heads and activation badges below the top bar. */
    public static final float BOARD_ORIGIN_Y = 16f;
    /** System property: directory for the scripted UI screenshot tour (see lwjgl3 task uiTour). */
    public static final String UI_TOUR_PROPERTY = "rogueknight.uiTour";
    private OrthographicCamera camera;
    private Viewport viewport;
    private final Vector3 touchPoint = new Vector3();
    private BoardProjection projection;
    private BoardInputHandler inputHandler;
    private BoardRenderer renderer;
    private BattlePlayback playback;
    private CrtPostProcessor crt;
    private GameAudio audio;
    private BackgroundMusic music;
    private NavigationManager navigation;
    private UiTour tour;
    private boolean screenshotRequested;
    private String runtimeFailure;
    private String setupFailure;
    private EquipmentType equippedFirst = EquipmentType.CANNON_MOVEMENT;
    private EquipmentType equippedSecond = EquipmentType.DIAGONAL_SKEWER;
    private Difficulty selectedDifficulty = Difficulty.NORMAL;
    private static final List<String> MAP_SEQUENCE = List.of("map01", "map02", "map03", "map04", "map05");
    private int currentMapIndex;

    @Override
    public void create() {
        camera = new OrthographicCamera();
        viewport = new FitViewport(VIRTUAL_WIDTH, VIRTUAL_HEIGHT, camera);
        camera.position.set(VIRTUAL_WIDTH / 2f, VIRTUAL_HEIGHT / 2f, 0f);
        projection = new BoardProjection(BOARD_ORIGIN_X, BOARD_ORIGIN_Y, TILE_SIZE);
        renderer = new BoardRenderer();
        navigation = new NavigationManager();
        audio = new GameAudio();
        music = new BackgroundMusic();
        navigation.setOnButtonClick(audio::playUiClick);
        warmUpBattleLogic();
        crt = new CrtPostProcessor((int) VIRTUAL_WIDTH, (int) VIRTUAL_HEIGHT);
        viewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
        Gdx.graphics.setTitle("RogueKnight");
        String tourDir = System.getProperty(UI_TOUR_PROPERTY);
        if (tourDir != null && !tourDir.isBlank()) tour = new UiTour(tourDir);
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (tour != null) return false;
                if (keycode == Input.Keys.F12) {
                    screenshotRequested = true;
                    return true;
                }
                if (navigation.activeOverlay() == NavigationManager.Overlay.TUTORIAL) {
                    // The battle guide is a scrollable list (issue #28).
                    float step = switch (keycode) {
                        case Input.Keys.UP -> -32f;
                        case Input.Keys.DOWN -> 32f;
                        case Input.Keys.PAGE_UP -> -240f;
                        case Input.Keys.PAGE_DOWN -> 240f;
                        default -> 0f;
                    };
                    if (step != 0f) {
                        navigation.scrollGuide(step);
                        return true;
                    }
                }
                if (keycode == Input.Keys.ESCAPE) {
                    navigation.togglePauseMenu();
                    audio.playUiClick();
                    return true;
                }
                if (keycode == Input.Keys.F1) {
                    navigation.openSettings();
                    audio.playUiClick();
                    return true;
                }
                if (keycode == Input.Keys.SLASH
                    && (Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
                        || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT))
                    && navigation.currentScreen() == NavigationManager.Screen.BATTLE
                    && navigation.activeOverlay() == NavigationManager.Overlay.NONE) {
                    navigation.openTutorial();
                    audio.playUiClick();
                    return true;
                }
                if (navigation.isBlockingBattleInput() || playback == null
                    || runtimeFailure != null) return false;
                if (keycode == Input.Keys.EQUALS || keycode == Input.Keys.PLUS
                    || keycode == Input.Keys.NUMPAD_ADD) {
                    playback.faster();
                    navigation.setOperationsSpeed(playback.speed());
                    return true;
                }
                if (keycode == Input.Keys.MINUS || keycode == Input.Keys.NUMPAD_SUBTRACT) {
                    playback.slower();
                    navigation.setOperationsSpeed(playback.speed());
                    return true;
                }
                return false;
            }

            @Override
            public boolean scrolled(float amountX, float amountY) {
                if (tour != null || navigation.activeOverlay() != NavigationManager.Overlay.TUTORIAL) return false;
                navigation.scrollGuide(amountY * 36f);
                return true;
            }
        });
    }

    @Override
    public void startBattle(EquipmentType first, EquipmentType second, Difficulty difficulty) {
        equippedFirst = first;
        equippedSecond = second;
        selectedDifficulty = difficulty;
        currentMapIndex = 0;
        startCurrentMap();
    }

    /** Recreates the current map and resets every battle-owned state from its JSON definition. */
    private void startCurrentMap() {
        String mapId = MAP_SEQUENCE.get(currentMapIndex);
        try {
            BattleControllerPort nextController = new BattleControllerAdapter(
                new BattleFactory().createController(mapId, equippedFirst, equippedSecond, selectedDifficulty, new EnemyAI()));
            BoardInputHandler nextInput = new BoardInputHandler(projection, nextController);
            BattlePlayback nextPlayback = new BattlePlayback(
                BattlePresentationModel.from(nextInput.getCurrentSnapshot()),
                navigation.playbackStepSeconds());
            nextPlayback.setOnSoundCue(audio::playCue);
            if (playback != null) playback.stop();
            audio.resetBattle();
            music.restartBattleTrack();
            inputHandler = nextInput;
            playback = nextPlayback;
            playback.setSpeed(navigation.operationsSpeed());
            runtimeFailure = null;
            setupFailure = null;
            fade = 1f;
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalStateException("Could not create " + mapId + ": "
                + exception.getMessage(), exception);
        }
    }

    @Override
    public void restartBattle() {
        startCurrentMap();
    }

    @Override
    public void applyOperationsSpeed(BattlePlayback.Speed speed) {
        if (playback != null) playback.setSpeed(speed);
    }

    @Override
    public void exitGame() {
        Gdx.app.exit();
    }

    private NavigationManager.Screen lastScreen = NavigationManager.Screen.MAIN_MENU;
    private float fade;

    /**
     * Plays a throw-away Map01 battle for a few turns at startup so class loading and JIT compilation of the
     * rules and enemy AI happen here, not as a hitch on the player's first click or turn.
     */
    private void warmUpBattleLogic() {
        long start = System.nanoTime();
        try {
            BattleControllerPort warmController = new BattleControllerAdapter(new BattleFactory().createMap01Controller(
                EquipmentType.CANNON_MOVEMENT, EquipmentType.DIAGONAL_SKEWER, new EnemyAI()));
            BoardInputHandler warmInput = new BoardInputHandler(projection, warmController);
            BattlePlayback warmPlayback = new BattlePlayback(
                BattlePresentationModel.from(warmInput.getCurrentSnapshot()), 0.18f);
            for (rogueknight.core.input.ActionMode mode : warmInput.getAvailableModes()) {
                warmController.legalTargets("knight", mode);
            }
            for (int turn = 0; turn < 8 && warmInput.getAvailableModes().contains(rogueknight.core.input.ActionMode.WAIT); turn++) {
                warmInput.selectMode(rogueknight.core.input.ActionMode.WAIT);
                warmPlayback.enqueue(warmInput.drainEvents());
                warmPlayback.update(10f); // apply every event (Normal speed, large step) through the animator
            }
        } catch (IOException | RuntimeException failure) {
            Gdx.app.error("RogueKnight", "Warm-up skipped", failure);
        }
        Gdx.app.log("RogueKnight", String.format(java.util.Locale.ROOT, "Battle logic warmed up in %.0fms",
            (System.nanoTime() - start) / 1e6));
    }

    // Frame timing probe, enabled with -Drogueknight.perf=true (see lwjgl3 task perfTour).
    private final boolean perf = Boolean.getBoolean("rogueknight.perf");
    private long perfWindowStart;
    private int perfFrames;
    private float perfWorstFrameMs;
    private double perfCpuMsTotal;
    private double perfCpuMsWorst;

    @Override
    public void render() {
        long cpuStart = System.nanoTime();
        renderFrame();
        if (perf) recordFrame(cpuStart);
    }

    private void recordFrame(long cpuStart) {
        long now = System.nanoTime();
        double cpuMs = (now - cpuStart) / 1e6;
        perfFrames++;
        perfCpuMsTotal += cpuMs;
        perfCpuMsWorst = Math.max(perfCpuMsWorst, cpuMs);
        perfWorstFrameMs = Math.max(perfWorstFrameMs, Gdx.graphics.getDeltaTime() * 1000f);
        if (cpuMs > 12.0) {
            Gdx.app.log("Perf", String.format(java.util.Locale.ROOT, "slow frame %.1fms screen=%s overlay=%s pending=%d",
                cpuMs, navigation.currentScreen(), navigation.activeOverlay(),
                playback == null ? -1 : playback.pendingEventCount()));
        }
        if (perfWindowStart == 0L) perfWindowStart = now;
        if (now - perfWindowStart >= 2_000_000_000L) {
            Gdx.app.log("Perf", String.format(java.util.Locale.ROOT,
                "fps=%d frames=%d worstFrame=%.1fms cpuAvg=%.2fms cpuWorst=%.2fms",
                Gdx.graphics.getFramesPerSecond(), perfFrames, perfWorstFrameMs,
                perfCpuMsTotal / perfFrames, perfCpuMsWorst));
            perfWindowStart = now;
            perfFrames = 0;
            perfWorstFrameMs = 0f;
            perfCpuMsTotal = 0;
            perfCpuMsWorst = 0;
        }
    }

    private void renderFrame() {
        if (Gdx.graphics.getWidth() <= 0 || Gdx.graphics.getHeight() <= 0) return;
        float delta = Math.min(Gdx.graphics.getDeltaTime(), 0.1f);
        renderer.tick(delta);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F6)) crt.toggle();
        touchPoint.set(Gdx.input.getX(), Gdx.input.getY(), 0f);
        viewport.unproject(touchPoint);
        float hoverX = touchPoint.x;
        float hoverY = touchPoint.y;
        if (tour != null) {
            tour.beforeFrame(this);
            hoverX = tour.pointerX();
            hoverY = tour.pointerY();
        }
        // During the scripted tour real mouse/keyboard input is ignored so the script stays deterministic.
        boolean liveInput = tour == null;
        if (navigation.isBlockingBattleInput()) {
            try {
                if (liveInput && playback != null && !playback.isAnimating()
                    && playback.model().result().isPresent()
                    && Gdx.input.isKeyJustPressed(Input.Keys.R)) {
                    navigation.restartCurrentBattle(this);
                } else if (liveInput && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
                    click(hoverX, hoverY);
                }
            } catch (RuntimeException failure) {
                setupFailure = failure.getMessage() == null
                    ? "Could not start the battle." : failure.getMessage();
                Gdx.app.error("RogueKnight", "Battle setup failed", failure);
            }
        } else if (runtimeFailure == null && playback != null) {
            try {
                if (!playback.isAnimating()) {
                    if (liveInput) {
                        processKeyboardInput();
                        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) click(hoverX, hoverY);
                    }
                    List<BattleEvent> events = inputHandler.drainEvents();
                    playback.enqueueResponsive(events);
                }
                playback.update(delta);
                // Show the result only after the last effect (e.g. a capture landing) has finished.
                if (!playback.isAnimating()) {
                    playback.model().result().ifPresent(outcome -> {
                        if (outcome == rogueknight.battle.BattleSnapshot.BattleResult.VICTORY
                            && currentMapIndex + 1 < MAP_SEQUENCE.size()) {
                            currentMapIndex++;
                            startCurrentMap();
                        } else {
                            navigation.notifyBattleOutcome(outcome);
                        }
                    });
                }
            } catch (RuntimeException failure) {
                runtimeFailure = failure.getClass().getSimpleName() + ": "
                    + (failure.getMessage() == null
                        ? "Unexpected battle runtime failure" : failure.getMessage());
                playback.stop();
                Gdx.app.error("RogueKnight", "Battle stopped after runtime failure", failure);
            }
        }
        audio.setEnabled(navigation.soundEffectsEnabled());
        music.setEnabled(navigation.musicEnabled());
        music.update(
            navigation.currentScreen() == NavigationManager.Screen.BATTLE,
            navigation.isBlockingBattleInput(),
            runtimeFailure != null
                || (playback != null && playback.model().result().isPresent())
        );
        camera.update();
        crt.begin();
        try {
            if (navigation.currentScreen() == NavigationManager.Screen.BATTLE
                && inputHandler != null && playback != null) {
                renderer.setShowBoardCoordinates(navigation.showBoardCoords());
                boolean menuOpen = navigation.isBlockingBattleInput();
                renderer.render(camera, inputHandler, playback,
                    menuOpen ? -1f : hoverX, menuOpen ? -1f : hoverY);
                if (runtimeFailure != null && !menuOpen) {
                    renderer.renderRuntimeFailure(camera, runtimeFailure);
                }
            }
            if (inputHandler != null && navigation.currentScreen() == NavigationManager.Screen.BATTLE) {
                navigation.setGuidePieces(List.copyOf(inputHandler.getCurrentSnapshot().piecesById().values()));
            } else {
                navigation.setGuidePieces(List.of());
            }
            renderer.renderNavigation(camera, navigation, hoverX, hoverY);
            // Short fade on every screen change hides the load of a new battle and reads as a transition.
            if (navigation.currentScreen() != lastScreen) {
                lastScreen = navigation.currentScreen();
                fade = 1f;
            }
            if (fade > 0f) {
                renderer.renderFade(camera, fade * fade);
                fade = Math.max(0f, fade - delta / 0.3f);
            }
            if (setupFailure != null) renderer.renderSetupFailure(camera, setupFailure);
        } finally {
            crt.end(viewport);
        }
        if (screenshotRequested) {
            screenshotRequested = false;
            Gdx.app.log("RogueKnight", "Screenshot saved: " + Screenshots.save("screenshots"));
        }
        if (tour != null) tour.afterFrame(this);
    }

    /** A left click at a world position, routed to menus, action cards or the board. */
    private void click(float worldX, float worldY) {
        if (navigation.isBlockingBattleInput()) {
            navigation.handleClick(worldX, worldY, this);
            return;
        }
        // Battle HUD buttons (Operations speed, "?" tutorial) are navigation buttons too.
        if (navigation.handleClick(worldX, worldY, this)) return;
        if (renderer.isMenuButton(worldX, worldY)) {
            navigation.togglePauseMenu();
            audio.playUiClick();
            return;
        }
        if (inputHandler == null || playback == null || playback.isAnimating() || runtimeFailure != null) return;
        int card = renderer.actionCardAt(inputHandler, worldX, worldY);
        if (card >= 0) {
            inputHandler.selectAction(card);
            if (!inputHandler.isFeedbackError()) audio.playUiClick();
        } else {
            inputHandler.handleWorldClick(worldX, worldY);
        }
        if (inputHandler.isFeedbackError()) audio.playUiError();
        playback.enqueueResponsive(inputHandler.drainEvents());
    }

    private void processKeyboardInput() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
            || Gdx.input.isKeyJustPressed(Input.Keys.W)) {
            inputHandler.selectAction(0);
            if (inputHandler.isFeedbackError()) audio.playUiError();
            return;
        }
        for (int index = 0; index <= 9; index++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_0 + index)
                || Gdx.input.isKeyJustPressed(Input.Keys.NUMPAD_0 + index)) {
                inputHandler.selectAction(index);
                if (inputHandler.isFeedbackError()) audio.playUiError();
                else audio.playUiClick();
                break;
            }
        }
    }

    // ----------------------------------------------------------------- UiTour.Host (scripted screenshots)

    @Override
    public void tourClick(float worldX, float worldY) {
        click(worldX, worldY);
    }

    @Override
    public void tourSelectAction(int index) {
        if (inputHandler != null) inputHandler.selectAction(index);
    }

    @Override
    public NavigationManager tourNavigation() {
        return navigation;
    }

    @Override
    public BattlePlayback tourPlayback() {
        return playback;
    }

    @Override
    public void tourPressEscape() {
        navigation.togglePauseMenu();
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
        if (audio != null) audio.dispose();
        if (music != null) music.dispose();
    }
}
