package com.ali.vodwidget;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;

public class OpenActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences s = Store.get(this);
        String id = s.getString("id", null);
        if (id == null) {
            startActivity(new Intent(this, MainActivity.class));
        } else {
            Uri u = Uri.parse("https://youtu.be/" + id + "?t=" + s.getLong("pos", 0) / 1000);
            Intent i = new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(new Intent(i).setPackage(s.getString("pkg", "app.morphe.android.youtube")));
            } catch (ActivityNotFoundException e) {
                startActivity(Intent.createChooser(i, "Open with"));
            }
        }
        finish();
    }
}
