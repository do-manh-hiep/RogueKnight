package rogueknight.core.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import rogueknight.action.ActionRequest.ActionKind;
import rogueknight.core.audio.BattleSoundCues.Cue;
import rogueknight.action.BattleEvent;
import rogueknight.battle.PieceState.PieceType;
import rogueknight.board.Position;
import rogueknight.core.view.BattleViewSnapshot.PresentationPiece;

/*
 * BattleAnimator.java  |  Capture Move + playback juice  |  TD 4.10, 5.6, R-U06
 *
 * Presentation-only motion derived from the ordered domain events. It never touches domain state and has no
 * libGDX dependency, so it is tested headlessly. Units are board tiles: (column, row), lift above the square.
 * Every action kind has its own cue (R-U06):
 * - MOVE (Knight / enemies): glide with a small hop, longer for longer slides, dust on landing.
 * - CAPTURE / Cannon capture: high leap; the victim stands until impact, then slash, debris, shake and the
 *   victim is knocked away spinning (a capture is a PieceMoved onto a square emptied earlier in the Action).
 * - CANNON_MOVEMENT to an empty square: the same leap over the screen, landing with dust.
 * - CANNON_ATTACK: a cannonball arcs to the target; the hit (flash, number, sparks, shake) waits for it.
 * - DIAGONAL_SKEWER: the Knight thrusts along the diagonal, a streak runs down the spear, each target is cut.
 * - SWORD / ATTACK: the attacker lunges, the victim recoils, flashes and shows "-N".
 * - WAIT: the Knight breathes and an hourglass floats up. Activated enemies bounce. Promotion bursts gold.
 * - TurnAdvanced pulses the turn counter; damage on the Knight pulses the HUD hearts and shakes the board.
 * Secondary motion on every impact: an expanding shockwave ring, the struck square lights up, neighbours
 * (one square away, two for heavy hits) flinch away from the blast, heavy hits leave a fading scorch mark and
 * flash the screen; a hit on the Knight pulses a red vignette. Defeated pieces stagger and topple over with a
 * bounce and a puff of dust (the Knight falls slowly), a skull rises; captured pieces are knocked away. The
 * cannonball trails smoke. Promotion rings gold with a crown; victory rains confetti.
 * Screen shake uses "trauma": hits add trauma, offset = trauma^2 * amplitude, trauma decays linearly.
 * Timings are deliberately unhurried; playback waits (holdSeconds) for motions to settle.
 */
public final class BattleAnimator {
    private record SoundBeat(float at, long order, Cue cue) { }
    private final java.util.PriorityQueue<SoundBeat> soundBeats = new java.util.PriorityQueue<>(
        java.util.Comparator.comparingDouble(SoundBeat::at).thenComparingLong(SoundBeat::order));
    private java.util.function.Consumer<Cue> onSoundCue = cue -> {};
    private long soundOrder;

    public void setOnSoundCue(java.util.function.Consumer<Cue> listener) {
        onSoundCue = Objects.requireNonNull(listener, "listener");
    }

    private void sound(Cue cue, float delay) {
        if (delay <= 0f) onSoundCue.accept(cue);
        else soundBeats.add(new SoundBeat(clock + delay, soundOrder++, cue));
    }

    private void flushSounds() {
        while (!soundBeats.isEmpty() && soundBeats.peek().at() <= clock) {
            onSoundCue.accept(soundBeats.remove().cue());
        }
    }

    public static final float SLIDE_SECONDS = 0.30f;
    private static final float SLIDE_PER_EXTRA_SQUARE = 0.06f;
    private static final float SLIDE_MAX_SECONDS = 0.60f;
    public static final float HOP_SECONDS = 0.62f;
    /** Fraction of a leap at which the mover lands. */
    public static final float IMPACT_AT = 0.70f;
    public static final float LUNGE_SECONDS = 0.26f;
    public static final float FLASH_SECONDS = 0.36f;
    public static final float FADE_SECONDS = 0.50f;
    public static final float SLASH_SECONDS = 0.34f;
    public static final float ALERT_SECONDS = 0.32f;
    public static final float FLOAT_SECONDS = 0.90f;
    public static final float HEART_PULSE_SECONDS = 0.50f;
    public static final float PROJECTILE_SECONDS = 0.46f;
    public static final float TURN_PULSE_SECONDS = 0.45f;
    public static final float DEATH_SECONDS = 0.95f;
    public static final float SHOCKWAVE_SECONDS = 0.42f;
    public static final float FLINCH_SECONDS = 0.36f;
    public static final float TILE_FLASH_SECONDS = 0.50f;
    public static final float DECAL_SECONDS = 2.60f;
    public static final float SCREEN_FLASH_SECONDS = 0.14f;
    public static final float VIGNETTE_SECONDS = 0.60f;
    /** A capture victim waits (standing) at most this long for the leap that knocks it away. */
    private static final float CAPTURE_WAIT_SECONDS = 2.0f;
    private static final float TRAIL_INTERVAL = 0.035f;
    /** Upper bound of the time a full shake needs to settle. */
    public static final float SHAKE_SECONDS = 0.45f;
    /** Fraction of a slide after which the next event may start. */
    private static final float SLIDE_HOLD = 0.8f;
    private static final float TRAUMA_DECAY = 2.4f;
    private static final float SHAKE_TILES = 0.15f;
    private static final float HOP_HEIGHT = 1.05f;
    private static final float STEP_HOP = 0.14f;
    private static final float GRAVITY = -12f;

    /** Particle colour roles, mapped to the palette by the renderer. */
    public enum Tint { CREAM, LAVENDER, RED, GOLD, DUST }

    /** Where and how to draw a piece this frame; squash > 0 = wider and shorter. */
    public record Visual(float column, float row, float lift, float squash) { }

    /** A removed piece still drawn while it is knocked away. */
    public record Ghost(String id, PieceType type, Position at, float alpha, float dx, float dy, float rotation) { }

    /** A slash effect frame (0..2) at a square. */
    public record Slash(Position at, int frame) { }

    public record Particle(float column, float row, float size, Tint tint, float alpha) { }

    /** Rising label: {@code icon} (UI icon name) when set, otherwise {@code text}. */
    public record Floater(String text, String icon, float column, float row, float alpha, Tint tint) { }

    /** A cannonball in flight, centre in tiles. */
    public record Projectile(float column, float row, float lift) { }

    /** Expanding ring centred at (column,row) tiles, radius in tiles. */
    public record Shockwave(float column, float row, float radius, float alpha, Tint tint) { }

    /** A square lit up by a hit. */
    public record TileFlash(Position at, float alpha, Tint tint) { }

    /** A scorch mark left by a heavy hit; fades slowly, purely decorative. */
    public record Decal(Position at, float alpha) { }

    private static final class Timed {
        final float delay;
        final float duration;
        float elapsed;

        Timed(float delay, float duration) {
            this.delay = delay;
            this.duration = duration;
        }

        float progress() {
            return Math.max(0f, Math.min(1f, (elapsed - delay) / duration));
        }

        boolean started() {
            return elapsed >= delay;
        }

        boolean done() {
            return elapsed >= delay + duration;
        }
    }

    private static final class Motion {
        final Position from;
        final Position to;
        final boolean leap;
        final boolean capture;
        final float duration;
        float elapsed;
        boolean landed;

        Motion(Position from, Position to, boolean leap, boolean capture) {
            this.from = from;
            this.to = to;
            this.leap = leap;
            this.capture = capture;
            int squares = Math.max(Math.abs(to.column() - from.column()), Math.abs(to.row() - from.row()));
            this.duration = leap ? HOP_SECONDS
                : Math.min(SLIDE_MAX_SECONDS, SLIDE_SECONDS + SLIDE_PER_EXTRA_SQUARE * Math.max(0, squares - 1));
        }
    }

    private record Lunge(float dx, float dy, float reach, Timed time) { }

    private record Recoil(float dx, float dy, Timed time) { }

    /** knocked = flung away by a capture; otherwise the piece topples over towards dirX. */
    private record GhostEntry(String id, PieceType type, Position at, float dirX, float dirY, boolean knocked, Timed time) { }

    private record ShockwaveEntry(float x, float y, float radius, Tint tint, Timed time) { }

    private record TileFlashEntry(Position at, Tint tint, Timed time) { }

    private record DecalEntry(Position at, Timed time) { }

    private record Flinch(float dirX, float dirY, float strength, Timed time) { }

    private record SlashEntry(Position at, Timed time) { }

    private record ProjectileEntry(float fromX, float fromY, float toX, float toY, Timed time) { }

    private static final class ParticleEntry {
        float x, y, vx, vy;
        final float size;
        final Tint tint;
        final float life;
        float age;
        final float delay;
        final float gravity;

        ParticleEntry(float x, float y, float vx, float vy, float size, Tint tint, float life, float delay, boolean gravity) {
            this(x, y, vx, vy, size, tint, life, delay, gravity ? 1f : 0f);
        }

        ParticleEntry(float x, float y, float vx, float vy, float size, Tint tint, float life, float delay, float gravity) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.tint = tint;
            this.life = life;
            this.delay = delay;
            this.gravity = gravity;
        }
    }

    private record FloaterEntry(String text, String icon, float column, float row, Tint tint, Timed time) { }

    private final Map<String, Motion> motions = new HashMap<>();
    private final Map<String, Lunge> lunges = new HashMap<>();
    private final Map<String, Recoil> recoils = new HashMap<>();
    private final Map<String, Timed> flashes = new HashMap<>();
    private final Map<String, Timed> alerts = new HashMap<>();
    private final List<GhostEntry> ghosts = new ArrayList<>();
    private final List<SlashEntry> slashes = new ArrayList<>();
    private final List<ParticleEntry> particles = new ArrayList<>();
    private final List<FloaterEntry> floaters = new ArrayList<>();
    private final List<ProjectileEntry> projectiles = new ArrayList<>();
    private final List<ShockwaveEntry> shockwaves = new ArrayList<>();
    private final List<TileFlashEntry> tileFlashes = new ArrayList<>();
    private final List<DecalEntry> decals = new ArrayList<>();
    private final Map<String, Flinch> flinches = new HashMap<>();
    private final List<Timed> screenFlashes = new ArrayList<>();
    private Timed vignette;
    private float trailClock;
    private final List<float[]> pendingTrauma = new ArrayList<>(); // {delay, amount}
    private final Random random = new Random(42);
    private Timed heartPulse;
    private Timed turnPulse;
    private float trauma;
    private float clock;

    private String actorId;
    private ActionKind actionKind;
    private int hitsThisAction;
    private boolean lungePending;
    private final Set<Position> removedThisAction = new HashSet<>();
    /** Hits of a capture Action wait for the leap to land: {column, row, amount}. */
    private final List<float[]> deferredHits = new ArrayList<>();
    /** Delay of the last hit cue in this Action (projectile flight, skewer order). */
    private float lastHitDelay;

    /**
     * Records the visual consequence of {@code event}. Call it with the model state BEFORE the event is
     * applied, so removed pieces still have their type and damaged pieces their position.
     */
    public void observe(BattleEvent event, BattlePresentationModel before) {
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(before, "before");
        if (event instanceof BattleEvent.ActionPerformed performed) {
            actorId = performed.actorId();
            actionKind = performed.kind();
            hitsThisAction = 0;
            lastHitDelay = 0f;
            removedThisAction.clear();
            deferredHits.clear();
            lungePending = performed.kind() == ActionKind.SWORD || performed.kind() == ActionKind.ATTACK;
            if (performed.kind() == ActionKind.WAIT) onWait(performed.actorId(), before);
        } else if (event instanceof BattleEvent.ActorActivated activated) {
            alerts.put(activated.actorId(), new Timed(0f, ALERT_SECONDS));
        } else if (event instanceof BattleEvent.PieceDamaged damaged) {
            onDamage(damaged, before);
        } else if (event instanceof BattleEvent.PieceRemoved removed) {
            onRemoved(removed, before);
        } else if (event instanceof BattleEvent.PieceMoved moved) {
            onMove(moved, before);
        } else if (event instanceof BattleEvent.PiecePromoted promoted) {
            sound(Cue.PROMOTION, 0f);
            Position at = promoted.at();
            flashes.put(promoted.pieceId(), new Timed(0f, FLASH_SECONDS * 2f));
            burst(at.column() + 0.5f, at.row() + 0.6f, 20, Tint.GOLD, 3.0f, 1.0f, 0f);
            shockwaves.add(new ShockwaveEntry(at.column() + 0.5f, at.row() + 0.5f, 1.2f, Tint.GOLD,
                new Timed(0f, SHOCKWAVE_SECONDS * 1.4f)));
            tileFlashes.add(new TileFlashEntry(at, Tint.GOLD, new Timed(0f, TILE_FLASH_SECONDS * 1.5f)));
            floaters.add(new FloaterEntry(null, "crown", at.column() + 0.5f, at.row() + 1.1f, Tint.GOLD,
                new Timed(0.1f, FLOAT_SECONDS * 1.2f)));
            alerts.put(promoted.pieceId(), new Timed(0f, ALERT_SECONDS * 1.5f));
            addTrauma(0.25f, 0f);
        } else if (event instanceof BattleEvent.TurnAdvanced) {
            turnPulse = new Timed(0f, TURN_PULSE_SECONDS);
        } else if (event instanceof BattleEvent.BattleEnded ended) {
            if (ended.result() == rogueknight.battle.BattleSnapshot.BattleResult.VICTORY) {
                sound(Cue.VICTORY, 0f);
                confetti();
            } else if (ended.result() == rogueknight.battle.BattleSnapshot.BattleResult.DEFEAT) {
                sound(Cue.DEFEAT, 0f);
            }
        }
    }

    private void onRemoved(BattleEvent.PieceRemoved removed, BattlePresentationModel before) {
        PieceType type = before.piece(removed.pieceId()).map(PresentationPiece::type).orElse(PieceType.PAWN);
        Position at = removed.at();
        removedThisAction.add(at);
        if (actionKind == ActionKind.CAPTURE || actionKind == ActionKind.CANNON_MOVEMENT) {
            // Stands until the leap lands on it (onMove re-times it), then is knocked away.
            ghosts.add(new GhostEntry(removed.pieceId(), type, at, 0f, 1f, true,
                new Timed(CAPTURE_WAIT_SECONDS, FADE_SECONDS)));
            return;
        }
        boolean knight = type == PieceType.KNIGHT;
        float delay = lastHitDelay;
        float soundDelay = (actionKind == ActionKind.SWORD || actionKind == ActionKind.ATTACK)
            ? Math.max(delay, LUNGE_SECONDS * 0.35f) : delay;
        sound(Cue.PIECE_DEATH, soundDelay);
        float duration = knight ? DEATH_SECONDS * 1.5f : DEATH_SECONDS;
        // Topple away from whoever struck the blow.
        float dir = at.row() % 2 == 0 ? 1f : -1f;
        if (actorId != null) {
            Optional<PresentationPiece> actor = before.piece(actorId);
            if (actor.isPresent() && actor.get().position().column() != at.column()) {
                dir = Math.signum(at.column() - actor.get().position().column());
            }
        }
        ghosts.add(new GhostEntry(removed.pieceId(), type, at, dir, 0f, false, new Timed(delay, duration)));
        float groundHit = delay + duration * 0.5f;
        dust(at, knight ? 14 : 9, groundHit);
        addTrauma(knight ? 0.5f : 0.18f, groundHit);
        floaters.add(new FloaterEntry(null, "skull", at.column() + 0.5f, at.row() + 1.0f,
            knight ? Tint.RED : Tint.CREAM, new Timed(groundHit, FLOAT_SECONDS * 1.2f)));
        if (knight) burst(at.column() + 0.5f, at.row() + 0.5f, 18, Tint.RED, 2.4f, 0.9f, delay);
    }

    private void onWait(String knightId, BattlePresentationModel before) {
        alerts.put(knightId, new Timed(0f, ALERT_SECONDS * 1.4f));
        before.piece(knightId).ifPresent(knight -> floaters.add(new FloaterEntry(null, "hourglass_small",
            knight.position().column() + 0.5f, knight.position().row() + 1.05f, Tint.LAVENDER, new Timed(0f, FLOAT_SECONDS))));
    }

    private void onDamage(BattleEvent.PieceDamaged damaged, BattlePresentationModel before) {
        Optional<PresentationPiece> victim = before.piece(damaged.pieceId());
        if (victim.isEmpty()) return;
        Position at = victim.get().position();
        if (actionKind == ActionKind.CAPTURE || actionKind == ActionKind.CANNON_MOVEMENT) {
            // A capture: show the hit when the leap lands, not before the Knight has moved.
            deferredHits.add(new float[] {at.column(), at.row(), damaged.amount()});
            return;
        }
        float delay = 0f;
        Optional<PresentationPiece> actor = actorId == null ? Optional.empty() : before.piece(actorId);
        if (actionKind == ActionKind.CANNON_ATTACK && actor.isPresent() && hitsThisAction == 0) {
            Position from = actor.get().position();
            projectiles.add(new ProjectileEntry(from.column() + 0.5f, from.row() + 0.6f, at.column() + 0.5f,
                at.row() + 0.5f, new Timed(0f, PROJECTILE_SECONDS)));
            float dx = -Integer.signum(at.column() - from.column());
            float dy = -Integer.signum(at.row() - from.row());
            recoils.put(actorId, new Recoil(dx, dy, new Timed(0f, LUNGE_SECONDS)));   // cannon kick
            burst(from.column() + 0.5f, from.row() + 0.7f, 6, Tint.DUST, 1.8f, 0.4f, 0f); // muzzle smoke
            delay = PROJECTILE_SECONDS;
        } else if (actionKind == ActionKind.DIAGONAL_SKEWER && actor.isPresent()) {
            Position from = actor.get().position();
            float dx = Integer.signum(at.column() - from.column());
            float dy = Integer.signum(at.row() - from.row());
            if (hitsThisAction == 0) {
                lunges.put(actorId, new Lunge(dx, dy, 0.42f, new Timed(0f, LUNGE_SECONDS * 1.4f)));
                streak(from, dx, dy);
            }
            delay = 0.08f + 0.12f * hitsThisAction;
            slashes.add(new SlashEntry(at, new Timed(delay, SLASH_SECONDS)));
        }
        float soundDelay = lungePending ? LUNGE_SECONDS * 0.35f : delay;
        Cue attackCue = actionKind == null ? null : switch (actionKind) {
            case SWORD -> Cue.SWORD_ATTACK;
            case ATTACK -> Cue.ENEMY_ATTACK;
            case CANNON_ATTACK -> Cue.CANNON_ATTACK;
            case DIAGONAL_SKEWER -> Cue.SKEWER;
            default -> null;
        };
        if (attackCue != null) sound(attackCue, soundDelay);
        if (damaged.pieceId().equals("knight")) sound(Cue.KNIGHT_HIT, soundDelay);
        hitsThisAction++;
        lastHitDelay = delay;
        boolean knight = victim.get().type() == PieceType.KNIGHT;
        flashes.put(damaged.pieceId(), new Timed(delay, FLASH_SECONDS));
        boolean heavy = actionKind == ActionKind.CANNON_ATTACK;
        Set<String> exclude = new HashSet<>();
        exclude.add(damaged.pieceId());
        if (actorId != null) exclude.add(actorId);
        impact(at, before, delay, heavy ? 1f : 0.4f, knight ? Tint.RED : Tint.CREAM, exclude);
        if (heavy) {
            decals.add(new DecalEntry(at, new Timed(delay, DECAL_SECONDS)));
            screenFlashes.add(new Timed(delay, SCREEN_FLASH_SECONDS));
            burst(at.column() + 0.5f, at.row() + 0.5f, 10, Tint.GOLD, 3.4f, 0.4f, delay);   // blast fire
            burst(at.column() + 0.5f, at.row() + 0.4f, 8, Tint.DUST, 1.4f, 0.9f, delay);    // lingering smoke
        }
        if (knight) vignette = new Timed(delay, VIGNETTE_SECONDS);
        floaters.add(new FloaterEntry("-" + damaged.amount(), null, at.column() + 0.5f, at.row() + 1.0f,
            knight ? Tint.RED : Tint.CREAM, new Timed(delay, FLOAT_SECONDS)));
        burst(at.column() + 0.5f, at.row() + 0.55f, actionKind == ActionKind.CANNON_ATTACK ? 16 : 8,
            knight ? Tint.RED : Tint.CREAM, 2.6f, 0.5f, delay);
        if (knight) {
            addTrauma(0.55f, delay);
            heartPulse = new Timed(delay, HEART_PULSE_SECONDS);
        } else {
            addTrauma(actionKind == ActionKind.CANNON_ATTACK ? 0.45f : 0.22f, delay);
        }
        if (lungePending && actor.isPresent()) {
            float dx = Integer.signum(at.column() - actor.get().position().column());
            float dy = Integer.signum(at.row() - actor.get().position().row());
            lunges.put(actorId, new Lunge(dx, dy, 0.36f, new Timed(0f, LUNGE_SECONDS)));
            recoils.put(damaged.pieceId(), new Recoil(dx, dy, new Timed(LUNGE_SECONDS * 0.35f, LUNGE_SECONDS)));
            slashes.add(new SlashEntry(at, new Timed(LUNGE_SECONDS * 0.35f, SLASH_SECONDS)));
            lungePending = false;
        }
    }

    private void onMove(BattleEvent.PieceMoved moved, BattlePresentationModel before) {
        boolean capture = removedThisAction.contains(moved.to());
        boolean leap = capture || actionKind == ActionKind.CANNON_MOVEMENT;
        Motion motion = new Motion(moved.from(), moved.to(), leap, capture);
        motions.put(moved.pieceId(), motion);
        if (!leap && actionKind == ActionKind.MOVE) sound(Cue.PIECE_MOVE, motion.duration);
        float impact = HOP_SECONDS * IMPACT_AT;
        if (leap) {
            sound(actionKind == ActionKind.CANNON_MOVEMENT ? Cue.CANNON_MOVE : Cue.CAPTURE, impact);
            if (capture) sound(Cue.PIECE_DEATH, impact);
            // Heavy landing: the ground wave reaches the neighbours (capture or not).
            impact(moved.to(), before, impact, capture ? 1f : 0.5f, Tint.LAVENDER, Set.of(moved.pieceId()));
        }
        if (!capture) return;
        decals.add(new DecalEntry(moved.to(), new Timed(impact, DECAL_SECONDS)));
        screenFlashes.add(new Timed(impact, SCREEN_FLASH_SECONDS));
        float dirX = Integer.signum(moved.to().column() - moved.from().column());
        float dirY = Integer.signum(moved.to().row() - moved.from().row());
        // The victim stands until the leap lands on it, then is knocked away along the leap direction.
        ghosts.replaceAll(ghost -> ghost.at().equals(moved.to())
            ? new GhostEntry(ghost.id(), ghost.type(), ghost.at(), dirX == 0f ? 0.4f : dirX, dirY == 0f ? 0.4f : dirY,
                true, new Timed(impact, FADE_SECONDS))
            : ghost);
        slashes.add(new SlashEntry(moved.to(), new Timed(impact, SLASH_SECONDS)));
        float cx = moved.to().column() + 0.5f;
        float cy = moved.to().row() + 0.45f;
        burst(cx, cy, 16, Tint.LAVENDER, 4.0f, 0.7f, impact);
        burst(cx, cy, 8, Tint.RED, 3.2f, 0.6f, impact);
        burst(cx, cy, 6, Tint.CREAM, 4.6f, 0.45f, impact);
        addTrauma(0.75f, impact);
        for (float[] hit : deferredHits) {
            floaters.add(new FloaterEntry("-" + (int) hit[2], null, hit[0] + 0.5f, hit[1] + 1.0f, Tint.CREAM,
                new Timed(impact, FLOAT_SECONDS)));
        }
        deferredHits.clear();
    }

    /** Extra time playback must wait after {@code event} before applying the next one. */
    public float holdSeconds(BattleEvent event) {
        if (event instanceof BattleEvent.PieceMoved moved) {
            Motion motion = motions.get(moved.pieceId());
            if (motion == null) return 0f;
            if (motion.leap) return HOP_SECONDS;
            // One-square steps fit inside the regular event interval; long slides hold the queue
            // until they have nearly arrived so the next beat never starts mid-glide.
            return motion.duration > SLIDE_SECONDS ? motion.duration * SLIDE_HOLD : 0f;
        }
        if (event instanceof BattleEvent.PieceDamaged) {
            return lastHitDelay;
        }
        return 0f;
    }

    public void update(float deltaSeconds) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0f) {
            throw new IllegalArgumentException("deltaSeconds must be finite and non-negative");
        }
        clock += deltaSeconds;
        flushSounds();
        for (Motion motion : motions.values()) {
            motion.elapsed += deltaSeconds;
            float landAt = motion.leap ? IMPACT_AT : 1f;
            if (!motion.landed && motion.elapsed >= motion.duration * landAt) {
                motion.landed = true;
                if (!motion.capture) dust(motion.to, motion.leap ? 10 : 6);
                if (motion.leap && !motion.capture) addTrauma(0.3f, 0f);
            }
        }
        motions.values().removeIf(motion -> motion.elapsed >= motion.duration + (motion.leap ? 0f : 0.1f));
        lunges.values().removeIf(lunge -> tick(lunge.time(), deltaSeconds));
        recoils.values().removeIf(recoil -> tick(recoil.time(), deltaSeconds));
        flashes.values().removeIf(time -> tick(time, deltaSeconds));
        alerts.values().removeIf(time -> tick(time, deltaSeconds));
        ghosts.removeIf(ghost -> tick(ghost.time(), deltaSeconds));
        slashes.removeIf(slash -> tick(slash.time(), deltaSeconds));
        floaters.removeIf(floater -> tick(floater.time(), deltaSeconds));
        trailClock += deltaSeconds;
        if (trailClock >= TRAIL_INTERVAL) {
            trailClock = 0f;
            for (Projectile ball : projectiles()) {
                particles.add(new ParticleEntry(ball.column() + (random.nextFloat() - 0.5f) * 0.08f,
                    ball.row() + ball.lift() - 0.05f, 0f, 0.25f, 2f + random.nextInt(2), Tint.DUST, 0.38f, 0f, 0f));
            }
        }
        projectiles.removeIf(projectile -> tick(projectile.time(), deltaSeconds));
        shockwaves.removeIf(wave -> tick(wave.time(), deltaSeconds));
        tileFlashes.removeIf(flash -> tick(flash.time(), deltaSeconds));
        decals.removeIf(decal -> tick(decal.time(), deltaSeconds));
        flinches.values().removeIf(flinch -> tick(flinch.time(), deltaSeconds));
        screenFlashes.removeIf(flash -> tick(flash, deltaSeconds));
        if (vignette != null && tick(vignette, deltaSeconds)) vignette = null;
        if (heartPulse != null && tick(heartPulse, deltaSeconds)) heartPulse = null;
        if (turnPulse != null && tick(turnPulse, deltaSeconds)) turnPulse = null;
        for (ParticleEntry particle : particles) {
            particle.age += deltaSeconds;
            if (particle.age < particle.delay) continue;
            particle.vy += GRAVITY * particle.gravity * deltaSeconds;
            particle.x += particle.vx * deltaSeconds;
            particle.y += particle.vy * deltaSeconds;
            particle.vx *= 0.96f;
        }
        particles.removeIf(particle -> particle.age >= particle.delay + particle.life);
        for (float[] pending : pendingTrauma) pending[0] -= deltaSeconds;
        pendingTrauma.removeIf(pending -> {
            if (pending[0] > 0f) return false;
            trauma = Math.min(1f, trauma + pending[1]);
            return true;
        });
        trauma = Math.max(0f, trauma - TRAUMA_DECAY * deltaSeconds);
    }

    /**
     * True while a piece is still away from its logical square (move, leap, lunge, recoil), a cannonball is in
     * flight or a capture victim is still standing. Cosmetic effects (sparks, numbers, flashes, shake) do not
     * block input.
     */
    public boolean isBlocking() {
        return !soundBeats.isEmpty() || !motions.isEmpty() || !lunges.isEmpty() || !recoils.isEmpty() || !projectiles.isEmpty()
            || ghosts.stream().anyMatch(ghost -> !ghost.time().started());
    }

    /** True while any effect, cosmetic or not, is still playing. */
    public boolean isBusy() {
        return isBlocking() || !ghosts.isEmpty() || !slashes.isEmpty() || !flashes.isEmpty()
            || !particles.isEmpty() || !floaters.isEmpty() || !pendingTrauma.isEmpty() || trauma > 0f
            || !shockwaves.isEmpty() || !tileFlashes.isEmpty() || !flinches.isEmpty() || !screenFlashes.isEmpty()
            || vignette != null;
    }

    public void clear() {
        soundBeats.clear();
        motions.clear();
        lunges.clear();
        recoils.clear();
        flashes.clear();
        alerts.clear();
        ghosts.clear();
        slashes.clear();
        particles.clear();
        floaters.clear();
        projectiles.clear();
        shockwaves.clear();
        tileFlashes.clear();
        decals.clear();
        flinches.clear();
        screenFlashes.clear();
        vignette = null;
        pendingTrauma.clear();
        removedThisAction.clear();
        deferredHits.clear();
        heartPulse = null;
        turnPulse = null;
        trauma = 0f;
        actorId = null;
        actionKind = null;
        lungePending = false;
        hitsThisAction = 0;
        lastHitDelay = 0f;
    }

    /** Visual placement of a piece whose logical (already applied) square is {@code logical}. */
    public Visual visual(String pieceId, Position logical) {
        Motion motion = motions.get(pieceId);
        if (motion != null) return motionVisual(motion);
        float column = logical.column();
        float row = logical.row();
        float lift = 0f;
        float squash = 0f;
        Lunge lunge = lunges.get(pieceId);
        if (lunge != null) {
            float push = lunge.reach() * (float) Math.sin(Math.PI * easeInOut(lunge.time().progress()));
            column += lunge.dx() * push;
            row += lunge.dy() * push;
        }
        Recoil recoil = recoils.get(pieceId);
        if (recoil != null && recoil.time().started()) {
            float push = 0.18f * (float) Math.sin(Math.PI * recoil.time().progress());
            column += recoil.dx() * push;
            row += recoil.dy() * push;
            squash = 0.08f * (1f - recoil.time().progress());
        }
        Flinch flinch = flinches.get(pieceId);
        if (flinch != null && flinch.time().started()) {
            float p = flinch.time().progress();
            float fade = 1f - p;
            float shiver = (float) Math.sin(p * Math.PI * 7f) * 0.045f * flinch.strength() * fade;
            float lean = 0.10f * flinch.strength() * (float) Math.sin(Math.PI * Math.min(1f, p * 1.6f));
            column += flinch.dirX() * lean + shiver;
            row += flinch.dirY() * lean * 0.5f;
            lift += 0.06f * flinch.strength() * (float) Math.sin(Math.PI * Math.min(1f, p * 2f));
            squash += 0.10f * flinch.strength() * fade * (float) Math.cos(p * Math.PI * 3f);
        }
        Timed alert = alerts.get(pieceId);
        if (alert != null) {
            float p = alert.progress();
            lift += 0.2f * (float) Math.sin(Math.PI * p);
            squash += p > 0.85f ? 0.08f : 0f;
        }
        return new Visual(column, row, lift, squash);
    }

    private static Visual motionVisual(Motion motion) {
        float t = Math.min(1f, motion.elapsed / motion.duration);
        if (motion.leap) {
            float travel = Math.min(1f, t / IMPACT_AT);
            float eased = easeInOut(travel);
            float column = lerp(motion.from.column(), motion.to.column(), eased);
            float row = lerp(motion.from.row(), motion.to.row(), eased);
            float lift = travel < 1f ? 4f * HOP_HEIGHT * travel * (1f - travel) : 0f;
            float squash;
            if (travel < 0.12f) {
                squash = 0.16f * (1f - travel / 0.12f);                          // crouch before the leap
            } else if (travel < 1f) {
                squash = -0.12f * (float) Math.sin(Math.PI * travel);           // stretch in the air
            } else {
                float settle = (t - IMPACT_AT) / (1f - IMPACT_AT);
                squash = 0.2f * (1f - settle) * (float) Math.cos(settle * Math.PI * 2f); // land and wobble
            }
            return new Visual(column, row, lift, squash);
        }
        float eased = easeInOut(t);
        float lift = STEP_HOP * (float) Math.sin(Math.PI * Math.min(1f, t));
        float squash = t >= 1f ? 0.1f : -0.05f * (float) Math.sin(Math.PI * t);
        return new Visual(lerp(motion.from.column(), motion.to.column(), eased),
            lerp(motion.from.row(), motion.to.row(), eased), lift, squash);
    }

    /** 1 right after a hit, fading to 0 (0 while the hit is still on its way). */
    public float flash(String pieceId) {
        Timed time = flashes.get(pieceId);
        return time == null || !time.started() ? 0f : 1f - time.progress();
    }

    public List<Ghost> ghosts() {
        List<Ghost> visible = new ArrayList<>();
        for (GhostEntry ghost : ghosts) {
            float p = ghost.time().progress();
            if (ghost.knocked()) {
                // Knocked away: flies along the leap, arcs up then falls, spinning.
                float dx = ghost.dirX() * 0.9f * p;
                float dy = ghost.dirY() * 0.5f * p + 1.6f * p * (1f - p) - 0.4f * p * p;
                float rotation = -ghost.dirX() * 340f * p - 90f * p;
                visible.add(new Ghost(ghost.id(), ghost.type(), ghost.at(), 1f - p * p, dx, dy, rotation));
            } else {
                // Defeated: staggers back, topples over with a bounce, lies still, fades.
                float dir = ghost.dirX() == 0f ? 1f : ghost.dirX();
                float rotation;
                float dx;
                float dy;
                if (p < 0.16f) {
                    float s = p / 0.16f;
                    rotation = dir * 10f * (float) Math.sin(Math.PI * s);      // recoil the other way
                    dx = 0f;
                    dy = 0.05f * (float) Math.sin(Math.PI * s);
                } else {
                    float fall = easeOutBounce(Math.min(1f, (p - 0.16f) / 0.34f));
                    rotation = -dir * 90f * fall;
                    dx = dir * 0.28f * fall;
                    dy = -0.06f * fall;
                }
                float alpha = p < 0.7f ? 1f : 1f - (p - 0.7f) / 0.3f;
                visible.add(new Ghost(ghost.id(), ghost.type(), ghost.at(), alpha, dx, dy, rotation));
            }
        }
        return visible;
    }

    public List<Slash> slashes() {
        List<Slash> visible = new ArrayList<>();
        for (SlashEntry slash : slashes) {
            if (!slash.time().started()) continue;
            visible.add(new Slash(slash.at(), Math.min(2, (int) (slash.time().progress() * 3f))));
        }
        return visible;
    }

    public List<Particle> particles() {
        List<Particle> visible = new ArrayList<>();
        for (ParticleEntry particle : particles) {
            if (particle.age < particle.delay) continue;
            float life = (particle.age - particle.delay) / particle.life;
            visible.add(new Particle(particle.x, particle.y, particle.size, particle.tint, 1f - life * life));
        }
        return visible;
    }

    public List<Floater> floaters() {
        List<Floater> visible = new ArrayList<>();
        for (FloaterEntry floater : floaters) {
            if (!floater.time().started()) continue;
            float p = floater.time().progress();
            float rise = 0.7f * easeOut(p);
            float alpha = p < 0.6f ? 1f : 1f - (p - 0.6f) / 0.4f;
            visible.add(new Floater(floater.text(), floater.icon(), floater.column(), floater.row() + rise, alpha,
                floater.tint()));
        }
        return visible;
    }

    public List<Projectile> projectiles() {
        List<Projectile> visible = new ArrayList<>();
        for (ProjectileEntry projectile : projectiles) {
            float p = easeInOut(projectile.time().progress());
            float lift = 1.6f * p * (1f - p) * 2f;
            visible.add(new Projectile(lerp(projectile.fromX(), projectile.toX(), p),
                lerp(projectile.fromY(), projectile.toY(), p), lift));
        }
        return visible;
    }

    /** Screen shake offset in tiles {x, y} (0 when calm). */
    public float[] shakeOffset() {
        float amount = shakeAmplitude();
        if (amount == 0f) return new float[] {0f, 0f};
        float x = (float) (Math.sin(clock * 53.0) * 0.6 + Math.sin(clock * 97.0) * 0.4);
        float y = (float) (Math.cos(clock * 61.0) * 0.6 + Math.sin(clock * 113.0) * 0.4);
        return new float[] {x * amount, y * amount};
    }

    /** Current shake strength in tiles. */
    public float shakeAmplitude() {
        return trauma * trauma * SHAKE_TILES;
    }

    /** 0..1 pulse for the HUD hearts after the Knight is hit. */
    public float heartPulse() {
        return heartPulse == null || !heartPulse.started() ? 0f : 1f - heartPulse.progress();
    }

    public List<Shockwave> shockwaves() {
        List<Shockwave> visible = new ArrayList<>();
        for (ShockwaveEntry wave : shockwaves) {
            if (!wave.time().started()) continue;
            float p = wave.time().progress();
            visible.add(new Shockwave(wave.x(), wave.y(), 0.2f + wave.radius() * easeOut(p), (1f - p) * (1f - p),
                wave.tint()));
        }
        return visible;
    }

    public List<TileFlash> tileFlashes() {
        List<TileFlash> visible = new ArrayList<>();
        for (TileFlashEntry flash : tileFlashes) {
            if (!flash.time().started()) continue;
            visible.add(new TileFlash(flash.at(), 1f - easeOut(flash.time().progress()), flash.tint()));
        }
        return visible;
    }

    public List<Decal> decals() {
        List<Decal> visible = new ArrayList<>();
        for (DecalEntry decal : decals) {
            if (!decal.time().started()) continue;
            float p = decal.time().progress();
            visible.add(new Decal(decal.at(), p < 0.6f ? 1f : 1f - (p - 0.6f) / 0.4f));
        }
        return visible;
    }

    /** 0..1 white flash over the whole board for heavy impacts. */
    public float screenFlash() {
        float strongest = 0f;
        for (Timed flash : screenFlashes) {
            if (flash.started()) strongest = Math.max(strongest, 1f - flash.progress());
        }
        return strongest;
    }

    /** 0..1 red vignette after the Knight is hurt. */
    public float damageVignette() {
        return vignette == null || !vignette.started() ? 0f : 1f - easeOut(vignette.progress());
    }

    /** 0..1 pulse for the HUD turn counter right after the turn advanced. */
    public float turnPulse() {
        return turnPulse == null ? 0f : 1f - turnPulse.progress();
    }

    private void addTrauma(float amount, float delay) {
        if (delay <= 0f) trauma = Math.min(1f, trauma + amount);
        else pendingTrauma.add(new float[] {delay, amount});
    }

    private void burst(float x, float y, int count, Tint tint, float speed, float life, float delay) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            float v = speed * (0.45f + random.nextFloat() * 0.55f);
            float vx = (float) Math.cos(angle) * v;
            float vy = (float) Math.sin(angle) * v * 0.8f + 2.0f;
            float size = 2f + random.nextInt(3);
            particles.add(new ParticleEntry(x, y, vx, vy, size, tint,
                life * (0.7f + random.nextFloat() * 0.5f), delay, true));
        }
    }

    /** A bright line of sparks running down the spear along one diagonal (two squares). */
    private void streak(Position from, float dx, float dy) {
        for (int i = 0; i < 14; i++) {
            float t = 0.3f + i * 0.13f;
            float delay = i * 0.012f;
            particles.add(new ParticleEntry(from.column() + 0.5f + dx * t, from.row() + 0.5f + dy * t,
                dx * 0.6f, dy * 0.6f, i % 3 == 0 ? 3f : 2f, i % 2 == 0 ? Tint.GOLD : Tint.CREAM, 0.28f, delay, false));
        }
    }

    private void dust(Position at, int count) {
        dust(at, count, 0f);
    }

    private void dust(Position at, int count, float delay) {
        for (int i = 0; i < count; i++) {
            float side = i % 2 == 0 ? -1f : 1f;
            float vx = side * (0.8f + random.nextFloat() * 0.9f);
            particles.add(new ParticleEntry(at.column() + 0.5f + side * 0.2f, at.row() + 0.08f, vx,
                0.6f + random.nextFloat() * 0.5f, 2f + random.nextInt(2), Tint.DUST, 0.34f, delay, true));
        }
    }

    /**
     * Shared secondary motion of a hit on {@code square}: a shockwave ring, the square lights up, and every
     * other piece within reach flinches away (strength >= 0.8 reaches two squares, the outer ring weaker).
     */
    private void impact(Position square, BattlePresentationModel before, float delay, float strength, Tint tint,
                        Set<String> exclude) {
        float cx = square.column() + 0.5f;
        float cy = square.row() + 0.5f;
        shockwaves.add(new ShockwaveEntry(cx, cy, 0.8f + 0.8f * strength, tint, new Timed(delay, SHOCKWAVE_SECONDS)));
        tileFlashes.add(new TileFlashEntry(square, tint, new Timed(delay, TILE_FLASH_SECONDS)));
        int reach = strength >= 0.8f ? 2 : 1;
        for (PresentationPiece piece : before.piecesById().values()) {
            if (exclude.contains(piece.id())) continue;
            Position at = piece.position();
            int dc = at.column() - square.column();
            int dr = at.row() - square.row();
            int distance = Math.max(Math.abs(dc), Math.abs(dr));
            if (distance == 0 || distance > reach) continue;
            float power = strength * (distance == 1 ? 1f : 0.45f);
            // The wave travels outward: farther pieces react a moment later.
            flinches.put(piece.id(), new Flinch(Math.signum(dc), Math.signum(dr), power,
                new Timed(delay + 0.05f * distance, FLINCH_SECONDS)));
        }
    }

    /** Victory: confetti drifts down over the board. */
    private void confetti() {
        Tint[] colours = {Tint.GOLD, Tint.CREAM, Tint.LAVENDER, Tint.RED};
        for (int i = 0; i < 56; i++) {
            float x = random.nextFloat() * 8f;
            float y = 8.2f + random.nextFloat() * 0.8f;
            particles.add(new ParticleEntry(x, y, (random.nextFloat() - 0.5f) * 1.2f, -0.6f - random.nextFloat(),
                2f + random.nextInt(3), colours[i % colours.length], 2.2f + random.nextFloat(),
                random.nextFloat() * 0.6f, 0.08f));
        }
    }

    private static float easeOutBounce(float x) {
        final float n1 = 7.5625f;
        final float d1 = 2.75f;
        if (x < 1f / d1) return n1 * x * x;
        if (x < 2f / d1) { x -= 1.5f / d1; return n1 * x * x + 0.75f; }
        if (x < 2.5f / d1) { x -= 2.25f / d1; return n1 * x * x + 0.9375f; }
        x -= 2.625f / d1;
        return n1 * x * x + 0.984375f;
    }

    private static boolean tick(Timed time, float delta) {
        time.elapsed += delta;
        return time.done();
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float easeOut(float t) {
        return 1f - (1f - t) * (1f - t);
    }

    private static float easeInOut(float t) {
        return t < 0.5f ? 2f * t * t : 1f - (float) Math.pow(-2f * t + 2f, 2) / 2f;
    }
}
