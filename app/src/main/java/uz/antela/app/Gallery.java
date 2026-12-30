package uz.antela.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Size;
import android.webkit.WebResourceResponse;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/** Telefondagi rasm va videolar: ro‘yxat, kichik rasm va asl fayl. */
final class Gallery {
    private static final Uri FILES = MediaStore.Files.getContentUri("external");
    private static final String TYPE = MediaStore.Files.FileColumns.MEDIA_TYPE;
    private static final String WHERE = TYPE + " IN (1,3) AND " + MediaStore.MediaColumns.SIZE + ">0";

    private Gallery() { }

    static String[] wants() {
        if (Build.VERSION.SDK_INT >= 34) return new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"};
        if (Build.VERSION.SDK_INT >= 33) return new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO};
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private static boolean has(Context c, String p) { return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    /** 0: ruxsat yo‘q, 1: hammasi, 2: faqat tanlanganlari. */
    static int state(Context c) {
        String[] w = wants();
        if (has(c, w[0]) || w.length > 1 && has(c, w[1])) return 1;
        return w.length > 2 && has(c, w[2]) ? 2 : 0;
    }

    static String list(Context c, String bucket, int from, int count) {
        JSONArray out = new JSONArray();
        String[] cols = {MediaStore.MediaColumns._ID, TYPE, "duration", MediaStore.MediaColumns.WIDTH, MediaStore.MediaColumns.HEIGHT,
                MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.DISPLAY_NAME};
        boolean b = bucket != null && bucket.matches("-?\\d{1,20}");
        try (Cursor q = c.getContentResolver().query(FILES, cols, b ? WHERE + " AND bucket_id=?" : WHERE, b ? new String[]{bucket} : null,
                MediaStore.MediaColumns.DATE_ADDED + " DESC, " + MediaStore.MediaColumns._ID + " DESC")) {
            if (q == null || !q.moveToPosition(Math.max(0, from))) return "[]";
            int n = Math.min(300, count);
            do {
                JSONObject o = new JSONObject();
                o.put("i", q.getLong(0));
                o.put("v", q.getInt(1) == 3 ? 1 : 0);
                o.put("d", q.getLong(2));
                o.put("w", q.getInt(3));
                o.put("h", q.getInt(4));
                o.put("z", q.getLong(5));
                o.put("t", q.getString(6) == null ? "" : q.getString(6));
                o.put("n", q.getString(7) == null ? "" : q.getString(7));
                out.put(o);
            } while (--n > 0 && q.moveToNext());
        } catch (JSONException | RuntimeException e) { return out.toString(); }
        return out.toString();
    }

    static String albums(Context c) {
        Map<String, Object[]> m = new LinkedHashMap<>();
        try (Cursor q = c.getContentResolver().query(FILES, new String[]{"bucket_id", "bucket_display_name"}, WHERE, null, MediaStore.MediaColumns.DATE_ADDED + " DESC")) {
            while (q != null && q.moveToNext()) {
                String id = q.getString(0);
                if (id == null) continue;
                Object[] x = m.get(id);
                if (x == null) m.put(id, new Object[]{q.getString(1), 1});
                else x[1] = (Integer) x[1] + 1;
            }
            JSONArray out = new JSONArray();
            for (Map.Entry<String, Object[]> e : m.entrySet()) {
                JSONObject o = new JSONObject();
                o.put("b", e.getKey());
                o.put("n", e.getValue()[0] == null ? "" : e.getValue()[0]);
                o.put("c", e.getValue()[1]);
                out.put(o);
            }
            return out.toString();
        } catch (JSONException | RuntimeException e) { return "[]"; }
    }

    static String wantsAudio() { return Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_AUDIO" : Manifest.permission.READ_EXTERNAL_STORAGE; }

    static int audioState(Context c) { return has(c, wantsAudio()) ? 1 : 0; }

    /** Telefondagi musiqalar: nomi, ijrochisi, davomiyligi. Yangisi tepada. */
    static String songs(Context c) {
        JSONArray out = new JSONArray();
        String[] cols = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.DISPLAY_NAME};
        try (Cursor q = c.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cols, MediaStore.Audio.Media.IS_MUSIC + "!=0 AND " + MediaStore.Audio.Media.SIZE + ">0", null,
                MediaStore.Audio.Media.DATE_ADDED + " DESC, " + MediaStore.Audio.Media._ID + " DESC")) {
            while (q != null && q.moveToNext() && out.length() < 5000) {
                JSONObject o = new JSONObject();
                o.put("i", q.getLong(0));
                o.put("n", q.getString(1) == null ? "" : q.getString(1));
                o.put("a", q.getString(2) == null ? "" : q.getString(2));
                o.put("d", q.getLong(3));
                o.put("z", q.getLong(4));
                o.put("t", q.getString(5) == null ? "" : q.getString(5));
                o.put("f", q.getString(6) == null ? "" : q.getString(6));
                out.put(o);
            }
        } catch (JSONException | RuntimeException e) { return out.toString(); }
        return out.toString();
    }

    /** Musiqa muqovasi, bo‘lmasa null. */
    private static Bitmap cover(Context c, Uri u) throws IOException {
        if (Build.VERSION.SDK_INT >= 29) return c.getContentResolver().loadThumbnail(u, new Size(160, 160), null);
        android.media.MediaMetadataRetriever m = new android.media.MediaMetadataRetriever();
        try {
            m.setDataSource(c, u);
            byte[] b = m.getEmbeddedPicture();
            return b == null ? null : android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length);
        } finally { try { m.release(); } catch (Exception e) { /* yopilgan */ } }
    }

    /** _g/t/i/12 kichik rasm, _g/f/v/12 asl fayl, a — musiqa. */
    static WebResourceResponse open(Context c, String path) throws IOException {
        String[] p = path.split("/");
        if (p.length != 4 || !p[3].matches("\\d{1,18}")) throw new IOException();
        boolean video = p[2].equals("v"), song = p[2].equals("a");
        long id = Long.parseLong(p[3]);
        Uri u = ContentUris.withAppendedId(song ? MediaStore.Audio.Media.EXTERNAL_CONTENT_URI : video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
        ContentResolver r = c.getContentResolver();
        try {
            if (p[1].equals("t")) {
                Bitmap b = song ? cover(c, u) : Build.VERSION.SDK_INT >= 29 ? r.loadThumbnail(u, new Size(320, 320), null)
                        : video ? MediaStore.Video.Thumbnails.getThumbnail(r, id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                        : MediaStore.Images.Thumbnails.getThumbnail(r, id, MediaStore.Images.Thumbnails.MINI_KIND, null);
                if (b == null) throw new IOException();
                ByteArrayOutputStream o = new ByteArrayOutputStream(32768);
                b.compress(Bitmap.CompressFormat.JPEG, 82, o);
                return new WebResourceResponse("image/jpeg", null, new ByteArrayInputStream(o.toByteArray()));
            }
            InputStream i = r.openInputStream(u);
            if (i == null) throw new IOException();
            String t = r.getType(u);
            return new WebResourceResponse(t == null ? "application/octet-stream" : t, null, i);
        } catch (RuntimeException e) { throw new IOException(e); }
    }
}
