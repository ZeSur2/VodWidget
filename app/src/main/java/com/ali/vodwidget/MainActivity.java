package com.ali.vodwidget;
import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.regex.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 160, 48, 48);
        status = new TextView(this);
        status.setTextSize(18);
        status.setText(Store.get(this).getString("title", "No video yet"));
        EditText link = new EditText(this);
        link.setHint("Paste a YouTube link");
        Button set = new Button(this);
        set.setText("Set video");
        set.setOnClickListener(v -> load(link.getText().toString()));
        Button access = new Button(this);
        access.setText("Allow notification access");
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        l.addView(status); l.addView(link); l.addView(set); l.addView(access);
        setContentView(l);
        if (b == null && Intent.ACTION_SEND.equals(getIntent().getAction()))
            load(getIntent().getStringExtra(Intent.EXTRA_TEXT));
    }

    private void load(String text) {
        Matcher m = Pattern.compile("(?:youtu\\.be/|[?&]v=|/live/|/shorts/)([A-Za-z0-9_-]{11})")
                .matcher(text == null ? "" : text);
        if (!m.find()) { status.setText("That's not a YouTube video link"); return; }
        String id = m.group(1);
        Matcher tm = Pattern.compile("[?&]t=(\\d+)").matcher(text);
        long start = tm.find() ? Long.parseLong(tm.group(1)) * 1000 : 0;
        status.setText("Loading...");
        Context app = getApplicationContext();
        new Thread(() -> {
            try {
                String json = new String(fetch("https://www.youtube.com/oembed?format=json&url=https://youtu.be/" + id), "UTF-8");
                String title = new JSONObject(json).getString("title");
                byte[] img;
                try { img = fetch("https://i.ytimg.com/vi/" + id + "/maxresdefault.jpg"); }
                catch (IOException e) { img = fetch("https://i.ytimg.com/vi/" + id + "/hqdefault.jpg"); }
                try (FileOutputStream f = new FileOutputStream(new File(app.getFilesDir(), "thumb.jpg"))) { f.write(img); }
                SharedPreferences s = Store.get(app);
                SharedPreferences.Editor e = s.edit();
                if (!id.equals(s.getString("id", null))) e.putLong("pos", start).putLong("dur", 0);
                e.putString("id", id).putString("title", title).apply();
                VodWidget.refresh(app);
                runOnUiThread(() -> status.setText("Set: " + title));
            } catch (Exception e) {
                runOnUiThread(() -> status.setText("Couldn't load it: " + e.getMessage()));
            }
        }).start();
    }

    private static byte[] fetch(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        } finally { c.disconnect(); }
    }
}
