package uz.antela.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.HttpsURLConnection;

/**
 * Ilova yopiq turganda xabar va qo‘ng‘iroqni kutib turadi. Serverdan faqat “yangilik bor” degan bo‘sh turtki keladi,
 * matnni telefon o‘z kaliti bilan so‘rab oladi. Google xizmatlari kerak emas.
 */
public class Aloqa extends Service {
    static final String GO = "yur", CALL = "qong", TICK = "tekshir";
    static volatile boolean visible, running, linked, inCall;
    static volatile String callName = "";
    private static final String T = "ANTELA-aloqa";
    private volatile Thread loop;
    private volatile boolean stop, now;
    private volatile Socket sock;
    private PowerManager.WakeLock awake, brief;
    private final Map<String, List<String[]>> said = new HashMap<>();
    private final Set<String> rings = new HashSet<>();
    private String ringing;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("aloqa", Context.MODE_PRIVATE); }

    static JSONObject conf(Context c) {
        try { return new JSONObject(prefs(c).getString("c", "{}")); } catch (JSONException e) { return new JSONObject(); }
    }

    static boolean wanted(Context c) { JSONArray a = conf(c).optJSONArray("acc"); return a != null && a.length() > 0; }

    static void start(Context c, String act) {
        if (!wanted(c) && !inCall) { c.stopService(new Intent(c, Aloqa.class)); return; }
        try { c.startForegroundService(new Intent(c, Aloqa.class).setAction(act)); }
        catch (RuntimeException e) { Log.w(T, "boshlanmadi: " + e.getMessage()); }
    }

    static String words(Context c, String uz, String ru, String en) {
        String l = conf(c).optString("lang", "uz");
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
        if (!wanted(this) && !inCall) { quit(); return START_NOT_STICKY; }
        boolean fast = conf(this).optInt("fast", 1) == 1;
        if (fast && wanted(this)) awake.acquire(); else if (awake.isHeld()) awake.release();
        brief.acquire(20000);
        now = true;
        if (wanted(this)) {
            alarm();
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
            if (wanted(this) || t == 0) t |= ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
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
        while (!stop && wanted(this)) {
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

    private static String md5(String s) {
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

    private synchronized void take() {
        JSONArray a = conf(this).optJSONArray("acc");
        String ring = null;
        if (visible) said.clear();
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject q = a.optJSONObject(i);
            String k = q.optString("key"), ac = q.optString("ac");
            try {
                long last = prefs(this).getLong("l" + md5(k), -1);
                JSONObject r = rpc(this, "push_take", new JSONObject().put("p_key", k).put("p_after", last));
                if (r == null) continue;
                JSONArray it = r.optJSONArray("items");
                Set<String> mute = new HashSet<>();
                JSONArray mu = q.optJSONArray("mute");
                for (int j = 0; mu != null && j < mu.length(); j++) mute.add(mu.optString(j));
                if (!visible && q.optInt("nt", 1) == 1 && !quiet(q.optJSONObject("qh"))) for (int j = 0; it != null && j < it.length(); j++) { JSONObject m = it.getJSONObject(j); if (!mute.contains(m.optString("sid"))) show(ac, m, q.optInt("nps", 1) == 0); }
                prefs(this).edit().putLong("l" + md5(k), Math.max(last, r.optLong("last"))).apply();
                notes(q, k, ac, r.optLong("note", -1));
                JSONObject g = r.optJSONObject("ring");
                if (g != null) { ring = g.optString("call"); if (!visible && !inCall && rings.add(ring)) ring(ac, g); }
            } catch (IOException | JSONException e) { Log.i(T, "olinmadi: " + e.getMessage()); }
        }
        if (ring == null && ringing != null || inCall) { getSystemService(NotificationManager.class).cancel("qong", 2); ringing = null; } else if (ring != null) ringing = ring;
    }

    /** ANTELA’ning o‘zidan kelgan xabarlar. Ilova ochiq bo‘lsa, ularni sahifaning o‘zi oladi. */
    private void notes(JSONObject q, String k, String ac, long now) throws IOException, JSONException {
        if (now < 0) return;
        long had = prefs(this).getLong("n" + md5(k), -1);
        if (now <= had) return;
        if (had >= 0 && !visible && q.optInt("nt", 1) == 1 && q.optInt("mn") == 0 && !quiet(q.optJSONObject("qh"))) {
            JSONObject r = rpc(this, "push_notes", new JSONObject().put("p_key", k).put("p_after", had));
            JSONArray l = r == null ? null : r.optJSONArray("notices");
            for (int j = 0; l != null && j < l.length(); j++) {
                JSONObject n = l.getJSONObject(j);
                String d = n.optString("kind"), b = n.isNull("body") ? "" : n.optString("body");
                if ("ans".equals(d)) b = w("Murojaatingizga javob", "Ответ на ваше обращение", "Reply to your request") + ": " + b;
                else if ("lim".equals(d)) b = w("Hisobingiz cheklandi. Batafsil ilovada.", "Ваш аккаунт ограничен. Подробнее в приложении.", "Your account is limited. See the app for details.");
                else if ("unl".equals(d)) b = w("Cheklov olib tashlandi.", "Ограничение снято.", "The limit was lifted.");
                show(ac, new JSONObject().put("sid", "a777").put("k", "p").put("t", "ANTELA").put("b", b).put("at", when(n.optString("at"))), q.optInt("nps", 1) == 0);
            }
        }
        prefs(this).edit().putLong("n" + md5(k), now).apply();
    }

    private static long when(String s) {
        try { return java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli(); } catch (RuntimeException e) { return System.currentTimeMillis(); }
    }

    /** Tinch soatlar: xabar jim qoladi, qo‘ng‘iroq esa jiringlaydi. */
    private static boolean quiet(JSONObject q) {
        if (q == null) return false;
        java.util.Calendar c = java.util.Calendar.getInstance();
        int n = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE), a = min(q.optString("a")), b = min(q.optString("b")), d = (c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7;
        if (a > b && n < b) d = (d + 6) % 7;
        JSONArray l = q.optJSONArray("d");
        boolean day = l == null;
        for (int i = 0; l != null && i < l.length(); i++) day |= l.optInt(i) == d;
        return day && (a <= b ? n >= a && n < b : n >= a || n < b);
    }

    private static int min(String s) {
        try { return Integer.parseInt(s.substring(0, 2)) * 60 + Integer.parseInt(s.substring(3, 5)); } catch (RuntimeException e) { return 0; }
    }

    private String kind(String d) {
        switch (d) {
            case "img": case "al": case "v1": return w("🖼 Rasm", "🖼 Фото", "🖼 Photo");
            case "vo": return w("🎤 Ovozli xabar", "🎤 Голосовое сообщение", "🎤 Voice message");
            case "rv": case "cl": return w("📹 Video xabar", "📹 Видеосообщение", "📹 Video message");
            case "fl": return w("📎 Fayl", "📎 Файл", "📎 File");
            case "st": case "si": case "as": case "pk": return w("Stiker", "Стикер", "Sticker");
            case "poll": return w("📊 So‘rovnoma", "📊 Опрос", "📊 Poll");
            case "geo": return w("📍 Joylashuv", "📍 Геопозиция", "📍 Location");
            case "ct": return w("👤 Kontakt", "👤 Контакт", "👤 Contact");
            case "ca": return w("📞 Qo‘ng‘iroq", "📞 Звонок", "📞 Call");
            default: return w("Yangi xabar", "Новое сообщение", "New message");
        }
    }

    private void show(String ac, JSONObject m, boolean hide) {
        String sid = m.optString("sid"), tag = ac + "|" + sid, k = m.optString("k"), t = m.optString("t"), n = m.isNull("n") ? "" : m.optString("n"), b = m.isNull("b") ? "" : m.optString("b").replaceAll("[*_~|`]{2}", "");
        String d = m.isNull("d") ? "" : m.optString("d"), x = hide ? w("Yangi xabar", "Новое сообщение", "New message") : b.isEmpty() ? kind(d) : b;
        List<String[]> l = said.get(tag);
        if (l == null) said.put(tag, l = new ArrayList<>());
        l.add(new String[]{n.isEmpty() ? t : n, x, String.valueOf(m.optLong("at"))});
        if (l.size() > 7) l.remove(0);
        Intent i = new Intent(this, MainActivity.class).setAction("chat:" + tag).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", tag + "|");
        boolean many = !"p".equals(k);
        Notification.MessagingStyle st;
        if (Build.VERSION.SDK_INT >= 28) { st = new Notification.MessagingStyle(new Person.Builder().setName(w("Siz", "Вы", "You")).build()); st.setGroupConversation(many); }
        else st = new Notification.MessagingStyle(w("Siz", "Вы", "You"));
        for (String[] z : l) {
            CharSequence who = z[0].isEmpty() ? "ANTELA" : z[0];
            if (Build.VERSION.SDK_INT >= 28) st.addMessage(z[1], Long.parseLong(z[2]), new Person.Builder().setName(who).build()); else st.addMessage(z[1], Long.parseLong(z[2]), who);
        }
        if (many) st.setConversationTitle(t);
        getSystemService(NotificationManager.class).notify(tag, 1, new Notification.Builder(this, "g".equals(k) ? "guruh" : "k".equals(k) ? "kanal" : "shaxsiy")
                .setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6).setContentTitle(t).setContentText(x).setCategory(Notification.CATEGORY_MESSAGE).setAutoCancel(true).setShowWhen(true).setWhen(m.optLong("at")).setStyle(st)
                .setContentIntent(PendingIntent.getActivity(this, tag.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
    }

    private PendingIntent open(String ac, String call, int ok) {
        Intent i = new Intent(this, MainActivity.class).setAction("ring" + ok + call).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("ring", true).putExtra("chat", ac + "|~ring|" + call + "|" + ok);
        return PendingIntent.getActivity(this, 20 + ok, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void ring(String ac, JSONObject g) {
        String call = g.optString("call"), n = g.optString("name");
        PendingIntent no = PendingIntent.getBroadcast(this, 23, new Intent(this, Yoqish.class).setAction("rad").putExtra("call", call).putExtra("ac", ac), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent yes = open(ac, call, 1), see = open(ac, call, 0);
        String t = g.optBoolean("v") ? w("Video qo‘ng‘iroq", "Видеозвонок", "Video call") : w("Kiruvchi qo‘ng‘iroq", "Входящий звонок", "Incoming call");
        Notification.Builder b = new Notification.Builder(this, "qongiroq").setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6).setContentTitle(n).setContentText(t)
                .setCategory(Notification.CATEGORY_CALL).setOngoing(true).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC).setTimeoutAfter(45000).setContentIntent(see).setFullScreenIntent(see, true);
        if (Build.VERSION.SDK_INT >= 31) b.setStyle(Notification.CallStyle.forIncomingCall(new Person.Builder().setName(n).setImportant(true).build(), no, yes));
        else b.addAction(new Notification.Action.Builder(null, w("Rad etish", "Отклонить", "Decline"), no).build()).addAction(new Notification.Action.Builder(null, w("Javob berish", "Ответить", "Answer"), yes).build());
        Notification z = b.build();
        z.flags |= Notification.FLAG_INSISTENT;
        ringing = call;
        getSystemService(NotificationManager.class).notify("qong", 2, z);
        Log.i(T, "jiringladi");
    }

    /** Bildirishnomadagi “Rad etish”: ilova ochilmasdan ham suhbatdoshga yetadi. */
    static void deny(Context c, String ac, String call) {
        c.getSystemService(NotificationManager.class).cancel("qong", 2);
        JSONArray a = conf(c).optJSONArray("acc");
        for (int i = 0; a != null && i < a.length(); i++) if (ac.equals(a.optJSONObject(i).optString("ac")))
            try { rpc(c, "push_deny", new JSONObject().put("p_key", a.optJSONObject(i).optString("key")).put("p_call", call)); } catch (IOException | JSONException e) { Log.i(T, "rad: " + e.getMessage()); }
    }

    static void forget(Context c, String tag) { c.getSystemService(NotificationManager.class).cancel(tag, 1); }
}
