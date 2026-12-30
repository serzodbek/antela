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
        SharedPreferences p = c.getSharedPreferences("amal", Context.MODE_PRIVATE);
        synchronized (Note.class) {
            try {
                JSONArray a = new JSONArray(p.getString("a", "[]"));
                a.put(new JSONObject().put("tag", tag).put("t", text).put("at", System.currentTimeMillis()));
                p.edit().putString("a", a.toString()).commit();
            } catch (JSONException e) { p.edit().remove("a").apply(); }
        }
        c.getSystemService(NotificationManager.class).cancel(tag, 1);
        MainActivity.wake();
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
