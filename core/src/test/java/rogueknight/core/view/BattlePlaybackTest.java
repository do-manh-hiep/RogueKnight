package rogueknight.core.view;

import org.junit.jupiter.api.Test;
import rogueknight.action.BattleEvent;
import rogueknight.board.Position;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BattlePlaybackTest {

    @Test
    void appliesEventsOnlyWhenTheirPlaybackIntervalHasElapsed() {
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.2f);
        playback.enqueue(List.of(
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e4"), Position.fromNotation("e5")),
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e5"), Position.fromNotation("e6"))
        ));

        assertEquals(0, playback.update(0.19f));
        assertEquals(Position.fromNotation("e4"),
            playback.model().piece("rook-1").orElseThrow().position());

        assertEquals(1, playback.update(0.01f));
        assertEquals(Position.fromNotation("e5"),
            playback.model().piece("rook-1").orElseThrow().position());

        assertEquals(1, playback.update(0.2f));
        assertEquals(Position.fromNotation("e6"),
            playback.model().piece("rook-1").orElseThrow().position());
        assertFalse(playback.isPlaying());
    }

    @Test
    void skippedActivationIsConsumedInOrderWithoutInventingAnAction() {
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.1f);
        playback.enqueue(List.of(
            new BattleEvent.ActorActivated("rook-1", Position.fromNotation("e4"), 1),
            new BattleEvent.ActorActivated("rook-1", Position.fromNotation("e4"), 1),
            new BattleEvent.ActionPerformed(rogueknight.action.ActionRequest.ActionKind.MOVE, "rook-1"),
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e4"), Position.fromNotation("e5"))
        ));

        assertEquals(2, playback.update(0.2f));
        assertEquals(Position.fromNotation("e4"),
            playback.model().piece("rook-1").orElseThrow().position());
        assertEquals(2, playback.pendingEventCount());

        assertEquals(2, playback.update(0.2f));
        assertEquals(Position.fromNotation("e5"),
            playback.model().piece("rook-1").orElseThrow().position());
    }

    @Test
    void playsKnightDeathAndTerminalEventInSequence() {
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.1f);
        playback.enqueue(List.of(
            new BattleEvent.PieceDamaged("knight", 5, 0),
            new BattleEvent.PieceRemoved("knight", Position.fromNotation("d4")),
            new BattleEvent.BattleEnded(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT)
        ));

        assertEquals(1, playback.update(0.1f));
        assertEquals(0, playback.model().piece("knight").orElseThrow().hp());
        assertTrue(playback.model().result().isEmpty());

        assertEquals(1, playback.update(0.1f));
        assertTrue(playback.model().piece("knight").isEmpty());
        assertTrue(playback.model().result().isEmpty());

        assertEquals(1, playback.update(0.1f));
        assertEquals(rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT,
            playback.model().result().orElseThrow());
        assertFalse(playback.isPlaying());
    }

    @Test
    void fasterAndSlowerCycleThroughNormalFastAndInstant() {
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.18f);

        assertEquals(BattlePlayback.Speed.NORMAL, playback.speed());
        playback.faster();
        assertEquals(BattlePlayback.Speed.FAST, playback.speed());
        playback.faster();
        assertEquals(BattlePlayback.Speed.INSTANT, playback.speed());
        playback.faster();
        assertEquals(BattlePlayback.Speed.INSTANT, playback.speed());

        playback.slower();
        assertEquals(BattlePlayback.Speed.FAST, playback.speed());
        playback.slower();
        assertEquals(BattlePlayback.Speed.NORMAL, playback.speed());
        playback.slower();
        assertEquals(BattlePlayback.Speed.NORMAL, playback.speed());
    }

    @Test
    void instantModeAppliesWholeQueueInOrderWithoutWaitingForIntervals() {
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.18f);
        playback.setSpeed(BattlePlayback.Speed.INSTANT);
        playback.enqueue(List.of(
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e4"), Position.fromNotation("e5")),
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e5"), Position.fromNotation("e6"))
        ));

        assertEquals(2, playback.update(0f));
        assertEquals(Position.fromNotation("e6"),
            playback.model().piece("rook-1").orElseThrow().position());
        assertFalse(playback.isPlaying());
    }

    @Test
    void fastModeUsesEightyMillisecondEventInterval() {
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.18f);
        playback.faster();
        playback.enqueue(List.of(
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e4"), Position.fromNotation("e5")),
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e5"), Position.fromNotation("e6"))
        ));

        assertEquals(0, playback.update(0.079f));
        assertEquals(1, playback.update(0.001f));
        assertEquals(Position.fromNotation("e5"),
            playback.model().piece("rook-1").orElseThrow().position());
        assertEquals(1, playback.update(0.08f));
        assertEquals(Position.fromNotation("e6"),
            playback.model().piece("rook-1").orElseThrow().position());
    }

    @Test
    void stopDiscardsPendingPresentationEventsWithoutChangingAppliedState() {
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.1f);
        playback.enqueue(List.of(
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e4"), Position.fromNotation("e5")),
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e5"), Position.fromNotation("e6"))
        ));

        playback.stop();

        assertFalse(playback.isPlaying());
        assertEquals(0, playback.pendingEventCount());
        assertEquals(Position.fromNotation("e4"),
            playback.model().piece("rook-1").orElseThrow().position());
    }

    @Test
    void rejectsInvalidDeltaAndInvalidInterval() {
        assertThrows(IllegalArgumentException.class,
            () -> new BattlePlayback(BattlePresentationModel.from(snapshot()), 0f));
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.1f);
        assertThrows(IllegalArgumentException.class, () -> playback.update(-0.1f));
    }

    @Test
    void rejectsNullBatchWithoutPartiallyEnqueuingEvents() {
        BattlePlayback playback = new BattlePlayback(
            BattlePresentationModel.from(snapshot()), 0.1f);
        playback.enqueue(List.of(
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e4"), Position.fromNotation("e5"))
        ));

        assertThrows(NullPointerException.class, () -> playback.enqueue(Arrays.asList(
            new BattleEvent.PieceMoved("rook-1", Position.fromNotation("e5"), Position.fromNotation("e6")),
            null
        )));
        assertEquals(1, playback.pendingEventCount());
        assertEquals(1, playback.update(0.1f));
        assertEquals(Position.fromNotation("e5"),
            playback.model().piece("rook-1").orElseThrow().position());
    }

    private static BattleViewSnapshot snapshot() {
        Position knightPos = Position.fromNotation("d4");
        rogueknight.core.view.BattleViewSnapshot.PresentationPiece knight = new rogueknight.core.view.BattleViewSnapshot.PresentationPiece("knight", rogueknight.battle.PieceState.PieceType.KNIGHT, 5, knightPos);
        rogueknight.core.view.BattleViewSnapshot.PresentationPiece rook = new rogueknight.core.view.BattleViewSnapshot.PresentationPiece(
            "rook-1", rogueknight.battle.PieceState.PieceType.ROOK, 3, Position.fromNotation("e4"));
        return new BattleViewSnapshot(
            1, knightPos, Set.of(),
            Map.of("knight", knight, "rook-1", rook)
        );
    }
}
