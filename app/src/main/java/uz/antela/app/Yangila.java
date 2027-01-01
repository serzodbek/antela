package uz.antela.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Ilovaning yangi versiyasi: rasmiy sahifadan yuklaydi, tekshiradi va o‘rnatadi.
 * Nusxa faqat o‘zimizning kalit bilan imzolangan bo‘lsa o‘rnaladi: buni Android’ning o‘zi ham tekshiradi.
 */
public class Yangila extends BroadcastReceiver {
    private static final String T = "ANTELA-yangi";
    private static volatile boolean going, stop;

    private static File file(Context c) { return new File(new File(c.getCacheDir(), "yangi"), "ANTELA.apk"); }

    private static void tell(String k, int v) { MainActivity.run("window.anYa&&anYa('" + k + "'," + v + ")"); }

    static int code(Context c) {
        try { PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0); return p.versionCode; } catch (Exception e) { return 0; }
    }

    static void cancel() { stop = true; }

    static void load(Context c, String url, String sha) {
        if (going || !url.matches("https://github\\.com/serzodbek/antela/releases/[A-Za-z0-9/_.-]+") || !sha.matches("[0-9a-f]{64}")) return;
        going = true;
        stop = false;
        new Thread(() -> {
            File f = file(c);
            try {
                if (!f.getParentFile().isDirectory() && !f.getParentFile().mkdirs()) throw new IOException("joy yo‘q");
                if (!f.isFile() || !sha.equals(hash(f))) {
                    HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
                    h.setConnectTimeout(20000);
                    h.setReadTimeout(30000);
                    try {
                        if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
                        long all = h.getContentLengthLong(), got = 0;
                        int was = -1;
                        try (InputStream in = h.getInputStream(); OutputStream o = new FileOutputStream(f)) {
                            byte[] b = new byte[65536];
                            for (int k; (k = in.read(b)) > 0; ) {
                                if (stop) throw new IOException("bekor");
                                o.write(b, 0, k);
                                got += k;
                                int p = all > 0 ? (int) (got * 100 / all) : 0;
                                if (p != was) { was = p; tell("p", Math.min(99, p)); }
                            }
                        }
                    } finally { h.disconnect(); }
                }
                if (!sha.equals(hash(f))) { f.delete(); throw new IOException("fayl mos kelmadi"); }
                PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
                if (p == null || !c.getPackageName().equals(p.packageName) || p.versionCode <= code(c)) { f.delete(); throw new IOException("eski yoki begona"); }
                tell("ok", p.versionCode);
            } catch (IOException | RuntimeException e) { Log.i(T, String.valueOf(e.getMessage())); tell(stop ? "x" : "er", 0); }
            finally { going = false; }
        }, "yangi").start();
    }

    private static String hash(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[65536];
            for (int k; (k = in.read(b)) > 0; ) d.update(b, 0, k);
            StringBuilder s = new StringBuilder();
            for (byte x : d.digest()) s.append(String.format("%02x", x));
            return s.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    /** O‘rnatish. Birinchi marta telefon “shu manbadan o‘rnatish” ruxsatini so‘raydi. */
    static void install(Context c) {
        if (!file(c).isFile()) { tell("er", 0); return; }
        if (!c.getPackageManager().canRequestPackageInstalls()) {
            tell("ruxsat", 0);
            try { c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { tell("er", 0); }
            return;
        }
        new Thread(() -> {
            PackageInstaller q = c.getPackageManager().getPackageInstaller();
            int id = -1;
            try {
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(c.getPackageName());
                if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                id = q.createSession(p);
                try (PackageInstaller.Session s = q.openSession(id)) {
                    File f = file(c);
                    try (InputStream in = new FileInputStream(f); OutputStream o = s.openWrite("ANTELA", 0, f.length())) {
                        byte[] b = new byte[65536];
                        for (int k; (k = in.read(b)) > 0; ) o.write(b, 0, k);
                        s.fsync(o);
                    }
                    s.commit(PendingIntent.getBroadcast(c, 54, new Intent(c, Yangila.class).setAction("holat"), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
                }
            } catch (IOException | RuntimeException e) {
                Log.w(T, String.valueOf(e.getMessage()));
                if (id > 0) try { q.abandonSession(id); } catch (RuntimeException x) { /* tugagan */ }
                tell("er", 0);
            }
        }, "ornatish").start();
    }

    /** Yangilangandan keyin: fayl o‘chadi, ochish uchun bildirishnoma qoladi. */
    static void after(Context c) {
        boolean was = file(c).delete();
        if (!was || Aloqa.visible) return;
        try {
            getChannel(c);
            c.getSystemService(NotificationManager.class).notify("yangi", 4, new Notification.Builder(c, "shaxsiy").setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6).setContentTitle(Aloqa.words(c, "ANTELA yangilandi", "ANTELA обновлена", "ANTELA was updated")).setContentText(Aloqa.words(c, "Ochish uchun bosing", "Нажмите, чтобы открыть", "Tap to open")).setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(c, 53, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
        } catch (RuntimeException e) { Log.i(T, String.valueOf(e.getMessage())); }
    }

    private static void getChannel(Context c) { NotificationManager m = c.getSystemService(NotificationManager.class); if (m.getNotificationChannel("shaxsiy") == null) m.createNotificationChannel(new android.app.NotificationChannel("shaxsiy", "ANTELA", NotificationManager.IMPORTANCE_HIGH)); }

    @Override
    public void onReceive(Context c, Intent i) {
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -99);
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent q = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (q != null) try { c.startActivity(q.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { tell("er", 0); }
        } else if (s == PackageInstaller.STATUS_FAILURE_ABORTED) tell("x", 0);
        else if (s != PackageInstaller.STATUS_SUCCESS) { Log.w(T, s + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)); tell("er", s); }
    }
}
