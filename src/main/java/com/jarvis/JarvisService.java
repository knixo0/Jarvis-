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
    static final int OFF = 0, STARTING = 1, READY = 2, LISTENING = 3,
            THINKING = 4, SPEAKING = 5;
    static long heardAt = -1000;
    static String heardText = "", saidText = "";

    // Same as saying "Hey Jarvis", for tapping the rings.
    static boolean wake() {
        JarvisService s = live;
        if (s == null || s.speech == null) return false;
        s.awakeUntil = SystemClock.elapsedRealtime() + 8000;
        s.happy("Yes?");
        return true;
    }
    private static JarvisService live;
    private boolean thinking = false;

    // What the animated rings in the app should show right now.
    static int mode() {
        JarvisService s = live;
        if (s == null) return OFF;
        if (s.tts != null && s.tts.isSpeaking()) return SPEAKING;
        if (s.thinking) return THINKING;
        if (s.asker != null || SystemClock.elapsedRealtime() < s.awakeUntil) return LISTENING;
        return s.model == null ? STARTING : READY;
    }

    private SpeechService speech;
    private TextToSpeech tts;
    private PowerManager.WakeLock lock;
    private long awakeUntil = 0;
    private String history = "";
    private boolean stopped = false;
    private Model model;
    private android.speech.SpeechRecognizer asker;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public void onCreate() {
        super.onCreate();
        live = this;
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
        this.model = model;
        try {
            speech = new SpeechService(
                    new Recognizer(model, 16000.0f, words()), 16000.0f);
            speech.startListening(this);
            happy(pick("Jarvis is ready!", "Hey! I am ready to help.",
                    "Online and ready. Let us do this!"));
        } catch (Exception e) {
            say("Microphone failed");
        }
    }

    private String savedWords;

    // Builds the word list once, so listening restarts quickly.
    private String words() {
        if (savedWords == null) savedWords = grammar();
        return savedWords;
    }

    // The only words Jarvis listens for, so it guesses less wildly.
    private String grammar() {
        org.json.JSONArray words = new org.json.JSONArray();
        words.put("hey jarvis");
        words.put("jarvis");
        String basic = "hey open set an alarm for at a p m am pm morning evening night "
                + "zero one two three four five six seven eight nine ten eleven twelve "
                + "thirteen fourteen fifteen sixteen seventeen eighteen nineteen "
                + "twenty thirty forty fifty "
                + "volume up down what is the time battery torch flashlight on off call";
        for (String w : basic.split(" ")) words.put(w);
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo app : pm.queryIntentActivities(main, 0)) {
            String label = app.loadLabel(pm).toString().toLowerCase(Locale.ROOT)
                    .replaceAll("[^a-z ]", " ").trim();
            if (!label.isEmpty()) words.put(label);
        }
        String[] phrases = {
                "insta gram", "instant gram", "in star gram", "snap chat",
                "you tube", "whats app", "what's app",
                "what is the date", "what day is it", "set timer for",
                "minute", "minutes", "second", "seconds",
                "play music", "pause music", "next song", "previous song",
                "mute", "unmute", "full volume", "go home",
                "wi fi settings", "bluetooth settings",
                "hello", "how are you", "thank you", "stop listening",
                "tell me a joke", "flip a coin", "roll a dice",
                "good morning", "good night", "motivate me",
                "i am happy", "i am sad", "i am tired", "i am bored",
                "you are awesome", "you are stupid", "well done", "i did it",
                "question", "i have a question",
                "play a song", "search you tube", "search youtube",
                "send a message", "send message",
                "remind me", "set a reminder", "take a note", "read my notes",
                "delete my notes", "calculate", "weather", "what is the weather",
                "change city", "let us chat", "start chat",
                "torch on", "torch off", "flashlight on", "flashlight off",
                "make a call", "call someone", "search google", "search goo gle",
                "directions", "open camera", "take a photo",
                "storage", "repeat that", "speak hindi", "speak english"};
        for (String phrase : phrases) words.put(phrase);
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
        if (text.contains("jarvis") || (!text.isEmpty()
                && SystemClock.elapsedRealtime() < awakeUntil)) heardText = text;
        int i = text.indexOf("jarvis");
        if (i >= 0) {
            String rest = text.substring(i + 6).trim();
            if (rest.isEmpty()) {
                awakeUntil = SystemClock.elapsedRealtime() + 8000;
                happy(pick("Yes?", "I am listening!", "Tell me!", "Yes, what can I do?"));
            } else {
                run(rest);
            }
        } else if (!text.isEmpty() && SystemClock.elapsedRealtime() < awakeUntil) {
            run(text);
        }
    }

    private void run(String command) {
        awakeUntil = 0;
        if (extraCommand(command)) return;
        if (command.equals("speak hindi")) {
            prefs().edit().putBoolean("hindi", true).apply();
            happy("ठीक है, अब मैं हिंदी में जवाब दूँगा");
            return;
        }
        if (command.equals("speak english")) {
            prefs().edit().putBoolean("hindi", false).apply();
            happy("Okay, I will reply in English");
            return;
        }
        if (command.equals("search google") || command.equals("search goo gle")) {
            listenFor("What should I search?", wanted -> launch(
                    new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(
                            "https://www.google.com/search?q="
                            + android.net.Uri.encode(wanted))),
                    "Searching for " + wanted));
            return;
        }
        if (command.equals("directions")) {
            listenFor("Where do you want to go?", place -> launch(
                    new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(
                            "https://www.google.com/maps/dir/?api=1&destination="
                            + android.net.Uri.encode(place))),
                    "Showing the way to " + place));
            return;
        }
        if (command.equals("open camera") || command.equals("take a photo")) {
            happy("Opening the camera");
            show(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
            return;
        }
        if (command.equals("storage")) {
            StatFs disk = new StatFs(Environment.getDataDirectory().getPath());
            say(disk.getAvailableBytes() / 1000000000L + " gigabytes free out of "
                    + disk.getTotalBytes() / 1000000000L);
            return;
        }
        if (command.equals("repeat that")) {
            say(saidText.isEmpty() ? "I have not said anything yet" : saidText);
            return;
        }
        if (command.equals("torch on") || command.equals("flashlight on")) {
            torch(true);
            return;
        }
        if (command.equals("torch off") || command.equals("flashlight off")) {
            torch(false);
            return;
        }
        if (command.equals("call") || command.equals("make a call")
                || command.equals("call someone")) {
            listenFor("Who should I call?", this::call);
            return;
        }
        if (command.equals("question") || command.equals("i have a question")) {
            askQuestion();
        } else if (command.equals("send a message") || command.equals("send message")) {
            listenFor("Who is it for?", this::findContact);
        } else if (command.equals("play a song")) {
            listenFor("Which song or singer?", this::playOnSpotify);
        } else if (command.equals("search you tube") || command.equals("search youtube")) {
            listenFor("What should I search on YouTube?", this::searchYouTube);
        } else if (command.startsWith("open ")) {
            openApp(command.substring(5)
                    .replace("insta gram", "instagram")
                    .replace("instant gram", "instagram")
                    .replace("in star gram", "instagram"));
        } else if (command.contains("timer")) {
            setTimer(command);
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
        } else if (command.contains("date") || command.contains("what day")) {
            say(new java.text.SimpleDateFormat("EEEE, d MMMM", Locale.US)
                    .format(new Date()));
        } else if (command.equals("play music")) {
            mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY);
        } else if (command.equals("pause music")) {
            mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PAUSE);
        } else if (command.equals("next song")) {
            mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT);
        } else if (command.equals("previous song")) {
            mediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        } else if (command.equals("unmute")) {
            changeVolume(android.media.AudioManager.ADJUST_UNMUTE);
        } else if (command.equals("mute")) {
            changeVolume(android.media.AudioManager.ADJUST_MUTE);
        } else if (command.equals("full volume")) {
            android.media.AudioManager audio =
                    getSystemService(android.media.AudioManager.class);
            audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC,
                    audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC),
                    android.media.AudioManager.FLAG_SHOW_UI);
        } else if (command.equals("go home")) {
            show(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        } else if (command.equals("wi fi settings")) {
            show(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS));
        } else if (command.equals("bluetooth settings")) {
            show(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
        } else if (command.equals("tell me a joke")) {
            happy(pick("Why did the phone wear glasses? It lost its contacts.",
                    "Why was the computer cold? It left its Windows open.",
                    "I would tell you a U D P joke, but you might not get it."));
        } else if (command.equals("flip a coin")) {
            say(pick("Heads", "Tails"));
        } else if (command.equals("roll a dice")) {
            say("You got " + (new Random().nextInt(6) + 1));
        } else if (command.equals("good morning")) {
            int level = getSystemService(BatteryManager.class)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            say("Good morning. It is " + new java.text.SimpleDateFormat(
                    "h:mm a, EEEE, d MMMM", Locale.US).format(new Date())
                    + ". Battery is at " + level + " percent.");
        } else if (command.equals("good night")) {
            calm("Good night. Sleep well, and sweet dreams.");
        } else if (command.equals("motivate me")) {
            happy(pick("Every expert was once a beginner. Keep going.",
                    "You built your own assistant. You can do hard things.",
                    "Small steps every day add up to big results."));
        } else if (command.equals("i am happy")) {
            excited(pick("Yay! That makes my day!", "Wonderful! Tell someone the good news too!"));
        } else if (command.equals("i did it")) {
            excited(pick("Woohoo! I knew you could!", "Amazing! You should be proud!"));
        } else if (command.equals("i am sad")) {
            calm("Oh, I am sorry you feel that way. "
                    + "It may help to talk to someone you trust.");
        } else if (command.equals("i am tired")) {
            calm("You have been working hard. Take a little rest.");
        } else if (command.equals("i am bored")) {
            happy(pick("Let us fix that! Ask me for a joke.",
                    "How about a short walk, or some music?"));
        } else if (command.equals("you are awesome") || command.equals("well done")) {
            excited(pick("Aww, thank you! You made me blush, if I could.",
                    "Yay! I love hearing that!"));
        } else if (command.equals("you are stupid")) {
            sad(pick("Ouch. That hurts my circuits. I am still learning.",
                    "Oh. I will try to do better."));
        } else if (command.equals("hello")) {
            happy(pick("Hello! How can I help?", "Hi there! Nice to hear you."));
        } else if (command.equals("how are you")) {
            happy(pick("I am feeling great, thanks for asking!",
                    "Doing well! Hope you are too."));
        } else if (command.equals("thank you")) {
            happy(pick("You are welcome!", "Happy to help!", "Any time!"));
        } else if (command.equals("stop listening")) {
            calm("Okay, goodbye. See you soon!");
            handler.postDelayed(this::stopSelf, 1500);
        } else {
            sad(pick("Sorry, I don't know that one yet.",
                    "Oh, I have not learned that yet."));
        }
    }

    private String apiKey() {
        return getSharedPreferences("jarvis", MODE_PRIVATE).getString("key", "");
    }

    private void askQuestion() {
        if (apiKey().isEmpty()) {
            sad("Please save your A P I key in the app first");
            return;
        }
        listenFor("What is your question?", this::answer);
    }

    // Asks something, then hands whatever was said to the given action.
    private void listenFor(String prompt, java.util.function.Consumer<String> action) {
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            sad("This tablet has no speech recognition service");
            return;
        }
        // Free the microphone so the tablet's own recognizer can use it.
        handler.post(() -> {
            if (stopped || speech == null) return;
            speech.stop();
            speech.shutdown();
            speech = null;
            ask(prompt, action);
        });
    }

    private void ask(String prompt, java.util.function.Consumer<String> action) {
        happy(prompt);
        afterSpeaking(() -> listenForSpeech(action));
    }

    private void listenForSpeech(java.util.function.Consumer<String> action) {
        asker = android.speech.SpeechRecognizer.createSpeechRecognizer(this);
        asker.setRecognitionListener(new android.speech.RecognitionListener() {
            @Override
            public void onResults(Bundle results) {
                ArrayList<String> heard = results.getStringArrayList(
                        android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
                closeAsker();
                if (heard == null || heard.isEmpty()) {
                    reply("Sorry, I did not catch that");
                } else {
                    heardText = heard.get(0);
                    action.accept(heard.get(0));
                }
            }

            @Override
            public void onError(int error) {
                closeAsker();
                reply("Sorry, I could not hear you. Error " + error);
            }

            @Override public void onReadyForSpeech(Bundle b) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {
                if (v > 4) heardAt = SystemClock.elapsedRealtime();
            }
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onPartialResults(Bundle b) {}
            @Override public void onEvent(int type, Bundle b) {}
        });
        asker.startListening(new Intent(
                android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "en-IN"));
    }

    private void closeAsker() {
        if (asker != null) {
            asker.destroy();
            asker = null;
        }
    }

    private void findContact(String name) {
        String found = null;
        String number = null;
        boolean unclear = false;
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED) {
            android.net.Uri search = android.net.Uri.withAppendedPath(
                    android.provider.ContactsContract.CommonDataKinds.Phone
                            .CONTENT_FILTER_URI, android.net.Uri.encode(name));
            String[] columns = {
                    android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
                    android.provider.ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER};
            try (android.database.Cursor c = getContentResolver()
                    .query(search, columns, null, null, null)) {
                while (c != null && c.moveToNext()) {
                    String person = c.getString(0);
                    String phone = c.getString(2) != null ? c.getString(2) : c.getString(1);
                    if (person == null || phone == null) continue;
                    if (person.equalsIgnoreCase(name)) {
                        found = person;
                        number = phone;
                        unclear = false;
                        break;
                    }
                    if (found == null) {
                        found = person;
                        number = phone;
                    } else if (!found.equals(person)) {
                        unclear = true;
                    }
                }
            }
        }
        // If unsure who is meant, let the person choose inside WhatsApp.
        String target = unclear ? null : number;
        String person = target == null ? null : found;
        String prompt = person == null
                ? "I am not sure who that is. Say your message, then pick the person."
                : "What should I tell " + person + "?";
        ask(prompt, message -> sendWhatsApp(target, person, message));
    }

    // WhatsApp opens with the text ready, so nothing is sent without your tap.
    private void sendWhatsApp(String number, String person, String message) {
        Intent send;
        if (number == null) {
            send = new Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, message);
        } else {
            String digits = number.replaceAll("[^0-9]", "").replaceFirst("^0+", "");
            if (digits.length() == 10) digits = "91" + digits;
            send = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(
                    "https://api.whatsapp.com/send?phone=" + digits
                    + "&text=" + android.net.Uri.encode(message)));
        }
        send.setPackage("com.whatsapp");
        launch(send, person == null ? "Choose who to send it to"
                : "Check the message for " + person + " and tap send");
    }

    private void playOnSpotify(String wanted) {
        Intent play = new Intent(
                android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                .setPackage("com.spotify.music")
                .putExtra(android.app.SearchManager.QUERY, wanted);
        launch(play, "Playing " + wanted + " on Spotify");
    }

    private void searchYouTube(String wanted) {
        Intent search = new Intent(Intent.ACTION_SEARCH)
                .setPackage("com.google.android.youtube")
                .putExtra(android.app.SearchManager.QUERY, wanted);
        launch(search, "Searching YouTube for " + wanted);
    }

    // Speaks first, so the app's sound does not talk over Jarvis.
    private void launch(Intent intent, String message) {
        happy(message);
        afterSpeaking(() -> {
            show(intent);
            resume();
        });
    }

    private void answer(String question) {
        android.widget.Toast.makeText(this, "Question: " + question,
                android.widget.Toast.LENGTH_LONG).show();
        String key = apiKey();
        thinking = true;
        new Thread(() -> {
            String result = askGemini(key, question);
            handler.post(() -> {
                thinking = false;
                if (!stopped) reply(result);
            });
        }).start();
    }

    private String askGemini(String key, String question) {
        try {
            if (prefs().getBoolean("hindi", false)) {
                question += " Reply in Hindi, written in Devanagari script.";
            }
            JSONObject part = new JSONObject().put("text",
                    "Answer in at most three short spoken sentences, "
                    + "without symbols or lists. Question: " + question);
            JSONObject body = new JSONObject().put("contents",
                    new org.json.JSONArray().put(new JSONObject().put("parts",
                            new org.json.JSONArray().put(part))));
            // The lighter model answers faster. If it is busy, try the other.
            String[] models = {"gemini-3.5-flash-lite", "gemini-3.8-flash"};
            java.net.HttpURLConnection web = null;
            int code = 0;
            for (String name : models) {
                web = (java.net.HttpURLConnection) new java.net.URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/"
                        + name + ":generateContent").openConnection();
                web.setConnectTimeout(15000);
                web.setReadTimeout(30000);
                web.setDoOutput(true);
                web.setRequestProperty("x-goog-api-key", key);
                web.setRequestProperty("Content-Type", "application/json");
                try (java.io.OutputStream out = web.getOutputStream()) {
                    out.write(body.toString().getBytes("UTF-8"));
                }
                code = web.getResponseCode();
                if (code != 500 && code != 503) break;
            }
            if (code == 429) return "I have reached the free limit. Try again later.";
            if (code == 503) return "The A I service is busy. Please try again.";
            if (code != 200) return "The A I service gave error " + code;
            String reply;
            try (java.io.InputStream in = web.getInputStream();
                    Scanner scanner = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
                reply = scanner.next();
            }
            org.json.JSONArray parts = new JSONObject(reply)
                    .getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts");
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                text.append(parts.getJSONObject(i).optString("text"));
            }
            return text.toString().replace("*", "");
        } catch (Exception e) {
            handler.post(() -> android.widget.Toast.makeText(this, "Error: " + e,
                    android.widget.Toast.LENGTH_LONG).show());
            return "I could not get an answer. Please check the internet.";
        }
    }

    // Speaks, then goes back to waiting for "Hey Jarvis".
    private void reply(String text) {
        say(text);
        afterSpeaking(this::resume);
    }

    // Waits until Jarvis stops talking, so it does not hear itself.
    private void afterSpeaking(Runnable next) {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (stopped) return;
                if (tts.isSpeaking()) handler.postDelayed(this, 100);
                else next.run();
            }
        }, 350);
    }

    private void resume() {
        try {
            speech = new SpeechService(
                    new Recognizer(model, 16000.0f, words()), 16000.0f);
            speech.startListening(this);
        } catch (Exception e) {
            say("Microphone failed");
        }
    }

    // Reminders, notes, calculator, weather and chat.
    private boolean extraCommand(String command) {
        if (command.equals("remind me") || command.equals("set a reminder")) {
            listenFor("What should I remind you about?", this::reminderTime);
        } else if (command.equals("take a note")) {
            listenFor("What should I write down?", this::addNote);
        } else if (command.equals("read my notes")) {
            String notes = prefs().getString("notes", "");
            say(notes.isEmpty() ? "You have no notes" : "Your notes are. " + notes);
        } else if (command.equals("delete my notes")) {
            listenFor("Say yes to delete all your notes", answer -> {
                if (answer.toLowerCase(Locale.ROOT).startsWith("yes")) {
                    prefs().edit().remove("notes").apply();
                    reply("Notes deleted");
                } else {
                    reply("Okay, I kept them");
                }
            });
        } else if (command.equals("calculate")) {
            listenFor("What should I calculate?", this::calculate);
        } else if (command.equals("weather") || command.equals("what is the weather")) {
            String city = prefs().getString("city", "");
            if (city.isEmpty()) listenFor("Which city are you in?", this::weather);
            else weather(city);
        } else if (command.equals("change city")) {
            listenFor("Which city are you in?", this::weather);
        } else if (command.equals("let us chat") || command.equals("start chat")) {
            if (apiKey().isEmpty()) {
                sad("Please save your A P I key in the app first");
            } else {
                history = "";
                listenFor("Sure, let us chat. Say bye to stop.", this::chat);
            }
        } else {
            return false;
        }
        return true;
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences("jarvis", MODE_PRIVATE);
    }

    // The clock app runs the timer, so it rings even if Jarvis is stopped.
    private void reminderTime(String what) {
        ask("In how many minutes?", time -> {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+")
                    .matcher(digits(time));
            int minutes = m.find() && m.group().length() < 5
                    ? Integer.parseInt(m.group()) : 0;
            if (time.toLowerCase(Locale.ROOT).contains("hour")) minutes *= 60;
            if (minutes < 1 || minutes > 1440) {
                reply("Sorry, I did not get the time. Please try again.");
                return;
            }
            show(new Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, what)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true));
            reply("Okay, I will remind you to " + what + " in " + minutes + " minutes");
        });
    }

    private void addNote(String note) {
        String notes = prefs().getString("notes", "");
        prefs().edit().putString("notes", notes + note + ". ").apply();
        reply("Noted");
    }

    // Speech recognition sometimes writes small numbers as words.
    private String digits(String text) {
        String result = text.toLowerCase(Locale.ROOT).replace(",", "");
        String[] names = {"one", "two", "three", "four", "five",
                "six", "seven", "eight", "nine", "ten"};
        for (int i = 0; i < names.length; i++) {
            result = result.replaceAll("\\b" + names[i] + "\\b", String.valueOf(i + 1));
        }
        return result;
    }

    private void calculate(String sum) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "(\\d+(?:\\.\\d+)?)\\s*"
                + "(plus|\\+|minus|-|multiplied by|times|into|x|\\*|\u00d7|divided by|by|/|\u00f7)"
                + "\\s*(\\d+(?:\\.\\d+)?)").matcher(digits(sum));
        if (!m.find()) {
            reply("Sorry, say it like twenty five times four");
            return;
        }
        double a = Double.parseDouble(m.group(1));
        double b = Double.parseDouble(m.group(3));
        String op = m.group(2);
        double result;
        if (op.equals("plus") || op.equals("+")) {
            result = a + b;
        } else if (op.equals("minus") || op.equals("-")) {
            result = a - b;
        } else if (op.equals("divided by") || op.equals("by")
                || op.equals("/") || op.equals("\u00f7")) {
            if (b == 0) {
                reply("I cannot divide by zero");
                return;
            }
            result = a / b;
        } else {
            result = a * b;
        }
        reply("The answer is " + new java.text.DecimalFormat("0.####",
                java.text.DecimalFormatSymbols.getInstance(Locale.US)).format(result));
    }

    // Weather data from open-meteo.com, which needs no key.
    private void weather(String city) {
        new Thread(() -> {
            String result;
            try {
                org.json.JSONArray places = new JSONObject(download(
                        "https://geocoding-api.open-meteo.com/v1/search?count=1&name="
                        + java.net.URLEncoder.encode(city, "UTF-8")))
                        .optJSONArray("results");
                if (places == null) {
                    result = "I could not find " + city + ". Say change city to try again.";
                } else {
                    JSONObject place = places.getJSONObject(0);
                    JSONObject data = new JSONObject(download(
                            "https://api.open-meteo.com/v1/forecast?latitude="
                            + place.getDouble("latitude") + "&longitude="
                            + place.getDouble("longitude")
                            + "&current=temperature_2m&daily=temperature_2m_max,"
                            + "temperature_2m_min,precipitation_probability_max"
                            + "&timezone=auto&forecast_days=1"));
                    JSONObject day = data.getJSONObject("daily");
                    result = "In " + place.getString("name") + " it is "
                            + Math.round(data.getJSONObject("current")
                                    .getDouble("temperature_2m"))
                            + " degrees. High " + Math.round(day
                                    .getJSONArray("temperature_2m_max").getDouble(0))
                            + ", low " + Math.round(day
                                    .getJSONArray("temperature_2m_min").getDouble(0))
                            + ", rain chance " + day
                                    .getJSONArray("precipitation_probability_max").optInt(0)
                            + " percent.";
                    prefs().edit().putString("city", city).apply();
                }
            } catch (Exception e) {
                result = "I could not get the weather. Please check the internet.";
            }
            String text = result;
            handler.post(() -> {
                if (stopped) return;
                // Restart listening only if it was stopped to ask for the city.
                if (speech == null && asker == null) reply(text);
                else say(text);
            });
        }).start();
    }

    private String download(String address) throws Exception {
        java.net.HttpURLConnection web = (java.net.HttpURLConnection)
                new java.net.URL(address).openConnection();
        web.setConnectTimeout(15000);
        web.setReadTimeout(15000);
        try (java.io.InputStream in = web.getInputStream();
                Scanner scanner = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
            return scanner.next();
        }
    }

    // Keeps listening after each answer until you say bye.
    private void chat(String said) {
        String lower = said.toLowerCase(Locale.ROOT).trim();
        if (lower.equals("bye") || lower.equals("goodbye")
                || lower.equals("stop") || lower.equals("bye jarvis")) {
            reply("Okay, bye for now");
            return;
        }
        String key = apiKey();
        String question = history.isEmpty() ? said
                : "Earlier conversation: " + history + " Now: " + said;
        thinking = true;
        new Thread(() -> {
            String result = askGemini(key, question);
            handler.post(() -> {
                thinking = false;
                if (stopped) return;
                history += " User: " + said + " Jarvis: " + result;
                if (history.length() > 2000) {
                    history = history.substring(history.length() - 2000);
                }
                say(result);
                afterSpeaking(() -> listenForSpeech(this::chat));
            });
        }).start();
    }

    private void torch(boolean on) {
        android.hardware.camera2.CameraManager cameras =
                getSystemService(android.hardware.camera2.CameraManager.class);
        try {
            for (String id : cameras.getCameraIdList()) {
                Boolean flash = cameras.getCameraCharacteristics(id).get(
                        android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(flash)) {
                    cameras.setTorchMode(id, on);
                    say(on ? "Torch on" : "Torch off");
                    return;
                }
            }
            sad("This device has no torch");
        } catch (Exception e) {
            sad("I could not use the torch");
        }
    }

    // Opens the dialer with the number filled in; you tap the call button.
    private void call(String name) {
        String number = null;
        String person = name;
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED) {
            android.net.Uri search = android.net.Uri.withAppendedPath(
                    android.provider.ContactsContract.CommonDataKinds.Phone
                            .CONTENT_FILTER_URI, android.net.Uri.encode(name));
            String[] columns = {
                    android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER};
            try (android.database.Cursor c = getContentResolver()
                    .query(search, columns, null, null, null)) {
                while (c != null && c.moveToNext()) {
                    boolean exact = name.equalsIgnoreCase(c.getString(0));
                    if (number == null || exact) {
                        person = c.getString(0);
                        number = c.getString(1);
                    }
                    if (exact) break;
                }
            }
        }
        if (number == null) {
            reply("I could not find " + name + " in your contacts");
            return;
        }
        launch(new Intent(Intent.ACTION_DIAL,
                android.net.Uri.fromParts("tel", number, null)),
                "Tap the call button to call " + person);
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
                    happy(pick("Sure! Opening ", "You got it! Opening ",
                            "Right away! Opening ") + name);
                    startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
            }
        }
        sad("Sorry, I could not find " + name);
    }

    private String pick(String... options) {
        return options[new Random().nextInt(options.length)];
    }

    private void mediaKey(int key) {
        android.media.AudioManager audio =
                getSystemService(android.media.AudioManager.class);
        audio.dispatchMediaKeyEvent(new android.view.KeyEvent(
                android.view.KeyEvent.ACTION_DOWN, key));
        audio.dispatchMediaKeyEvent(new android.view.KeyEvent(
                android.view.KeyEvent.ACTION_UP, key));
    }

    private void show(Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            say("I could not open that");
        }
    }

    // Understands 1 to 59 minutes or seconds, such as "twenty five minutes".
    private void setTimer(String command) {
        String[] names = ("one two three four five six seven eight nine ten eleven "
                + "twelve thirteen fourteen fifteen sixteen seventeen eighteen "
                + "nineteen").split(" ");
        List<String> ones = Arrays.asList(names);
        List<String> tens = Arrays.asList("twenty", "thirty", "forty", "fifty");
        int number = 0;
        for (String word : command.split(" ")) {
            if (tens.contains(word)) number += 20 + tens.indexOf(word) * 10;
            else if (ones.contains(word)) number += ones.indexOf(word) + 1;
        }
        if (number < 1 || number > 59) {
            say("Please say a time up to fifty nine");
            return;
        }
        boolean secs = command.contains("second");
        show(new Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, secs ? number : number * 60)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true));
        say("Timer set for " + number + (secs ? " seconds" : " minutes"));
    }

    private void setAlarm(String command) {
        List<String> ones = Arrays.asList("zero", "one", "two", "three", "four",
                "five", "six", "seven", "eight", "nine", "ten", "eleven",
                "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
                "seventeen", "eighteen", "nineteen");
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
        speak(text, 1.0f, 1.0f);
    }

    private void excited(String text) {
        speak(text, 1.4f, 1.15f);
    }

    // Higher pitch and faster sounds cheerful, lower and slower sounds gentle.
    private void happy(String text) {
        speak(text, 1.2f, 1.05f);
    }

    private void sad(String text) {
        speak(text, 0.85f, 0.9f);
    }

    private void calm(String text) {
        speak(text, 0.95f, 0.85f);
    }

    // Turns listening back on once Jarvis has finished talking.
    private final Runnable listenAgain = new Runnable() {
        @Override
        public void run() {
            if (stopped || speech == null) return;
            if (tts.isSpeaking()) {
                handler.postDelayed(this, 100);
                return;
            }
            speech.reset();
            speech.setPause(false);
            if (awakeUntil > 0) awakeUntil = SystemClock.elapsedRealtime() + 8000;
        }
    };

    private void speak(String text, float pitch, float rate) {
        if (prefs().getBoolean("hindi", false)) text = Hindi.of(text);
        saidText = text;
        boolean devanagari = text.matches("(?s).*[\\u0900-\\u097F].*");
        int voice = tts.setLanguage(new Locale(devanagari ? "hi" : "en", "IN"));
        if (devanagari && voice < TextToSpeech.LANG_AVAILABLE) {
            android.widget.Toast.makeText(this, "Install the Hindi voice in "
                    + "Settings, Text-to-speech", android.widget.Toast.LENGTH_LONG).show();
        }
        // Do not listen while talking, or Jarvis hears its own voice.
        if (speech != null) {
            speech.setPause(true);
            handler.removeCallbacks(listenAgain);
            handler.postDelayed(listenAgain, 500);
        }
        tts.setPitch(pitch);
        tts.setSpeechRate(rate);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis");
    }

    @Override public void onPartialResult(String s) {
        try {
            if (!new JSONObject(s).optString("partial").isEmpty()) {
                heardAt = SystemClock.elapsedRealtime();
            }
        } catch (Exception ignored) {}
    }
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
        live = null;
        heardText = "";
        saidText = "";
        closeAsker();
        if (speech != null) {
            speech.stop();
            speech.shutdown();
        }
        tts.shutdown();
        lock.release();
        super.onDestroy();
    }
}
