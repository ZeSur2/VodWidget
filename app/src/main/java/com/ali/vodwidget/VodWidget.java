package com.ali.vodwidget;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.widget.RemoteViews;
import java.io.File;

public class VodWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }

    static void refresh(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setImageViewBitmap(R.id.card, draw(c));
        v.setOnClickPendingIntent(R.id.card, PendingIntent.getActivity(c, 0,
                new Intent(c, OpenActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c, VodWidget.class), v);
    }

    static Bitmap draw(Context c) {
        SharedPreferences s = Store.get(c);
        long pos = s.getLong("pos", 0), dur = s.getLong("dur", 0);
        int w = 960, h = 540;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Path clip = new Path();
        clip.addRoundRect(0, 0, w, h, 40, 40, Path.Direction.CW);
        cv.clipPath(clip);
        cv.drawColor(0xFF181818);

        Bitmap t = BitmapFactory.decodeFile(new File(c.getFilesDir(), "thumb.jpg").getPath());
        if (t != null) {
            float scale = Math.max(w / (float) t.getWidth(), h / (float) t.getHeight());
            float dw = t.getWidth() * scale, dh = t.getHeight() * scale;
            cv.drawBitmap(t, null, new RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), p);
        }
        p.setShader(new LinearGradient(0, h * 0.5f, 0, h, 0x00000000, 0xE6000000, Shader.TileMode.CLAMP));
        cv.drawRect(0, h * 0.5f, w, h, p);
        p.setShader(null);

        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(48);
        String label = s.getString("id", null) == null ? "Share a video to VOD Widget" : "▶  Continue";
        cv.drawText(label, 36, h - 48, p);

        if (dur > 0) {
            String left = Store.clock(dur - pos) + " left";
            p.setTextSize(36);
            float tw = p.measureText(left);
            p.setColor(0xCC000000);
            cv.drawRoundRect(w - tw - 68, h - 98, w - 28, h - 38, 14, 14, p);
            p.setColor(Color.WHITE);
            cv.drawText(left, w - tw - 48, h - 55, p);

            float x = w * Math.min(1f, pos / (float) dur);
            p.setColor(0x66FFFFFF);
            cv.drawRect(0, h - 14, w, h, p);
            p.setColor(0xFFFF0033);
            cv.drawRect(0, h - 14, x, h, p);
        }
        return out;
    }
}
