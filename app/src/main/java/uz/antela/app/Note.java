package uz.antela.app;

import android.app.NotificationManager;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Bildirishnomadagi “Javob berish” va “O‘qildi”. Ilova yopiq bo‘lsa, amal navbatda turadi va ochilganda bajariladi. */
public class Note extends BroadcastReceiver {
    static final String KEY = "javob";

    @Override
    public void onReceive(Context c, Intent i) {
        String tag = i.getStringExtra("tag");
        if (tag == null) return;
        String text = "";
        Bundle b = RemoteInput.getResultsFromIntent(i);
        if (b != null && b.getCharSequence(KEY) != null) text = b.getCharSequence(KEY).toString().trim();
        if (text.length() > 4000) text = text.substring(0, 4000);
        final String say = text, cid = java.util.UUID.randomUUID().toString();
        c.getSystemService(NotificationManager.class).cancel(tag, 1);
        Xabar.of(c).forget(tag);
        // sahifa ochiq turgan bo‘lsa, ishni o‘zi bajaradi; yopiq bo‘lsa, telefon serverga o‘zi yuboradi
        if (MainActivity.alive()) { put(c, tag, say, cid); MainActivity.wake(); return; }
        final PendingResult r = goAsync();
        final Context x = c.getApplicationContext();
        new Thread(() -> {
            try {
                if (!direct(x, tag, say, cid)) put(x, tag, say, cid);
            } finally { r.finish(); }
        }).start();
    }

    private static boolean direct(Context c, String tag, String text, String cid) {
        int k = tag.indexOf('|');
        if (k < 0) return false;
        String ac = tag.substring(0, k), sid = tag.substring(k + 1);
        if (!sid.matches("[0-9a-f-]{36}")) return false;
        JSONArray a = Aloqa.conf(c).optJSONArray("acc");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject q = a.optJSONObject(i);
            if (!ac.equals(q.optString("ac"))) continue;
            for (int n = 0; n < 2; n++) try {
                JSONObject b = new JSONObject().put("p_key", q.optString("key")).put("p_sid", sid);
                boolean ok = Aloqa.rpc(c, text.isEmpty() ? "push_read" : "push_send", text.isEmpty() ? b : b.put("p_client", cid).put("p_body", text)) != null;
                if (ok && !text.isEmpty()) try { Aloqa.rpc(c, "push_read", new JSONObject().put("p_key", q.optString("key")).put("p_sid", sid)); } catch (java.io.IOException | JSONException e) { /* keyin o‘qiladi */ }
                return ok;
            } catch (java.io.IOException | JSONException e) { if (String.valueOf(e.getMessage()).startsWith("HTTP")) return false; }
        }
        return false;
    }

    private static void put(Context c, String tag, String text, String cid) {
        SharedPreferences p = c.getSharedPreferences("amal", Context.MODE_PRIVATE);
        synchronized (Note.class) {
            try {
                JSONArray a = new JSONArray(p.getString("a", "[]"));
                a.put(new JSONObject().put("tag", tag).put("t", text).put("at", System.currentTimeMillis()).put("cid", cid));
                p.edit().putString("a", a.toString()).commit();
            } catch (JSONException e) { p.edit().remove("a").apply(); }
        }
    }

    static String take(Context c) {
        SharedPreferences p = c.getSharedPreferences("amal", Context.MODE_PRIVATE);
        synchronized (Note.class) {
            String a = p.getString("a", "[]");
            p.edit().remove("a").commit();
            return a;
        }
    }
}
