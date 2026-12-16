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

    private static String norm(CharSequence t) {
        return t == null ? "" : t.toString().replaceAll("\\s+", " ").trim().toLowerCase();
    }

    private void poll() {
        SharedPreferences s = Store.get(this);
        String title = norm(s.getString("title", null));
        if (title.isEmpty()) return;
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
            if (!norm(md.getText(MediaMetadata.METADATA_KEY_TITLE)).equals(title)) continue;
            long dur = md.getLong(MediaMetadata.METADATA_KEY_DURATION);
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
