package rogueknight.core.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.utils.Disposable;

public final class BackgroundMusic implements Disposable {
    private final Music menu;
    private final Music battle;

    private Music current;
    private float currentVolume = -1f;
    private boolean enabled = true;

    /** Settings toggle: when off no track plays; turning it back on resumes the right track. */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public BackgroundMusic() {
        menu = load("music/menu_theme.ogg");
        battle = load("music/battle_theme.ogg");
    }

    private Music load(String path) {
        if (!Gdx.files.internal(path).exists()) {
            return null;
        }

        try {
            Music track = Gdx.audio.newMusic(
                Gdx.files.internal(path)
            );
            track.setLooping(true);
            return track;
        } catch (RuntimeException error) {
            Gdx.app.error("Music", "Cannot load " + path, error);
            return null;
        }
    }

    public void update(
        boolean battleScreen,
        boolean paused,
        boolean finished
    ) {
        Music wanted = !enabled ? null
            : battleScreen
            ? (finished ? null : battle)
            : menu;

        float volume = battleScreen
            ? (paused ? 0.30f : 0.80f)
            : 1f;

        if (wanted != current) {
            if (current != null) {
                current.stop();
            }

            current = wanted;
            currentVolume = -1f;

            if (current != null) {
                current.setVolume(volume);
                currentVolume = volume;
                current.play();
            }
        } else if (current != null && currentVolume != volume) {
            current.setVolume(volume);
            currentVolume = volume;
        }
    }

    public void restartBattleTrack() {
        if (battle != null) {
            battle.stop();
        }

        if (current == battle) {
            current = null;
            currentVolume = -1f;
        }
    }

    @Override
    public void dispose() {
        if (menu != null) {
            menu.dispose();
        }

        if (battle != null) {
            battle.dispose();
        }
    }
}