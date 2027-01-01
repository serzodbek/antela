package uz.antela.app;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Qo‘ng‘iroqda ekranni ko‘rsatish. Kadrlar faqat telefon ichida sahifaga beriladi, u videoga aylantirib suhbatdoshga yuboradi. */
public class Ekran extends Service {
    private static volatile Ekran me;
    static volatile byte[] jpg;
    private static volatile int n;
    private static volatile boolean busy;
    private static volatile long busyAt;
    private MediaProjection mp;
    private VirtualDisplay vd;
    private ImageReader reader;
    private HandlerThread th;
    private Handler h;
    private Image held;
    private boolean fresh;
    private long sent;
    private int w, he;
    private Chiziq over;

    static void go(Context c, int code, Intent data) {
        c.startForegroundService(new Intent(c, Ekran.class).putExtra("code", code).putExtra("data", data));
    }

    static void stop(Context c) { c.stopService(new Intent(c, Ekran.class)); }

    static void done(int k) { if (k >= n) busy = false; }

    static void draw(String json) { Ekran e = me; if (e != null && e.over != null) e.over.add(json); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        if (i != null && "stop".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        NotificationManager m = getSystemService(NotificationManager.class);
        NotificationChannel q = new NotificationChannel("ekran", Aloqa.words(this, "Ekranni ko‘rsatish", "Показ экрана", "Screen sharing"), NotificationManager.IMPORTANCE_LOW);
        q.setShowBadge(false);
        m.createNotificationChannel(q);
        Notification z = new Notification.Builder(this, "ekran").setSmallIcon(R.drawable.ic_stat).setColor(0xFFD3394A).setOngoing(true).setShowWhen(false)
                .setContentTitle(Aloqa.words(this, "Ekraningiz ko‘rsatilmoqda", "Ваш экран показывается", "Your screen is being shared")).setContentText(Aloqa.callName)
                .setContentIntent(PendingIntent.getActivity(this, 56, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .addAction(new Notification.Action.Builder(null, Aloqa.words(this, "To‘xtatish", "Остановить", "Stop"), PendingIntent.getService(this, 55, new Intent(this, Ekran.class).setAction("stop"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build()).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(46, z, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION); else startForeground(46, z);
            Intent d = i == null ? null : (Intent) i.getParcelableExtra("data");
            if (d == null || mp != null) { if (mp == null) stopSelf(); return START_NOT_STICKY; }
            mp = getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("code", Activity.RESULT_CANCELED), d);
            th = new HandlerThread("ekran");
            th.start();
            h = new Handler(th.getLooper());
            mp.registerCallback(new MediaProjection.Callback() { @Override public void onStop() { stopSelf(); } }, h);
            size();
            reader = reader();
            vd = mp.createVirtualDisplay("antela-ekran", w, he, getResources().getDisplayMetrics().densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, h);
            me = this;
            busy = false;
            h.postDelayed(tick, 100);
            overlay();
            MainActivity.run("window.ekSt&&ekSt(1)");
        } catch (RuntimeException e) { Log.w("ANTELA-ekran", String.valueOf(e)); MainActivity.run("window.ekSt&&ekSt(0)"); stopSelf(); }
        return START_NOT_STICKY;
    }

    private void size() {
        DisplayMetrics m = new DisplayMetrics();
        getSystemService(DisplayManager.class).getDisplay(0).getRealMetrics(m);
        float k = Math.min(1f, 1280f / Math.max(m.widthPixels, m.heightPixels));
        w = Math.max(16, Math.round(m.widthPixels * k) / 16 * 16);
        he = Math.max(16, Math.round(m.heightPixels * k) / 2 * 2);
    }

    private ImageReader reader() {
        ImageReader r = ImageReader.newInstance(w, he, PixelFormat.RGBA_8888, 3);
        r.setOnImageAvailableListener(x -> {
            Image i = null;
            try { i = x.acquireLatestImage(); } catch (RuntimeException e) { return; }
            if (i == null) return;
            if (held != null) held.close();
            held = i;
            fresh = true;
        }, h);
        return r;
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (mp == null) return;
            long t = SystemClock.elapsedRealtime();
            if (busy && t - busyAt > 1500) busy = false;
            if (held != null && !busy && (fresh || t - sent > 1800)) try { frame(t); } catch (RuntimeException e) { Log.i("ANTELA-ekran", "kadr: " + e.getMessage()); }
            h.postDelayed(this, 85);
        }
    };

    private void frame(long t) {
        Image.Plane p = held.getPlanes()[0];
        int iw = held.getWidth(), ih = held.getHeight(), row = p.getRowStride() / p.getPixelStride();
        Bitmap b = Bitmap.createBitmap(row, ih, Bitmap.Config.ARGB_8888);
        p.getBuffer().rewind();
        b.copyPixelsFromBuffer(p.getBuffer());
        if (row != iw) { Bitmap q = Bitmap.createBitmap(b, 0, 0, iw, ih); b.recycle(); b = q; }
        ByteArrayOutputStream o = new ByteArrayOutputStream(90000);
        b.compress(Bitmap.CompressFormat.JPEG, 64, o);
        b.recycle();
        fresh = false;
        sent = t;
        jpg = o.toByteArray();
        busy = true;
        busyAt = t;
        final int k = ++n;
        MainActivity.run("window.ekF&&ekF(" + k + ")");
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (h == null || vd == null) return;
        h.post(() -> {
            int ow = w, oh = he;
            size();
            if (ow == w && oh == he || vd == null) return;
            ImageReader old = reader;
            if (held != null) { held.close(); held = null; }
            reader = reader();
            vd.resize(w, he, getResources().getDisplayMetrics().densityDpi);
            vd.setSurface(reader.getSurface());
            old.close();
        });
    }

    private void overlay() {
        if (!Settings.canDrawOverlays(this)) return;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.alpha = 0.78f;
        if (Build.VERSION.SDK_INT >= 30) p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        else if (Build.VERSION.SDK_INT >= 28) p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        try { Chiziq v = new Chiziq(this); getSystemService(WindowManager.class).addView(v, p); over = v; } catch (RuntimeException e) { Log.i("ANTELA-ekran", "ustiga chizib bo‘lmadi: " + e.getMessage()); }
    }

    @Override
    public void onDestroy() {
        me = null;
        jpg = null;
        busy = false;
        if (over != null) { try { getSystemService(WindowManager.class).removeView(over); } catch (RuntimeException e) { /* olingan */ } over = null; }
        MediaProjection p = mp;
        mp = null;
        if (vd != null) { vd.release(); vd = null; }
        if (p != null) try { p.stop(); } catch (RuntimeException e) { /* to‘xtagan */ }
        if (h != null) h.post(() -> { if (held != null) { held.close(); held = null; } if (reader != null) reader.close(); th.quitSafely(); });
        MainActivity.run("window.ekSt&&ekSt(0)");
        super.onDestroy();
    }

    /** Suhbatdosh chizgan chiziqlar: hamma ilova ustida ko‘rinadi, bosishga xalaqit bermaydi, 3 soniyada yo‘qoladi. */
    static final class Chiziq extends View {
        private static final class L { int id; long t; boolean end; final List<float[]> p = new ArrayList<>(); }
        private final List<L> all = new ArrayList<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Chiziq(Context c) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(0xFFFF3B47);
            paint.setStrokeWidth(7 * c.getResources().getDisplayMetrics().density);
        }

        void add(String json) {
            try {
                JSONObject o = new JSONObject(json);
                JSONArray a = o.getJSONArray("p");
                final int id = o.optInt("i");
                final boolean end = o.optInt("e") == 1;
                final List<float[]> q = new ArrayList<>();
                for (int i = 0; i < a.length() && i < 80; i++) q.add(new float[]{(float) a.getJSONArray(i).getDouble(0), (float) a.getJSONArray(i).getDouble(1)});
                post(() -> {
                    L l = null;
                    for (L x : all) if (x.id == id && !x.end) l = x;
                    if (l == null) { if (all.size() > 30) all.remove(0); l = new L(); l.id = id; all.add(l); }
                    if (l.p.size() < 4000) l.p.addAll(q);
                    l.t = SystemClock.elapsedRealtime();
                    l.end = end;
                    invalidate();
                });
            } catch (JSONException e) { /* buzuq chiziq */ }
        }

        @Override
        protected void onDraw(Canvas c) {
            long now = SystemClock.elapsedRealtime();
            for (int i = all.size() - 1; i >= 0; i--) if (now - all.get(i).t > 3400) all.remove(i);
            for (L l : all) {
                float a = Math.min(1f, Math.max(0f, 1 - (now - l.t - 2600) / 700f));
                paint.setAlpha((int) (255 * a));
                Path p = new Path();
                for (int i = 0; i < l.p.size(); i++) { float x = l.p.get(i)[0] * getWidth(), y = l.p.get(i)[1] * getHeight(); if (i == 0) { p.moveTo(x, y); if (l.p.size() == 1) p.lineTo(x + 1, y); } else p.lineTo(x, y); }
                c.drawPath(p, paint);
            }
            if (!all.isEmpty()) postInvalidateDelayed(40);
        }
    }
}
