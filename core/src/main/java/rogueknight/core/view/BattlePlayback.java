package rogueknight.core.view;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import rogueknight.action.BattleEvent;

/**
 * Frame-driven, deterministic playback of the ordered domain event stream.
 * This class has no libGDX dependency and can be tested headlessly.
 */
public final class BattlePlayback {
    public enum Speed {
        NORMAL("Normal", 0.18f),
        FAST("Fast", 0.08f),
        INSTANT("Instant", 0f);

        private final String label;
        private final float secondsPerEvent;

        Speed(String label, float secondsPerEvent) {
            this.label = label;
            this.secondsPerEvent = secondsPerEvent;
        }

        public String label() {
            return label;
        }
    }

    private final BattlePresentationModel model;
    private final BattleAnimator animator = new BattleAnimator();
    private final ArrayDeque<BattleEvent> events = new ArrayDeque<>();
    private Speed speed = Speed.NORMAL;
    private float elapsed;
    private float customNormalInterval;
    /** Extra wait requested by the last applied event (e.g. a capture hop must land first). */
    private float pendingHold;
    private boolean previousWasCue;
    private java.util.function.Consumer<BattleEvent> onEvent = event -> {};
    private java.util.function.Consumer<rogueknight.core.audio.BattleSoundCues.Cue> onSoundCue = cue -> {};

    public void setOnSoundCue(java.util.function.Consumer<rogueknight.core.audio.BattleSoundCues.Cue> listener) {
        onSoundCue = Objects.requireNonNull(listener, "listener");
        animator.setOnSoundCue(listener);
    }

    public void setOnEvent(java.util.function.Consumer<BattleEvent> listener) {
        onEvent = Objects.requireNonNull(listener, "listener");
    }

    private void applyEvent(BattleEvent event) {
        model.apply(event);
        if (speed == Speed.INSTANT && event instanceof BattleEvent.BattleEnded ended) {
            if (ended.result() == rogueknight.battle.BattleSnapshot.BattleResult.VICTORY)
                onSoundCue.accept(rogueknight.core.audio.BattleSoundCues.Cue.VICTORY);
            else if (ended.result() == rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT)
                onSoundCue.accept(rogueknight.core.audio.BattleSoundCues.Cue.DEFEAT);
        }
        // Instant mode skips action effects, keeping only the final outcome sound.
        if (speed != Speed.INSTANT || event instanceof BattleEvent.BattleEnded) {
            onEvent.accept(event);
        }
    }


    public BattlePlayback(BattlePresentationModel model, float secondsPerEvent) {
        this.model = Objects.requireNonNull(model, "model");
        if (!Float.isFinite(secondsPerEvent) || secondsPerEvent <= 0f) {
            throw new IllegalArgumentException("secondsPerEvent must be finite and positive");
        }
        // Keep the constructor useful for deterministic tests/custom playback intervals.
        this.customNormalInterval = secondsPerEvent;
    }

    public BattlePresentationModel model() {
        return model;
    }

    /** Presentation-only motion for the renderer (capture hop, slides, hits). */
    public BattleAnimator animator() {
        return animator;
    }

    /** True while events are queued or the last visual effect (e.g. a capture landing) is still playing. */
    public boolean isAnimating() {
        return isPlaying() || animator.isBlocking();
    }

    public Speed speed() {
        return speed;
    }

    public String speedLabel() {
        return speed.label();
    }

    public void faster() {
        setSpeed(switch (speed) {
            case NORMAL -> Speed.FAST;
            case FAST, INSTANT -> Speed.INSTANT;
        });
    }

    public void slower() {
        setSpeed(switch (speed) {
            case NORMAL, FAST -> Speed.NORMAL;
            case INSTANT -> Speed.FAST;
        });
    }

    public void setSpeed(Speed newSpeed) {
        speed = Objects.requireNonNull(newSpeed, "newSpeed");
        elapsed = 0f;
    }

    /** Changes timing without replacing the model or discarding queued events. */
    public void setNormalInterval(float secondsPerEvent) {
        if (!Float.isFinite(secondsPerEvent) || secondsPerEvent <= 0f) {
            throw new IllegalArgumentException("secondsPerEvent must be finite and positive");
        }
        customNormalInterval = secondsPerEvent;
        setSpeed(Speed.NORMAL);
    }

    public void enqueue(Collection<? extends BattleEvent> orderedEvents) {
        // Validate/copy the whole batch before mutation, so null cannot partially enqueue it.
        events.addAll(List.copyOf(Objects.requireNonNull(orderedEvents, "orderedEvents")));
    }

    /**
     * Enqueues a fresh Player turn so its first event plays on the next frame instead of after one full
     * interval: the board reacts the moment the player clicks. Later events keep their normal pacing.
     */
    public void enqueueResponsive(Collection<? extends BattleEvent> orderedEvents) {
        List<BattleEvent> batch = List.copyOf(Objects.requireNonNull(orderedEvents, "orderedEvents"));
        if (batch.isEmpty()) return;
        if (events.isEmpty() && pendingHold == 0f) {
            elapsed = speed == Speed.NORMAL ? customNormalInterval : Speed.FAST.secondsPerEvent;
        }
        events.addAll(batch);
    }

    /**
     * Advances playback by frame delta and applies every event whose time slot elapsed.
     * Instant mode applies the entire pending event stream in this frame, without
     * skipping domain events or changing their order.
     *
     * @return the number of events applied during this call
     */
    public int update(float deltaSeconds) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0f) {
            throw new IllegalArgumentException("deltaSeconds must be finite and non-negative");
        }
        animator.update(deltaSeconds);
        if (events.isEmpty()) {
            elapsed = 0f;
            pendingHold = 0f;
            previousWasCue = false;
            return 0;
        }

        if (speed == Speed.INSTANT) {
            int applied = 0;
            while (!events.isEmpty()) {
                applyEvent(events.removeFirst());
                applied++;
            }
            animator.clear(); // Instant skips the visual effects, never the domain events.
            elapsed = 0f;
            pendingHold = 0f;
            previousWasCue = false;
            return applied;
        }

        elapsed += deltaSeconds;
        int applied = 0;
        float secondsPerEvent = speed == Speed.NORMAL ? customNormalInterval : Speed.FAST.secondsPerEvent;
        // A cue-only event (no board change to watch) shares its slot with the event that follows it,
        // so the replay never pauses on an invisible step.
        while (!events.isEmpty() && elapsed >= waitBefore(secondsPerEvent)) {
            elapsed -= waitBefore(secondsPerEvent);
            BattleEvent next = events.removeFirst();
            previousWasCue = next instanceof BattleEvent.ActionPerformed || next instanceof BattleEvent.TurnAdvanced;
            animator.observe(next, model);
            applyEvent(next);
            pendingHold = animator.holdSeconds(next);
            applied++;
        }
        if (events.isEmpty()) {
            elapsed = 0f;
            pendingHold = 0f;
            previousWasCue = false;
        }
        return applied;
    }

    private float waitBefore(float secondsPerEvent) {
        return previousWasCue ? pendingHold : Math.max(secondsPerEvent, pendingHold);
    }

    /** Discards pending presentation events after a fatal runtime error. Domain state is untouched. */
    public void stop() {
        events.clear();
        elapsed = 0f;
        pendingHold = 0f;
        previousWasCue = false;
        animator.clear();
    }

    public boolean isPlaying() {
        return !events.isEmpty();
    }

    public int pendingEventCount() {
        return events.size();
    }
}
