package com.ali.vodwidget;
import android.content.*;
import java.io.*;
import java.net.*;
import org.json.*;

/** Network helpers: find a video by title and length, and save it as the widget's video. */
final class Videos {
    static byte[] fetch(String url) throws IOException { return read((HttpURLConnection) new URL(url).openConnection()); }

    private static byte[] read(HttpURLConnection c) throws IOException {
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        } finally { c.disconnect(); }
    }

    static String norm(CharSequence t) {
        return t == null ? "" : t.toString().replaceAll("\\s+", " ").trim().toLowerCase();
    }

    /** Video id whose title matches and length is within 3s, or null. */
    static String search(String title, String channel, long durMs) throws IOException, JSONException {
        JSONObject client = new JSONObject().put("clientName", "WEB")
                .put("clientVersion", "2.20250101.00.00").put("hl", "en");
        JSONObject body = new JSONObject()
                .put("context", new JSONObject().put("client", client))
                .put("query", (title + " " + channel).trim());
        HttpURLConnection c = (HttpURLConnection) new URL("https://www.youtube.com/youtubei/v1/search?prettyPrint=false").openConnection();
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes("UTF-8")); }
        return walk(new JSONObject(new String(read(c), "UTF-8")), norm(title), durMs / 1000);
    }

    private static String walk(Object node, String title, long secs) {
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            JSONObject v = o.optJSONObject("videoRenderer");
            if (v != null && matches(v, title, secs)) return v.optString("videoId", null);
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String found = walk(o.opt(it.next()), title, secs);
                if (found != null) return found;
            }
        } else if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) {
                String found = walk(a.opt(i), title, secs);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean matches(JSONObject v, String title, long secs) {
        JSONObject t = v.optJSONObject("title"), len = v.optJSONObject("lengthText");
        if (t == null || len == null || t.optJSONArray("runs") == null) return false;
        StringBuilder name = new StringBuilder();
        JSONArray runs = t.optJSONArray("runs");
        for (int i = 0; i < runs.length(); i++) name.append(runs.optJSONObject(i).optString("text"));
        long total = 0;
        for (String part : len.optString("simpleText").split(":")) {
            try { total = total * 60 + Long.parseLong(part); } catch (NumberFormatException e) { return false; }
        }
        return norm(name).equals(title) && Math.abs(total - secs) <= 3;
    }

    static synchronized void save(Context c, String id, String title, long startMs) throws IOException {
        byte[] img;
        try { img = fetch("https://i.ytimg.com/vi/" + id + "/maxresdefault.jpg"); }
        catch (IOException e) { img = fetch("https://i.ytimg.com/vi/" + id + "/hqdefault.jpg"); }
        try (FileOutputStream f = new FileOutputStream(new File(c.getFilesDir(), "thumb.jpg"))) { f.write(img); }
        SharedPreferences s = Store.get(c);
        SharedPreferences.Editor e = s.edit();
        if (!id.equals(s.getString("id", null))) e.putLong("pos", startMs).putLong("dur", 0);
        e.putString("id", id).putString("title", title).apply();
        VodWidget.refresh(c);
    }
}
