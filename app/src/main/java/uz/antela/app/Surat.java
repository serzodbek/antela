package uz.antela.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Bildirishnoma, yorliq va vidjet uchun rasmlar: dumaloq qirqish, harfli belgi, serverdan kichik rasm. */
final class Surat {
    private static final int[][] RANG = {{0xFFA04F9C, 0xFF5C2C63}, {0xFF3F9A55, 0xFF1F5230}, {0xFF3D6FB8, 0xFF23406F}, {0xFFB85A3A, 0xFF6A2F1E}, {0xFF1F8F8A, 0xFF0F4D4C}, {0xFFC4466A, 0xFF6F2440}, {0xFF6A55C0, 0xFF392C70}, {0xFFB3852F, 0xFF634716}};

    private Surat() { }

    static Bitmap round(Bitmap b, int z) {
        if (b == null) return null;
        Bitmap o = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(o);
        float k = z / (float) Math.min(b.getWidth(), b.getHeight());
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(k, k);
        m.postTranslate((z - b.getWidth() * k) / 2, (z - b.getHeight() * k) / 2);
        BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        s.setLocalMatrix(m);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setShader(s);
        c.drawCircle(z / 2f, z / 2f, z / 2f, p);
        return o;
    }

    static Bitmap letter(String n, int z) {
        long h = 7;
        for (int i = 0; i < n.length(); ) { int x = n.codePointAt(i); h = (h * 33 + x) & 0xFFFFFFFFL; i += Character.charCount(x); }
        int[] r = RANG[(int) (h % RANG.length)];
        Bitmap o = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(o);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, z, z, r[0], r[1], Shader.TileMode.CLAMP));
        c.drawCircle(z / 2f, z / 2f, z / 2f, p);
        StringBuilder t = new StringBuilder();
        for (String w : n.trim().split("\\s+")) if (!w.isEmpty() && t.codePointCount(0, t.length()) < 2) t.appendCodePoint(w.codePointAt(0));
        p.setShader(null);
        p.setColor(0xFFFFFFFF);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(z * .4f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(t.toString().toUpperCase(), z / 2f, z / 2f - (p.descent() + p.ascent()) / 2, p);
        return o;
    }

    private static byte[] get(String u, String[] h, int max) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(6000);
            c.setReadTimeout(8000);
            for (int i = 0; i + 1 < h.length; i += 2) c.setRequestProperty(h[i], h[i + 1]);
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] q = new byte[16384];
            try (InputStream in = c.getInputStream()) { for (int n; (n = in.read(q)) > 0; ) { b.write(q, 0, n); if (b.size() > max) throw new IOException("katta"); } }
            return b.toByteArray();
        } finally { c.disconnect(); }
    }

    private static Bitmap small(byte[] d, int z) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(d, 0, d.length, o);
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= z) s *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = s;
        return BitmapFactory.decodeByteArray(d, 0, d.length, o);
    }

    /** Profil rasmi ochiq omborda turadi va telefonda saqlanib qoladi. */
    static Bitmap face(Context c, String path, String name) {
        if (path != null && !path.isEmpty() && path.matches("[A-Za-z0-9/_.-]{3,200}") && !path.contains("..")) try {
            File d = new File(c.getCacheDir(), "yuz"), f = new File(d, Aloqa.md5(path) + ".png");
            if (f.isFile()) { Bitmap b = BitmapFactory.decodeFile(f.getPath()); if (b != null) return b; }
            Bitmap b = round(small(get(Aloqa.conf(c).optString("url") + "/storage/v1/object/public/avatars/" + path, new String[0], 1500000), 192), 192);
            if (b != null) {
                if (d.isDirectory() || d.mkdirs()) {
                    File[] a = d.listFiles();
                    if (a != null && a.length > 80) for (File x : a) x.delete();
                    try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
                }
                return b;
            }
        } catch (IOException | RuntimeException e) { Log.i("ANTELA-rasm", "yuz olinmadi: " + e.getMessage()); }
        return letter(name == null || name.isEmpty() ? "A" : name, 192);
    }

    /** Xabardagi rasm: faqat shu telefon kaliti bilan, o‘zi a’zo bo‘lgan chatdan. */
    static Uri photo(Context c, String path, String key) {
        if ("SINOV".equals(path)) try { Bitmap q = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888); new Canvas(q).drawColor(0xFF2F9E62); return Picks.keep(c, q); } catch (IOException e) { return null; }
        if (path == null || path.isEmpty() || !path.matches("[A-Za-z0-9/_.-]{3,300}") || path.contains("..")) return null;
        try {
            String k = Aloqa.conf(c).optString("key");
            Bitmap b = small(get(Aloqa.conf(c).optString("url") + "/storage/v1/object/authenticated/media/" + path, new String[]{"apikey", k, "Authorization", "Bearer " + k, "x-antela-key", key}, 12000000), 900);
            return b == null ? null : Picks.keep(c, b);
        } catch (IOException | RuntimeException e) { Log.i("ANTELA-rasm", "rasm olinmadi: " + e.getMessage()); return null; }
    }
}
