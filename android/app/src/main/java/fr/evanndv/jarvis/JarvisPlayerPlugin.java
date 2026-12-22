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
        if (PlayerActivity.current != null) { PlayerActivity.current.runOnUiThread(() -> PlayerActivity.current.go(url, call.getString("title"))); call.resolve(); return; }
        Intent i = new Intent(getContext(), PlayerActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", call.getString("title", ""));
        getActivity().startActivity(i);
        call.resolve();
    }

    @PluginMethod
    public void close(PluginCall call) {
        if (PlayerActivity.current != null) PlayerActivity.current.runOnUiThread(() -> { if (PlayerActivity.current != null) PlayerActivity.current.finish(); });
        call.resolve();
    }

    void closed(String url) {
        JSObject o = new JSObject();
        o.put("url", url == null ? "" : url);
        notifyListeners("closed", o);
    }
}
