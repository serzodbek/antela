package uz.antela.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;

/** Bosh ekrandagi oxirgi chatlar. PIN qo‘yilgan bo‘lsa, yozishma ko‘rinmaydi. */
public class Vidjet extends AppWidgetProvider {
    private static final int[] ROW = {R.id.q1, R.id.q2, R.id.q3, R.id.q4, R.id.q5}, ICO = {R.id.i1, R.id.i2, R.id.i3, R.id.i4, R.id.i5}, NOM = {R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5}, TXT = {R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5}, VAQ = {R.id.v1, R.id.v2, R.id.v3, R.id.v4, R.id.v5}, SON = {R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int i : ids) draw(c, m, i); }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle b) { draw(c, m, id); }

    private static int[] ids(Context c, AppWidgetManager m) { return m == null ? new int[0] : m.getAppWidgetIds(new ComponentName(c, Vidjet.class)); }

    static void all(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int i : ids(c, m)) draw(c, m, i);
    }

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("yaqin", Context.MODE_PRIVATE); }

    /** Ilova yopiq turganda kelgan xabar ham vidjetda ko‘rinadi. */
    static synchronized void bump(Context c, String tag, String name, String text, long at) {
        if (ids(c, AppWidgetManager.getInstance(c)).length == 0) return;
        try {
            JSONObject o = new JSONObject(p(c).getString("j", "{}"));
            JSONArray l = o.optJSONArray("l"), n = new JSONArray();
            JSONObject x = null;
            for (int i = 0; l != null && i < l.length(); i++) if (tag.equals(l.getJSONObject(i).optString("t"))) x = l.getJSONObject(i);
            if (x == null) x = new JSONObject().put("t", tag).put("n", name);
            x.put("x", text).put("at", at).put("u", x.optInt("u") + 1);
            n.put(x);
            for (int i = 0; l != null && i < l.length() && n.length() < 8; i++) if (l.getJSONObject(i) != x && !tag.equals(l.getJSONObject(i).optString("t"))) n.put(l.getJSONObject(i));
            p(c).edit().putString("j", o.put("l", n).toString()).commit();
        } catch (JSONException e) { return; }
        all(c);
    }

    private static PendingIntent open(Context c, int q, String chat) {
        return PendingIntent.getActivity(c, 300 + q, new Intent(c, MainActivity.class).setAction("vidjet:" + chat).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", chat), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static String when(long t) {
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        b.setTimeInMillis(t);
        if (a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR) && a.get(Calendar.YEAR) == b.get(Calendar.YEAR)) return String.format(java.util.Locale.ROOT, "%02d:%02d", b.get(Calendar.HOUR_OF_DAY), b.get(Calendar.MINUTE));
        return String.format(java.util.Locale.ROOT, "%02d.%02d", b.get(Calendar.DAY_OF_MONTH), b.get(Calendar.MONTH) + 1);
    }

    private static void draw(Context c, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.vidjet);
        JSONObject o;
        try { o = new JSONObject(p(c).getString("j", "{}")); } catch (JSONException e) { o = new JSONObject(); }
        JSONArray l = o.optJSONArray("l");
        boolean pin = o.optInt("pin") == 1;
        Bundle b = m.getAppWidgetOptions(id);
        int h = b == null ? 0 : b.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT), max = h < 60 ? 3 : Math.max(1, Math.min(5, (h - 52) / 54)), n = pin || l == null ? 0 : Math.min(max, l.length());
        String[] t = {Aloqa.words(c, "Chatlar", "Чаты", "Chats"), Aloqa.words(c, "PIN qo‘yilgan, chatlar yashirin", "Установлен PIN, чаты скрыты", "PIN is on, chats are hidden"), Aloqa.words(c, "Oxirgi chatlar shu yerda chiqadi", "Здесь появятся последние чаты", "Recent chats will appear here")};
        v.setTextViewText(R.id.sarlavha, t[0]);
        v.setViewVisibility(R.id.bosh, n == 0 ? View.VISIBLE : View.GONE);
        v.setTextViewText(R.id.bosh, pin ? t[1] : t[2]);
        v.setOnClickPendingIntent(R.id.tepa, open(c, 0, ""));
        v.setOnClickPendingIntent(R.id.bosh, open(c, 0, ""));
        v.setOnClickPendingIntent(R.id.yoz, open(c, 1, "~|~new|"));
        for (int i = 0; i < ROW.length; i++) {
            if (i >= n) { v.setViewVisibility(ROW[i], View.GONE); continue; }
            JSONObject x = l.optJSONObject(i);
            String tag = x.optString("t"), nm = x.optString("n");
            v.setViewVisibility(ROW[i], View.VISIBLE);
            Bitmap f = BitmapFactory.decodeFile(Tez.icon(c, tag).getPath());
            v.setImageViewBitmap(ICO[i], f == null ? Surat.letter(nm.isEmpty() ? "A" : nm, 128) : Surat.round(f, 128));
            v.setTextViewText(NOM[i], nm);
            v.setTextViewText(TXT[i], x.optString("x"));
            v.setTextViewText(VAQ[i], x.optLong("at") > 0 ? when(x.optLong("at")) : "");
            int u = x.optInt("u");
            v.setViewVisibility(SON[i], u > 0 ? View.VISIBLE : View.GONE);
            v.setTextViewText(SON[i], u > 99 ? "99+" : String.valueOf(u));
            v.setOnClickPendingIntent(ROW[i], open(c, 10 + i, tag + "|"));
        }
        m.updateAppWidget(id, v);
    }
}
