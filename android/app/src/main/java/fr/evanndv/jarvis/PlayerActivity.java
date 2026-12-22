package fr.evanndv.jarvis;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lecteur plein écran (vraie fenêtre web, pas une page dans une page : les sites qui refusent l'intégration s'ouvrent ici). */
public class PlayerActivity extends Activity {
    static JarvisPlayerPlugin plugin;
    static PlayerActivity current;
    private WebView web;
    private FrameLayout root, fullscreen;
    private WebChromeClient.CustomViewCallback fsCallback;
    private TextView label;
    private String home = "", auto = null;
    private int autoS = 1, autoE = 1;
    private static final Pattern EP = Pattern.compile("/lecture/s-(\\d+)\\?s=(\\d+)&e=(\\d+)");

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        current = this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        String url = getIntent().getStringExtra("url"), title = getIntent().getStringExtra("title");
        auto = getIntent().getStringExtra("auto"); autoS = getIntent().getIntExtra("s", 1); autoE = getIntent().getIntExtra("e", 1);
        try { home = Uri.parse(url).getHost(); } catch (Exception e) { home = ""; }

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        fullscreen = new FrameLayout(this);
        fullscreen.setBackgroundColor(Color.BLACK);
        fullscreen.setVisibility(View.GONE);
        root.addView(fullscreen, new FrameLayout.LayoutParams(-1, -1));

        // barre de commandes discrète en haut à droite
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xAA000000); bg.setCornerRadius(dp(22)); bg.setStroke(dp(1), 0x66E8D9B0);
        bar.setBackground(bg);
        bar.setPadding(dp(6), dp(4), dp(6), dp(4));
        label = text(title == null ? "" : title, 14, false);
        bar.addView(label);
        if (EP.matcher(url).find() || "s".equals(auto)) { bar.addView(button("⏮", v -> episode(-1))); bar.addView(button("⏭", v -> episode(1))); }
        bar.addView(button("✕  Jarvis", v -> finish()));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        lp.setMargins(0, dp(10), dp(10), 0);
        root.addView(bar, lp);
        setContentView(root);
        hideBars();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportMultipleWindows(false); // pas de fenêtres pop-up publicitaires
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", ""));
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void found(String kind, String id) { runOnUiThread(() -> resolved(kind, id)); }
        }, "JarvisAuto");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String u) {
                // si l'on touche soi-même un résultat, Jarvis retient quand même son numéro
                Matcher lm = u == null ? null : Pattern.compile("/lecture/(m|s)-(\\d+)").matcher(u);
                if (auto != null && lm != null && lm.find()) { auto = null; if (plugin != null) plugin.resolved(lm.group(1), lm.group(2)); return; }
                if (auto != null && u != null && u.contains("/recherche")) v.evaluateJavascript(PICK.replace("$K", auto), null); }
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                // la page principale reste sur le site : les redirections vers des pubs sont bloquées
                String h = r.getUrl().getHost();
                return h == null || !(h.equals(home) || h.endsWith("." + home) || sameSite(h));
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                fsCallback = cb; fullscreen.addView(view, new FrameLayout.LayoutParams(-1, -1)); fullscreen.setVisibility(View.VISIBLE); hideBars();
            }
            @Override
            public void onHideCustomView() {
                fullscreen.removeAllViews(); fullscreen.setVisibility(View.GONE); if (fsCallback != null) fsCallback.onCustomViewHidden(); fsCallback = null;
            }
        });
        web.loadUrl(url);
    }

    // page de recherche mewdew : on ouvre tout seul le premier résultat du bon type (film / série)
    private static final String PICK = "(function(){var want='$K',n=0;var t=setInterval(function(){n++;var as=document.querySelectorAll('a[href]'),first=null;"
        + "for(var i=0;i<as.length;i++){var h=as[i].getAttribute('href')||'';var m=h.match(/(?:^|\\/)(m|s|film|films|movie|serie|series|tv)[-\\/](\\d+)/);if(!m)continue;"
        + "var k=/^(s|serie|series|tv)$/.test(m[1])?'s':'m';if(!first)first=[k,m[2]];if(k===want){clearInterval(t);JarvisAuto.found(k,m[2]);return;}}"
        + "if(n>=24){clearInterval(t);if(first)JarvisAuto.found(first[0],first[1]);}},500);})();";

    private void resolved(String kind, String id) {
        if (auto == null) return;
        auto = null;
        String u = "https://" + home + "/lecture/" + kind + "-" + id + ("s".equals(kind) ? "?s=" + autoS + "&e=" + autoE : "");
        web.loadUrl(u);
        if (plugin != null) plugin.resolved(kind, id);
    }

    private boolean sameSite(String h) { // mewdew.xyz ↔ mewdew.tv : même site
        String a = base(h), b = base(home);
        return !a.isEmpty() && a.equals(b);
    }
    private static String base(String h) { String[] p = h.split("\\."); return p.length >= 2 ? p[p.length - 2] : h; }

    private void episode(int d) {
        Matcher m = EP.matcher(web.getUrl() == null ? "" : web.getUrl());
        if (!m.find()) return;
        int s = Integer.parseInt(m.group(2)), e = Math.max(1, Integer.parseInt(m.group(3)) + d);
        String u = web.getUrl().replaceFirst("\\?s=\\d+&e=\\d+", "?s=" + s + "&e=" + e);
        web.loadUrl(u);
        String t = label.getText().toString().replaceFirst("S\\d+ É\\d+", "S" + s + " É" + e);
        label.setText(t);
    }

    void go(String url, String title, String a, int s, int e) { auto = a; autoS = s; autoE = e; web.loadUrl(url); if (title != null) label.setText(title); }

    private TextView text(String t, int size, boolean bold) {
        TextView v = new TextView(this); v.setText(t); v.setTextColor(0xFFE8D9B0); v.setTextSize(size); v.setPadding(dp(10), dp(6), dp(6), dp(6));
        if (bold) v.setTypeface(null, android.graphics.Typeface.BOLD);
        return v;
    }
    private TextView button(String t, View.OnClickListener l) {
        TextView v = text(t, 16, true); v.setPadding(dp(14), dp(8), dp(14), dp(8)); v.setOnClickListener(l); return v;
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) hideBars(); }

    @Override
    public void onBackPressed() {
        if (fullscreen.getVisibility() == View.VISIBLE) { web.getWebChromeClient().onHideCustomView(); return; }
        if (web.canGoBack()) web.goBack(); else finish();
    }

    @Override
    protected void onDestroy() {
        String last = web != null ? web.getUrl() : null;
        if (plugin != null) plugin.closed(last);
        if (current == this) current = null;
        if (web != null) { ((ViewGroup) web.getParent()).removeView(web); web.destroy(); }
        CookieManager.getInstance().flush();
        super.onDestroy();
    }
}
