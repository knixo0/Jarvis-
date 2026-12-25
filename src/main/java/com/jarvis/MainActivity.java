package com.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
    private static final int NAVY = Color.parseColor("#050B18");
    private static final int CARD = Color.parseColor("#0C1B33");
    private static final int CYAN = Color.parseColor("#29B6FF");

    private TextView status;
    private TextView live;

    @Override
    protected void onCreate(Bundle b) {
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(b);
        getWindow().setStatusBarColor(NAVY);
        getWindow().setNavigationBarColor(NAVY);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(24), dp(40), dp(24), dp(24));

        HudView hud = new HudView(this);
        hud.setOnClickListener(v -> {
            if (!JarvisService.wake()) {
                Toast.makeText(this, "Start Jarvis first", Toast.LENGTH_SHORT).show();
            }
        });
        page.addView(hud, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(300)));

        TextView title = text("JARVIS", 36, CYAN);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.3f);
        title.setPadding(0, dp(16), 0, 0);
        page.addView(title);

        status = text("Tap Start, then say \"Hey Jarvis\"", 16, Color.LTGRAY);
        status.setPadding(0, dp(8), 0, dp(24));
        page.addView(status);

        TextView talk = text("", 16, Color.WHITE);
        talk.setPadding(0, 0, 0, dp(16));
        page.addView(talk, wide());
        live = talk;

        Button start = button("START JARVIS", CYAN, NAVY);
        start.setOnClickListener(v -> start());
        page.addView(start, wide());

        Button stop = button("STOP JARVIS", CARD, Color.WHITE);
        stop.setOnClickListener(v -> {
            stopService(new Intent(this, JarvisService.class));
            status.setText("Jarvis is off");
            status.removeCallbacks(showState);
            live.setText("");
        });
        page.addView(stop, wide());

        EditText key = new EditText(this);
        key.setHint("Paste your Gemini API key");
        key.setTextColor(Color.WHITE);
        key.setHintTextColor(Color.LTGRAY);
        key.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        page.addView(key, wide());

        Button save = button("SAVE KEY", CARD, Color.WHITE);
        save.setOnClickListener(v -> {
            String value = key.getText().toString().trim();
            if (value.isEmpty()) return;
            getSharedPreferences("jarvis", MODE_PRIVATE).edit()
                    .putString("key", value).apply();
            key.setText("");
            Toast.makeText(this, "Key saved", Toast.LENGTH_SHORT).show();
        });
        page.addView(save, wide());

        TextView help = text("TRY SAYING\n\n"
                + "Open YouTube\n"
                + "What is the time\n"
                + "Battery\n"
                + "Volume up\n"
                + "Set timer for five minutes\n"
                + "Play music\n"
                + "Question\n"
                + "Play a song\n"
                + "Send a message\n"
                + "Remind me\n"
                + "Take a note\n"
                + "Read my notes\n"
                + "Calculate\n"
                + "What is the weather\n"
                + "Let us chat\n"
                + "Search YouTube\n"
                + "Torch on / Torch off\n"
                + "Make a call\n"
                + "Search Google\n"
                + "Directions\n"
                + "Open camera\n"
                + "Storage\n"
                + "Repeat that\n"
                + "Speak Hindi / Speak English\n"
                + "Stop listening\n\n"
                + "Or tap the rings to talk", 16, Color.WHITE);
        help.setBackground(rounded(CARD));
        help.setPadding(dp(20), dp(20), dp(20), dp(20));
        page.addView(help, wide());

        page.addView(text("All the credit goes to Raushan", 16, CYAN), wide());

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(NAVY);
        scroll.setFillViewport(true);
        scroll.addView(page);
        setContentView(scroll);

        requestPermissions(new String[]{
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_CONTACTS,
                "android.permission.POST_NOTIFICATIONS"}, 1);
    }

    // Keeps the line under the title in step with the rings.
    private final Runnable showState = new Runnable() {
        @Override
        public void run() {
            String[] names = {"Jarvis is off", "Starting...", "Say \"Hey Jarvis\"",
                    "Listening...", "Thinking...", "Speaking..."};
            status.setText(names[JarvisService.mode()]);
            String heard = JarvisService.heardText;
            String said = JarvisService.saidText;
            live.setText((heard.isEmpty() ? "" : "YOU: " + heard + "\n")
                    + (said.isEmpty() ? "" : "JARVIS: " + said));
            status.postDelayed(this, 250);
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (JarvisService.mode() != JarvisService.OFF) status.post(showState);
    }

    @Override
    protected void onPause() {
        status.removeCallbacks(showState);
        super.onPause();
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
            status.setText("Starting... wait for \"Jarvis is ready\"");
            status.removeCallbacks(showState);
            status.postDelayed(showState, 1000);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(28));
        shape.setStroke(dp(1), CYAN);
        return shape;
    }

    private Button button(String label, int back, int front) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(18);
        button.setTextColor(front);
        button.setBackground(rounded(back));
        button.setPadding(0, dp(16), 0, dp(16));
        return button;
    }

    private LinearLayout.LayoutParams wide() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(16));
        return params;
    }
}
