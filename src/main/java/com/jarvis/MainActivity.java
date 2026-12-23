package com.jarvis;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.widget.Button;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private TextToSpeech tts;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        tts = new TextToSpeech(this, s -> {});
        Button button = new Button(this);
        button.setText("Talk to Jarvis");
        button.setOnClickListener(v -> listen());
        setContentView(button);
    }

    private void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        try {
            startActivityForResult(i, 1);
        } catch (Exception e) {
            say("Speech recognition is not available");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != 1 || result != RESULT_OK || data == null) return;
        ArrayList<String> words = data.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS);
        if (words == null || words.isEmpty()) return;
        String command = words.get(0).toLowerCase();

        if (command.startsWith("open ")) {
            openApp(command.substring(5).trim());
        } else if (command.contains("alarm")) {
            setAlarm(command.replace(".", ""));
        } else {
            say("I don't know that command yet");
        }
    }

    private void openApp(String name) {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo app : pm.queryIntentActivities(main, 0)) {
            String label = app.loadLabel(pm).toString().toLowerCase();
            if (label.equals(name)) {
                Intent launch = pm.getLaunchIntentForPackage(
                        app.activityInfo.packageName);
                if (launch != null) {
                    say("Opening " + name);
                    startActivity(launch);
                    return;
                }
            }
        }
        say("I could not find " + name);
    }

    private void setAlarm(String command) {
        Matcher m = Pattern.compile(
                "(\\d{1,2})(?:[: ]?(\\d{2}))?\\s*(am|pm)?").matcher(command);
        if (!m.find()) {
            say("Please say a time");
            return;
        }
        int hour = Integer.parseInt(m.group(1));
        int minute = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        if ("pm".equals(m.group(3)) && hour < 12) hour += 12;
        if ("am".equals(m.group(3)) && hour == 12) hour = 0;
        if (hour > 23 || minute > 59) {
            say("That time is not valid");
            return;
        }
        Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        try {
            startActivity(i);
            say("Alarm set");
        } catch (Exception e) {
            say("I could not set the alarm");
        }
    }

    private void say(String text) {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis");
    }

    @Override
    protected void onDestroy() {
        tts.shutdown();
        super.onDestroy();
    }
}
