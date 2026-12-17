package com.ali.vodwidget;
import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.service.notification.NotificationListenerService;
import java.util.List;

/** Reads the playback position from the YouTube / Morphe media session. */
public class Tracker extends NotificationListenerService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaSessionManager manager;
    private long drawnPos = -1;
    private String candidate = "";
    private volatile String failed = "";
    private volatile long candidateSince;
    private volatile boolean searching;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            poll();
            handler.postDelayed(this, 5000);
        }
    };

    @Override public void onListenerConnected() {
        manager = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
        handler.removeCallbacks(tick);
        handler.post(tick);
    }
    @Override public void onListenerDisconnected() { handler.removeCallbacks(tick); }
    @Override public void onDestroy() { handler.removeCallbacks(tick); super.onDestroy(); }

    private static String norm(CharSequence t) { return Videos.norm(t); }

    private void detect(String name, String channel, long dur, String pkg) {
        String key = norm(name) + dur;
        long now = SystemClock.elapsedRealtime();
        if (!key.equals(candidate)) { candidate = key; candidateSince = now; return; }
        if (searching || key.equals(failed) || now - candidateSince < 30000) return;
        searching = true;
        Context app = getApplicationContext();
        new Thread(() -> {
            try {
                String id = Videos.search(name, channel, dur);
                if (id == null) failed = key;
                else {
                    Store.get(app).edit().putString("pkg", pkg).apply();
                    Videos.save(app, id, name, 0);
                }
            } catch (Exception e) {
                candidateSince = SystemClock.elapsedRealtime(); // offline etc: retry in 30s
            } finally { searching = false; }
        }).start();
    }

    private void poll() {
        SharedPreferences s = Store.get(this);
        String title = norm(s.getString("title", null));
        List<MediaController> list;
        try {
            list = manager.getActiveSessions(new ComponentName(this, Tracker.class));
        } catch (SecurityException e) { return; }

        for (MediaController mc : list) {
            String pkg = mc.getPackageName();
            if (!pkg.contains("youtube") || pkg.contains("music")) continue;
            MediaMetadata md = mc.getMetadata();
            PlaybackState st = mc.getPlaybackState();
            if (md == null || st == null) continue;
            CharSequence name = md.getText(MediaMetadata.METADATA_KEY_TITLE);
            long dur = md.getLong(MediaMetadata.METADATA_KEY_DURATION);
            if (!norm(name).equals(title)) {
                // a different video: switch to it if it's long and still playing after 30s
                if (st.getState() == PlaybackState.STATE_PLAYING && dur >= 600000 && name != null) {
                    CharSequence by = md.getText(MediaMetadata.METADATA_KEY_ARTIST);
                    detect(name.toString(), by == null ? "" : by.toString(), dur, pkg);
                }
                continue;
            }
            long pos = st.getPosition();
            if (st.getState() == PlaybackState.STATE_PLAYING) {
                pos += (long) ((SystemClock.elapsedRealtime() - st.getLastPositionUpdateTime())
                        * st.getPlaybackSpeed());
            } else if (st.getState() != PlaybackState.STATE_PAUSED) continue;
            // skip ads and loading states
            if (dur < 60000 || pos <= 0) continue;
            pos = Math.min(pos, dur);
            s.edit().putLong("pos", pos).putLong("dur", dur).putString("pkg", pkg).apply();
            if (Math.abs(pos - drawnPos) >= 15000 || st.getState() == PlaybackState.STATE_PAUSED && pos != drawnPos) {
                drawnPos = pos;
                VodWidget.refresh(this);
            }
            return;
        }
    }
}
