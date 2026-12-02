package rogueknight.core.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rogueknight.action.ActionRequest.ActionKind;
import rogueknight.action.BattleEvent;
import rogueknight.battle.PieceState.PieceType;
import rogueknight.board.Position;
import rogueknight.core.view.BattleViewSnapshot.PresentationPiece;

/*
 * BattleAnimatorTest  |  Capture Move animation  |  TD 4.10 (event order), R-U06
 * Fixture: Knight d1, Pawn d7 (HP 1), King e5 (HP 5); Map01-like Cannon capture d1 -> d7.
 */
class BattleAnimatorTest {
    private static final float EPS = 1e-4f;

    private static Position at(String notation) {
        return Position.fromNotation(notation);
    }

    private static BattlePresentationModel model() {
        return BattlePresentationModel.from(new BattleViewSnapshot(1, at("d1"), Set.of(), Map.of(
            "knight", new PresentationPiece("knight", PieceType.KNIGHT, 5, at("d1")),
            "pawn-2", new PresentationPiece("pawn-2", PieceType.PAWN, 1, at("d7")),
            "king-1", new PresentationPiece("king-1", PieceType.KING, 5, at("e5")))));
    }

    private static List<BattleEvent> cannonCapture() {
        return List.of(
            new BattleEvent.ActionPerformed(ActionKind.CANNON_MOVEMENT, "knight"),
            new BattleEvent.PieceDamaged("pawn-2", 2, 0),
            new BattleEvent.PieceRemoved("pawn-2", at("d7")),
            new BattleEvent.PieceMoved("knight", at("d1"), at("d7")));
    }

    private static void play(BattleAnimator animator, BattlePresentationModel model, List<BattleEvent> events) {
        for (BattleEvent event : events) {
            animator.observe(event, model);
            model.apply(event);
        }
    }

    @Test
    void captureHopsInAnArcAndLandsOnTheVictimSquare() {
        BattleAnimator animator = new BattleAnimator();
        BattlePresentationModel model = model();
        play(animator, model, cannonCapture());

        BattleAnimator.Visual start = animator.visual("knight", at("d7"));
        assertEquals(0f, start.row(), EPS);
        assertEquals(0f, start.lift(), EPS);

        animator.update(BattleAnimator.HOP_SECONDS * BattleAnimator.IMPACT_AT / 2f);
        BattleAnimator.Visual midAir = animator.visual("knight", at("d7"));
        assertTrue(midAir.row() > 0f && midAir.row() < 6f, "travels between d1 and d7");
        assertTrue(midAir.lift() > 0.5f, "arc lifts the Knight above the board");
        assertEquals(3f, midAir.column(), EPS);

        animator.update(BattleAnimator.HOP_SECONDS * BattleAnimator.IMPACT_AT / 2f + 0.01f);
        BattleAnimator.Visual landed = animator.visual("knight", at("d7"));
        assertEquals(6f, landed.row(), EPS);
        assertEquals(0f, landed.lift(), EPS);

        animator.update(BattleAnimator.HOP_SECONDS);
        BattleAnimator.Visual settled = animator.visual("knight", at("d7"));
        assertEquals(6f, settled.row(), EPS);
        assertEquals(0f, settled.squash(), EPS);
    }

    @Test
    void victimStaysVisibleUntilImpactThenSlashesAndFades() {
        BattleAnimator animator = new BattleAnimator();
        play(animator, model(), cannonCapture());
        float impact = BattleAnimator.HOP_SECONDS * BattleAnimator.IMPACT_AT;

        animator.update(impact * 0.9f);
        assertEquals(1, animator.ghosts().size());
        assertEquals(1f, animator.ghosts().get(0).alpha(), EPS, "the Pawn is still standing before impact");
        assertEquals(PieceType.PAWN, animator.ghosts().get(0).type());
        assertTrue(animator.slashes().isEmpty(), "no slash before the Knight lands");

        animator.update(impact * 0.2f);
        assertEquals(1, animator.slashes().size());
        assertEquals(at("d7"), animator.slashes().get(0).at());

        animator.update(BattleAnimator.FADE_SECONDS + BattleAnimator.SLASH_SECONDS);
        assertTrue(animator.ghosts().isEmpty());
        assertTrue(animator.slashes().isEmpty());
    }

    @Test
    void plainMoveSlidesWithoutLiftAndIsNotACapture() {
        BattleAnimator animator = new BattleAnimator();
        BattlePresentationModel model = model();
        play(animator, model, List.of(
            new BattleEvent.ActionPerformed(ActionKind.MOVE, "knight"),
            new BattleEvent.PieceMoved("knight", at("d1"), at("e3"))));

        float hold = animator.holdSeconds(new BattleEvent.PieceMoved("knight", at("d1"), at("e3")));
        assertTrue(hold > 0f && hold < BattleAnimator.HOP_SECONDS, "a two-row slide holds the queue briefly");
        animator.update(BattleAnimator.SLIDE_SECONDS / 2f);
        BattleAnimator.Visual mid = animator.visual("knight", at("e3"));
        assertTrue(mid.lift() > 0f && mid.lift() < 0.2f, "a step only hops a little");
        assertTrue(mid.column() > 3f && mid.column() < 4f);
        assertTrue(animator.ghosts().isEmpty());
        assertEquals(0f, animator.shakeAmplitude(), EPS, "a plain move does not shake the screen");

        animator.update(BattleAnimator.SLIDE_SECONDS);
        assertFalse(animator.particles().isEmpty(), "landing kicks up dust");
    }

    @Test
    void captureImpactShakesBurstsDebrisAndKnocksTheVictimAway() {
        BattleAnimator animator = new BattleAnimator();
        play(animator, model(), cannonCapture());
        float impact = BattleAnimator.HOP_SECONDS * BattleAnimator.IMPACT_AT;

        animator.update(impact * 0.9f);
        assertEquals(0f, animator.shakeAmplitude(), EPS, "the shake waits for the landing");
        assertTrue(animator.particles().isEmpty(), "no sparks before the Knight lands");
        assertTrue(animator.floaters().isEmpty(), "the damage number waits for the landing too");

        animator.update(impact * 0.2f);
        assertTrue(animator.shakeAmplitude() > 0f);
        assertTrue(animator.particles().size() >= 20, "debris burst on impact");
        assertEquals("-2", animator.floaters().get(0).text());

        animator.update(BattleAnimator.FADE_SECONDS * 0.5f);
        BattleAnimator.Ghost victim = animator.ghosts().get(0);
        assertTrue(victim.dy() > 0f || victim.dx() != 0f, "the victim flies off");
        assertTrue(victim.rotation() != 0f, "and spins");
        assertTrue(victim.alpha() < 1f);
    }

    @Test
    void damageShowsAFloatingNumberAndPulsesTheHearts() {
        BattleAnimator animator = new BattleAnimator();
        play(animator, model(), List.of(
            new BattleEvent.ActionPerformed(ActionKind.ATTACK, "king-1"),
            new BattleEvent.PieceDamaged("knight", 1, 4)));

        assertEquals(1, animator.floaters().size());
        assertEquals("-1", animator.floaters().get(0).text());
        assertEquals(1f, animator.heartPulse(), EPS);
        float startRow = animator.floaters().get(0).row();
        animator.update(BattleAnimator.FLOAT_SECONDS / 2f);
        assertTrue(animator.floaters().get(0).row() > startRow, "the number rises");
        animator.update(BattleAnimator.FLOAT_SECONDS);
        assertTrue(animator.floaters().isEmpty());
        assertEquals(0f, animator.heartPulse(), EPS);
    }

    @Test
    void swordMakesTheAttackerLungeAndTheVictimFlash() {
        BattleAnimator animator = new BattleAnimator();
        BattlePresentationModel model = BattlePresentationModel.from(new BattleViewSnapshot(1, at("d4"), Set.of(),
            Map.of("knight", new PresentationPiece("knight", PieceType.KNIGHT, 5, at("d4")),
                "king-1", new PresentationPiece("king-1", PieceType.KING, 5, at("e5")))));
        play(animator, model, List.of(
            new BattleEvent.ActionPerformed(ActionKind.SWORD, "knight"),
            new BattleEvent.PieceDamaged("king-1", 1, 4)));

        assertEquals(1f, animator.flash("king-1"), EPS);
        animator.update(BattleAnimator.LUNGE_SECONDS / 2f);
        BattleAnimator.Visual lunge = animator.visual("knight", at("d4"));
        assertTrue(lunge.column() > 3f && lunge.row() > 3f, "lunges toward e5");
        assertTrue(animator.flash("king-1") < 1f);
    }

    @Test
    void damageOnTheKnightShakesTheBoard() {
        BattleAnimator animator = new BattleAnimator();
        play(animator, model(), List.of(
            new BattleEvent.ActionPerformed(ActionKind.ATTACK, "king-1"),
            new BattleEvent.PieceDamaged("knight", 1, 4)));

        assertTrue(animator.shakeAmplitude() > 0f);
        animator.update(BattleAnimator.SHAKE_SECONDS + 0.01f);
        assertEquals(0f, animator.shakeAmplitude(), EPS);
    }

    @Test
    void playbackWaitsForTheCaptureLandingBeforeTheNextEvent() {
        BattlePlayback playback = new BattlePlayback(model(), 0.1f);
        playback.enqueue(cannonCapture());
        playback.enqueue(List.of(new BattleEvent.TurnAdvanced(1, 2)));

        assertEquals(2, playback.update(0.1f), "ActionPerformed is a cue: it plays with the first hit");
        assertEquals(1, playback.update(0.1f));
        assertEquals(1, playback.update(0.1f));
        assertEquals(1, playback.pendingEventCount());
        int waited = 0;
        while (playback.update(0.1f) == 0) {
            waited++;
            assertTrue(waited < 20, "TurnAdvanced must eventually play");
        }
        assertTrue((waited + 1) * 0.1f >= BattleAnimator.HOP_SECONDS - EPS,
            "TurnAdvanced plays only once the Knight has landed");
        assertFalse(playback.isPlaying());
        assertFalse(playback.isAnimating(), "the Knight has landed: input is free again");
        assertTrue(playback.animator().isBusy(), "sparks and the damage number keep playing meanwhile");
        playback.update(1f);
        assertFalse(playback.animator().isBusy());
        assertEquals(2, playback.model().globalTurn());
    }

    @Test
    void aFreshPlayerTurnStartsOnTheNextFrame() {
        BattlePlayback playback = new BattlePlayback(model(), 0.18f);
        playback.enqueueResponsive(List.of(
            new BattleEvent.ActionPerformed(ActionKind.MOVE, "knight"),
            new BattleEvent.PieceMoved("knight", at("d1"), at("e3")),
            new BattleEvent.TurnAdvanced(1, 2)));

        assertEquals(2, playback.update(1f / 60f), "the Knight starts moving right after the click");
        assertTrue(playback.isAnimating(), "the slide blocks input until the Knight arrives");
        assertEquals(at("e3"), playback.model().piece("knight").orElseThrow().position());
    }

    @Test
    void cosmeticEffectsDoNotBlockInput() {
        BattleAnimator animator = new BattleAnimator();
        play(animator, model(), List.of(
            new BattleEvent.ActionPerformed(ActionKind.CANNON_ATTACK, "knight"),
            new BattleEvent.PieceDamaged("king-1", 1, 4)));

        assertTrue(animator.isBlocking(), "the cannonball is still in flight");
        animator.update(Math.max(BattleAnimator.PROJECTILE_SECONDS, BattleAnimator.LUNGE_SECONDS) + 0.05f);
        assertTrue(animator.isBusy());
        assertFalse(animator.isBlocking(), "a hit number, sparks and shake must not swallow the next click");
    }

    @Test
    void instantSpeedAppliesEverythingAndSkipsEffects() {
        BattlePlayback playback = new BattlePlayback(model(), 0.1f);
        playback.setSpeed(BattlePlayback.Speed.INSTANT);
        playback.enqueue(cannonCapture());

        assertEquals(4, playback.update(0f));
        assertFalse(playback.isAnimating());
        assertEquals(at("d7"), playback.model().piece("knight").orElseThrow().position());
        assertTrue(playback.model().piece("pawn-2").isEmpty());
    }

    @Test
    void cannonShotFliesBeforeTheTargetIsHit() {
        BattleAnimator animator = new BattleAnimator();
        play(animator, model(), List.of(
            new BattleEvent.ActionPerformed(ActionKind.CANNON_ATTACK, "knight"),
            new BattleEvent.PieceDamaged("king-1", 1, 4)));

        assertEquals(1, animator.projectiles().size(), "a cannonball leaves the Knight");
        assertTrue(animator.floaters().isEmpty(), "no damage number while the ball is in the air");
        animator.update(BattleAnimator.PROJECTILE_SECONDS + 0.02f);
        assertTrue(animator.projectiles().isEmpty());
        assertEquals("-1", animator.floaters().get(0).text(), "the hit lands with the ball");
    }

    @Test
    void waitingFloatsAnHourglassAndTurnsPulseTheCounter() {
        BattleAnimator animator = new BattleAnimator();
        play(animator, model(), List.of(
            new BattleEvent.ActionPerformed(ActionKind.WAIT, "knight"),
            new BattleEvent.TurnAdvanced(1, 2)));

        assertEquals("hourglass_small", animator.floaters().get(0).icon());
        assertEquals(1f, animator.turnPulse(), EPS);
        animator.update(BattleAnimator.TURN_PULSE_SECONDS + 0.01f);
        assertEquals(0f, animator.turnPulse(), EPS);
    }

    @Test
    void aCannonBlastRingsOutScorchesAndMakesNeighboursFlinch() {
        BattleAnimator animator = new BattleAnimator();
        // king-1 on e5 is hit; pawn-2 on d7 is two squares away, the Knight (shooter) is excluded.
        play(animator, model(), List.of(
            new BattleEvent.ActionPerformed(ActionKind.CANNON_ATTACK, "knight"),
            new BattleEvent.PieceDamaged("king-1", 1, 4)));
        assertTrue(animator.shockwaves().isEmpty(), "nothing explodes before the ball arrives");

        animator.update(BattleAnimator.PROJECTILE_SECONDS + 0.12f);
        assertEquals(1, animator.shockwaves().size());
        assertTrue(animator.shockwaves().get(0).radius() > 0.2f);
        assertEquals(at("e5"), animator.tileFlashes().get(0).at(), "the struck square lights up");
        assertEquals(at("e5"), animator.decals().get(0).at(), "a scorch mark is left behind");
        assertTrue(animator.screenFlash() > 0f);
        BattleAnimator.Visual pawn = animator.visual("pawn-2", at("d7"));
        assertTrue(pawn.column() != 3f || pawn.row() != 6f || pawn.squash() != 0f, "the neighbour flinches");
        BattleAnimator.Visual knight = animator.visual("knight", at("d1"));
        assertEquals(0f, knight.squash(), EPS, "far pieces do not react");

        animator.update(BattleAnimator.DECAL_SECONDS);
        assertTrue(animator.decals().isEmpty());
        assertTrue(animator.shockwaves().isEmpty());
    }

    @Test
    void aDefeatedPieceTopplesOverAndASkullRises() {
        BattleAnimator animator = new BattleAnimator();
        BattlePresentationModel model = model();
        play(animator, model, List.of(
            new BattleEvent.ActionPerformed(ActionKind.ATTACK, "king-1"),
            new BattleEvent.PieceDamaged("knight", 5, 0),
            new BattleEvent.PieceRemoved("knight", at("d1"))));

        animator.update(BattleAnimator.DEATH_SECONDS * 1.5f * 0.6f);
        BattleAnimator.Ghost fallen = animator.ghosts().get(0);
        assertEquals(90f, Math.abs(fallen.rotation()), 1f, "lies on its side");
        assertTrue(fallen.alpha() > 0.5f, "still visible while lying there");
        assertTrue(animator.floaters().stream().anyMatch(f -> "skull".equals(f.icon())));
        assertTrue(animator.damageVignette() == 0f || animator.damageVignette() < 1f);
        assertFalse(animator.isBlocking(), "a falling piece never blocks the next click");
    }

    @Test
    void victoryRainsConfetti() {
        BattleAnimator animator = new BattleAnimator();
        play(animator, model(), List.of(
            new BattleEvent.BattleEnded(rogueknight.battle.BattleSnapshot.BattleResult.VICTORY)));
        animator.update(0.7f);
        assertTrue(animator.particles().size() >= 40);
    }
}
