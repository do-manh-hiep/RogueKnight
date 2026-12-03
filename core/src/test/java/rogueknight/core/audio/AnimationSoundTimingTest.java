package rogueknight.core.audio;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import rogueknight.action.ActionRequest.ActionKind;
import rogueknight.action.BattleEvent;
import rogueknight.battle.BattleSnapshot.BattleResult;
import rogueknight.battle.PieceState.PieceType;
import rogueknight.board.Position;
import rogueknight.core.audio.BattleSoundCues.Cue;
import rogueknight.core.view.BattleAnimator;
import rogueknight.core.view.BattlePlayback;
import rogueknight.core.view.BattlePresentationModel;
import rogueknight.core.view.BattleViewSnapshot;
import static org.junit.jupiter.api.Assertions.*;

class AnimationSoundTimingTest {
    private static Position at(String square) { return Position.fromNotation(square); }
    private static BattlePresentationModel model() {
        return BattlePresentationModel.from(new BattleViewSnapshot(1, at("d4"), Set.of(), Map.of(
            "knight", new BattleViewSnapshot.PresentationPiece("knight", PieceType.KNIGHT, 5, at("d4")),
            "enemy", new BattleViewSnapshot.PresentationPiece("enemy", PieceType.ROOK, 2, at("c6")))));
    }
    private static void play(BattleAnimator animator, BattlePresentationModel model, BattleEvent... events) {
        for (BattleEvent event : events) { animator.observe(event, model); model.apply(event); }
    }
    private static BattleEvent[] capture(ActionKind kind) {
        return new BattleEvent[] {new BattleEvent.ActionPerformed(kind, "knight"),
            new BattleEvent.PieceDamaged("enemy", 2, 0),
            new BattleEvent.PieceRemoved("enemy", at("c6")),
            new BattleEvent.PieceMoved("knight", at("d4"), at("c6"))};
    }

    @Test void captureAndDeathWaitForActualLandingAndOnlyPlayOnce() {
        BattleAnimator animator = new BattleAnimator(); var model = model();
        List<Cue> heard = new ArrayList<>(); animator.setOnSoundCue(heard::add);
        BattleEvent[] events = capture(ActionKind.CAPTURE);
        play(animator, model, events[0], events[1], events[2]);
        animator.update(.18f); // Damage/removal events can precede PieceMoved in playback.
        assertTrue(heard.isEmpty());
        play(animator, model, events[3]);
        float impact = BattleAnimator.HOP_SECONDS * BattleAnimator.IMPACT_AT;
        animator.update(impact - .005f);
        assertTrue(heard.isEmpty());
        assertTrue(animator.visual("knight", at("c6")).lift() > 0f);
        animator.update(.01f);
        assertEquals(List.of(Cue.CAPTURE, Cue.PIECE_DEATH), heard);
        assertEquals(0f, animator.visual("knight", at("c6")).lift(), .0001f);
        animator.update(2f);
        assertEquals(2, heard.size());
    }

    @Test void cannonCaptureUsesCannonSoundAtLanding() {
        BattleAnimator animator = new BattleAnimator(); List<Cue> heard = new ArrayList<>();
        animator.setOnSoundCue(heard::add); play(animator, model(), capture(ActionKind.CANNON_MOVEMENT));
        assertTrue(heard.isEmpty()); animator.update(BattleAnimator.HOP_SECONDS * BattleAnimator.IMPACT_AT + .001f);
        assertEquals(List.of(Cue.CANNON_MOVE, Cue.PIECE_DEATH), heard);
    }

    @Test void cannonEmptyLandingHasNoDeathSound() {
        BattleAnimator animator = new BattleAnimator(); List<Cue> heard = new ArrayList<>();
        animator.setOnSoundCue(heard::add);
        play(animator, model(), new BattleEvent.ActionPerformed(ActionKind.CANNON_MOVEMENT, "knight"),
            new BattleEvent.PieceMoved("knight", at("d4"), at("d7")));
        animator.update(BattleAnimator.HOP_SECONDS * BattleAnimator.IMPACT_AT + .001f);
        assertEquals(List.of(Cue.CANNON_MOVE), heard);
    }

    @Test void cannonExplosionAndDeathWaitForProjectile() {
        BattleAnimator animator = new BattleAnimator(); List<Cue> heard = new ArrayList<>();
        animator.setOnSoundCue(heard::add);
        play(animator, model(), new BattleEvent.ActionPerformed(ActionKind.CANNON_ATTACK, "knight"),
            new BattleEvent.PieceDamaged("enemy", 2, 0), new BattleEvent.PieceRemoved("enemy", at("c6")));
        animator.update(BattleAnimator.PROJECTILE_SECONDS - .005f); assertTrue(heard.isEmpty());
        animator.update(.01f); assertEquals(List.of(Cue.CANNON_ATTACK, Cue.PIECE_DEATH), heard);
    }

    @Test void swordWaitsForSlashInsteadOfActionStart() {
        BattleAnimator animator = new BattleAnimator(); List<Cue> heard = new ArrayList<>();
        animator.setOnSoundCue(heard::add);
        play(animator, model(), new BattleEvent.ActionPerformed(ActionKind.SWORD, "knight"),
            new BattleEvent.PieceDamaged("enemy", 1, 1));
        animator.update(BattleAnimator.LUNGE_SECONDS * .35f - .005f); assertTrue(heard.isEmpty());
        animator.update(.01f); assertEquals(List.of(Cue.SWORD_ATTACK), heard);
    }

    @Test void enemyAttackAndKnightHitShareTheImpactBeat() {
        BattleAnimator animator = new BattleAnimator(); List<Cue> heard = new ArrayList<>();
        animator.setOnSoundCue(heard::add);
        play(animator, model(), new BattleEvent.ActionPerformed(ActionKind.ATTACK, "enemy"),
            new BattleEvent.PieceDamaged("knight", 1, 4));
        assertTrue(heard.isEmpty()); animator.update(BattleAnimator.LUNGE_SECONDS * .35f + .001f);
        assertEquals(List.of(Cue.ENEMY_ATTACK, Cue.KNIGHT_HIT), heard);
    }

    @Test void ordinaryMoveWaitsUntilSlideArrives() {
        BattleAnimator animator = new BattleAnimator(); List<Cue> heard = new ArrayList<>();
        animator.setOnSoundCue(heard::add);
        play(animator, model(), new BattleEvent.ActionPerformed(ActionKind.MOVE, "knight"),
            new BattleEvent.PieceMoved("knight", at("d4"), at("d5")));
        animator.update(BattleAnimator.SLIDE_SECONDS - .005f); assertTrue(heard.isEmpty());
        animator.update(.01f); assertEquals(List.of(Cue.PIECE_MOVE), heard);
    }

    @Test void skewerSoundsWaitForEachVictimsSlash() {
        BattleAnimator animator = new BattleAnimator(); List<Cue> heard = new ArrayList<>();
        animator.setOnSoundCue(heard::add);
        play(animator, model(), new BattleEvent.ActionPerformed(ActionKind.DIAGONAL_SKEWER, "knight"),
            new BattleEvent.PieceDamaged("enemy", 1, 1));
        animator.update(.075f); assertTrue(heard.isEmpty());
        animator.update(.01f); assertEquals(List.of(Cue.SKEWER), heard);
    }

    @Test void stopCancelsPendingSounds() {
        BattlePlayback playback = new BattlePlayback(model(), .18f);
        List<Cue> heard = new ArrayList<>(); playback.setOnSoundCue(heard::add);
        playback.enqueueResponsive(List.of(capture(ActionKind.CAPTURE)));
        playback.update(.01f); playback.update(.18f); playback.update(.18f);
        playback.stop(); playback.update(5f); assertTrue(heard.isEmpty());
    }

    @Test void instantModeOnlyPlaysOutcomeSound() {
        BattlePlayback playback = new BattlePlayback(model(), .18f);
        List<Cue> heard = new ArrayList<>(); playback.setOnSoundCue(heard::add);
        playback.setSpeed(BattlePlayback.Speed.INSTANT);
        List<BattleEvent> events = new ArrayList<>(List.of(capture(ActionKind.CAPTURE)));
        events.add(new BattleEvent.BattleEnded(BattleResult.VICTORY));
        playback.enqueue(events); playback.update(0f); playback.update(5f);
        assertEquals(List.of(Cue.VICTORY), heard);
    }
}
