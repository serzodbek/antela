package uz.antela.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Rasm va videoni telefon galereyasidagi ANTELA albomiga yozadi, boshqa fayllarni Yuklanmalarga. */
final class Saqla {
    private static final class Ish { OutputStream o; Uri u; File f; String mime; }
    private static final Map<String, Ish> BOR = new ConcurrentHashMap<>();
    private static final AtomicInteger N = new AtomicInteger();

    private Saqla() { }

    static boolean can(Context c) {
        return Build.VERSION.SDK_INT >= 29 || c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    static String open(Context c, String name, String mime) {
        if (!can(c)) return "!ask";
        String n = name.replaceAll("[^A-Za-z0-9._-]", "_");
        while (n.startsWith(".")) n = n.substring(1);
        if (n.isEmpty()) n = "ANTELA";
        String t = mime == null ? "application/octet-stream" : mime;
        boolean img = t.startsWith("image/"), vid = t.startsWith("video/");
        String dir = img ? Environment.DIRECTORY_PICTURES : vid ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_DOWNLOADS;
        Ish i = new Ish();
        i.mime = t;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, n);
                v.put(MediaStore.MediaColumns.MIME_TYPE, t);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, dir + "/ANTELA");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                ContentResolver r = c.getContentResolver();
                i.u = r.insert(img ? MediaStore.Images.Media.EXTERNAL_CONTENT_URI : vid ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (i.u == null) return "!err";
                i.o = r.openOutputStream(i.u);
            } else {
                File d = new File(Environment.getExternalStoragePublicDirectory(dir), "ANTELA");
                if (!d.isDirectory() && !d.mkdirs()) return "!err";
                int p = n.lastIndexOf('.');
                String a = p > 0 ? n.substring(0, p) : n, b = p > 0 ? n.substring(p) : "";
                File f = new File(d, n);
                for (int k = 1; f.exists() && k < 1000; k++) f = new File(d, a + "_" + k + b);
                i.f = f;
                i.o = new FileOutputStream(f);
            }
            if (i.o == null) return "!err";
            String h = "s" + N.incrementAndGet();
            BOR.put(h, i);
            return h;
        } catch (IOException | RuntimeException e) {
            drop(c, i);
            return full(e) ? "!full" : "!err";
        }
    }

    static String put(String h, String b64) {
        Ish i = BOR.get(h);
        if (i == null) return "err";
        try { i.o.write(Base64.decode(b64, Base64.DEFAULT)); return "ok"; }
        catch (IOException | RuntimeException e) { return full(e) ? "full" : "err"; }
    }

    static boolean end(Context c, String h, boolean ok) {
        Ish i = BOR.remove(h);
        if (i == null) return false;
        try { i.o.close(); } catch (IOException e) { ok = false; }
        if (!ok) { drop(c, i); return false; }
        try {
            if (i.u != null) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                c.getContentResolver().update(i.u, v, null, null);
            } else MediaScannerConnection.scanFile(c.getApplicationContext(), new String[]{i.f.getPath()}, new String[]{i.mime}, null);
            return true;
        } catch (RuntimeException e) { return false; }
    }

    private static void drop(Context c, Ish i) {
        try {
            if (i.o != null) i.o.close();
        } catch (IOException e) { /* baribir o‘chiriladi */ }
        try {
            if (i.u != null) c.getContentResolver().delete(i.u, null, null);
            if (i.f != null) i.f.delete();
        } catch (RuntimeException e) { /* chala fayl qolsa ham zarar yo‘q */ }
    }

    private static boolean full(Exception e) { String m = String.valueOf(e.getMessage()); return m.contains("ENOSPC") || m.contains("No space"); }
}
