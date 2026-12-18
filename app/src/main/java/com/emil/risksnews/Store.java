package com.emil.risksnews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Downloads, checks and caches the app's screen layout (ui/index.html) and data (data.json).
 * Plain Java (no Android classes) so it can be tested on a normal JVM.
 * A download is only saved if it passes validation, and is written atomically,
 * so a bad or partial download can never replace a good cached copy.
 */
public class Store {
    public static final int SHELL_VERSION = 2;
    public static final String UI_FILE = "ui_cache.html";
    public static final String DATA_FILE = "data_cache.json";
    private static final Pattern MIN_SHELL = Pattern.compile("<meta\\s+name=\"emil-min-shell\"\\s+content=\"(\\d+)\"");

    private final File dir;
    public int connectTimeoutMs = 8000;
    public int readTimeoutMs = 15000;

    public Store(File dir) { this.dir = dir; }

    public static boolean validUi(String s) {
        if (s == null || s.length() < 2000) return false;
        String t = s.trim();
        if (!t.endsWith("<!--EMIL-UI-END-->")) return false;          // detects truncated downloads
        if (!t.contains("function loadData") || !t.contains("</html>")) return false;
        Matcher m = MIN_SHELL.matcher(t);
        if (m.find()) {
            try { if (Integer.parseInt(m.group(1)) > SHELL_VERSION) return false; } catch (NumberFormatException e) { return false; }
        }
        return true;
    }

    public static boolean validData(String s) {
        if (s == null || s.isEmpty()) return false;
        try {
            JSONObject o = new JSONObject(s);
            JSONArray r = o.optJSONArray("risks");
            return r != null && r.length() > 0 && o.has("updated");
        } catch (Exception e) { return false; }
    }

    public String cachedUi() { String s = read(UI_FILE); return validUi(s) ? s : null; }
    public String cachedData() { String s = read(DATA_FILE); return validData(s) ? s : null; }

    /** Returns the new content if it was downloaded, valid and different from the cache; otherwise null. */
    public String updateUi(String url) { return update(url, UI_FILE, true); }
    public String updateData(String url) { return update(url, DATA_FILE, false); }

    /** Outcome of the last update call: "changed", "same" (download fine, nothing new) or "failed". */
    public volatile String lastStatus = "failed";

    private String update(String url, String name, boolean ui) {
        lastStatus = "failed";
        String s = fetch(url);
        if (s == null) return null;
        if (ui ? !validUi(s) : !validData(s)) return null;
        String old = read(name);
        if (s.equals(old)) { lastStatus = "same"; return null; }
        if (!write(name, s)) return null;
        lastStatus = "changed";
        return s;
    }

    public String fetch(String url) {
        HttpURLConnection c = null;
        try {
            String sep = url.contains("?") ? "&" : "?";
            c = (HttpURLConnection) new URL(url + sep + "t=" + System.currentTimeMillis()).openConnection();
            c.setConnectTimeout(connectTimeoutMs);
            c.setReadTimeout(readTimeoutMs);
            c.setUseCaches(false);
            c.setRequestProperty("Cache-Control", "no-cache");
            c.setRequestProperty("Accept-Encoding", "identity");   // keeps Content-Length meaningful for the partial-download check
            if (c.getResponseCode() != 200) return null;
            long expected = c.getContentLengthLong();
            byte[] b = readAll(c.getInputStream());
            if (expected >= 0 && b.length != expected) return null;          // partial download
            return new String(b, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public String read(String name) {
        File f = new File(dir, name);
        if (!f.exists()) return null;
        try { return new String(readAll(new FileInputStream(f)), StandardCharsets.UTF_8); } catch (Exception e) { return null; }
    }

    private boolean write(String name, String s) {
        File tmp = new File(dir, name + ".tmp");
        try {
            FileOutputStream fo = new FileOutputStream(tmp);
            fo.write(s.getBytes(StandardCharsets.UTF_8));
            fo.getFD().sync();
            fo.close();
            return tmp.renameTo(new File(dir, name));
        } catch (Exception e) {
            tmp.delete();
            return false;
        }
    }

    public static byte[] readAll(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        } finally { in.close(); }
    }
}
