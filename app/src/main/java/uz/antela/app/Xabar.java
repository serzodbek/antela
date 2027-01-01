package uz.antela.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Yangi xabar va qo‘ng‘iroqni serverdan so‘rab olib, bildirishnoma qilib ko‘rsatadi. Doimiy aloqa ham, Google signali ham shuni chaqiradi. */
final class Xabar extends ContextWrapper {
    private static final String T = "ANTELA-aloqa";
    private static Xabar one;
    private final Map<String, List<String[]>> said = new HashMap<>();
    private final Set<String> rings = new HashSet<>();
    private String ringing;

    private Xabar(Context c) { super(c); }

    static synchronized Xabar of(Context c) {
        if (one == null) { one = new Xabar(c.getApplicationContext()); Aloqa.channels(one); }
        return one;
    }

    private String w(String uz, String ru, String en) { return Aloqa.words(this, uz, ru, en); }

    synchronized void take() {
        JSONArray a = Aloqa.conf(this).optJSONArray("acc");
        String ring = null;
        boolean bad = false;
        if (Aloqa.visible) said.clear();
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject q = a.optJSONObject(i);
            String k = q.optString("key"), ac = q.optString("ac");
            try {
                long last = Aloqa.prefs(this).getLong("l" + Aloqa.md5(k), -1);
                JSONObject r = Aloqa.rpc(this, "push_take", new JSONObject().put("p_key", k).put("p_after", last));
                if (r == null) continue;
                JSONArray it = r.optJSONArray("items");
                Set<String> mute = new HashSet<>();
                JSONArray mu = q.optJSONArray("mute");
                for (int j = 0; mu != null && j < mu.length(); j++) mute.add(mu.optString(j));
                if (!Aloqa.visible && q.optInt("nt", 1) == 1 && !quiet(q.optJSONObject("qh"))) for (int j = 0; it != null && j < it.length(); j++) { JSONObject m = it.getJSONObject(j); if (!mute.contains(m.optString("sid"))) show(ac, k, m, q.optInt("nps", 1) == 0); }
                Aloqa.prefs(this).edit().putLong("l" + Aloqa.md5(k), Math.max(last, r.optLong("last"))).apply();
                notes(q, k, ac, r.optLong("note", -1));
                JSONObject g = r.optJSONObject("ring");
                if (g != null) { ring = g.optString("call"); if (!Aloqa.visible && !Aloqa.inCall && rings.add(ring)) ring(ac, g); }
            } catch (IOException | JSONException e) { bad = true; Log.i(T, "olinmadi: " + e.getMessage()); }
        }
        if (ring == null && !bad || Aloqa.inCall) { getSystemService(NotificationManager.class).cancel("qong", 2); ringing = null; } else if (ring != null) ringing = ring;
    }

    /** ANTELA’ning o‘zidan kelgan xabarlar. Ilova ochiq bo‘lsa, ularni sahifaning o‘zi oladi. */
    private void notes(JSONObject q, String k, String ac, long now) throws IOException, JSONException {
        if (now < 0) return;
        long had = Aloqa.prefs(this).getLong("n" + Aloqa.md5(k), -1);
        if (now <= had) return;
        if (had >= 0 && !Aloqa.visible && q.optInt("nt", 1) == 1 && q.optInt("mn") == 0 && !quiet(q.optJSONObject("qh"))) {
            JSONObject r = Aloqa.rpc(this, "push_notes", new JSONObject().put("p_key", k).put("p_after", had));
            JSONArray l = r == null ? null : r.optJSONArray("notices");
            for (int j = 0; l != null && j < l.length(); j++) {
                JSONObject n = l.getJSONObject(j);
                String d = n.optString("kind"), b = n.isNull("body") ? "" : n.optString("body");
                if ("ans".equals(d)) b = w("Murojaatingizga javob", "Ответ на ваше обращение", "Reply to your request") + ": " + b;
                else if ("lim".equals(d)) b = w("Hisobingiz cheklandi. Batafsil ilovada.", "Ваш аккаунт ограничен. Подробнее в приложении.", "Your account is limited. See the app for details.");
                else if ("unl".equals(d)) b = w("Cheklov olib tashlandi.", "Ограничение снято.", "The limit was lifted.");
                show(ac, k, new JSONObject().put("sid", "a777").put("k", "p").put("t", "ANTELA").put("b", b).put("at", when(n.optString("at"))), q.optInt("nps", 1) == 0);
            }
        }
        Aloqa.prefs(this).edit().putLong("n" + Aloqa.md5(k), now).apply();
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

    /** Ilova yopilib, qayta uyg‘onganda: ekranda turgan bildirishnomadagi oldingi xabarlar yo‘qolmasin. */
    private List<String[]> shown(String tag) {
        List<String[]> l = new ArrayList<>();
        try {
            for (android.service.notification.StatusBarNotification n : getSystemService(NotificationManager.class).getActiveNotifications()) {
                if (!tag.equals(n.getTag())) continue;
                android.os.Parcelable[] a = n.getNotification().extras.getParcelableArray(Notification.EXTRA_MESSAGES);
                for (int i = 0; a != null && i < a.length; i++) {
                    android.os.Bundle b = (android.os.Bundle) a[i];
                    CharSequence x = b.getCharSequence("text"), who = b.getCharSequence("sender");
                    if (x != null) { android.net.Uri u = b.getParcelable("uri"); l.add(new String[]{who == null ? "" : who.toString(), x.toString(), String.valueOf(b.getLong("time")), "", u == null ? "" : u.toString()}); }
                }
            }
        } catch (RuntimeException e) { Log.i(T, "oldingilari o‘qilmadi: " + e.getMessage()); }
        return l;
    }

    /** Biror rasm yoki ko‘rinish telefonda o‘xshamasa ham, xabarning o‘zi albatta chiqsin. */
    private void show(String ac, String key, JSONObject m, boolean hide) {
        try { rich(ac, key, m, hide); }
        catch (RuntimeException e) {
            Log.w(T, "boy ko‘rinish chiqmadi: " + e);
            String tag = ac + "|" + m.optString("sid"), b = m.isNull("b") ? "" : m.optString("b");
            Intent i = new Intent(this, MainActivity.class).setAction("chat:" + tag).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", tag + "|");
            getSystemService(NotificationManager.class).notify(tag, 1, new Notification.Builder(this, "shaxsiy").setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6).setContentTitle(m.optString("t", "ANTELA")).setContentText(hide || b.isEmpty() ? w("Yangi xabar", "Новое сообщение", "New message") : b).setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(this, tag.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
        }
    }

    private void rich(String ac, String key, JSONObject m, boolean hide) {
        String sid = m.optString("sid"), tag = ac + "|" + sid, k = m.optString("k"), t = m.optString("t"), n = m.isNull("n") ? "" : m.optString("n"), b = m.isNull("b") ? "" : m.optString("b").replaceAll("[*_~|`]{2}", "");
        String d = m.isNull("d") ? "" : m.optString("d"), x = hide ? w("Yangi xabar", "Новое сообщение", "New message") : b.isEmpty() ? kind(d) : b;
        int vs = m.optInt("vs");
        if (!hide && "vo".equals(d) && vs > 0) x += ", " + vs / 60 + ":" + (vs % 60 < 10 ? "0" : "") + vs % 60;
        boolean many = !"p".equals(k);
        String who = n.isEmpty() ? t : n, av = m.isNull("av") ? "" : m.optString("av"), hv = m.isNull("hv") ? "" : m.optString("hv");
        List<String[]> l = said.get(tag);
        if (l == null) said.put(tag, l = shown(tag));
        String im = hide || m.isNull("im") ? "" : m.optString("im");
        android.net.Uri pic = im.isEmpty() || Build.VERSION.SDK_INT < 28 ? null : Surat.photo(this, im, key);
        l.add(new String[]{who, x, String.valueOf(m.optLong("at")), "k".equals(k) ? hv : av, pic == null ? "" : pic.toString()});
        if (l.size() > 7) l.remove(0);
        Intent i = new Intent(this, MainActivity.class).setAction("chat:" + tag).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", tag + "|");
        boolean own = "a777".equals(sid);
        android.graphics.Bitmap face = own ? null : Surat.face(this, many ? hv : av, t);
        Notification.MessagingStyle st;
        if (Build.VERSION.SDK_INT >= 28) { st = new Notification.MessagingStyle(new Person.Builder().setName(w("Siz", "Вы", "You")).build()); st.setGroupConversation(many); }
        else st = new Notification.MessagingStyle(w("Siz", "Вы", "You"));
        for (String[] z : l) {
            CharSequence w0 = z[0].isEmpty() ? "ANTELA" : z[0];
            if (Build.VERSION.SDK_INT >= 28) {
                Person.Builder p = new Person.Builder().setName(w0).setKey(tag + w0);
                if (!own) p.setIcon(android.graphics.drawable.Icon.createWithBitmap("g".equals(k) ? Surat.face(this, z.length > 3 ? z[3] : "", z[0]) : face));
                Person who1 = p.build();
                if (z.length > 4 && !z[4].isEmpty()) {
                    st.addMessage(new Notification.MessagingStyle.Message(w("Rasm", "Фото", "Photo"), Long.parseLong(z[2]), who1).setData("image/jpeg", android.net.Uri.parse(z[4])));
                    if (z[1].startsWith("🖼")) continue;
                }
                st.addMessage(z[1], Long.parseLong(z[2]), who1);
            } else st.addMessage(z[1], Long.parseLong(z[2]), w0);
        }
        if (many) st.setConversationTitle(t);
        Notification.Builder o = new Notification.Builder(this, "g".equals(k) ? "guruh" : "k".equals(k) ? "kanal" : "shaxsiy")
                .setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6).setContentTitle(t).setContentText(x).setCategory(Notification.CATEGORY_MESSAGE).setAutoCancel(true).setShowWhen(true).setWhen(m.optLong("at")).setStyle(st)
                .setContentIntent(PendingIntent.getActivity(this, tag.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        if (face != null) { o.setLargeIcon(face); if (Build.VERSION.SDK_INT >= 30) Tez.talk(this, o, tag, t, face, many); }
        if (!own) actions(this, o, tag, "k".equals(k), w("Javob berish", "Ответить", "Reply"), w("Xabar", "Сообщение", "Message"), w("O‘qildi", "Прочитано", "Mark as read"));
        getSystemService(NotificationManager.class).notify(tag, 1, o.build());
        Vidjet.bump(this, tag, t, (many && !n.isEmpty() ? n + ": " : "") + x, m.optLong("at"));
    }

    /** “Javob berish” va “O‘qildi” tugmalari: ilova ochiq bo‘lsa ham, yopiq bo‘lsa ham bir xil. */
    static void actions(Context c, Notification.Builder b, String tag, boolean canal, String reply, String hint, String read) {
        int up = PendingIntent.FLAG_UPDATE_CURRENT;
        if (!canal) {
            PendingIntent q = PendingIntent.getBroadcast(c, tag.hashCode(), new Intent(c, Note.class).setAction("javob:" + tag).putExtra("tag", tag), up | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
            b.addAction(new Notification.Action.Builder(null, reply, q).addRemoteInput(new android.app.RemoteInput.Builder(Note.KEY).setLabel(hint).build()).build());
        }
        b.addAction(new Notification.Action.Builder(null, read, PendingIntent.getBroadcast(c, tag.hashCode() + 1, new Intent(c, Note.class).setAction("oqildi:" + tag).putExtra("tag", tag), up | PendingIntent.FLAG_IMMUTABLE)).build());
    }

    void forget(String tag) { synchronized (this) { said.remove(tag); } }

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
}
