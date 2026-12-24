package com.jarvis;

import android.app.*;
import android.content.Intent;
import android.content.pm.*;
import android.os.*;
import android.provider.AlarmClock;
import android.speech.tts.TextToSpeech;
import java.util.*;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.*;

public class JarvisService extends Service implements RecognitionListener {
    private SpeechService speech;
    private TextToSpeech tts;
    private PowerManager.WakeLock lock;
    private long awakeUntil = 0;
    private boolean stopped = false;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "jarvis", "Jarvis", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "jarvis")
                .setContentTitle("Jarvis is listening")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .build();
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, n);
        }
        lock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jarvis:listen");
        lock.acquire();
        tts = new TextToSpeech(this, s -> {});
        StorageService.unpack(this, "model", "model",
                this::start, e -> say("Model failed to load"));
    }

    private void start(Model model) {
        if (stopped) return;
        try {
            speech = new SpeechService(
                    new Recognizer(model, 16000.0f, grammar()), 16000.0f);
            speech.startListening(this);
            say("Jarvis is ready");
        } catch (Exception e) {
            say("Microphone failed");
        }
    }

    private String grammar() {
        org.json.JSONArray words = new org.json.JSONArray();
        words.put("hey jarvis");
        words.put("jarvis");
        String basic = "hey open set an alarm for at a p m am pm morning evening night "
                + "zero one two three four five six seven eight nine ten eleven twelve "
                + "thirteen fourteen fifteen sixteen seventeen eighteen nineteen "
                + "twenty thirty forty fifty "
                + "volume up down what is the time battery";
        for (String w : basic.split(" ")) words.put(w);
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo app : pm.queryIntentActivities(main, 0)) {
            String label = app.loadLabel(pm).toString().toLowerCase(Locale.ROOT)
                    .replaceAll("[^a-z ]", " ").trim();
            if (!label.isEmpty()) words.put(label);
        }
        words.put("[unk]");
        return words.toString();
    }

    @Override
    public void onResult(String json) {
        String text;
        try {
            text = new JSONObject(json).optString("text").replace("[unk]", " ")
                    .replaceAll(" +", " ").trim();
        } catch (Exception e) {
            return;
        }
        if (!text.isEmpty()) android.widget.Toast.makeText(this, "Heard: " + text,
                android.widget.Toast.LENGTH_LONG).show();
        int i = text.indexOf("jarvis");
        if (i >= 0) {
            String rest = text.substring(i + 6).trim();
            if (rest.isEmpty()) {
                awakeUntil = SystemClock.elapsedRealtime() + 8000;
                say("Yes?");
            } else {
                run(rest);
            }
        } else if (!text.isEmpty() && SystemClock.elapsedRealtime() < awakeUntil) {
            run(text);
        }
    }

    private void run(String command) {
        awakeUntil = 0;
        if (command.startsWith("open ")) {
            openApp(command.substring(5));
        } else if (command.contains("alarm")) {
            setAlarm(command);
        } else if (command.contains("volume up")) {
            changeVolume(android.media.AudioManager.ADJUST_RAISE);
        } else if (command.contains("volume down")) {
            changeVolume(android.media.AudioManager.ADJUST_LOWER);
        } else if (command.endsWith("time")) {
            say("It is " + new java.text.SimpleDateFormat("h:mm a", Locale.US)
                    .format(new Date()));
        } else if (command.contains("battery")) {
            int level = getSystemService(BatteryManager.class)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            say("Battery is at " + level + " percent");
        } else {
            say("I don't know that command yet");
        }
    }

    private void changeVolume(int direction) {
        getSystemService(android.media.AudioManager.class).adjustStreamVolume(
                android.media.AudioManager.STREAM_MUSIC, direction,
                android.media.AudioManager.FLAG_SHOW_UI);
    }

    private void openApp(String name) {
        String wanted = name.replace(" ", "");
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo app : pm.queryIntentActivities(main, 0)) {
            String label = app.loadLabel(pm).toString()
                    .toLowerCase().replace(" ", "");
            if (label.equals(wanted)) {
                Intent launch = pm.getLaunchIntentForPackage(
                        app.activityInfo.packageName);
                if (launch != null) {
                    say("Opening " + name);
                    startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
            }
        }
        say("I could not find " + name);
    }

    private void setAlarm(String command) {
        List<String> ones = Arrays.asList("zero", "one", "two", "three", "four",
                "five", "six", "seven", "eight", "nine", "ten", "eleven",
                "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
                "seventeen", "eighteen");
        List<String> tens = Arrays.asList("twenty", "thirty", "forty", "fifty");
        List<Integer> numbers = new ArrayList<>();
        String[] words = command.split(" ");
        for (int i = 0; i < words.length; i++) {
            int t = tens.indexOf(words[i]);
            if (t >= 0) {
                int value = 20 + t * 10;
                if (i + 1 < words.length) {
                    int u = ones.indexOf(words[i + 1]);
                    if (u > 0 && u < 10) {
                        value += u;
                        i++;
                    }
                }
                numbers.add(value);
            } else if (ones.contains(words[i])) {
                numbers.add(ones.indexOf(words[i]));
            }
        }
        if (numbers.isEmpty()) {
            say("Please say a time");
            return;
        }
        int hour = numbers.get(0);
        int minute = numbers.size() > 1 ? numbers.get(1) : 0;
        String all = " " + command + " ";
        boolean pm = all.contains(" p m ") || all.contains(" pm ")
                || all.contains("evening") || all.contains("night");
        boolean am = all.contains(" a m ") || all.contains(" am ")
                || all.contains("morning");
        if (pm && hour < 12) hour += 12;
        if (am && hour == 12) hour = 0;
        if (hour > 23 || minute > 59) {
            say("That time is not valid");
            return;
        }
        Intent alarm = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(alarm);
            say("Alarm set for " + hour + " " + minute);
        } catch (Exception e) {
            say("I could not set the alarm");
        }
    }

    private void say(String text) {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis");
    }

    @Override public void onPartialResult(String s) {}
    @Override public void onFinalResult(String s) {}
    @Override public void onError(Exception e) { say("Listening stopped"); }
    @Override public void onTimeout() {}

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public void onDestroy() {
        stopped = true;
        if (speech != null) {
            speech.stop();
            speech.shutdown();
        }
        tts.shutdown();
        lock.release();
        super.onDestroy();
    }
}
