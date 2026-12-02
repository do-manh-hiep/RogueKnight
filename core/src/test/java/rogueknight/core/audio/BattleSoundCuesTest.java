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
import rogueknight.core.view.BattlePlayback;
import rogueknight.core.view.BattlePresentationModel;
import rogueknight.core.view.BattleViewSnapshot;
import static org.junit.jupiter.api.Assertions.*;

class BattleSoundCuesTest {
    private static Position at(String square) { return Position.fromNotation(square); }

    @Test void ordinaryPlayerAndEnemyMovesHaveTheSameMoveSound() {
        BattleSoundCues cues = new BattleSoundCues();
        for (String id : List.of("knight", "rook")) {
            assertTrue(cues.accept(new BattleEvent.ActionPerformed(ActionKind.MOVE, id)).isEmpty());
            assertEquals(List.of(Cue.PIECE_MOVE), cues.accept(new BattleEvent.PieceMoved(id, at("d4"), at("c6"))));
        }
    }

    @Test void eachAttackHasItsOwnSoundAndItsMovementDoesNotPlayOrdinaryMove() {
        Map<ActionKind, Cue> expected = Map.of(ActionKind.SWORD, Cue.SWORD_ATTACK,
            ActionKind.CAPTURE, Cue.CAPTURE, ActionKind.CANNON_MOVEMENT, Cue.CANNON_MOVE,
            ActionKind.CANNON_ATTACK, Cue.CANNON_ATTACK, ActionKind.DIAGONAL_SKEWER, Cue.SKEWER,
            ActionKind.ATTACK, Cue.ENEMY_ATTACK);
        expected.forEach((kind, sound) -> {
            BattleSoundCues cues = new BattleSoundCues();
            assertEquals(List.of(sound), cues.accept(new BattleEvent.ActionPerformed(kind, "knight")));
            assertTrue(cues.accept(new BattleEvent.PieceMoved("knight", at("d4"), at("c6"))).isEmpty());
        });
    }

    @Test void captureProducesOneCaptureAndOneDeathWithoutDuplicateMoveSound() {
        BattleSoundCues cues = new BattleSoundCues();
        List<Cue> actual = new ArrayList<>();
        for (BattleEvent event : List.of(new BattleEvent.ActionPerformed(ActionKind.CAPTURE, "knight"),
            new BattleEvent.PieceDamaged("rook", 2, 0), new BattleEvent.PieceRemoved("rook", at("c6")),
            new BattleEvent.PieceMoved("knight", at("d4"), at("c6")))) actual.addAll(cues.accept(event));
        assertEquals(List.of(Cue.CAPTURE, Cue.PIECE_DEATH), actual);
    }

    @Test void hitSoundOnlyReportsDamageToKnight() {
        BattleSoundCues cues = new BattleSoundCues();
        assertEquals(List.of(Cue.KNIGHT_HIT), cues.accept(new BattleEvent.PieceDamaged("knight", 1, 4)));
        assertTrue(cues.accept(new BattleEvent.PieceDamaged("rook", 1, 1)).isEmpty());
    }

    @Test void promotionAndOutcomesHaveDedicatedSounds() {
        BattleSoundCues cues = new BattleSoundCues();
        assertEquals(List.of(Cue.PROMOTION), cues.accept(new BattleEvent.PiecePromoted(
            "pawn", PieceType.PAWN, PieceType.QUEEN, at("a1"), 2, 4, 11)));
        assertEquals(List.of(Cue.VICTORY), cues.accept(new BattleEvent.BattleEnded(BattleResult.VICTORY)));
        assertEquals(List.of(Cue.DEFEAT), cues.accept(new BattleEvent.BattleEnded(BattleResult.DEFEAT)));
    }

    @Test void waitsTurnsAndActivationsAreSilent() {
        BattleSoundCues cues = new BattleSoundCues();
        assertTrue(cues.accept(new BattleEvent.ActionPerformed(ActionKind.WAIT, "knight")).isEmpty());
        assertTrue(cues.accept(new BattleEvent.TurnAdvanced(1, 2)).isEmpty());
        assertTrue(cues.accept(new BattleEvent.ActorActivated("rook", at("c6"), 2)).isEmpty());
    }

    @Test void resettingDoesNotReusePreviousAction() {
        BattleSoundCues cues = new BattleSoundCues();
        cues.accept(new BattleEvent.ActionPerformed(ActionKind.MOVE, "knight"));
        cues.reset();
        assertTrue(cues.accept(new BattleEvent.PieceMoved("knight", at("d4"), at("c6"))).isEmpty());
    }

    @Test void playbackOnlyNotifiesOnceAnEventIsApplied() {
        BattlePlayback playback = playback();
        List<BattleEvent> heard = new ArrayList<>();
        playback.setOnEvent(heard::add);
        BattleEvent moved = new BattleEvent.PieceMoved("knight", at("d4"), at("e5"));
        playback.enqueue(List.of(moved));
        playback.update(0.01f);
        assertTrue(heard.isEmpty());
        playback.update(0.2f);
        assertEquals(List.of(moved), heard);
        assertEquals(at("e5"), playback.model().piece("knight").orElseThrow().position());
    }

    @Test void instantConsumesAllEventsButOnlyNotifiesOutcomeSound() {
        BattlePlayback playback = playback();
        List<BattleEvent> heard = new ArrayList<>();
        playback.setOnEvent(heard::add);
        playback.setSpeed(BattlePlayback.Speed.INSTANT);
        BattleEvent ended = new BattleEvent.BattleEnded(BattleResult.VICTORY);
        playback.enqueue(List.of(new BattleEvent.ActionPerformed(ActionKind.MOVE, "knight"),
            new BattleEvent.PieceMoved("knight", at("d4"), at("e5")), ended));
        assertEquals(3, playback.update(0f));
        assertEquals(List.of(ended), heard);
        assertEquals(at("e5"), playback.model().piece("knight").orElseThrow().position());
        assertEquals(BattleResult.VICTORY, playback.model().result().orElseThrow());
    }

    private static BattlePlayback playback() {
        var piece = new BattleViewSnapshot.PresentationPiece("knight", PieceType.KNIGHT, 5, at("d4"));
        return new BattlePlayback(BattlePresentationModel.from(new BattleViewSnapshot(
            1, at("d4"), Set.of(), Map.of("knight", piece))), 0.18f);
    }
}
