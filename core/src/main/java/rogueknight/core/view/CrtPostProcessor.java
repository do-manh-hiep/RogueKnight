package rogueknight.core.view;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

/** CRT post-processing adapted from the supplied crt_filter.py; gameplay stays synchronous. */
public final class CrtPostProcessor implements Disposable {
    private final FrameBuffer frame;
    private final TextureRegion image;
    private final ShaderProgram shader;
    private final SpriteBatch batch;
    private final Matrix4 screen = new Matrix4();
    private boolean enabled = true;

    public CrtPostProcessor(int width, int height) {
        shader = new ShaderProgram(
                Gdx.files.internal("shaders/shotgun-crt.vert"),
                Gdx.files.internal("shaders/shotgun-crt.frag"));
        if (!shader.isCompiled()) {
            String log = shader.getLog();
            shader.dispose();
            throw new IllegalStateException("Cannot compile CRT shader: " + log);
        }
        // Render the 640x480 world into a 2x framebuffer: pixel art scales by whole numbers and text is
        // rasterised at twice the detail (see UiSkin.TEXT_SUPERSAMPLE).
        frame = new FrameBuffer(Pixmap.Format.RGBA8888, width * UiSkin.TEXT_SUPERSAMPLE,
                height * UiSkin.TEXT_SUPERSAMPLE, false);
        frame.getColorBufferTexture().setFilter(
                Texture.TextureFilter.Linear, Texture.TextureFilter.Nearest);
        image = new TextureRegion(frame.getColorBufferTexture());
        image.flip(false, true);
        batch = new SpriteBatch(1000, shader);
    }

    public void toggle() { enabled = !enabled; }
    public boolean isEnabled() { return enabled; }

    public void begin() {
        frame.begin();
        Gdx.gl.glClearColor(14f / 255f, 19f / 255f, 40f / 255f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    }

    public void end(Viewport viewport) {
        frame.end();
        int width = Gdx.graphics.getWidth();
        int height = Gdx.graphics.getHeight();
        if (width <= 0 || height <= 0) return;

        // Draw into the same fitted rectangle used by viewport.unproject().
        HdpiUtils.glViewport(0, 0, width, height);
        Gdx.gl.glClearColor(14f / 255f, 19f / 255f, 40f / 255f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        batch.setProjectionMatrix(screen.setToOrtho2D(0, 0, width, height));
        batch.disableBlending();
        batch.begin();
        shader.setUniformf("u_resolution",
                Math.max(1, HdpiUtils.toBackBufferX(viewport.getScreenWidth())),
                Math.max(1, HdpiUtils.toBackBufferY(viewport.getScreenHeight())));
        shader.setUniformf("u_strength", enabled ? 0.65f : 0f);
        batch.draw(image, viewport.getScreenX(), viewport.getScreenY(),
                viewport.getScreenWidth(), viewport.getScreenHeight());
        batch.end();
    }

    @Override
    public void dispose() {
        batch.dispose();
        shader.dispose();
        frame.dispose();
    }
}
