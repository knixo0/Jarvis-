package com.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        Button start = new Button(this);
        start.setText("Start Jarvis");
        start.setOnClickListener(v -> start());
        Button stop = new Button(this);
        stop.setText("Stop Jarvis");
        stop.setOnClickListener(v ->
                stopService(new Intent(this, JarvisService.class)));
        layout.addView(start);
        layout.addView(stop);
        setContentView(layout);
        requestPermissions(new String[]{
                Manifest.permission.RECORD_AUDIO,
                "android.permission.POST_NOTIFICATIONS"}, 1);
    }

    private void start() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Allow the microphone first",
                    Toast.LENGTH_LONG).show();
        } else if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } else {
            startForegroundService(new Intent(this, JarvisService.class));
        }
    }
}
