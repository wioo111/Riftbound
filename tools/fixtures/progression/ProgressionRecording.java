import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.concurrent.ArrayBlockingQueue;

/** Frame capture for the opt-in test agent, from the actual rendered framebuffer. */
final class ProgressionRecording {
    private static final byte[] END = new byte[0];
    private final ArrayBlockingQueue<byte[]> frames = new ArrayBlockingQueue<>(5);
    private final Process encoder;
    private final ByteBuffer pixels;
    private final Method readTexture;
    private final int width, height;
    private long next;
    private int sampled;

    ProgressionRecording(Object target, ClassLoader loader) throws Exception {
        width = target.getClass().getField("f_83915_").getInt(target);
        height = target.getClass().getField("f_83916_").getInt(target);
        readTexture = loader.loadClass("org.lwjgl.opengl.GL45").getMethod("glGetTextureImage",
            int.class, int.class, int.class, int.class, ByteBuffer.class);
        pixels = ByteBuffer.allocateDirect(width * height * 4);
        encoder = new ProcessBuilder("ffmpeg.exe", "-loglevel", "error", "-y", "-f", "rawvideo",
            "-pixel_format", "rgba", "-video_size", width + "x" + height, "-framerate", "10",
            "-i", "-", "-an", "-vf", "vflip", "-c:v", "libx264", "-preset", "veryfast",
            "-crf", "22", "-pix_fmt", "yuv420p", "-movflags", "+faststart", "progression-video.mp4")
            .redirectError(ProcessBuilder.Redirect.appendTo(Path.of("progression-encoder.log").toFile()))
            .start();
        new Thread(this::encode, "Progression video encoder input").start();
        System.out.println("PROGRESSION_PROBE recording started " + width + "x" + height);
    }

    void frame(Object target) throws Exception {
        long now = System.nanoTime();
        if (now < next || !encoder.isAlive() || frames.remainingCapacity() == 0
            || target.getClass().getField("f_83915_").getInt(target) != width
            || target.getClass().getField("f_83916_").getInt(target) != height) return;
        next = now + 100_000_000L;
        int texture = (int) target.getClass().getMethod("m_83975_").invoke(target);
        pixels.clear();
        readTexture.invoke(null, texture, 0, 6408, 5121, pixels);
        byte[] frame = new byte[pixels.capacity()];
        pixels.get(frame);
        if (frames.offer(frame)) sampled++;
    }

    void finish() throws InterruptedException {
        frames.put(END);
        System.out.println("PROGRESSION_PROBE recording ended frames=" + sampled);
    }

    private void encode() {
        try {
            try (var sink = encoder.getOutputStream()) {
                while (true) {
                    byte[] frame = frames.take();
                    if (frame == END) break;
                    sink.write(frame);
                }
            }
            System.out.println("PROGRESSION_PROBE encoder exit=" + encoder.waitFor());
        } catch (IOException | InterruptedException error) {
            error.printStackTrace();
        }
    }
}
