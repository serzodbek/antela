package uz.antela.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Eslatmalar: ilova yopiq bo‘lsa ham vaqti kelganda chiqadi. */
public class Eslat extends BroadcastReceiver {
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("eslatma", Context.MODE_PRIVATE); }

    static synchronized void set(Context c, String json, String acc) {
        p(c).edit().putString("a" + acc, json).commit();
        next(c);
    }

    private static PendingIntent pi(Context c) { return PendingIntent.getBroadcast(c, 77, new Intent(c, Eslat.class).setAction("vaqt"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }

    static synchronized void next(Context c) {
        long best = Long.MAX_VALUE, now = System.currentTimeMillis();
        for (java.util.Map.Entry<String, ?> e : p(c).getAll().entrySet()) if (e.getKey().startsWith("a")) try {
            JSONArray a = new JSONArray(String.valueOf(e.getValue()));
            for (int i = 0; i < a.length(); i++) { long t = a.getJSONObject(i).optLong("at"); if (t > now - 2000 && t < best) best = t; }
        } catch (JSONException x) { /* bo‘sh */ }
        AlarmManager m = c.getSystemService(AlarmManager.class);
        if (best == Long.MAX_VALUE) { m.cancel(pi(c)); return; }
        try {
            if (Build.VERSION.SDK_INT < 31 || m.canScheduleExactAlarms()) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Math.max(best, now + 500), pi(c));
            else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Math.max(best, now + 500), pi(c));
        } catch (RuntimeException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Math.max(best, now + 500), pi(c)); }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        long now = System.currentTimeMillis();
        synchronized (Eslat.class) {
            for (java.util.Map.Entry<String, ?> e : p(c).getAll().entrySet()) if (e.getKey().startsWith("a")) try {
                JSONArray a = new JSONArray(String.valueOf(e.getValue())), q = new JSONArray();
                for (int k = 0; k < a.length(); k++) {
                    JSONObject x = a.getJSONObject(k);
                    if (x.optLong("at") > now + 1500) { q.put(x); continue; }
                    if (!Aloqa.visible) show(c, x, e.getKey().substring(1), k);
                }
                if (q.length() != a.length()) p(c).edit().putString(e.getKey(), q.toString()).commit();
            } catch (JSONException x) { /* bo‘sh */ }
        }
        next(c);
    }

    private static void show(Context c, JSONObject x, String acc, int k) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        NotificationChannel q = new NotificationChannel("eslatma", Aloqa.words(c, "Eslatmalar", "Напоминания", "Reminders"), NotificationManager.IMPORTANCE_HIGH);
        q.enableVibration(true);
        m.createNotificationChannel(q);
        String n = x.optString("n");
        Intent o = new Intent(c, MainActivity.class).setAction("eslatma" + x.optLong("at")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", "~|~rem|");
        m.notify("eslatma" + x.optLong("at"), 3, new Notification.Builder(c, "eslatma").setSmallIcon(R.drawable.ic_stat).setColor(0xFFB8642A).setContentTitle(x.optString("t")).setContentText(Aloqa.words(c, "Eslatma", "Напоминание", "Reminder") + (n.isEmpty() ? "" : ", " + n)).setCategory(Notification.CATEGORY_REMINDER).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, (int) (x.optLong("at") % 1000000) + 500, o, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
    }
}
