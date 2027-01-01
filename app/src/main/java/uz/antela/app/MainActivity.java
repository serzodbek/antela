package uz.antela.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.speech.RecognizerIntent;
import android.util.Base64;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** ANTELA: ilova sahifasi telefon ichidagi fayllardan ochiladi. */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/index.html";
    private static final int PICK = 1, ASK_WEB = 2, ASK_SHOT = 3, ASK_GEO = 4, ASK_NOTE = 5, ASK_GAL = 6, ASK_AUD = 91, ASK_SAVE = 92, MIN_WEBVIEW = 123;
    private static final int SAY = 77, EKR = 78;
    private Zip zip;

    private FrameLayout root;
    private WebView web;
    private ValueCallback<Uri[]> picked;
    private Uri shot;
    private final List<Uri> given = new ArrayList<>();
    private String givenText = "";
    private boolean shotVideo;
    private PermissionRequest webAsk;
    private GeolocationPermissions.Callback geoAsk;
    private String geoOrigin;
    private volatile String chatToOpen;
    private volatile boolean demo;
    private static java.lang.ref.WeakReference<MainActivity> now = new java.lang.ref.WeakReference<>(null);
    private Ear ear;
    private volatile int earAt = -1;
    private final java.util.Map<String, List<Notification.MessagingStyle.Message>> said = new java.util.HashMap<>();

    /** Sahifa xotirada turibdimi: shunda ishni o‘zi bajaradi. */
    static boolean alive() { MainActivity a = now.get(); return a != null && !a.isDestroyed() && a.web != null; }

    static void run(String code) { MainActivity a = now.get(); if (a != null) a.runOnUiThread(() -> a.js(code)); }

    static void media(String k) { run("window.anMedia&&anMedia(" + JSONObject.quote(k) + ")"); }

    /** Orqadagi ish (ovoz yoki yuborish) tugagach, ekranda bo‘lmagan sahifa dam oladi. */
    static void rest() { MainActivity a = now.get(); if (a != null) a.runOnUiThread(() -> { if (a.paused && a.web != null && !busy()) a.web.onPause(); }); }

    private static boolean busy() { return Aloqa.inCall || Pleyer.on || Yukla.on; }

    private boolean paused, pip, locked, secret;
    private View cover;
    private String givenTo = "";

    static void wake() {
        MainActivity a = now.get();
        if (a != null) a.runOnUiThread(() -> a.js("window.anAct&&anAct()"));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state0(state)) Picks.clean(this);
        if (state0(state)) take(getIntent());
        now = new java.lang.ref.WeakReference<>(this);
        ear = new Ear(this, k -> { if (k != 1) earAt = -1; js("window.anEar&&anEar(" + k + ")"); });
        if (zip == null) zip = new Zip(getApplicationContext(), (i, k, v) -> js("window.anZip&&anZip(" + JSONObject.quote(i) + "," + JSONObject.quote(k) + "," + JSONObject.quote(v) + ")"));
        root = new FrameLayout(this);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            if (Build.VERSION.SDK_INT < 35) {
                getWindow().setStatusBarColor(Color.TRANSPARENT);
                getWindow().setNavigationBarColor(Color.TRANSPARENT);
            }
            root.setOnApplyWindowInsetsListener((v, in) -> {
                Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::goBack);
        }
        channels();
        if (getIntent() != null && getIntent().getBooleanExtra("ring", false)) overLock(true);
        demo = getIntent() != null && getIntent().getBooleanExtra("sinov", false);
        chatToOpen = state == null ? target(getIntent()) : getIntent() == null ? null : getIntent().getStringExtra("chat");
        if (tooOld()) return;
        openWeb();
    }

    /** Telefon sozlamalarida har birini alohida o‘chirish mumkin. */
    private void channels() {
        String[][] all = {{"shaxsiy", "Shaxsiy chatlar"}, {"guruh", "Guruhlar"}, {"kanal", "Kanallar"}};
        NotificationManager m = getSystemService(NotificationManager.class);
        for (String[] x : all) {
            NotificationChannel c = new NotificationChannel(x[0], x[1], NotificationManager.IMPORTANCE_HIGH);
            c.enableVibration(true);
            m.createNotificationChannel(c);
        }
    }

    /** Bildirishnomadagi chat yoki tashqaridan bosilgan taklif va post havolasi. */
    static String target(Intent i) {
        if (i == null) return null;
        Uri u = i.getData();
        if (Intent.ACTION_VIEW.equals(i.getAction()) && u != null && (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            String s = u.toString();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(?:antela://join/|https://antela\\.me/j/)([A-Za-z0-9]{6,10})/?$").matcher(s);
            if (m.find()) return "~|~j|" + m.group(1);
            m = java.util.regex.Pattern.compile("^(?:antela://post/|https://antela\\.me/p/)([0-9a-f-]{36})/?$").matcher(s);
            if (m.find()) return "~|~p|" + m.group(1);
            m = java.util.regex.Pattern.compile("^https://antela\\.me/([1-9][0-9]{0,11})/?$").matcher(s);
            if (m.find()) return "~|~u|" + m.group(1);
        }
        return i.getStringExtra("chat");
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (i.getBooleanExtra("ring", false)) overLock(true);
        take(i);
        String t = target(i);
        if (t != null && web != null) web.evaluateJavascript("window.anOpen&&anOpen(" + JSONObject.quote(t) + ")", null);
    }

    /** Eski WebView’da sahifa buzilib chiqadi, shuning uchun oldindan aytamiz. */
    private boolean tooOld() {
        PackageInfo p = WebView.getCurrentWebViewPackage();
        int v = 999;
        try { if (p != null) v = Integer.parseInt(p.versionName.split("\\.")[0]); } catch (RuntimeException e) { v = 999; }
        if (p != null && v >= MIN_WEBVIEW) return false;
        new AlertDialog.Builder(this)
                .setTitle("Bitta yangilanish kerak")
                .setMessage("ANTELA ishlashi uchun Play Market’dan “Android System WebView” va “Chrome”ni yangilang, keyin ilovani qayta oching.")
                .setCancelable(false)
                .setPositiveButton("Yangilash", (d, w) -> {
                    outside(Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.webview"));
                    finish();
                })
                .setNegativeButton("Yopish", (d, w) -> finish())
                .show();
        return true;
    }

    private void openWeb() {
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        // ilovaning o‘zi hech qachon surilmaydi, faqat ichidagi ro‘yxatlar suriladi
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setOnScrollChangeListener((v, x, y, ox, oy) -> { if (x != 0 || y != 0) v.scrollTo(0, 0); });
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        s.setGeolocationEnabled(true);
        web.addJavascriptInterface(new Bridge(), "AntelaApp");
        web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
        web.setWebViewClient(new Pages());
        web.setWebChromeClient(new Chrome());
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        web.loadUrl(START);
    }

    /** Chatdagi havola: o‘sha saytning ilovasi bo‘lsa, unda, bo‘lmasa ANTELA ichida ochiladi. */
    private volatile boolean inside = true, darkNow = true;
    private volatile String fromWho = "", fromSay = "", fromIcon = "";

    private void link(Uri u) {
        String s = u.getScheme();
        if (!inside || !("https".equals(s) || "http".equals(s))) { outside(u); return; }
        if (Build.VERSION.SDK_INT >= 30) try {
            startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER));
            return;
        } catch (RuntimeException e) { /* alohida ilovasi yo‘q */ }
        try { startActivity(new Intent(this, Sayt.class).setData(u).putExtra("dark", darkNow).putExtra("who", fromWho).putExtra("say", fromSay).putExtra("icon", fromIcon)); }
        catch (RuntimeException e) { outside(u); }
    }

    private void outside(Uri u) {
        String s = u.getScheme();
        if (!("https".equals(s) || "http".equals(s) || "mailto".equals(s) || "tel".equals(s) || "geo".equals(s))) return;
        try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException e) { /* ochadigan ilova yo‘q */ }
    }

    private void goBack() {
        if (web == null) { finish(); return; }
        web.evaluateJavascript("window.anBack?String(anBack()):'0'", r -> { if (r == null || !r.contains("1")) moveTaskToBack(true); });
    }

    @Override
    public void onBackPressed() { goBack(); }

    @Override
    protected void onPause() {
        paused = true;
        if (web != null) { web.evaluateJavascript("window.anSave&&anSave()", null); if (!busy()) web.onPause(); }
        if (locked && Build.VERSION.SDK_INT < 33 && !(Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode())) hideNow(true);
        super.onPause();
    }

    @Override
    protected void onStart() { super.onStart(); Aloqa.visible = true; getSystemService(NotificationManager.class).cancel("qong", 2); if (Aloqa.wanted(this)) { Aloqa.start(this, Aloqa.TICK); Aloqa.enroll(this, false); } }

    @Override
    protected void onStop() { Aloqa.visible = false; super.onStop(); }

    /** Qulflangan ekranda ham qo‘ng‘iroq oynasi chiqadi. */
    private void overLock(boolean on) {
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(on); setTurnScreenOn(on); }
    }

    @Override
    protected void onResume() { super.onResume(); paused = false; hideNow(false); if (web != null) web.onResume(); }

    /** PIN qo‘yilgan bo‘lsa, “oxirgi ilovalar” oynasida yozishma o‘rniga belgi turadi. */
    private void hideNow(boolean on) {
        if (on && cover == null && root != null) {
            FrameLayout f = new FrameLayout(this);
            f.setBackgroundColor(0xFF2763C4);
            android.widget.ImageView i = new android.widget.ImageView(this);
            i.setImageResource(R.mipmap.ic_launcher);
            int z = Math.round(96 * getResources().getDisplayMetrics().density);
            f.addView(i, new FrameLayout.LayoutParams(z, z, android.view.Gravity.CENTER));
            root.addView(f, new FrameLayout.LayoutParams(-1, -1));
            cover = f;
        } else if (!on && cover != null) { root.removeView(cover); cover = null; }
    }

    private void guard() {
        runOnUiThread(() -> {
            if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!locked);
            if (secret) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE); else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        });
    }

    /** Video qo‘ng‘iroq: boshqa ilovaga o‘tganda kichik oyna. */
    private android.app.PictureInPictureParams pipBox(boolean muted, int w, int h) {
        android.util.Rational r = new android.util.Rational(Math.max(1, w), Math.max(1, h));
        if (r.floatValue() < 0.42f) r = new android.util.Rational(42, 100); else if (r.floatValue() > 2.38f) r = new android.util.Rational(238, 100);
        List<android.app.RemoteAction> a = new ArrayList<>();
        a.add(pipBut(muted ? R.drawable.ic_micx : R.drawable.ic_mic, "Mikrofon", "pip-m", 1));
        a.add(pipBut(R.drawable.ic_end, "Tugatish", "pip-e", 2));
        android.app.PictureInPictureParams.Builder b = new android.app.PictureInPictureParams.Builder().setAspectRatio(r).setActions(a);
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(pip).setSeamlessResizeEnabled(true);
        return b.build();
    }

    private android.app.RemoteAction pipBut(int icon, String t, String act, int n) {
        return new android.app.RemoteAction(android.graphics.drawable.Icon.createWithResource(this, icon), t, t, PendingIntent.getBroadcast(this, 70 + n, new Intent(this, Yoqish.class).setAction(act), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private android.app.PictureInPictureParams box;

    private boolean canPip() { return getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE); }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (pip && box != null && Build.VERSION.SDK_INT < 31) try { enterPictureInPictureMode(box); } catch (RuntimeException e) { /* ruxsat yo‘q telefon */ }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean on, android.content.res.Configuration c) {
        super.onPictureInPictureModeChanged(on, c);
        js("window.anPip&&anPip(" + on + ")");
    }

    @Override
    protected void onDestroy() {
        if (ear != null) ear.watch(false);
        if (isFinishing()) { Pleyer.stop(getApplicationContext()); Yukla.end(getApplicationContext()); Ekran.stop(getApplicationContext()); }
        if (web != null) { root.removeView(web); web.destroy(); web = null; }
        super.onDestroy();
    }

    private boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    private static boolean state0(Bundle b) { return b == null; }

    private void answer(Uri[] u) { if (picked != null) picked.onReceiveValue(u); picked = null; shot = null; }

    private void takeShot() {
        try {
            Intent i;
            if (shotVideo) i = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
            else {
                ContentValues c = new ContentValues();
                c.put(MediaStore.MediaColumns.DISPLAY_NAME, "ANTELA-" + System.currentTimeMillis() + ".jpg");
                c.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
                shot = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c);
                i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, shot)
                        .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            startActivityForResult(i, PICK);
        } catch (RuntimeException e) { dropShot(); answer(null); }
    }

    private void dropShot() {
        if (shot != null) try { getContentResolver().delete(shot, null, null); } catch (RuntimeException e) { /* bo‘sh qolsa ham zarari yo‘q */ }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == SAY) {
            ArrayList<String> w = result == RESULT_OK && data != null ? data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
            js("window.anSay&&anSay(" + JSONObject.quote(w == null || w.isEmpty() ? "" : w.get(0)) + ")");
            return;
        }
        if (code == EKR) {
            if (result == RESULT_OK && data != null) try { Ekran.go(this, result, data); return; } catch (RuntimeException e) { /* pastda */ }
            js("window.ekSt&&ekSt(0)");
            return;
        }
        if (code != PICK) return;
        if (result != RESULT_OK) { dropShot(); answer(null); return; }
        List<Uri> l = new ArrayList<>();
        if (shot != null) l.add(shot);
        else if (data != null) {
            if (data.getClipData() != null) for (int i = 0; i < data.getClipData().getItemCount(); i++) l.add(data.getClipData().getItemAt(i).getUri());
            else if (data.getData() != null) l.add(data.getData());
        }
        if (l.isEmpty()) { answer(null); return; }
        zip.picked(l);
        final ValueCallback<Uri[]> cb = picked;
        picked = null;
        shot = null;
        if (cb == null) return;
        new Thread(() -> {
            Uri[] a = new Uri[l.size()];
            for (int i = 0; i < a.length; i++) a[i] = Picks.copy(getApplicationContext(), l.get(i));
            runOnUiThread(() -> cb.onReceiveValue(a));
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] res) {
        super.onRequestPermissionsResult(code, names, res);
        if (code == ASK_WEB && webAsk != null) { grantWeb(webAsk); webAsk = null; }
        else if (code == ASK_SHOT) { if (has(Manifest.permission.CAMERA)) takeShot(); else answer(null); }
        else if (code == ASK_GAL) js("window.anGal&&anGal(" + (Gallery.state(this) > 0) + ")");
        else if (code == ASK_SAVE) js("window.gPm5&&gPm5(" + Saqla.can(this) + ")");
        else if (code == ASK_AUD) js("window.anAud&&anAud(" + (Gallery.audioState(this) > 0) + ")");
        else if (code == ASK_GEO && geoAsk != null) {
            geoAsk.invoke(geoOrigin, has(Manifest.permission.ACCESS_COARSE_LOCATION), false);
            geoAsk = null;
        }
    }

    private void js(String code) { if (web != null) web.evaluateJavascript(code, null); }

    /** Boshqa ilovadan “Ulashish” orqali kelgan matn va fayllar. */
    private void take(Intent i) {
        String a = i == null ? null : i.getAction();
        if (!Intent.ACTION_SEND.equals(a) && !Intent.ACTION_SEND_MULTIPLE.equals(a)) return;
        if ((i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        final List<Uri> l = new ArrayList<>();
        try {
            if (Intent.ACTION_SEND.equals(a)) { Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM); if (u != null) l.add(u); }
            else { ArrayList<Uri> m = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM); if (m != null) l.addAll(m); }
        } catch (RuntimeException e) { return; }
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        final String to = i.getStringExtra(Intent.EXTRA_SHORTCUT_ID);
        final String text = t == null ? "" : t.length() > 4000 ? t.toString().substring(0, 4000) : t.toString();
        i.setAction(Intent.ACTION_MAIN);
        new Thread(() -> {
            List<Uri> ok = new ArrayList<>();
            for (Uri u : l) {
                // faqat boshqa ilovaning content manzili: o‘z ichki fayllarimiz so‘ralmasin
                if (ok.size() > 9 || !"content".equals(u.getScheme()) || u.getAuthority() == null || u.getAuthority().contains(getPackageName())) continue;
                Uri c = Picks.copy(getApplicationContext(), u);
                if (Picks.AUTH.equals(c.getAuthority())) ok.add(c);
            }
            runOnUiThread(() -> {
                synchronized (given) { given.clear(); given.addAll(ok); givenText = text; givenTo = to == null || to.startsWith("~") ? "" : to; }
                js("window.anShare&&anShare()");
            });
        }).start();
    }

    private static String need(String r) {
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) return Manifest.permission.CAMERA;
        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) return Manifest.permission.RECORD_AUDIO;
        return null;
    }

    private void grantWeb(PermissionRequest q) {
        List<String> ok = new ArrayList<>();
        for (String r : q.getResources()) { String n = need(r); if (n != null && has(n)) ok.add(r); }
        if (ok.isEmpty()) q.deny(); else q.grant(ok.toArray(new String[0]));
    }

    private final class Pages extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest q) {
            Uri u = q.getUrl();
            if (!HOST.equals(u.getHost())) return null;
            String p = u.getPath() == null || u.getPath().length() < 2 ? "index.html" : u.getPath().substring(1);
            try {
                if (p.startsWith("_z/")) {
                    java.io.File f = zip.out(p.substring(3));
                    if (f == null || !f.isFile()) throw new IOException();
                    return new WebResourceResponse("video/mp4", null, 200, "OK", java.util.Collections.singletonMap("Content-Length", String.valueOf(f.length())), new java.io.FileInputStream(f));
                }
                if (p.startsWith("_e/")) {
                    byte[] k = Ekran.jpg;
                    if (k == null) throw new IOException();
                    return new WebResourceResponse("image/jpeg", null, 200, "OK", java.util.Collections.singletonMap("Cache-Control", "no-store"), new ByteArrayInputStream(k));
                }
                if (p.startsWith("_g/")) return Gallery.open(MainActivity.this, p);
                if (p.startsWith("_s/")) {
                    Uri g;
                    synchronized (given) { g = given.get(Integer.parseInt(p.substring(3))); }
                    return new WebResourceResponse(getContentResolver().getType(g), null, getContentResolver().openInputStream(g));
                }
            } catch (IOException | RuntimeException e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
            }
            String t = p.endsWith(".html") ? "text/html" : p.endsWith(".css") ? "text/css" : p.endsWith(".woff") ? "font/woff" : p.endsWith(".wasm") ? "application/wasm" : p.endsWith(".js") || p.endsWith(".mjs") ? "text/javascript" : "application/octet-stream";
            try { return new WebResourceResponse(t, t.startsWith("text") ? "utf-8" : null, getAssets().open(p)); }
            catch (IOException e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
            }
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) {
            Uri u = q.getUrl();
            if (HOST.equals(u.getHost())) return false;
            if (q.isForMainFrame()) link(u);
            return true;
        }

        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            root.removeView(v);
            v.destroy();
            web = null;
            openWeb();
            return true;
        }
    }

    private final class Chrome extends WebChromeClient {
        /** Video hali boshlanmaganda kulrang belgi o‘rniga hech narsa ko‘rinmasin. */
        @Override
        public Bitmap getDefaultVideoPoster() {
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
        }

        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams f) {
            answer(null);
            picked = cb;
            StringBuilder b = new StringBuilder();
            for (String x : f.getAcceptTypes()) b.append(x).append(',');
            String a = b.toString();
            boolean img = a.contains("image/"), vid = a.contains("video/");
            if (f.isCaptureEnabled() && (img || vid)) {
                shotVideo = vid && !img;
                if (Build.VERSION.SDK_INT >= 29 || shotVideo) {
                    if (has(Manifest.permission.CAMERA)) takeShot(); else requestPermissions(new String[]{Manifest.permission.CAMERA}, ASK_SHOT);
                    return true;
                }
            }
            boolean many = f.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE;
            Intent i;
            if (Build.VERSION.SDK_INT >= 33 && (img || vid)) {
                i = new Intent(MediaStore.ACTION_PICK_IMAGES);
                if (img != vid) i.setType(img ? "image/*" : "video/*");
                if (many) i.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 10);
            } else {
                i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE);
                if (img && vid) i.setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
                else i.setType(img ? "image/*" : vid ? "video/*" : a.contains("audio/") ? "audio/*" : "*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many);
            }
            try { startActivityForResult(i, PICK); } catch (ActivityNotFoundException e) { answer(null); }
            return true;
        }

        @Override
        public void onPermissionRequest(PermissionRequest q) {
            runOnUiThread(() -> {
                if (!HOST.equals(q.getOrigin().getHost())) { q.deny(); return; }
                List<String> l = new ArrayList<>();
                for (String r : q.getResources()) { String n = need(r); if (n != null && !has(n)) l.add(n); }
                if (l.isEmpty()) { grantWeb(q); return; }
                if (webAsk != null) webAsk.deny();
                webAsk = q;
                requestPermissions(l.toArray(new String[0]), ASK_WEB);
            });
        }

        @Override
        public void onPermissionRequestCanceled(PermissionRequest q) { if (webAsk == q) webAsk = null; }

        @Override
        public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
            if (has(Manifest.permission.ACCESS_COARSE_LOCATION)) { cb.invoke(origin, true, false); return; }
            geoAsk = cb;
            geoOrigin = origin;
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}, ASK_GEO);
        }
    }

    /** Sahifa chaqiradigan ikki amal: faylni saqlash va panel rangini moslash. */
    private final class Bridge {
        /** Eski chaqiruv: kichik faylni birdan saqlaydi. */
        @JavascriptInterface
        public boolean save(String name, String mime, String b64) {
            String h = gOpen(name, mime);
            if (h.startsWith("!")) return false;
            boolean ok = "ok".equals(gPut(h, b64));
            return gEnd(h, ok) && ok;
        }

        /** Galereyaga saqlash: ochish, bo‘laklab yozish, tugatish. “!ask” — Android 8-9 da ruxsat kerak. */
        @JavascriptInterface
        public String gOpen(String name, String mime) { return Saqla.open(MainActivity.this, name, mime); }

        @JavascriptInterface
        public String gPut(String h, String b64) { return Saqla.put(h, b64); }

        @JavascriptInterface
        public boolean gEnd(String h, boolean ok) { return Saqla.end(MainActivity.this, h, ok); }

        @JavascriptInterface
        public boolean gOk() { return Saqla.can(MainActivity.this); }

        @JavascriptInterface
        public void gAsk() {
            runOnUiThread(() -> {
                if (Saqla.can(MainActivity.this)) js("window.gPm5&&gPm5(true)");
                else requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, ASK_SAVE);
            });
        }

        /** Video qo‘ng‘iroq: odam shaklini telefonning o‘zida ajratadi, rasm hech qayerga ketmaydi. */
        @JavascriptInterface
        public void seg(int id, String jpg) {
            Shakl.run(jpg, (w, h, m) -> runOnUiThread(() -> js("window.seg5&&seg5(" + id + "," + w + "," + h + ",'" + m + "')")));
        }

        /** Havola kartasi: sahifaning nomi, izohi va rasmi telefonda o‘qiladi. */
        @JavascriptInterface
        public void link(int id, String url) { Havola.look(url, r -> runOnUiThread(() -> js("window.lk9&&lk9(" + id + "," + JSONObject.quote(r) + ")"))); }

        /** Joy nomi yoki ko‘cha: Androidning o‘z xizmati. */
        @JavascriptInterface
        public void place(int id, String q, double la, double lo) { Havola.place(MainActivity.this, q, la, lo, lang, r -> runOnUiThread(() -> js("window.pl9&&pl9(" + id + "," + JSONObject.quote(r) + ")"))); }

        @JavascriptInterface
        public void askNotify() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS))
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, ASK_NOTE);
            });
        }

        @JavascriptInterface
        public String pending() { String t = chatToOpen; chatToOpen = null; return t == null ? "" : t; }

        @JavascriptInterface
        public void clear(String tag) { synchronized (said) { said.remove(tag); } getSystemService(NotificationManager.class).cancel(tag, 1); }

        @JavascriptInterface
        public void notify(String tag, String kind, String title, String text, String sub, String icon, String ts) {
            Intent i = new Intent(MainActivity.this, MainActivity.class).setAction("chat:" + tag)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", tag + "|" + ts);
            Notification.Builder b = new Notification.Builder(MainActivity.this, kind)
                    .setSmallIcon(R.drawable.ic_stat).setColor(0xFF1B70D6)
                    .setContentTitle(title).setContentText(text)
                    .setCategory(Notification.CATEGORY_MESSAGE).setAutoCancel(true).setShowWhen(true)
                    .setContentIntent(PendingIntent.getActivity(MainActivity.this, tag.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            if (!sub.isEmpty()) b.setSubText(sub);
            Bitmap p = null;
            if (!icon.isEmpty()) {
                byte[] d = Base64.decode(icon, Base64.DEFAULT);
                p = BitmapFactory.decodeByteArray(d, 0, d.length);
                if (p != null) b.setLargeIcon(p);
            }
            boolean many = !"shaxsiy".equals(kind);
            int cut = "guruh".equals(kind) ? text.indexOf(": ") : -1;
            String who = cut > 0 && cut < 60 ? text.substring(0, cut) : title, what = cut > 0 && cut < 60 ? text.substring(cut + 2) : text;
            CharSequence from = who.isEmpty() ? "ANTELA" : who;
            Notification.MessagingStyle st;
            if (Build.VERSION.SDK_INT >= 28) {
                android.app.Person.Builder m = new android.app.Person.Builder().setName(from).setKey(tag + from);
                if (p != null && !many) m.setIcon(android.graphics.drawable.Icon.createWithBitmap(p));
                st = new Notification.MessagingStyle(new android.app.Person.Builder().setName("Siz").build());
                st.setGroupConversation(many);
                synchronized (said) { add(tag, new Notification.MessagingStyle.Message(what, System.currentTimeMillis(), m.build())); for (Notification.MessagingStyle.Message x : said.get(tag)) st.addMessage(x); }
            } else {
                st = new Notification.MessagingStyle("Siz");
                synchronized (said) { add(tag, new Notification.MessagingStyle.Message(what, System.currentTimeMillis(), from)); for (Notification.MessagingStyle.Message x : said.get(tag)) st.addMessage(x); }
            }
            if (many) st.setConversationTitle(title);
            b.setStyle(st);
            if (!tag.endsWith("|a777")) {
                Xabar.actions(MainActivity.this, b, tag, "kanal".equals(kind), words("Javob berish", "Ответить", "Reply"), words("Xabar", "Сообщение", "Message"), words("O‘qildi", "Прочитано", "Mark as read"));
                if (p != null && Build.VERSION.SDK_INT >= 30) Tez.talk(MainActivity.this, b, tag, title, Surat.round(p, 192), many);
            }
            getSystemService(NotificationManager.class).notify(tag, 1, b.build());
        }

        private void add(String tag, Notification.MessagingStyle.Message m) {
            List<Notification.MessagingStyle.Message> l = said.get(tag);
            if (l == null) said.put(tag, l = new ArrayList<>());
            l.add(m);
            if (l.size() > 8) l.remove(0);
        }

        private String lang = "uz";

        private String words(String uz, String ru, String en) { return "ru".equals(lang) ? ru : "en".equals(lang) ? en : uz; }

        @JavascriptInterface
        public void lang(String l) { lang = l; Aloqa.prefs(MainActivity.this).edit().putString("til", l).apply(); }

        /** Ilova yopiq turganda xabar kutish: hisoblar va sozlama. Bo‘sh bo‘lsa, to‘xtaydi. */
        @JavascriptInterface
        public void bg(String json) {
            android.content.SharedPreferences p = Aloqa.prefs(MainActivity.this);
            if (json.equals(p.getString("c", ""))) return;
            java.util.Set<String> old = keys(p.getString("c", "")), fresh = keys(json);
            p.edit().putString("c", json).commit();
            for (String k : old) if (!fresh.contains(k)) Aloqa.leave(getApplicationContext(), k);
            Aloqa.enroll(MainActivity.this, !old.containsAll(fresh));
            runOnUiThread(() -> Aloqa.start(MainActivity.this, Aloqa.GO));
        }

        private java.util.Set<String> keys(String c) {
            java.util.Set<String> s = new java.util.HashSet<>();
            try { org.json.JSONArray a = new org.json.JSONObject(c.isEmpty() ? "{}" : c).optJSONArray("acc"); for (int i = 0; a != null && i < a.length(); i++) s.add(a.getJSONObject(i).optString("key")); } catch (org.json.JSONException e) { /* bo‘sh */ }
            return s;
        }

        /** 0: o‘chiq, 1: yoqiq, lekin ulanmagan, 2: ulangan; +4: batareya cheklovi olingan; +8: Google signali orqali, doimiy aloqasiz. */
        @JavascriptInterface
        public int bgState() {
            boolean free = getSystemService(android.os.PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            if (Aloqa.wanted(MainActivity.this) && Aloqa.push(MainActivity.this)) return 10 + (free ? 4 : 0);
            return (Aloqa.running && Aloqa.wanted(MainActivity.this) ? Aloqa.linked ? 2 : 1 : 0) + (free ? 4 : 0);
        }

        @JavascriptInterface
        public void bgFree() {
            runOnUiThread(() -> {
                try { startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
                catch (ActivityNotFoundException e) { try { startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (ActivityNotFoundException x) { /* bu telefonda yo‘q */ } }
            });
        }

        /** Qo‘ng‘iroq: boshlandi yoki tugadi, karnay yoki quloqqa. */
        @JavascriptInterface
        public void call(boolean on, boolean speaker, String name) {
            runOnUiThread(() -> {
                android.media.AudioManager m = getSystemService(android.media.AudioManager.class);
                boolean was = Aloqa.inCall;
                Aloqa.inCall = on;
                Aloqa.callName = name == null ? "" : name;
                near(on && !speaker);
                if (on) {
                    if (focus == null) {
                        focus = new android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                            .setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
                            .setOnAudioFocusChangeListener(c -> { }).build();
                        m.requestAudioFocus(focus);
                    }
                    setVolumeControlStream(android.media.AudioManager.STREAM_VOICE_CALL);
                    m.setMode(android.media.AudioManager.MODE_IN_COMMUNICATION);
                    if (Build.VERSION.SDK_INT >= 31) {
                        android.media.AudioDeviceInfo best = null;
                        for (android.media.AudioDeviceInfo d : m.getAvailableCommunicationDevices()) {
                            int t = d.getType();
                            boolean ext = t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO || t == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET || t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET || t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == android.media.AudioDeviceInfo.TYPE_USB_HEADSET;
                            if (speaker ? t == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER : ext || best == null && t == android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) best = d;
                        }
                        if (best != null) m.setCommunicationDevice(best); else m.clearCommunicationDevice();
                    } else m.setSpeakerphoneOn(speaker);
                    if (!was) Aloqa.start(MainActivity.this, Aloqa.CALL);
                } else {
                    if (focus != null) { m.abandonAudioFocusRequest(focus); focus = null; }
                    if (Build.VERSION.SDK_INT >= 31) m.clearCommunicationDevice(); else m.setSpeakerphoneOn(false);
                    m.setMode(android.media.AudioManager.MODE_NORMAL);
                    setVolumeControlStream(android.media.AudioManager.USE_DEFAULT_STREAM_TYPE);
                    overLock(false);
                    if (was) Aloqa.start(MainActivity.this, Aloqa.CALL);
                }
            });
        }

        private android.media.AudioFocusRequest focus;
        private android.os.PowerManager.WakeLock near;

        /** Telefon quloqqa olib borilganda ekran o‘chadi. */
        private void near(boolean on) {
            android.os.PowerManager p = getSystemService(android.os.PowerManager.class);
            if (near == null && p.isWakeLockLevelSupported(android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) { near = p.newWakeLock(android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "antela:quloq"); near.setReferenceCounted(false); }
            if (near == null) return;
            if (on) near.acquire(4 * 3600 * 1000L); else if (near.isHeld()) near.release();
        }

        private android.media.Ringtone tone;

        /** Ilova ochiq turganda kelgan qo‘ng‘iroq ovozi. */
        @JavascriptInterface
        public void ring(boolean on) {
            runOnUiThread(() -> {
                try {
                    if (tone != null) { tone.stop(); tone = null; }
                    if (on) { tone = android.media.RingtoneManager.getRingtone(MainActivity.this, android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)); if (tone != null) { if (Build.VERSION.SDK_INT >= 28) tone.setLooping(true); tone.play(); } }
                } catch (RuntimeException e) { tone = null; }
            });
        }

        /** Bildirishnomadan kelgan javob va “O‘qildi”lar. */
        @JavascriptInterface
        public String acts() { return Note.take(MainActivity.this); }

        /** Ilova sarflagan internet: yuklab olingan va yuborilgan baytlar (telefon yoqilganidan beri). */
        @JavascriptInterface
        public String traffic() {
            int u = android.os.Process.myUid();
            return android.net.TrafficStats.getUidRxBytes(u) + "," + android.net.TrafficStats.getUidTxBytes(u);
        }

        @JavascriptInterface
        public String ver() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { return ""; }
        }

        @JavascriptInterface
        public void keep(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        @JavascriptInterface
        public int ntState() { return getSystemService(NotificationManager.class).areNotificationsEnabled() ? 1 : 0; }

        @JavascriptInterface
        public void ntSettings() {
            runOnUiThread(() -> {
                try { startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())); }
                catch (ActivityNotFoundException e) { galSettings(); }
            });
        }

        /** Bosh ekrandagi belgi: 0 dan 7 gacha. */
        @JavascriptInterface
        public void icon(int n) {
            if (n < 0 || n > 7) return;
            PackageManager m = getPackageManager();
            for (int k = 0; k < 16; k++) {
                int i = k % 8;
                if ((k < 8) != (i == n)) continue; // avval yangisi yoqiladi, keyin eskisi o‘chadi
                m.setComponentEnabledSetting(new android.content.ComponentName(getPackageName(), "uz.antela.app.Belgi" + i),
                        i == n ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            }
        }

        @JavascriptInterface
        public void ear(boolean on) { runOnUiThread(() -> ear.watch(on)); }

        @JavascriptInterface
        public void earPlay(String b64, int ms, float rate) {
            byte[] d = Base64.decode(b64, Base64.DEFAULT);
            runOnUiThread(() -> ear.play(d, ms, rate));
        }

        @JavascriptInterface
        public int earPos() { runOnUiThread(() -> earAt = ear.at()); return earAt; }

        @JavascriptInterface
        public void earStop() { runOnUiThread(() -> { ear.stop(); earAt = -1; }); }

        /** Emulyator sinovi: serverga ulanmasdan ishlaydi. */
        @JavascriptInterface
        public boolean demo() { return demo; }

        @JavascriptInterface
        public int audState() { return Gallery.audioState(MainActivity.this); }

        @JavascriptInterface
        public void audAsk() { runOnUiThread(() -> requestPermissions(new String[]{Gallery.wantsAudio()}, ASK_AUD)); }

        @JavascriptInterface
        public String songs() { return Gallery.songs(MainActivity.this); }

        @JavascriptInterface
        public int galState() { return Gallery.state(MainActivity.this); }

        @JavascriptInterface
        public void galAsk() { runOnUiThread(() -> requestPermissions(Gallery.wants(), ASK_GAL)); }

        @JavascriptInterface
        public String gallery(String bucket, int from, int count) { return Gallery.list(MainActivity.this, bucket, from, count); }

        @JavascriptInterface
        public String galAlbums() { return Gallery.albums(MainActivity.this); }

        @JavascriptInterface
        public void galSettings() {
            runOnUiThread(() -> {
                try { startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); }
                catch (ActivityNotFoundException e) { /* sozlama oynasi yo‘q telefon */ }
            });
        }

        /** Turning hozirgi ohangi: nomi, bo‘sh bo‘lsa ovozsiz. */
        @JavascriptInterface
        public String tone(String kind) {
            try {
                if (!kind.matches("shaxsiy|guruh|kanal")) return "?";
                android.app.NotificationChannel c = getSystemService(NotificationManager.class).getNotificationChannel(kind);
                if (c == null) return "?";
                if (c.getImportance() < NotificationManager.IMPORTANCE_DEFAULT || c.getSound() == null) return "";
                android.media.Ringtone r = android.media.RingtoneManager.getRingtone(MainActivity.this, c.getSound());
                String n = r == null ? null : r.getTitle(MainActivity.this);
                return n == null || n.isEmpty() ? "?" : n;
            } catch (RuntimeException e) { return "?"; }
        }

        /** Telefondagi bo‘sh joy, bayt. */
        @JavascriptInterface
        public double free() {
            try { return new android.os.StatFs(getFilesDir().getPath()).getAvailableBytes(); } catch (RuntimeException e) { return -1; }
        }

        @JavascriptInterface
        public void sound(String kind) {
            if (!kind.matches("shaxsiy|guruh|kanal")) return;
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())
                            .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, kind));
                } catch (ActivityNotFoundException e) { /* sozlama oynasi yo‘q telefon */ }
            });
        }

        @JavascriptInterface
        public String shared() {
            try {
                JSONObject o = new JSONObject();
                org.json.JSONArray f = new org.json.JSONArray();
                synchronized (given) {
                    for (int i = 0; i < given.size(); i++)
                        f.put(new JSONObject().put("i", i).put("n", given.get(i).getLastPathSegment()).put("t", getContentResolver().getType(given.get(i))));
                    o.put("t", givenText).put("f", f).put("c", givenTo);
                    givenText = "";
                    givenTo = "";
                }
                return o.toString();
            } catch (org.json.JSONException e) { return "null"; }
        }

        /** QR karta va boshqa rasmni boshqa ilovaga ulashish. */
        @JavascriptInterface
        public void shareImg(String b64, String name, String text) {
            byte[] d = Base64.decode(b64, Base64.DEFAULT);
            runOnUiThread(() -> {
                try {
                    Uri u = Picks.keep(MainActivity.this, d, name, "image/png");
                    Intent i = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    if (!text.isEmpty()) i.putExtra(Intent.EXTRA_TEXT, text);
                    i.setClipData(android.content.ClipData.newRawUri("", u));
                    startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new android.content.ComponentName[]{new android.content.ComponentName(MainActivity.this, MainActivity.class)}));
                } catch (IOException | RuntimeException e) { /* ulashib bo‘lmadi */ }
            });
        }

        /** Faylni boshqa ilovada ochish. */
        @JavascriptInterface
        public boolean openFile(String b64, String name, String mime) {
            try {
                Uri u = Picks.keep(MainActivity.this, Base64.decode(b64, Base64.DEFAULT), name, mime);
                startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                return true;
            } catch (IOException | RuntimeException e) { return false; }
        }

        @JavascriptInterface public void xt(String j) { try { Xabar.of(MainActivity.this).show("m", "", new JSONObject(j), false); } catch (org.json.JSONException e) { } }

        @JavascriptInterface public void rem(String json, String acc) { Eslat.set(getApplicationContext(), json, acc); }

        /** Yaqin chatlar: yorliqlar, ulashish oynasi va vidjet. */
        @JavascriptInterface public void near(String json) { Tez.set(getApplicationContext(), json); }

        @JavascriptInterface
        public boolean widget() {
            try {
                android.appwidget.AppWidgetManager m = getSystemService(android.appwidget.AppWidgetManager.class);
                return m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(new android.content.ComponentName(MainActivity.this, Vidjet.class), null, null);
            } catch (RuntimeException e) { return false; }
        }

        @JavascriptInterface public void media(String json) { Pleyer.set(getApplicationContext(), json); }

        @JavascriptInterface public void up(String json) { Yukla.set(getApplicationContext(), json); }

        @JavascriptInterface public void lock(boolean on) { locked = on; guard(); }

        @JavascriptInterface public void secure(boolean on) { secret = on; guard(); }

        @JavascriptInterface
        public void from(boolean in, boolean dark, String who, String say, String icon) { inside = in; darkNow = dark; fromWho = who; fromSay = say; fromIcon = icon; }

        @JavascriptInterface
        public void pip(boolean on, boolean muted, int w, int h) {
            runOnUiThread(() -> {
                pip = on && canPip();
                if (!canPip()) return;
                try { box = pipBox(muted, w, h); setPictureInPictureParams(box); } catch (RuntimeException e) { pip = false; }
            });
        }

        @JavascriptInterface
        public void ekGo() {
            runOnUiThread(() -> {
                android.media.projection.MediaProjectionManager m = getSystemService(android.media.projection.MediaProjectionManager.class);
                try { startActivityForResult(Build.VERSION.SDK_INT >= 34 ? m.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()) : m.createScreenCaptureIntent(), EKR); }
                catch (RuntimeException e) { js("window.ekSt&&ekSt(0)"); }
            });
        }

        @JavascriptInterface public void ekStop() { Ekran.stop(getApplicationContext()); }

        @JavascriptInterface public void ekOk(int n) { Ekran.done(n); }

        @JavascriptInterface public void ekDraw(String json) { Ekran.draw(json); }

        @JavascriptInterface public int ekOver() { return android.provider.Settings.canDrawOverlays(MainActivity.this) ? 1 : 0; }

        @JavascriptInterface
        public void ekAsk() {
            runOnUiThread(() -> { try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (RuntimeException e) { /* sozlama yo‘q */ } });
        }

        @JavascriptInterface public int code() { return Yangila.code(MainActivity.this); }

        @JavascriptInterface public void yaLoad(String url, String sha) { Yangila.load(getApplicationContext(), url, sha); }

        @JavascriptInterface public void yaStop() { Yangila.cancel(); }

        @JavascriptInterface public void yaPut() { runOnUiThread(() -> Yangila.install(MainActivity.this)); }

        @JavascriptInterface
        public void sharedDone() { synchronized (given) { given.clear(); givenText = ""; } }

        @JavascriptInterface
        public void share(String text) {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, text.length() > 4000 ? text.substring(0, 4000) : text);
                Intent ch = Intent.createChooser(i, null).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new android.content.ComponentName[]{new android.content.ComponentName(MainActivity.this, MainActivity.class)});
                try { startActivity(ch); } catch (Exception e) { }
            });
        }

        /** Videoni kichraytirish. Avval manba beriladi: tanlangan faylning o‘zi yoki bo‘laklab. */
        @JavascriptInterface
        public boolean zipFrom(String id, String name, double size) { return zip.from(id, name, (long) size); }

        @JavascriptInterface
        public boolean zipPut(String id, String b64, boolean first) { return zip.put(id, b64, first); }

        @JavascriptInterface
        public void zipGo(String id, int side, int bits, double from, double to, boolean mute) { zip.go(id, side, bits, (long) from, (long) to, mute); }

        @JavascriptInterface
        public void zipStop() { zip.stop(); }

        @JavascriptInterface
        public void zipDone(String id) { zip.done(id); }

        /** Ovoz bilan qidirish: telefonning o‘z oynasi ochiladi. */
        @JavascriptInterface
        public void say(String l) {
            runOnUiThread(() -> {
                try {
                    startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, l), SAY);
                } catch (ActivityNotFoundException e) { js("window.anSay&&anSay('')"); }
            });
        }

        /** To‘liq ekranda video: telefon chiziqlari yashirinadi. */
        @JavascriptInterface
        public void full(boolean on) {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 30) {
                    WindowInsetsController c = getWindow().getInsetsController();
                    if (c == null) return;
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    if (on) c.hide(WindowInsets.Type.systemBars()); else c.show(WindowInsets.Type.systemBars());
                } else if (on) {
                    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                } else getWindow().getDecorView().setSystemUiVisibility(0);
            });
        }

        /** Video ko‘rayotganda ekran yorug‘ligi: 0..1, -1 bo‘lsa telefonniki qaytadi. */
        @JavascriptInterface
        public void bright(double v) {
            runOnUiThread(() -> {
                android.view.WindowManager.LayoutParams p = getWindow().getAttributes();
                p.screenBrightness = v < 0 ? android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : (float) Math.max(0.02, Math.min(1, v));
                getWindow().setAttributes(p);
            });
        }

        /** Tepa va past chiziqlar har xil rangda: profil sahifasi uchun. */
        @JavascriptInterface
        public void theme2(boolean topDark, int top, boolean botDark, int bot) {
            runOnUiThread(() -> {
                int t = 0xFF000000 | top, b = 0xFF000000 | bot;
                root.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{t, t, b, b}));
                if (Build.VERSION.SDK_INT >= 30) {
                    WindowInsetsController c = getWindow().getInsetsController();
                    int s = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS, n = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    if (c != null) c.setSystemBarsAppearance((topDark ? 0 : s) | (botDark ? 0 : n), s | n);
                } else {
                    getWindow().setStatusBarColor(t);
                    getWindow().setNavigationBarColor(b);
                    getWindow().getDecorView().setSystemUiVisibility((topDark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR) | (botDark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
                }
            });
        }

        @JavascriptInterface
        public void theme(boolean dark, int rgb) {
            runOnUiThread(() -> {
                root.setBackgroundColor(0xFF000000 | rgb);
                if (Build.VERSION.SDK_INT >= 30) {
                    WindowInsetsController c = getWindow().getInsetsController();
                    int m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    if (c != null) c.setSystemBarsAppearance(dark ? 0 : m, m);
                } else {
                    getWindow().setStatusBarColor(0xFF000000 | rgb);
                    getWindow().setNavigationBarColor(0xFF000000 | rgb);
                    getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
                }
            });
        }
    }
}
