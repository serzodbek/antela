package uz.antela.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.util.Base64;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

/** Ovozli xabar, musiqa va video: qulflangan ekran va bildirishnomadan boshqariladi, ilovadan chiqsa ham to‘xtamaydi. */
public class Pleyer extends Service {
    static volatile boolean on, play;
    private static volatile JSONObject now;
    private static Bitmap art;
    private static String artKey = "";
    private MediaSession ses;

    /** Sahifadan: {t, a, p:1|0, ms, dur, rate, n, b, art}; bo‘sh matn: tugadi. */
    static synchronized void set(Context c, String json) {
        try {
            JSONObject o = json.isEmpty() ? null : new JSONObject(json);
            if (o == null) { stop(c); return; }
            if (o.has("art")) {
                String k = o.optString("art");
                if (!k.equals(artKey)) { artKey = k; art = null; if (!k.isEmpty()) { byte[] d = Base64.decode(k, Base64.DEFAULT); art = BitmapFactory.decodeByteArray(d, 0, d.length); } }
                o.remove("art");
            }
            now = o;
            play = o.optInt("p") == 1;
            if (!on && !play) return;
            if (!on && !Aloqa.visible) return;
            on = true;
            Intent i = new Intent(c, Pleyer.class).setAction("yangi");
            if (Aloqa.visible) c.startForegroundService(i); else c.startService(i);
        } catch (JSONException | RuntimeException e) { Log.w("ANTELA-pleyer", String.valueOf(e.getMessage())); }
    }

    static synchronized void stop(Context c) { now = null; play = false; if (on) { on = false; c.stopService(new Intent(c, Pleyer.class)); } MainActivity.rest(); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationChannel q = new NotificationChannel("pleyer", Aloqa.words(this, "Pleyer", "Плеер", "Player"), NotificationManager.IMPORTANCE_LOW);
        q.setShowBadge(false);
        q.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        getSystemService(NotificationManager.class).createNotificationChannel(q);
        ses = new MediaSession(this, "ANTELA");
        ses.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { MainActivity.media("play"); }
            @Override public void onPause() { MainActivity.media("pause"); }
            @Override public void onStop() { MainActivity.media("stop"); }
            @Override public void onSkipToNext() { MainActivity.media("next"); }
            @Override public void onSkipToPrevious() { MainActivity.media("prev"); }
            @Override public void onSeekTo(long ms) { MainActivity.media("seek:" + ms); }
        });
        ses.setActive(true);
    }

    private PendingIntent act(String a, int n) { return PendingIntent.getService(this, 60 + n, new Intent(this, Pleyer.class).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }

    private Notification.Action but(int icon, String t, String a, int n) { return new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icon), t, act(a, n)).build(); }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        String a = i == null ? "" : String.valueOf(i.getAction());
        JSONObject o = now;
        boolean next = o != null && o.optInt("n") == 1, prev = o != null && o.optInt("b") == 1;
        String t = o == null ? "ANTELA" : o.optString("t", "ANTELA"), s = o == null ? "" : o.optString("a");
        long dur = o == null ? 0 : o.optLong("dur"), ms = o == null ? 0 : o.optLong("ms");
        MediaMetadata.Builder m = new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, t).putString(MediaMetadata.METADATA_KEY_ARTIST, s).putLong(MediaMetadata.METADATA_KEY_DURATION, dur > 0 ? dur : -1);
        if (art != null) m.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art);
        ses.setMetadata(m.build());
        ses.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP | (dur > 0 ? PlaybackState.ACTION_SEEK_TO : 0) | (next ? PlaybackState.ACTION_SKIP_TO_NEXT : 0) | (prev ? PlaybackState.ACTION_SKIP_TO_PREVIOUS : 0))
                .setState(play ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, ms, play ? (float) (o == null ? 1 : o.optDouble("rate", 1)) : 0).build());
        Notification.Builder b = new Notification.Builder(this, "pleyer").setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6).setContentTitle(t).setContentText(s).setShowWhen(false).setOngoing(play).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(PendingIntent.getActivity(this, 59, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).setDeleteIntent(act("stop", 4));
        if (art != null) b.setLargeIcon(art);
        int n = 0, mid = 0;
        if (prev) { b.addAction(but(R.drawable.ic_prev, "<<", "prev", 1)); mid = 1; n++; }
        b.addAction(but(play ? R.drawable.ic_pause : R.drawable.ic_play, play ? "||" : ">", play ? "pause" : "play", 2)); n++;
        if (next) { b.addAction(but(R.drawable.ic_next, ">>", "next", 3)); n++; }
        b.addAction(but(R.drawable.ic_stop, "x", "stop", 4));
        Notification.MediaStyle st = new Notification.MediaStyle().setMediaSession(ses.getSessionToken());
        if (n == 1) st.setShowActionsInCompactView(0, 1); else if (n == 2) st.setShowActionsInCompactView(0, 1); else st.setShowActionsInCompactView(0, 1, 2);
        b.setStyle(st);
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(44, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(44, b.build());
        } catch (RuntimeException e) { Log.w("ANTELA-pleyer", "oldinga chiqmadi: " + e.getMessage()); getSystemService(NotificationManager.class).notify(44, b.build()); }
        if (o == null || "stop".equals(a)) { MainActivity.media("stop"); stop(this); return START_NOT_STICKY; }
        if (!"yangi".equals(a) && !a.isEmpty() && !"null".equals(a)) MainActivity.media(a);
        return START_NOT_STICKY;
    }

    @Override public void onTaskRemoved(Intent i) { stop(this); }

    @Override
    public void onDestroy() {
        on = false; play = false;
        if (ses != null) { ses.setActive(false); ses.release(); }
        getSystemService(NotificationManager.class).cancel(44);
        super.onDestroy();
    }
}
