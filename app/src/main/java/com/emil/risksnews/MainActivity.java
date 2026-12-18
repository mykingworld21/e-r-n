package com.emil.risksnews;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;

/**
 * Thin shell: shows the screen layout and data downloaded from GitHub, so both update without reinstalling.
 * Order of preference for each: last good download (cache) -> copy built into the APK.
 */
public class MainActivity extends Activity {
    static final String BASE = "https://raw.githubusercontent.com/mykingworld21/e-r-n/main/";
    static final String UI_URL = BASE + "ui/index.html";
    static final String DATA_URL = BASE + "data.json";

    private WebView web;
    private Store store;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean busy = false;
    private volatile boolean uiReloaded = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.parseColor("#7a1f2b"));
        store = new Store(getFilesDir());
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return openExternal(r.getUrl()); }
            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView v, String url) { return openExternal(Uri.parse(url)); }
        });
        setContentView(web);
        String html = store.cachedUi();
        if (html == null) html = bundled("index.html");
        show(html);
    }

    private void show(String html) {
        web.loadDataWithBaseURL("https://emil-app.local/", html, "text/html", "utf-8", null);
    }

    private String bundled(String name) {
        try { return new String(Store.readAll(getAssets().open(name)), StandardCharsets.UTF_8); } catch (Exception e) { return ""; }
    }

    private boolean openExternal(Uri u) {
        String sc = u.getScheme();
        if (("http".equals(sc) || "https".equals(sc)) && !"emil-app.local".equals(u.getHost())) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
            return true;
        }
        return false;
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(function(){try{if(TAB!=='dash'){go('dash');return 1}}catch(e){}return 0})()", new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) { if (!"1".equals(v)) finish(); }
        });
    }

    class Bridge {
        @JavascriptInterface
        public int shellVersion() { return Store.SHELL_VERSION; }

        @JavascriptInterface
        public String getCachedOrigin() { return store.cachedData() != null ? "cache" : "bundled"; }

        @JavascriptInterface
        public String getCached() {
            String s = store.cachedData();
            return s != null ? s : bundled("data.json");
        }

        @JavascriptInterface
        public void refresh() {
            if (busy) return;
            busy = true;
            new Thread(new Runnable() { @Override public void run() {
                final String data = store.updateData(DATA_URL);
                final boolean dataOk = !"failed".equals(store.lastStatus);
                final String newUi = uiReloaded ? null : store.updateUi(UI_URL);
                ui.post(new Runnable() { @Override public void run() {
                    busy = false;
                    if (newUi != null) {
                        uiReloaded = true;      // new layout: reload once; it reads the freshest cached data itself
                        show(newUi);
                        return;
                    }
                    uiReloaded = false;
                    if (data != null) web.evaluateJavascript("loadData(" + JSONObject.quote(data) + ",'online')", null);
                    else if (dataOk) web.evaluateJavascript("loadData(Android.getCached(),'online')", null);
                    else web.evaluateJavascript("syncFailed()", null);
                }});
            }}).start();
        }
    }
}
