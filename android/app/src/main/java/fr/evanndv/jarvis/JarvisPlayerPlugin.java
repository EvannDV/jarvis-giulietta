package fr.evanndv.jarvis;

import android.content.Intent;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "JarvisPlayer")
public class JarvisPlayerPlugin extends Plugin {
    @PluginMethod
    public void open(PluginCall call) {
        String url = call.getString("url");
        if (url == null) { call.reject("adresse manquante"); return; }
        PlayerActivity.plugin = this;
        if (PlayerActivity.current != null) { PlayerActivity.current.runOnUiThread(() -> PlayerActivity.current.go(url, call.getString("title"), call.getString("auto"), call.getInt("s", 1), call.getInt("e", 1))); call.resolve(); return; }
        Intent i = new Intent(getContext(), PlayerActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", call.getString("title", ""));
        if (call.getString("auto") != null) { i.putExtra("auto", call.getString("auto")); i.putExtra("s", call.getInt("s", 1)); i.putExtra("e", call.getInt("e", 1)); }
        getActivity().startActivity(i);
        call.resolve();
    }

    /** Ouvre une page dans une fenêtre web invisible, et renvoie les affiches trouvées (titres, rubriques, liens). */
    @PluginMethod
    public void scrape(PluginCall call) {
        final String url = call.getString("url");
        if (url == null) { call.reject("adresse manquante"); return; }
        getActivity().runOnUiThread(() -> {
            try {
                final android.view.ViewGroup root = getActivity().findViewById(android.R.id.content);
                final android.webkit.WebView w = new android.webkit.WebView(getActivity());
                final boolean[] done = { false };
                final String auto = raw(R.raw.mewdew_auto), scr = raw(R.raw.mewdew_scrape);
                android.webkit.WebSettings st = w.getSettings();
                st.setJavaScriptEnabled(true); st.setDomStorageEnabled(true); st.setLoadsImagesAutomatically(true);
                st.setUserAgentString(st.getUserAgentString().replace("; wv", ""));
                android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
                final Runnable finish = () -> { try { root.removeView(w); w.destroy(); } catch (Exception ignored) {} };
                w.addJavascriptInterface(new Object() {
                    @android.webkit.JavascriptInterface public void done(String json) {
                        getActivity().runOnUiThread(() -> { if (done[0]) return; done[0] = true; JSObject r = new JSObject(); r.put("json", json); call.resolve(r); finish.run(); });
                    }
                    @android.webkit.JavascriptInterface public void found(String k, String id) { }
                }, "JarvisScrape");
                w.addJavascriptInterface(new Object() { @android.webkit.JavascriptInterface public void found(String k, String id) { } @android.webkit.JavascriptInterface public void openAd(String u) { } @android.webkit.JavascriptInterface public void openAd2(String u, String t) { } }, "JarvisAuto");
                w.setWebViewClient(new android.webkit.WebViewClient() {
                    @Override public void onPageFinished(android.webkit.WebView v, String u) {
                        v.evaluateJavascript("window.__jvCfg={want:null,s:1,e:1};" + auto, null);
                        v.evaluateJavascript(scr, null);
                    }
                    @Override public boolean shouldOverrideUrlLoading(android.webkit.WebView v, android.webkit.WebResourceRequest r) {
                        String h = r.getUrl().getHost(); return h == null || !h.contains("mewdew");
                    }
                });
                w.setVisibility(android.view.View.INVISIBLE);
                root.addView(w, 0, new android.widget.FrameLayout.LayoutParams(-1, -1));
                w.loadUrl(url);
                root.postDelayed(() -> { if (!done[0]) { done[0] = true; call.reject("délai dépassé"); finish.run(); } }, 35000);
            } catch (Exception e) { call.reject(e.getMessage()); }
        });
    }

    private String raw(int id) throws java.io.IOException {
        java.io.InputStream in = getContext().getResources().openRawResource(id);
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n); in.close(); return new String(o.toByteArray(), "UTF-8");
    }

    @PluginMethod
    public void close(PluginCall call) {
        if (PlayerActivity.current != null) PlayerActivity.current.runOnUiThread(() -> { if (PlayerActivity.current != null) PlayerActivity.current.finish(); });
        call.resolve();
    }

    void resolved(String kind, String id) {
        JSObject o = new JSObject(); o.put("kind", kind); o.put("id", id); notifyListeners("resolved", o);
    }

    void closed(String url) {
        JSObject o = new JSObject();
        o.put("url", url == null ? "" : url);
        notifyListeners("closed", o);
    }
}
