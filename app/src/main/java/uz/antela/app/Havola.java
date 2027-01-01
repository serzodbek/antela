package uz.antela.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.location.Address;
import android.location.Geocoder;
import android.content.Context;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/** Havola kartasi va ko‘cha nomi: ikkalasi ham telefonning o‘zida topiladi, ANTELA serveri qatnashmaydi. */
final class Havola {
    interface Done { void to(String json); }

    private static final ExecutorService Q = Executors.newFixedThreadPool(3);
    private static final int PAGE = 600 * 1024, PIC = 6 * 1024 * 1024;
    private static final Pattern META = Pattern.compile("<meta\\b[^>]{0,4000}>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR = Pattern.compile("([a-zA-Z:_-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))");
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>([^<]{1,600})", Pattern.CASE_INSENSITIVE);

    private Havola() { }

    static void look(String url, Done d) {
        Q.execute(() -> {
            String r = "";
            try { r = read(url); } catch (Throwable e) { r = ""; }
            d.to(r);
        });
    }

    /** Uy tarmog‘idagi manzillarga (router va boshqalar) so‘rov ketmaydi. */
    private static boolean open(URL u) throws Exception {
        String p = u.getProtocol();
        if (!p.equals("https") && !p.equals("http")) return false;
        for (InetAddress a : InetAddress.getAllByName(u.getHost())) {
            byte[] b = a.getAddress();
            if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress() || a.isMulticastAddress()) return false;
            if (b.length == 16 && (b[0] & 0xfe) == 0xfc) return false;
            if (b.length == 4 && (b[0] & 255) == 100 && (b[1] & 0xc0) == 64) return false;
        }
        return true;
    }

    private static HttpURLConnection get(String s, String accept) throws Exception {
        try { return get(s, accept, "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36 ANTELA-Havola (like TwitterBot)"); }
        catch (Exception e) {
            if (e.getMessage() == null || !e.getMessage().startsWith("javob 4")) throw e;
            return get(s, accept, "ANTELA-Havola/1.0 (+https://github.com/serzodbek/antela)");
        }
    }

    private static HttpURLConnection get(String s, String accept, String ua) throws Exception {
        for (int i = 0; i < 6; i++) {
            URL u = new URL(s);
            if (u.getProtocol().equals("http")) u = new URL("https" + s.substring(4));
            if (!open(u)) throw new Exception("yopiq");
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(7000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", ua);
            c.setRequestProperty("Accept", accept);
            c.setRequestProperty("Accept-Language", "uz,ru;q=0.8,en;q=0.6");
            int k = c.getResponseCode();
            if (k >= 300 && k < 400 && c.getHeaderField("Location") != null) {
                s = new URL(u, c.getHeaderField("Location")).toString();
                c.disconnect();
                continue;
            }
            if (k != 200) { c.disconnect(); throw new Exception("javob " + k); }
            return c;
        }
        throw new Exception("aylanma");
    }

    private static byte[] take(HttpURLConnection c, int max, boolean cut) throws Exception {
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            long end = System.currentTimeMillis() + 12000;
            while ((n = in.read(b)) > 0) {
                o.write(b, 0, n);
                if (o.size() > max) { if (cut) break; throw new Exception("katta"); }
                if (System.currentTimeMillis() > end) throw new Exception("uzoq");
            }
            return o.toByteArray();
        } finally { c.disconnect(); }
    }

    private static String read(String url) throws Exception {
        if (url.matches("(?i)https?://((www|m|music)\\.)?(youtube\\.com/(watch|shorts|live)|youtu\\.be/).*")) try {
            JSONObject y = new JSONObject(new String(take(get("https://www.youtube.com/oembed?format=json&url=" + java.net.URLEncoder.encode(url, "UTF-8"), "application/json"), 65536, false), "UTF-8")), o = new JSONObject();
            o.put("t", clean(y.getString("title"), 140)).put("d", clean(y.optString("author_name"), 60)).put("s", "YouTube");
            try { String im = small(take(get(y.getString("thumbnail_url"), "image/*"), PIC, false)); if (im != null) o.put("i", im); } catch (Exception e) { /* rasmsiz */ }
            return o.toString();
        } catch (Exception e) { /* oddiy yo‘l bilan o‘qiladi */ }
        HttpURLConnection c = get(url, "text/html,application/xhtml+xml,image/*;q=0.8,*/*;q=0.5");
        String ty = String.valueOf(c.getContentType()).toLowerCase(Locale.ROOT);
        URL at = c.getURL();
        JSONObject o = new JSONObject();
        if (ty.startsWith("image/")) {
            String im = small(take(c, PIC, false));
            if (im == null) return "";
            return o.put("i", im).toString();
        }
        if (!ty.contains("html")) { c.disconnect(); return ""; }
        byte[] b = take(c, PAGE, true);
        String h = new String(b, "UTF-8");
        Matcher cs = Pattern.compile("charset\\s*=\\s*[\"']?([\\w-]+)", Pattern.CASE_INSENSITIVE).matcher(ty + " " + h.substring(0, Math.min(h.length(), 4000)));
        if (cs.find() && !cs.group(1).equalsIgnoreCase("utf-8")) try { h = new String(b, Charset.forName(cs.group(1))); } catch (Exception e) { /* UTF-8 qoladi */ }
        String t = "", t2 = "", d = "", d2 = "", i = "", i2 = "", s = "";
        Matcher m = META.matcher(h);
        while (m.find()) {
            String k = "", v = "";
            Matcher a = ATTR.matcher(m.group());
            while (a.find()) {
                String n = a.group(1).toLowerCase(Locale.ROOT), x = a.group(2) != null ? a.group(2) : a.group(3) != null ? a.group(3) : a.group(4);
                if (n.equals("property") || n.equals("name") || n.equals("itemprop")) k = x.toLowerCase(Locale.ROOT).trim();
                else if (n.equals("content")) v = x;
            }
            if (v.isEmpty()) continue;
            switch (k) {
                case "og:title": if (t.isEmpty()) t = v; break;
                case "twitter:title": if (t2.isEmpty()) t2 = v; break;
                case "og:description": if (d.isEmpty()) d = v; break;
                case "description": case "twitter:description": if (d2.isEmpty()) d2 = v; break;
                case "og:image": case "og:image:secure_url": case "og:image:url": if (i.isEmpty()) i = v; break;
                case "twitter:image": case "twitter:image:src": case "image": if (i2.isEmpty()) i2 = v; break;
                case "og:site_name": if (s.isEmpty()) s = v; break;
                default: break;
            }
        }
        if (t.isEmpty()) t = t2;
        if (t.isEmpty()) { Matcher z = TITLE.matcher(h); if (z.find()) t = z.group(1); }
        if (d.isEmpty()) d = d2;
        if (i.isEmpty()) i = i2;
        t = clean(t, 140);
        if (t.isEmpty()) return "";
        o.put("t", t).put("d", clean(d, 220)).put("s", clean(s, 40));
        if (!i.isEmpty()) try {
            String im = small(take(get(new URL(at, plain(i).trim()).toString(), "image/*"), PIC, false));
            if (im != null) o.put("i", im);
        } catch (Throwable e) { /* rasmsiz ham bo‘ladi */ }
        return o.toString();
    }

    private static String plain(String t) { return android.text.Html.fromHtml(t, android.text.Html.FROM_HTML_MODE_LEGACY).toString(); }

    private static String clean(String t, int n) {
        t = plain(t).replaceAll("[\\u0000-\\u001f\\u200b-\\u200f\\u202a-\\u202e\\u2066-\\u2069\\ufffc\\s]+", " ").trim();
        return t.length() > n ? t.substring(0, n).trim() + "…" : t;
    }

    private static String small(byte[] b) {
        BitmapFactory.Options q = new BitmapFactory.Options();
        q.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(b, 0, b.length, q);
        if (q.outWidth < 48 || q.outHeight < 48) return null;
        int k = 1;
        while (Math.max(q.outWidth, q.outHeight) / (k * 2) >= 640) k *= 2;
        q.inJustDecodeBounds = false;
        q.inSampleSize = k;
        Bitmap p = BitmapFactory.decodeByteArray(b, 0, b.length, q);
        if (p == null) return null;
        float f = Math.min(1f, 640f / Math.max(p.getWidth(), p.getHeight()));
        Bitmap r = Bitmap.createBitmap(Math.max(1, Math.round(p.getWidth() * f)), Math.max(1, Math.round(p.getHeight() * f)), Bitmap.Config.RGB_565);
        android.graphics.Canvas v = new android.graphics.Canvas(r);
        v.drawColor(0xffffffff);
        v.drawBitmap(p, null, new android.graphics.Rect(0, 0, r.getWidth(), r.getHeight()), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        r.compress(Bitmap.CompressFormat.JPEG, 78, o);
        p.recycle();
        r.recycle();
        return "data:image/jpeg;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
    }

    /** q bo‘sh bo‘lsa, nuqtaning ko‘chasi; aks holda nomi bo‘yicha joylar. */
    static void place(Context c, String q, double la, double lo, String lang, Done d) {
        Q.execute(() -> {
            JSONArray r = new JSONArray();
            try {
                if (Geocoder.isPresent()) {
                    Geocoder g = new Geocoder(c, new Locale("en".equals(lang) ? "en" : "ru".equals(lang) ? "ru" : "uz"));
                    List<Address> L = null;
                    if (q.isEmpty()) L = g.getFromLocation(la, lo, 1);
                    else {
                        if (Math.abs(la) > .0001 || Math.abs(lo) > .0001)
                            L = g.getFromLocationName(q, 6, Math.max(-90, la - 1.5), Math.max(-180, lo - 2), Math.min(90, la + 1.5), Math.min(180, lo + 2));
                        if (L == null || L.isEmpty()) L = g.getFromLocationName(q, 6);
                    }
                    if (L != null) for (Address a : L) {
                        String st = a.getThoroughfare(), no = a.getSubThoroughfare(), f = a.getFeatureName(), ci = a.getLocality() != null ? a.getLocality() : a.getSubAdminArea() != null ? a.getSubAdminArea() : a.getAdminArea();
                        String n = st != null ? st + (no != null ? " " + no : "") : f != null && !f.matches("[\\d\\s,.+-]*|[A-Z0-9]{4,8}\\+[A-Z0-9]{2,3}.*") ? f : a.getSubLocality() != null ? a.getSubLocality() : ci;
                        if (!q.isEmpty() && f != null && f.length() > 3 && !f.matches("[\\d\\s,.+-]*")) n = f;
                        if (n == null) continue;
                        r.put(new JSONObject().put("n", n).put("c", ci == null || ci.equals(n) ? (a.getCountryName() == null ? "" : a.getCountryName()) : ci).put("la", a.hasLatitude() ? a.getLatitude() : la).put("lo", a.hasLongitude() ? a.getLongitude() : lo));
                    }
                }
            } catch (Throwable e) { /* internet yo‘q: koordinata ko‘rsatiladi */ }
            d.to(r.toString());
        });
    }
}
