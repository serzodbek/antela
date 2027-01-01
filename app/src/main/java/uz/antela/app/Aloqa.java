package uz.antela.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.HttpsURLConnection;

/**
 * Ilova yopiq turganda xabar va qo‘ng‘iroqni kutib turadi. Serverdan faqat “yangilik bor” degan bo‘sh turtki keladi,
 * matnni telefon o‘z kaliti bilan so‘rab oladi.
 * Google (Firebase) signali ishlayotgan telefonda bu xizmat faqat qo‘ng‘iroq paytida yuradi: qarang, Push.
 */
public class Aloqa extends Service {
    static final String GO = "yur", CALL = "qong", TICK = "tekshir";
    static volatile boolean visible, running, linked, inCall;
    private static volatile long asked;
    static volatile String callName = "";
    private static final String T = "ANTELA-aloqa";
    private volatile Thread loop;
    private volatile boolean stop, now;
    private volatile Socket sock;
    private PowerManager.WakeLock awake, brief;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("aloqa", Context.MODE_PRIVATE); }

    static JSONObject conf(Context c) {
        try { return new JSONObject(prefs(c).getString("c", "{}")); } catch (JSONException e) { return new JSONObject(); }
    }

    static boolean wanted(Context c) { JSONArray a = conf(c).optJSONArray("acc"); return a != null && a.length() > 0; }

    /** Google signali sinovdan o‘tgan: doimiy aloqa va uning yozuvi kerak emas. */
    static boolean push(Context c) { return prefs(c).getBoolean("fok", false); }

    /** Doimiy aloqa kerakmi: Google signali yo‘q telefonda yoki u hali ulanmaganda. */
    static boolean live(Context c) { return wanted(c) && !push(c); }

    /** Google manzilini oladi va serverga aytadi. Google xizmatlari bo‘lmasa, hammasi eskicha ishlayveradi. */
    static void enroll(Context c, boolean now) {
        long t = SystemClock.elapsedRealtime();
        if (!wanted(c) || !now && asked > 0 && t - asked < (push(c) ? 3600000 : 60000)) return;
        asked = t;
        final Context x = c.getApplicationContext();
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken().addOnCompleteListener(k -> {
                if (k.isSuccessful() && k.getResult() != null) { final String f = k.getResult(); new Thread(() -> tell(x, f)).start(); }
                else Log.i(T, "google manzili yo‘q: " + k.getException());
            });
        } catch (RuntimeException e) { Log.i(T, "google yo‘q: " + e.getMessage()); }
    }

    static synchronized void tell(Context x, String f) {
        SharedPreferences p = prefs(x);
        if (!f.equals(p.getString("ft", ""))) p.edit().putString("ft", f).putBoolean("fok", false).commit();
        JSONArray a = conf(x).optJSONArray("acc");
        boolean was = push(x), on = true;
        for (int i = 0; a != null && i < a.length(); i++) try {
            JSONObject r = rpc(x, "push_fcm", new JSONObject().put("p_key", a.optJSONObject(i).optString("key")).put("p_token", f).put("p_ok", was));
            if (r != null && !r.optBoolean("on")) on = false;
        } catch (IOException | JSONException e) { Log.i(T, "google manzili aytilmadi: " + e.getMessage()); if (String.valueOf(e.getMessage()).startsWith("HTTP 404")) on = false; }
        Log.i(T, "google: " + (was ? "ulangan" : "sinov kutilmoqda") + " " + on);
        if (was && !on) { p.edit().putBoolean("fok", false).commit(); start(x, TICK); }
    }

    /** Sinov signali yetib keldi. */
    static void proved(Context x) {
        if (!push(x)) { prefs(x).edit().putBoolean("fok", true).commit(); Log.i(T, "google signali keldi"); }
        tell(x, prefs(x).getString("ft", ""));
        if (push(x)) start(x, TICK);
    }

    static void leave(Context x, String key) {
        new Thread(() -> { try { rpc(x, "push_fcm", new JSONObject().put("p_key", key).put("p_token", "")); } catch (IOException | JSONException e) { Log.i(T, "uzilmadi: " + e.getMessage()); } }).start();
    }

    static void start(Context c, String act) {
        if (!live(c) && !inCall) { c.stopService(new Intent(c, Aloqa.class)); return; }
        try { c.startForegroundService(new Intent(c, Aloqa.class).setAction(act)); }
        catch (RuntimeException e) { Log.w(T, "boshlanmadi: " + e.getMessage()); }
    }

    static String words(Context c, String uz, String ru, String en) {
        String l = conf(c).optString("lang", prefs(c).getString("til", "uz"));
        return "ru".equals(l) ? ru : "en".equals(l) ? en : uz;
    }

    private String w(String uz, String ru, String en) { return words(this, uz, ru, en); }

    static void channels(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        NotificationChannel q = new NotificationChannel("aloqa", words(c, "Aloqa ushlab turish", "Фоновое соединение", "Background connection"), NotificationManager.IMPORTANCE_MIN);
        q.setShowBadge(false);
        m.createNotificationChannel(q);
        NotificationChannel r = new NotificationChannel("qongiroq", words(c, "Qo‘ng‘iroqlar", "Звонки", "Calls"), NotificationManager.IMPORTANCE_HIGH);
        r.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE), new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        r.enableVibration(true);
        r.setVibrationPattern(new long[]{0, 900, 700, 900, 700});
        r.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        m.createNotificationChannel(r);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        PowerManager p = getSystemService(PowerManager.class);
        awake = p.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "antela:aloqa");
        awake.setReferenceCounted(false);
        brief = p.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "antela:qisqa");
        brief.setReferenceCounted(false);
        channels(this);
        running = true;
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        try { front(); } catch (RuntimeException e) { Log.w(T, "oldinga chiqmadi: " + e.getMessage()); stopSelf(); return START_NOT_STICKY; }
        if (!live(this) && !inCall) { quit(); return START_NOT_STICKY; }
        boolean fast = conf(this).optInt("fast", 1) == 1;
        if (fast && live(this)) awake.acquire(); else if (awake.isHeld()) awake.release();
        brief.acquire(20000);
        now = true;
        if (live(this)) {
            alarm();
            enroll(this, false);
            if (loop == null || !loop.isAlive()) { stop = false; loop = new Thread(this::run, "aloqa"); loop.start(); }
            else { String a = i == null ? "" : String.valueOf(i.getAction()); if (GO.equals(a)) cut(); else new Thread(this::take).start(); }
        }
        return START_STICKY;
    }

    private void front() {
        Intent o = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Notification.Builder b = new Notification.Builder(this, "aloqa").setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6).setOngoing(true).setShowWhen(false)
                .setContentIntent(PendingIntent.getActivity(this, 7, o, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        if (inCall) b.setContentTitle(callName.isEmpty() ? "ANTELA" : callName).setContentText(w("Qo‘ng‘iroq davom etmoqda", "Идёт звонок", "Call in progress"));
        else b.setContentTitle("ANTELA").setContentText(w("Yangi xabarlarni kutmoqda", "Ждёт новые сообщения", "Waiting for new messages"));
        if (Build.VERSION.SDK_INT >= 34) {
            int t = 0;
            if (inCall && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == 0) t |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            if (live(this) || t == 0) t |= ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
            startForeground(41, b.build(), t);
        } else if (Build.VERSION.SDK_INT >= 30 && inCall) startForeground(41, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        else startForeground(41, b.build());
    }

    private void quit() { stop = true; cut(); if (awake.isHeld()) awake.release(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }

    /** Uyqu rejimida ham har 10 daqiqada bir marta tekshiradi. */
    private void alarm() {
        PendingIntent p = PendingIntent.getBroadcast(this, 9, new Intent(this, Yoqish.class).setAction(TICK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 600000, p);
    }

    @Override
    public void onDestroy() {
        stop = true; running = false; linked = false;
        cut();
        if (awake.isHeld()) awake.release();
        super.onDestroy();
    }

    private void cut() { Socket s = sock; sock = null; if (s != null) new Thread(() -> { try { s.close(); } catch (IOException e) { /* yopilgan */ } }).start(); Thread l = loop; if (l != null) l.interrupt(); }

    private void run() {
        int wait = 2;
        while (!stop && live(this)) {
            long t = SystemClock.elapsedRealtime();
            try { take(); link(); } catch (IOException | RuntimeException e) { Log.i(T, "uzildi: " + e.getClass().getSimpleName() + " " + e.getMessage()); }
            linked = false;
            wait = SystemClock.elapsedRealtime() - t > 60000 ? 2 : Math.min(300, wait * 2);
            if (now) { now = false; wait = 2; }
            try { Thread.sleep(wait * 1000L); } catch (InterruptedException e) { wait = 2; }
        }
    }

    // ---- jonli kanal (WebSocket) ----
    private OutputStream out;
    private int ref;

    private void link() throws IOException {
        JSONObject c = conf(this);
        URI u = URI.create(c.optString("url"));
        boolean tls = "https".equals(u.getScheme());
        int port = u.getPort() > 0 ? u.getPort() : tls ? 443 : 80;
        Socket s = tls ? SSLSocketFactory.getDefault().createSocket() : new Socket();
        s.connect(new java.net.InetSocketAddress(u.getHost(), port), 15000);
        s.setKeepAlive(true);
        s.setSoTimeout(15000);
        if (tls) {
            ((SSLSocket) s).startHandshake();
            if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(u.getHost(), ((SSLSocket) s).getSession())) { s.close(); throw new IOException("sertifikat"); }
        }
        sock = s;
        byte[] k = new byte[16];
        new SecureRandom().nextBytes(k);
        out = s.getOutputStream();
        out.write(("GET /realtime/v1/websocket?apikey=" + java.net.URLEncoder.encode(c.optString("key"), "UTF-8") + "&vsn=1.0.0 HTTP/1.1\r\nHost: " + u.getHost() + (u.getPort() > 0 ? ":" + port : "") + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: " + Base64.encodeToString(k, Base64.NO_WRAP) + "\r\nSec-WebSocket-Version: 13\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(s.getInputStream()));
        StringBuilder h = new StringBuilder();
        while (h.length() < 8000 && h.indexOf("\r\n\r\n") < 0) h.append((char) in.readUnsignedByte());
        if (!h.toString().startsWith("HTTP/1.1 101")) throw new IOException(h.substring(0, Math.min(40, h.length())));
        JSONArray a = c.optJSONArray("acc");
        for (int i = 0; a != null && i < a.length(); i++) {
            String t = "realtime:p:" + md5(a.optJSONObject(i).optString("key") + ":antela");
            say(t, "phx_join", "{\"config\":{\"broadcast\":{\"self\":false},\"presence\":{\"key\":\"\"},\"postgres_changes\":[],\"private\":false}}");
        }
        s.setSoTimeout(28000);
        int miss = 0;
        ByteArrayOutputStream big = new ByteArrayOutputStream();
        while (!stop && sock == s) {
            int b0;
            try { b0 = in.read(); } catch (SocketTimeoutException e) {
                if (++miss > 2) throw new IOException("javob yo‘q");
                say("phoenix", "heartbeat", "{}");
                continue;
            }
            if (b0 < 0) throw new IOException("yopildi");
            miss = 0;
            int b1 = in.readUnsignedByte();
            long n = b1 & 127;
            if (n == 126) n = in.readUnsignedShort(); else if (n == 127) n = in.readLong();
            if (n < 0 || n > 1 << 20) throw new IOException("katta");
            byte[] d = new byte[(int) n];
            in.readFully(d);
            int op = b0 & 15;
            if (op == 8) throw new IOException("server yopdi");
            if (op == 9) { frame(10, d); continue; }
            if (op > 2) continue;
            big.write(d, 0, d.length);
            if ((b0 & 128) == 0) continue;
            String m = big.toString("UTF-8");
            big.reset();
            try {
                JSONObject o = new JSONObject(m);
                String ev = o.optString("event");
                if ("phx_reply".equals(ev) && o.optString("topic").startsWith("realtime:p:")) linked = "ok".equals(o.optJSONObject("payload") == null ? "" : o.optJSONObject("payload").optString("status")) || linked;
                else if ("phx_error".equals(ev) || "phx_close".equals(ev)) throw new IOException(ev);
                else if ("broadcast".equals(ev)) { brief.acquire(20000); take(); }
            } catch (JSONException e) { /* boshqa xabar */ }
        }
    }

    private synchronized void frame(int op, byte[] d) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(128 | op);
        if (d.length < 126) b.write(128 | d.length); else { b.write(128 | 126); b.write(d.length >> 8); b.write(d.length & 255); }
        byte[] k = new byte[4];
        new SecureRandom().nextBytes(k);
        b.write(k, 0, 4);
        for (int i = 0; i < d.length; i++) b.write(d[i] ^ k[i & 3]);
        out.write(b.toByteArray());
        out.flush();
    }

    private void say(String topic, String ev, String payload) throws IOException {
        String r = String.valueOf(++ref);
        frame(1, ("{\"topic\":\"" + topic + "\",\"event\":\"" + ev + "\",\"payload\":" + payload + ",\"ref\":\"" + r + "\",\"join_ref\":\"" + r + "\"}").getBytes(StandardCharsets.UTF_8));
    }

    static String md5(String s) {
        try {
            StringBuilder b = new StringBuilder();
            for (byte x : MessageDigest.getInstance("MD5").digest(s.getBytes(StandardCharsets.UTF_8))) b.append(String.format("%02x", x));
            return b.toString();
        } catch (java.security.NoSuchAlgorithmException e) { return ""; }
    }

    // ---- so‘rab olish ----
    static JSONObject rpc(Context x, String fn, JSONObject body) throws IOException, JSONException {
        JSONObject c = conf(x);
        HttpURLConnection h = (HttpURLConnection) new URL(c.optString("url") + "/rest/v1/rpc/" + fn).openConnection();
        try {
            h.setConnectTimeout(15000); h.setReadTimeout(15000); h.setDoOutput(true); h.setRequestMethod("POST");
            h.setRequestProperty("apikey", c.optString("key")); h.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = h.getOutputStream()) { o.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            int code = h.getResponseCode();
            if (code / 100 != 2) throw new IOException("HTTP " + code);
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] q = new byte[8192];
            try (InputStream in = h.getInputStream()) { for (int n; (n = in.read(q)) > 0 && b.size() < 1 << 20; ) b.write(q, 0, n); }
            String s = b.toString("UTF-8").trim();
            return s.startsWith("{") ? new JSONObject(s) : null;
        } finally { h.disconnect(); }
    }

    private void take() { Xabar.of(this).take(); }

    /** Bildirishnomadagi “Rad etish”: ilova ochilmasdan ham suhbatdoshga yetadi. */
    static void deny(Context c, String ac, String call) {
        c.getSystemService(NotificationManager.class).cancel("qong", 2);
        JSONArray a = conf(c).optJSONArray("acc");
        for (int i = 0; a != null && i < a.length(); i++) if (ac.equals(a.optJSONObject(i).optString("ac")))
            try { rpc(c, "push_deny", new JSONObject().put("p_key", a.optJSONObject(i).optString("key")).put("p_call", call)); } catch (IOException | JSONException e) { Log.i(T, "rad: " + e.getMessage()); }
    }

    static void forget(Context c, String tag) { c.getSystemService(NotificationManager.class).cancel(tag, 1); }
}
