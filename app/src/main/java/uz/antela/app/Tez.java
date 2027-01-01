package uz.antela.app;

import android.app.Notification;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Belgini bosib turganda chiqadigan yorliqlar va “Ulashish” oynasidagi yaqin odamlar. */
final class Tez {
    static final String ODAM = "uz.antela.app.odam";

    private Tez() { }

    static File icon(Context c, String tag) { return new File(new File(c.getFilesDir(), "ic"), Aloqa.md5(tag) + ".png"); }

    /** Sahifadan: {pin, l:[{t,n,x,at,u,k,ic}], w:[yangi, saqlangan, qr]} */
    static synchronized void set(Context c, String json) {
        try {
            JSONObject o = new JSONObject(json);
            JSONArray l = o.optJSONArray("l");
            File d = new File(c.getFilesDir(), "ic");
            if (!d.isDirectory() && !d.mkdirs()) return;
            java.util.Set<String> keep = new java.util.HashSet<>();
            for (int i = 0; l != null && i < l.length(); i++) {
                JSONObject x = l.getJSONObject(i);
                File f = icon(c, x.optString("t"));
                keep.add(f.getName());
                String b = x.optString("ic");
                if (!b.isEmpty()) try (FileOutputStream q = new FileOutputStream(f)) { q.write(Base64.decode(b, Base64.DEFAULT)); }
                x.remove("ic");
            }
            File[] a = d.listFiles();
            if (a != null) for (File f : a) if (!keep.contains(f.getName())) f.delete();
            c.getSharedPreferences("yaqin", Context.MODE_PRIVATE).edit().putString("j", o.toString()).commit();
            shortcuts(c, o);
            Vidjet.all(c);
        } catch (JSONException | IOException | RuntimeException e) { Log.w("ANTELA-yorliq", String.valueOf(e.getMessage())); }
    }

    private static Intent go(Context c, String chat) {
        return new Intent(c, MainActivity.class).setAction("chat:" + chat).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", chat);
    }

    private static void shortcuts(Context c, JSONObject o) throws JSONException {
        ShortcutManager m = c.getSystemService(ShortcutManager.class);
        if (m == null) return;
        List<ShortcutInfo> s = new ArrayList<>();
        JSONArray l = o.optJSONArray("l"), w = o.optJSONArray("w");
        boolean pin = o.optInt("pin") == 1;
        int max = m.getMaxShortcutCountPerActivity(), n = pin || l == null ? 0 : Math.min(l.length(), 6), rank = 0;
        for (int i = 0; i < Math.min(2, n); i++) s.add(person(c, l.getJSONObject(i), rank++));
        String[][] a = {{"~yangi", "~|~new|", "#2F7FE3", "M4 20l1-4L16 5l3 3L8 19z"}, {"~saqla", "~|~sav|", "#4D6A86", "b"}, {"~qr", "~|~qr|", "#7A55C7", "q"}};
        for (int i = 0; i < a.length && s.size() < max; i++)
            s.add(new ShortcutInfo.Builder(c, a[i][0]).setShortLabel(w == null ? "ANTELA" : w.optString(i, "ANTELA")).setIcon(Icon.createWithAdaptiveBitmap(sign(i, android.graphics.Color.parseColor(a[i][2])))).setIntent(go(c, a[i][1])).setRank(rank++).build());
        for (int i = 2; i < n && s.size() < max; i++) s.add(person(c, l.getJSONObject(i), rank++));
        m.setDynamicShortcuts(s);
    }

    private static ShortcutInfo person(Context c, JSONObject x, int rank) {
        String t = x.optString("t"), n = x.optString("n", "ANTELA");
        Bitmap b = BitmapFactory.decodeFile(icon(c, t).getPath());
        ShortcutInfo.Builder q = new ShortcutInfo.Builder(c, t).setShortLabel(n.isEmpty() ? "ANTELA" : n).setIcon(Icon.createWithAdaptiveBitmap(pad(b == null ? Surat.letter(n, 192) : b)))
                .setIntent(go(c, t + "|")).setRank(rank).setCategories(Collections.singleton(ODAM));
        if (Build.VERSION.SDK_INT >= 29) q.setLongLived(true).setPerson(new android.app.Person.Builder().setName(n.isEmpty() ? "ANTELA" : n).setKey(t).build());
        return q.build();
    }

    /** Moslashuvchi belgi: rasm o‘rtadagi 72/108 qismni to‘ldiradi. */
    private static Bitmap pad(Bitmap b) {
        int z = 216;
        Bitmap o = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(o);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        int mid = b.getPixel(b.getWidth() / 2, Math.max(0, b.getHeight() / 12));
        c.drawColor(0xFF000000 | mid);
        c.drawBitmap(b, null, new android.graphics.RectF(z * .155f, z * .155f, z * .845f, z * .845f), p);
        return o;
    }

    private static Bitmap sign(int k, int color) {
        int z = 216;
        Bitmap o = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(o);
        c.drawColor(color);
        c.translate(z * .31f, z * .31f);
        c.scale(z * .38f / 24, z * .38f / 24);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        android.graphics.Path h = new android.graphics.Path();
        if (k == 0) { h.moveTo(4, 20); h.lineTo(5, 16); h.lineTo(16, 5); h.lineTo(19, 8); h.lineTo(8, 19); h.close(); h.moveTo(14, 7); h.lineTo(17, 10); }
        else if (k == 1) { h.moveTo(7, 4); h.lineTo(17, 4); h.lineTo(17, 20); h.lineTo(12, 16); h.lineTo(7, 20); h.close(); }
        else { h.addRoundRect(4, 4, 10, 10, 1, 1, android.graphics.Path.Direction.CW); h.addRoundRect(14, 4, 20, 10, 1, 1, android.graphics.Path.Direction.CW); h.addRoundRect(4, 14, 10, 20, 1, 1, android.graphics.Path.Direction.CW); h.moveTo(14, 14); h.lineTo(16, 14); h.lineTo(16, 16); h.moveTo(20, 14); h.lineTo(20, 20); h.lineTo(15, 20); }
        c.drawPath(h, p);
        return o;
    }

    /** Android 11+: bildirishnoma “Suhbatlar” bo‘limida, odamning rasmi bilan chiqadi. */
    static void talk(Context c, Notification.Builder b, String tag, String name, Bitmap face, boolean many) {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            ShortcutInfo.Builder q = new ShortcutInfo.Builder(c, tag).setShortLabel(name.isEmpty() ? "ANTELA" : name).setLongLived(true).setIcon(Icon.createWithAdaptiveBitmap(pad(face))).setIntent(go(c, tag + "|")).setCategories(Collections.singleton(ODAM));
            if (!many) q.setPerson(new android.app.Person.Builder().setName(name.isEmpty() ? "ANTELA" : name).setKey(tag).build());
            boolean pin = false;
            try { pin = new JSONObject(c.getSharedPreferences("yaqin", Context.MODE_PRIVATE).getString("j", "{}")).optInt("pin") == 1; } catch (JSONException e) { /* bo‘sh */ }
            if (pin) return;
            c.getSystemService(ShortcutManager.class).pushDynamicShortcut(q.setRank(5).build());
            b.setShortcutId(tag);
        } catch (RuntimeException e) { Log.i("ANTELA-yorliq", "suhbat: " + e.getMessage()); }
    }
}
