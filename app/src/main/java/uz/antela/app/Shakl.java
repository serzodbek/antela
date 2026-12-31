package uz.antela.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.Segmentation;
import com.google.mlkit.vision.segmentation.SegmentationMask;
import com.google.mlkit.vision.segmentation.Segmenter;
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Rasmda odam qayerda ekanini topadi. Model ilovaning ichida, internet kerak emas. */
final class Shakl {
    interface Say { void to(int w, int h, String m); }

    private static final ExecutorService E = Executors.newSingleThreadExecutor();
    private static Segmenter g;

    private Shakl() { }

    static void run(String jpg, Say say) {
        E.execute(() -> {
            try {
                byte[] d = Base64.decode(jpg, Base64.DEFAULT);
                Bitmap b = BitmapFactory.decodeByteArray(d, 0, d.length);
                if (b == null) { say.to(0, 0, ""); return; }
                if (g == null) g = Segmentation.getClient(new SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.STREAM_MODE).build());
                g.process(InputImage.fromBitmap(b, 0)).addOnCompleteListener(E, t -> {
                    if (!t.isSuccessful() || t.getResult() == null) { android.util.Log.w("ANTELA", "shakl", t.getException()); say.to(0, 0, ""); return; }
                    SegmentationMask m = t.getResult();
                    int w = m.getWidth(), h = m.getHeight(), W = w / 2, H = h / 2;
                    ByteBuffer q = m.getBuffer();
                    q.rewind();
                    FloatBuffer f = q.asFloatBuffer();
                    byte[] o = new byte[W * H];
                    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                        int a = (y * 2) * w + x * 2;
                        float v = (f.get(a) + f.get(a + 1) + f.get(a + w) + f.get(a + w + 1)) / 4f;
                        v = (v - .25f) / .5f;
                        o[y * W + x] = (byte) (v <= 0 ? 0 : v >= 1 ? 255 : (int) (v * v * (3 - 2 * v) * 255));
                    }
                    say.to(W, H, Base64.encodeToString(o, Base64.NO_WRAP));
                });
            } catch (RuntimeException | LinkageError e) { android.util.Log.w("ANTELA", "shakl", e); say.to(0, 0, ""); }
        });
    }
}
