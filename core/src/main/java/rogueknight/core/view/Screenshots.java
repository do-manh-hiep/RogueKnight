package rogueknight.core.view;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.ScreenUtils;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.zip.Deflater;

/** Saves the current back buffer (after CRT) as a PNG. F12 in game; also used by the UI tour. */
public final class Screenshots {
    private Screenshots() { }

    /** F12: saves into ~/RogueKnight/{folder}/ with a timestamped name. Returns the file path. */
    public static String save(String folder) {
        String name = "rogueknight-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        return write(Gdx.files.external("RogueKnight/" + folder + "/" + name + ".png"));
    }

    /** Saves to an absolute file path. Returns the file path. */
    public static String saveTo(String absolutePath) {
        return write(Gdx.files.absolute(absolutePath));
    }

    private static String write(FileHandle file) {
        int width = Gdx.graphics.getBackBufferWidth();
        int height = Gdx.graphics.getBackBufferHeight();
        // PixmapIO.writePNG(..., flipY = true) already turns the GL bottom-up rows into image rows.
        byte[] pixels = ScreenUtils.getFrameBufferPixels(0, 0, width, height, false);
        for (int i = 3; i < pixels.length; i += 4) pixels[i] = (byte) 255; // drop window alpha
        Pixmap pixmap = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        try {
            BufferUtils.copy(pixels, 0, pixmap.getPixels(), pixels.length);
            file.parent().mkdirs();
            PixmapIO.writePNG(file, pixmap, Deflater.DEFAULT_COMPRESSION, true);
        } finally {
            pixmap.dispose();
        }
        return file.file().getAbsolutePath();
    }
}
