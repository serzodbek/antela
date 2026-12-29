package uz.antela.app;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.util.Base64;

import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.AudioEncoderSettings;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.DefaultEncoderFactory;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.EditedMediaItemSequence;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.ProgressHolder;
import androidx.media3.transformer.Transformer;
import androidx.media3.transformer.VideoEncoderSettings;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Videoni yuklashdan oldin telefonning o‘zida kichraytiradi va qirqadi. Asl fayl o‘zgarmaydi. */
final class Zip {
    interface Say { void to(String id, String state, String value); }

    private final Context c;
    private final Say say;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Uri> last = new ArrayList<>();
    private Transformer now;
    private String nowId;
    private Uri src;
    private String srcId;

    Zip(Context c, Say say) { this.c = c; this.say = (i, k, v) -> { android.util.Log.i("ANTELA-zip", k + " " + v); say.to(i, k, v); }; clean(); }

    private File dir() { File d = new File(c.getCacheDir(), "zip"); d.mkdirs(); return d; }

    private void clean() { File[] a = dir().listFiles(); if (a != null) for (File f : a) f.delete(); }

    private static boolean ok(String id) { return id != null && id.matches("[a-z0-9]{4,40}"); }

    File out(String id) { return ok(id) ? new File(dir(), id + ".mp4") : null; }

    /** Oxirgi tanlangan fayllar: qayta nusxalamasdan shu joyidan o‘qiladi. */
    synchronized void picked(List<Uri> l) { last.clear(); last.addAll(l); }

    synchronized boolean from(String id, String name, long size) {
        if (!ok(id)) return false;
        ContentResolver r = c.getContentResolver();
        for (Uri u : last) {
            try (Cursor q = r.query(u, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
                if (q != null && q.moveToFirst() && name.equals(q.getString(0)) && q.getLong(1) == size) {
                    r.openInputStream(u).close();
                    src = u;
                    srcId = id;
                    return true;
                }
            } catch (IOException | RuntimeException e) { android.util.Log.i("ANTELA-zip", "manba " + e); /* ruxsati tugagan bo‘lsa, sahifa faylni o‘zi beradi */ }
        }
        return false;
    }

    synchronized boolean put(String id, String b64, boolean first) {
        if (!ok(id)) return false;
        File f = new File(dir(), id + ".in");
        try (FileOutputStream o = new FileOutputStream(f, !first)) {
            o.write(Base64.decode(b64, Base64.DEFAULT));
            src = Uri.fromFile(f);
            srcId = id;
            return true;
        } catch (IOException | RuntimeException e) { android.util.Log.i("ANTELA-zip", "yozish " + e); f.delete(); return false; }
    }

    void go(String id, int side, int bits, long from, long to, boolean mute) {
        android.util.Log.i("ANTELA-zip", "boshlandi " + side + " " + bits + " " + (src == null ? null : src.getScheme()));
        ui.post(() -> {
            if (!ok(id) || !id.equals(srcId)) { say.to(id, "er", "src"); return; }
            stop();
            try {
                MediaItem.Builder m = new MediaItem.Builder().setUri(src);
                if (from > 0 || to > 0) {
                    MediaItem.ClippingConfiguration.Builder k = new MediaItem.ClippingConfiguration.Builder().setStartPositionMs(from);
                    if (to > from) k.setEndPositionMs(to);
                    m.setClippingConfiguration(k.build());
                }
                EditedMediaItem.Builder e = new EditedMediaItem.Builder(m.build()).setRemoveAudio(mute);
                if (side > 0) {
                    int h = height(src, side);
                    if (h > 0) e.setEffects(new Effects(Collections.emptyList(), Collections.<Effect>singletonList(Presentation.createForHeight(h))));
                }
                Transformer.Builder t = new Transformer.Builder(c);
                if (side > 0 || bits > 0) t.setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC);
                if (bits > 0) t.setEncoderFactory(new DefaultEncoderFactory.Builder(c).setEnableFallback(true)
                        .setRequestedVideoEncoderSettings(new VideoEncoderSettings.Builder().setBitrate(bits).build())
                        .setRequestedAudioEncoderSettings(new AudioEncoderSettings.Builder().setBitrate(96000).build()).build());
                Transformer w = t.addListener(new Transformer.Listener() {
                    @Override
                    public void onCompleted(Composition x, ExportResult r) {
                        if (!id.equals(nowId)) return;
                        end();
                        say.to(id, "ok", String.valueOf(out(id).length()));
                    }

                    @Override
                    public void onError(Composition x, ExportResult r, ExportException z) {
                        if (!id.equals(nowId)) return;
                        end();
                        out(id).delete();
                        say.to(id, "er", z.getErrorCodeName());
                    }
                }).build();
                Composition.Builder b = new Composition.Builder(new EditedMediaItemSequence.Builder(e.build()).build());
                if (Build.VERSION.SDK_INT >= 29 && side > 0) b.setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL);
                now = w;
                nowId = id;
                w.start(b.build(), out(id).getPath());
                ui.postDelayed(tick, 300);
            } catch (RuntimeException z) {
                end();
                say.to(id, "er", String.valueOf(z.getMessage()));
            }
        });
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (now == null) return;
            ProgressHolder p = new ProgressHolder();
            if (now.getProgress(p) == Transformer.PROGRESS_STATE_AVAILABLE) say.to(nowId, "p", String.valueOf(p.progress));
            ui.postDelayed(this, 400);
        }
    };

    private void end() {
        ui.removeCallbacks(tick);
        now = null;
        nowId = null;
        File f = new File(dir(), srcId + ".in");
        f.delete();
    }

    void stop() {
        Runnable r = () -> {
            if (now == null) return;
            Transformer t = now;
            String id = nowId;
            ui.removeCallbacks(tick);
            now = null;
            nowId = null;
            t.cancel();
            out(id).delete();
        };
        if (Looper.myLooper() == Looper.getMainLooper()) r.run(); else ui.post(r);
    }

    void done(String id) { File f = out(id); if (f != null) f.delete(); }

    /** Qisqa tomoni so‘ralgan o‘lchamga keladigan balandlik. 0 bo‘lsa, kichraytirish shart emas. */
    private int height(Uri u, int side) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(c, u);
            int w = num(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH), h = num(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT), a = num(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            if (a % 180 != 0) { int x = w; w = h; h = x; }
            if (w <= 0 || h <= 0 || Math.min(w, h) <= side) return 0;
            int z = h <= w ? side : (int) Math.round((double) side * h / w);
            return z - z % 2;
        } catch (RuntimeException e) { return side; }
        finally { try { r.release(); } catch (IOException | RuntimeException e) { /* yopildi */ } }
    }

    private static int num(MediaMetadataRetriever r, int k) { String s = r.extractMetadata(k); try { return s == null ? 0 : Integer.parseInt(s); } catch (NumberFormatException e) { return 0; } }
}
