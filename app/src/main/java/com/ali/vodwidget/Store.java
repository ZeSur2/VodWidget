package com.ali.vodwidget;
import android.content.*;

final class Store {
    static SharedPreferences get(Context c) { return c.getSharedPreferences("vod", Context.MODE_PRIVATE); }
    static String clock(long ms) {
        long s = Math.max(0, ms / 1000);
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                         : String.format("%d:%02d", s / 60, s % 60);
    }
}
