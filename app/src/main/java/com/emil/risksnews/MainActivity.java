package com.emil.risksnews;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    static final String DATA_URL = "https://raw.githubusercontent.com/mykingworld21/e-r-n/main/data.json";
    static final String CACHE = "data_cache.json";
    private WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean busy = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.parseColor("#7a1f2b"));
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return openExternal(r.getUrl());
            }
            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return openExternal(Uri.parse(url));
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private boolean openExternal(Uri u) {
        String sc = u.getScheme();
        if ("http".equals(sc) || "https".equals(sc)) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
            return true;
        }
        return false;
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(function(){if(TAB!=='dash'){go('dash');return 1}return 0})()", new android.webkit.ValueCallback<String>() {
            @Override public void onReceiveValue(String v) { if (!"1".equals(v)) finish(); }
        });
    }

    private File cacheFile() { return new File(getFilesDir(), CACHE); }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), StandardCharsets.UTF_8);
    }

    private static boolean valid(String s) {
        try { return new JSONObject(s).has("risks"); } catch (Exception e) { return false; }
    }

    class Bridge {
        @JavascriptInterface
        public String getCachedOrigin() { return cacheFile().exists() ? "cache" : "bundled"; }

        @JavascriptInterface
        public String getCached() {
            try {
                File f = cacheFile();
                if (f.exists()) {
                    String s = readAll(new java.io.FileInputStream(f));
                    if (valid(s)) return s;
                }
                return readAll(getAssets().open("data.json"));
            } catch (Exception e) { return ""; }
        }

        @JavascriptInterface
        public void refresh() {
            if (busy) return;
            busy = true;
            new Thread(new Runnable() { @Override public void run() {
                String result = null;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(DATA_URL + "?t=" + System.currentTimeMillis()).openConnection();
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(15000);
                    c.setUseCaches(false);
                    c.setRequestProperty("Cache-Control", "no-cache");
                    if (c.getResponseCode() == 200) {
                        String s = readAll(c.getInputStream());
                        if (valid(s)) {
                            File tmp = new File(getFilesDir(), CACHE + ".tmp");
                            FileOutputStream fo = new FileOutputStream(tmp);
                            fo.write(s.getBytes(StandardCharsets.UTF_8));
                            fo.close();
                            tmp.renameTo(cacheFile());
                            result = s;
                        }
                    }
                    c.disconnect();
                } catch (Exception ignored) {}
                final String r = result;
                ui.post(new Runnable() { @Override public void run() {
                    busy = false;
                    if (r != null) web.evaluateJavascript("loadData(" + JSONObject.quote(r) + ",'online')", null);
                    else web.evaluateJavascript("syncFailed()", null);
                }});
            }}).start();
        }
    }
}
