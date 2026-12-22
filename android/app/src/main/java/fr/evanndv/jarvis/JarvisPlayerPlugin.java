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
