package rogueknight.core.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import java.util.EnumMap;
import java.util.Map;
import rogueknight.action.BattleEvent;
import rogueknight.core.audio.BattleSoundCues.Cue;

/** Optional WAV effects, loaded once and reused across battles. */
public final class GameAudio implements Disposable {
    private final Map<Cue, Sound> sounds = new EnumMap<>(Cue.class);
    private final BattleSoundCues cues = new BattleSoundCues();
    private boolean enabled = true;
    private float volume = 0.65f;

    public GameAudio() {
        for (Cue cue : Cue.values()) {
            var file = Gdx.files.internal(cue.path());
            if (!file.exists()) continue;
            try {
                sounds.put(cue, Gdx.audio.newSound(file));
            } catch (RuntimeException failure) {
                Gdx.app.error("Audio", "Cannot load " + cue.path(), failure);
            }
        }
    }

    public void onBattleEvent(BattleEvent event) {
        for (Cue cue : cues.accept(event)) play(cue);
    }

    public void playUiClick() { play(Cue.UI_CLICK); }
    public void playUiError() { play(Cue.UI_ERROR); }

    /** Called by the animator when the visual impact/landing occurs. */
    public void playCue(Cue cue) { play(cue); }

    private void play(Cue cue) {
        Sound sound = sounds.get(cue);
        if (!enabled || volume == 0f || sound == null) return;
        try {
            sound.play(volume);
        } catch (RuntimeException failure) {
            // An audio backend error must not stop valid battle playback.
            sounds.remove(cue);
            try { sound.dispose(); } catch (RuntimeException ignored) { }
            Gdx.app.error("Audio", "Cannot play " + cue.path(), failure);
        }
    }

    public void resetBattle() {
        for (Sound sound : sounds.values()) sound.stop();
        cues.reset();
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) for (Sound sound : sounds.values()) sound.stop();
    }

    public void setVolume(float volume) {
        if (!Float.isFinite(volume) || volume < 0f || volume > 1f)
            throw new IllegalArgumentException("volume must be between 0 and 1");
        this.volume = volume;
    }

    @Override
    public void dispose() {
        for (Sound sound : sounds.values()) sound.dispose();
        sounds.clear();
    }
}
