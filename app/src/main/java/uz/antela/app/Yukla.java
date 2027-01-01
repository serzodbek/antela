package uz.antela.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

/** Katta video yoki fayl yuborilayotganda: necha foiz ketgani ko‘rinadi va ilovadan chiqilsa ham davom etadi. */
public class Yukla extends Service {
    static volatile boolean on;
    private static volatile JSONObject now;
    private static volatile int last = -1;

    /** {t, x, p:0..100 | -1, w:1 internet kutilmoqda}; bo‘sh: tugadi. */
    static synchronized void set(Context c, String json) {
        try {
            if (json.isEmpty()) { end(c); return; }
            JSONObject o = new JSONObject(json);
            boolean same = on && last == o.optInt("p") && now != null && now.optString("x").equals(o.optString("x")) && now.optString("t").equals(o.optString("t"));
            now = o;
            if (same) return;
            last = o.optInt("p");
            if (on) { c.getSystemService(NotificationManager.class).notify(45, note(c, o)); return; }
            if (!Aloqa.visible) return;
            on = true;
            c.startForegroundService(new Intent(c, Yukla.class));
        } catch (JSONException | RuntimeException e) { on = false; Log.w("ANTELA-yukla", String.valueOf(e.getMessage())); }
    }

    static synchronized void end(Context c) { now = null; last = -1; if (on) { on = false; c.stopService(new Intent(c, Yukla.class)); } c.getSystemService(NotificationManager.class).cancel(45); MainActivity.rest(); }

    private static Notification note(Context c, JSONObject o) {
        NotificationChannel q = new NotificationChannel("yuborish", Aloqa.words(c, "Fayl yuborish", "Отправка файлов", "Sending files"), NotificationManager.IMPORTANCE_LOW);
        q.setShowBadge(false);
        c.getSystemService(NotificationManager.class).createNotificationChannel(q);
        int p = o == null ? -1 : o.optInt("p", -1);
        boolean w = o != null && o.optInt("w") == 1;
        Notification.Builder b = new Notification.Builder(c, "yuborish").setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6).setOnlyAlertOnce(true).setOngoing(true).setShowWhen(false)
                .setContentTitle(o == null ? "ANTELA" : o.optString("t")).setContentText(o == null ? "" : o.optString("x"))
                .setContentIntent(PendingIntent.getActivity(c, 58, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        if (!w) b.setProgress(100, Math.max(0, p), p < 0);
        if (p >= 0 && !w) b.setSubText(p + "%");
        b.addAction(new Notification.Action.Builder(null, Aloqa.words(c, "Bekor qilish", "Отменить", "Cancel"), PendingIntent.getService(c, 57, new Intent(c, Yukla.class).setAction("bekor"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
        return b.build();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(45, note(this, now), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC); else startForeground(45, note(this, now));
        } catch (RuntimeException e) { Log.w("ANTELA-yukla", "oldinga chiqmadi: " + e.getMessage()); }
        if (i != null && "bekor".equals(i.getAction())) { MainActivity.run("window.anUpX&&anUpX()"); end(this); }
        else if (now == null) end(this);
        return START_NOT_STICKY;
    }

    /** Android 15: bu turdagi ish kuniga cheklangan. */
    @Override public void onTimeout(int id, int type) { end(this); }

    @Override public void onTaskRemoved(Intent i) { end(this); }

    @Override public void onDestroy() { on = false; super.onDestroy(); }
}
