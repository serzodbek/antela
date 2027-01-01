package uz.antela.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Chatdagi havola shu yerda ochiladi. Bu oyna ANTELA’ning chatlariga va kalitlariga ulanmagan, oddiy brauzer. */
public class Sayt extends Activity {
    private WebView web;
    private TextView title, host;
    private ProgressBar bar;
    private ValueCallback<Uri[]> pick;
    private View full;
    private FrameLayout root;
    private LinearLayout col;
    private int zoom = 100;
    private boolean dark;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private ImageView button(int icon, String d, View.OnClickListener l) {
        ImageView b = new ImageView(this);
        b.setImageResource(icon);
        b.setColorFilter(dark ? 0xFFF2F3F6 : 0xFF15171C);
        b.setScaleType(ImageView.ScaleType.CENTER);
        b.setContentDescription(d);
        b.setOnClickListener(l);
        android.util.TypedValue v = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, v, true);
        b.setBackgroundResource(v.resourceId);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return b;
    }

    private String w(String uz, String ru, String en) { return Aloqa.words(this, uz, ru, en); }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        Intent in = getIntent();
        Uri u = in.getData();
        if (u == null || !("https".equals(u.getScheme()) || "http".equals(u.getScheme()))) { finish(); return; }
        dark = in.getBooleanExtra("dark", true);
        int bg = dark ? 0xFF121318 : 0xFFFFFFFF, ink = dark ? 0xFFF2F3F6 : 0xFF15171C, soft = dark ? 0xFFA3A8B4 : 0xFF676C78;
        root = new FrameLayout(this);
        root.setBackgroundColor(bg);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(4), 0, dp(4), 0);
        top.addView(button(R.drawable.ic_ort, w("Chatga qaytish", "Вернуться в чат", "Back to chat"), v -> finish()));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(6), 0, dp(6), 0);
        title = new TextView(this);
        title.setTextSize(15.5f);
        title.setTextColor(ink);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        host = new TextView(this);
        host.setTextSize(12.5f);
        host.setTextColor(soft);
        host.setSingleLine(true);
        mid.addView(title);
        mid.addView(host);
        top.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(button(R.drawable.ic_aa, w("Matn o‘lchami", "Размер текста", "Text size"), v -> { zoom = zoom >= 175 ? 100 : zoom + 25; web.getSettings().setTextZoom(zoom); }));
        top.addView(button(R.drawable.ic_nuqta, w("Yana", "Ещё", "More"), this::menu));
        col.addView(top, new LinearLayout.LayoutParams(-1, dp(54)));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF2F7FE3));
        col.addView(bar, new LinearLayout.LayoutParams(-1, dp(3)));
        web = new WebView(this);
        col.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        String who = in.getStringExtra("who"), say = in.getStringExtra("say");
        if (who != null && !who.isEmpty()) foot(who, say == null ? "" : say, in.getStringExtra("icon"), ink, soft);
        bars();
        WebSettings g = web.getSettings();
        g.setJavaScriptEnabled(true);
        g.setDomStorageEnabled(true);
        g.setAllowFileAccess(false);
        g.setAllowContentAccess(false);
        g.setBuiltInZoomControls(true);
        g.setDisplayZoomControls(false);
        g.setUseWideViewPort(true);
        g.setLoadWithOverviewMode(true);
        g.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) {
                String s = q.getUrl().getScheme();
                if ("http".equals(s) || "https".equals(s)) return false;
                if (q.hasGesture()) away(q.getUrl());
                return true;
            }
            @Override public void onPageStarted(WebView v, String x, Bitmap b) { show(x); bar.setVisibility(View.VISIBLE); }
            @Override public void onPageFinished(WebView v, String x) { show(x); bar.setVisibility(View.INVISIBLE); }
            @Override public void onReceivedSslError(WebView v, SslErrorHandler h, android.net.http.SslError e) { h.cancel(); }
            @Override public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) { finish(); return true; }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { bar.setProgress(p); }
            @Override public void onReceivedTitle(WebView v, String t) { title.setText(t); }
            @Override public void onPermissionRequest(PermissionRequest q) { q.deny(); }
            @Override public void onGeolocationPermissionsShowPrompt(String o, GeolocationPermissions.Callback c) { c.invoke(o, false, false); }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> c, FileChooserParams p) {
                if (pick != null) pick.onReceiveValue(null);
                pick = c;
                try { startActivityForResult(p.createIntent(), 1); } catch (ActivityNotFoundException e) { pick = null; return false; }
                return true;
            }
            @Override public void onShowCustomView(View v, CustomViewCallback c) { full = v; v.setBackgroundColor(Color.BLACK); root.addView(v, new FrameLayout.LayoutParams(-1, -1)); col.setVisibility(View.GONE); }
            @Override public void onHideCustomView() { if (full != null) { root.removeView(full); full = null; col.setVisibility(View.VISIBLE); } }
        });
        web.setDownloadListener((x, a, d, m, n) -> away(Uri.parse(x)));
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::back);
        show(u.toString());
        if (s != null) web.restoreState(s); else web.loadUrl(u.toString());
    }

    private void bars() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            if (Build.VERSION.SDK_INT < 35) { getWindow().setStatusBarColor(Color.TRANSPARENT); getWindow().setNavigationBarColor(Color.TRANSPARENT); }
            root.setOnApplyWindowInsetsListener((v, i) -> { Insets x = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()); v.setPadding(x.left, x.top, x.right, x.bottom); return WindowInsets.CONSUMED; });
            WindowInsetsController c = getWindow().getInsetsController();
            int m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (c != null) c.setSystemBarsAppearance(dark ? 0 : m, m);
        } else { getWindow().setStatusBarColor(dark ? 0xFF121318 : 0xFFFFFFFF); getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR); }
    }

    /** Pastda chat turadi: bosilsa, qaytadi. */
    private void foot(String who, String say, String icon, int ink, int soft) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(dark ? 0xFF1E2027 : 0xFFF0F2F6);
        g.setCornerRadius(dp(26));
        f.setBackground(g);
        f.setContentDescription(w("Chatga qaytish", "Вернуться в чат", "Back to chat"));
        ImageView a = new ImageView(this);
        Bitmap b = null;
        if (icon != null && !icon.isEmpty()) { byte[] d = Base64.decode(icon, Base64.DEFAULT); b = BitmapFactory.decodeByteArray(d, 0, d.length); }
        a.setImageBitmap(b == null ? Surat.letter(who, dp(40)) : Surat.round(b, dp(40)));
        f.addView(a, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), 0, dp(8), 0);
        TextView n = new TextView(this), x = new TextView(this);
        n.setText(who); n.setTextSize(15); n.setTextColor(ink); n.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0)); n.setSingleLine(true); n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        x.setText(say); x.setTextSize(13.5f); x.setTextColor(soft); x.setSingleLine(true); x.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.addView(n);
        if (!say.isEmpty()) t.addView(x);
        f.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView r = new ImageView(this);
        r.setImageResource(R.drawable.ic_javob);
        r.setScaleType(ImageView.ScaleType.CENTER);
        GradientDrawable o = new GradientDrawable();
        o.setShape(GradientDrawable.OVAL);
        o.setColor(0xFF2F7FE3);
        r.setBackground(o);
        f.addView(r, new LinearLayout.LayoutParams(dp(40), dp(40)));
        f.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(10), dp(8), dp(10), dp(8));
        col.addView(f, p);
    }

    private void show(String x) {
        Uri u = Uri.parse(x);
        String h = u.getHost() == null ? x : u.getHost().replaceFirst("^www\\.", "");
        host.setText("http".equals(u.getScheme()) ? h + ", " + w("himoyalanmagan", "не защищено", "not secure") : h);
        if (title.getText().length() == 0) title.setText(h);
    }

    private void menu(View v) {
        PopupMenu m = new PopupMenu(this, v);
        String[] t = {w("Yangilash", "Обновить", "Reload"), w("Brauzerda ochish", "Открыть в браузере", "Open in browser"), w("Havoladan nusxa", "Копировать ссылку", "Copy link"), w("Ulashish", "Поделиться", "Share")};
        for (int i = 0; i < t.length; i++) m.getMenu().add(0, i, i, t[i]);
        m.setOnMenuItemClickListener(q -> {
            String u = web.getUrl() == null ? String.valueOf(getIntent().getData()) : web.getUrl();
            if (q.getItemId() == 0) web.reload();
            else if (q.getItemId() == 1) { away(Uri.parse(u)); finish(); }
            else if (q.getItemId() == 2) getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("", u));
            else try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, u), null)); } catch (RuntimeException e) { /* yo‘q */ }
            return true;
        });
        m.show();
    }

    private void away(Uri u) {
        String s = u.getScheme();
        if (s == null || !s.matches("https?|mailto|tel|geo|market|tg")) return;
        try { startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE)); } catch (RuntimeException e) { /* ochadigan ilova yo‘q */ }
    }

    private void back() {
        if (full != null) { web.getWebChromeClient().onHideCustomView(); return; }
        if (web != null && web.canGoBack()) web.goBack(); else finish();
    }

    @Override public void onBackPressed() { back(); }

    @Override
    protected void onActivityResult(int r, int c, Intent d) {
        super.onActivityResult(r, c, d);
        if (r == 1 && pick != null) { pick.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(c, d)); pick = null; }
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); if (web != null) web.saveState(b); }

    @Override protected void onPause() { if (web != null) web.onPause(); super.onPause(); }

    @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); }

    @Override protected void onDestroy() { if (web != null) { col.removeView(web); web.destroy(); web = null; } super.onDestroy(); }
}
