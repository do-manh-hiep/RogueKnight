package rogueknight.core.view;

import com.badlogic.gdx.Gdx;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import rogueknight.battle.BattleSnapshot.BattleResult;

/**
 * Scripted playtest that walks every screen and saves numbered screenshots, for UI review and hand-off
 * (the guide asks for manual visual checks; JUnit cannot see layouts). Started only when the system
 * property {@code rogueknight.uiTour} names an output folder: {@code gradlew :lwjgl3:uiTour}.
 * Positions are world coordinates of the 640x480 virtual screen; board origin (112, 16), 52px squares.
 */
public final class UiTour {

    /** What the tour may do in the running game. */
    public interface Host {
        void tourClick(float worldX, float worldY);
        void tourSelectAction(int index);
        NavigationManager tourNavigation();
        BattlePlayback tourPlayback();
        void tourPressEscape();
    }

    private record Step(float delay, Predicate<Host> ready, float px, float py, Consumer<Host> action, String shot) { }

    private static final float TIMEOUT = 8f;
    private final String directory;
    private final List<Step> steps = new ArrayList<>();
    private int index;
    private float clock;
    private float pointerX = -100f;
    private float pointerY = -100f;
    private String pendingShot;

    public UiTour(String directory) {
        this.directory = directory;
        Predicate<Host> always = host -> true;
        Predicate<Host> idle = host -> host.tourPlayback() == null || !host.tourPlayback().isAnimating();
        Predicate<Host> hopping = host -> host.tourPlayback() != null
            && host.tourPlayback().animator().visual("knight", rogueknight.board.Position.fromNotation("d7")).lift() > 0.6f;
        Predicate<Host> impact = host -> host.tourPlayback() != null && !host.tourPlayback().animator().slashes().isEmpty();
        Predicate<Host> knightHit = host -> host.tourPlayback() != null && host.tourPlayback().animator().floaters().stream().anyMatch(f -> f.text() != null);

        step(0.8f, always, 320f, 242f, null, "01-main-menu");
        step(0.3f, always, 320f, 194f, host -> host.tourClick(320f, 194f), null);
        step(0.4f, always, 320f, 274f, null, "02-settings");
        step(0.2f, always, 320f, 140f, host -> host.tourClick(320f, 140f), null);
        step(0.3f, always, 320f, 242f, host -> host.tourClick(320f, 242f), null);
        step(0.4f, always, 247f, 200f, null, "03-lobby");
        step(0.3f, always, 320f, 309f, null, "03b-lobby-difficulty-hint");
        step(0.2f, always, 509f, 70f, host -> host.tourClick(509f, 70f), null);
        step(0.7f, always, 52f, 60f, null, "04-battle");
        step(0.2f, always, sq('c'), row(3), host -> host.tourSelectAction(1), null);
        step(0.5f, always, sq('c'), row(3), null, "05-move-targets");
        step(0.2f, always, sq('d'), row(7), host -> host.tourSelectAction(2), null);
        step(0.5f, always, sq('d'), row(7), null, "06-cannon-targets");
        step(0.1f, always, -100f, -100f, host -> host.tourClick(sq('d'), row(7)), null);
        step(0f, hopping, -100f, -100f, null, "07-capture-leap");
        step(0f, impact, -100f, -100f, null, "08-capture-impact");
        step(0.08f, always, -100f, -100f, null, "09-capture-debris");
        step(0.5f, idle, sq('d'), row(8), null, "10-hover-king");
        step(0.2f, idle, 52f, 60f, host -> host.tourSelectAction(0), null);
        step(0f, knightHit, 52f, 60f, null, "11-enemy-hits-knight");
        step(0.12f, always, 52f, 60f, null, "12-hit-shake");
        step(0.3f, idle, 588f, 339f, null, "13-turn-order-hover");
        step(0.2f, idle, 617f, 461f, host -> host.tourClick(617f, 461f), null);
        step(0.4f, always, 320f, 235f, null, "14-pause-menu");
        step(0.2f, always, 320f, 235f, host -> host.tourPressEscape(), null);
        step(0.3f, always, 585f, 461f, null, "14a-help-hint");
        step(0.2f, always, 585f, 461f, host -> host.tourClick(585f, 461f), null);
        step(0.4f, always, 320f, 140f, null, "14b-tutorial");
        step(0.2f, always, 320f, 140f, host -> host.tourNavigation().scrollGuide(260f), null);
        step(0.3f, always, 320f, 140f, null, "14c-guide-scrolled");
        step(0.2f, always, 320f, 140f, host -> host.tourNavigation().scrollGuide(10000f), null);
        step(0.3f, always, 320f, 140f, null, "14d-guide-end");
        step(0.2f, always, 320f, 140f, host -> host.tourPressEscape(), null);
        step(0.2f, always, 320f, 233f, host -> host.tourNavigation().notifyBattleOutcome(BattleResult.VICTORY), null);
        step(0.6f, always, 320f, 233f, null, "15-victory-forced");
        step(0.2f, always, 320f, 187f, host -> host.tourNavigation().notifyBattleOutcome(BattleResult.DEFEAT), null);
        step(0.6f, always, 320f, 187f, null, "16-defeat-forced");
    }

    private static float sq(char file) {
        return 112f + (file - 'a') * 52f + 26f;
    }

    private static float row(int rank) {
        return 16f + (rank - 1) * 52f + 26f;
    }

    private void step(float delay, Predicate<Host> ready, float px, float py, Consumer<Host> action, String shot) {
        steps.add(new Step(delay, ready, px, py, action, shot));
    }

    public float pointerX() {
        return pointerX;
    }

    public float pointerY() {
        return pointerY;
    }

    /** Runs the next step once its delay has elapsed and its condition holds; call before update/render. */
    public void beforeFrame(Host host) {
        if (index >= steps.size()) return;
        clock += Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        Step step = steps.get(index);
        if (clock < step.delay()) return;
        if (!step.ready().test(host) && clock < step.delay() + TIMEOUT) return;
        if (clock >= step.delay() + TIMEOUT) Gdx.app.error("UiTour", "timed out waiting for step " + index);
        clock = 0f;
        index++;
        pointerX = step.px();
        pointerY = step.py();
        if (step.action() != null) step.action().accept(host);
        pendingShot = step.shot();
    }

    /** Saves the screenshot requested by this frame's step; exits after the last step. */
    public void afterFrame(Host host) {
        if (pendingShot != null && Boolean.getBoolean("rogueknight.perf")) {
            pendingShot = null; // timing runs skip screenshots: saving a PNG stalls the frame
        }
        if (pendingShot != null) {
            String path = Screenshots.saveTo(directory + "/" + pendingShot + ".png");
            Gdx.app.log("UiTour", path);
            pendingShot = null;
        }
        if (index >= steps.size()) Gdx.app.exit();
    }
}
