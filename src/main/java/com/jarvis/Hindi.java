package com.jarvis;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

// Hindi versions of what Jarvis says. Anything not listed stays as it is.
final class Hindi {
    private static final Map<String, String> FIXED = new HashMap<>();
    private static final String[][] PATTERNS = {
            {"(?:Sure!|You got it!|Right away!) Opening (.+)", "$1 खोल रहा हूँ"},
            {"Sorry, I could not find (.+)", "माफ़ कीजिए, $1 नहीं मिला"},
            {"It is (.+)", "अभी $1 बजे हैं"},
            {"Battery is at (\\d+) percent", "बैटरी $1 प्रतिशत है"},
            {"Good morning\\. It is (.+)\\. Battery is at (\\d+) percent\\.", "सुप्रभात। अभी $1 है। बैटरी $2 प्रतिशत है।"},
            {"You got (\\d)", "आपको $1 मिला"},
            {"Timer set for (\\d+) seconds", "$1 सेकंड का टाइमर लग गया"},
            {"Timer set for (\\d+) minutes", "$1 मिनट का टाइमर लग गया"},
            {"Alarm set for (\\d+) (\\d+)", "$1 बजकर $2 मिनट का अलार्म लग गया"},
            {"What should I tell (.+)\\?", "$1 से क्या कहूँ?"},
            {"Check the message for (.+) and tap send", "$1 का संदेश देखकर सेंड दबाइए"},
            {"Playing (.+) on Spotify", "स्पॉटिफ़ाई पर $1 चला रहा हूँ"},
            {"Searching YouTube for (.+)", "यूट्यूब पर $1 खोज रहा हूँ"},
            {"Sorry, I could not hear you\\. Error (\\d+)", "आपकी आवाज़ नहीं सुन पाया। एरर $1"},
            {"The A I service gave error (\\d+)", "ए आई सेवा में एरर $1 आया"},
            {"Your notes are\\. (.+)", "आपके नोट हैं। $1"},
            {"Okay, I will remind you to (.+) in (\\d+) minutes", "ठीक है, $2 मिनट में याद दिलाऊँगा: $1"},
            {"The answer is (.+)", "जवाब है $1"},
            {"I could not find (.+)\\. Say change city to try again\\.", "$1 नहीं मिला। दोबारा कोशिश के लिए चेंज सिटी बोलें।"},
            {"In (.+) it is (-?\\d+) degrees\\. High (-?\\d+), low (-?\\d+), rain chance (\\d+) percent\\.", "$1 में अभी $2 डिग्री है। अधिकतम $3, न्यूनतम $4, बारिश की संभावना $5 प्रतिशत।"},
            {"I could not find (.+) in your contacts", "$1 आपके कॉन्टैक्ट्स में नहीं मिला"},
            {"Tap the call button to call (.+)", "$1 को कॉल करने के लिए कॉल बटन दबाइए"},
            {"Searching for (.+)", "$1 खोज रहा हूँ"},
            {"Showing the way to (.+)", "$1 का रास्ता दिखा रहा हूँ"},
            {"(\\d+) gigabytes free out of (\\d+)", "$2 में से $1 जीबी जगह खाली है"},
    };

    static {
        FIXED.put("Jarvis is ready!", "जार्विस तैयार है!");
        FIXED.put("Hey! I am ready to help.", "नमस्ते! मैं मदद के लिए तैयार हूँ।");
        FIXED.put("Online and ready. Let us do this!", "मैं ऑनलाइन हूँ। चलिए शुरू करते हैं!");
        FIXED.put("Model failed to load", "मॉडल लोड नहीं हुआ");
        FIXED.put("Microphone failed", "माइक्रोफ़ोन में दिक्कत है");
        FIXED.put("Listening stopped", "सुनना बंद हो गया");
        FIXED.put("Yes?", "जी?");
        FIXED.put("I am listening!", "मैं सुन रहा हूँ!");
        FIXED.put("Tell me!", "बताइए!");
        FIXED.put("Yes, what can I do?", "जी, मैं क्या कर सकता हूँ?");
        FIXED.put("Who is it for?", "किसे भेजना है?");
        FIXED.put("Which song or singer?", "कौन सा गाना या गायक?");
        FIXED.put("What should I search on YouTube?", "यूट्यूब पर क्या खोजूँ?");
        FIXED.put("Why did the phone wear glasses? It lost its contacts.", "फ़ोन ने चश्मा क्यों पहना? क्योंकि उसके कॉन्टैक्ट्स खो गए थे।");
        FIXED.put("Why was the computer cold? It left its Windows open.", "कंप्यूटर को ठंड क्यों लगी? उसने अपनी विंडोज़ खुली छोड़ दी थी।");
        FIXED.put("I would tell you a U D P joke, but you might not get it.", "मैं आपको यू डी पी वाला चुटकुला सुनाता, पर शायद वह आप तक पहुँचे ही नहीं।");
        FIXED.put("Heads", "चित");
        FIXED.put("Tails", "पट");
        FIXED.put("Good night. Sleep well, and sweet dreams.", "शुभ रात्रि। अच्छी नींद लीजिए।");
        FIXED.put("Every expert was once a beginner. Keep going.", "हर माहिर कभी नया था। लगे रहिए।");
        FIXED.put("You built your own assistant. You can do hard things.", "आपने अपना असिस्टेंट खुद बनाया है। आप मुश्किल काम कर सकते हैं।");
        FIXED.put("Small steps every day add up to big results.", "रोज़ के छोटे कदम बड़े नतीजे देते हैं।");
        FIXED.put("Yay! That makes my day!", "वाह! यह सुनकर दिन बन गया!");
        FIXED.put("Wonderful! Tell someone the good news too!", "बहुत बढ़िया! यह खुशखबरी किसी और को भी बताइए!");
        FIXED.put("Woohoo! I knew you could!", "वाह! मुझे पता था आप कर लेंगे!");
        FIXED.put("Amazing! You should be proud!", "कमाल! आपको खुद पर गर्व होना चाहिए!");
        FIXED.put("Oh, I am sorry you feel that way. It may help to talk to someone you trust.", "मुझे दुख है कि आप ऐसा महसूस कर रहे हैं। किसी भरोसेमंद से बात करने से मदद मिल सकती है।");
        FIXED.put("You have been working hard. Take a little rest.", "आपने बहुत मेहनत की है। थोड़ा आराम कर लीजिए।");
        FIXED.put("Let us fix that! Ask me for a joke.", "चलिए बोरियत भगाएँ! मुझसे चुटकुला पूछिए।");
        FIXED.put("How about a short walk, or some music?", "थोड़ा टहलें, या कुछ संगीत सुनें?");
        FIXED.put("Aww, thank you! You made me blush, if I could.", "धन्यवाद! मैं शरमा सकता तो ज़रूर शरमाता।");
        FIXED.put("Yay! I love hearing that!", "वाह! यह सुनकर अच्छा लगा!");
        FIXED.put("Ouch. That hurts my circuits. I am still learning.", "आह, मेरे सर्किट को बुरा लगा। मैं अभी सीख रहा हूँ।");
        FIXED.put("Oh. I will try to do better.", "ओह। मैं बेहतर करने की कोशिश करूँगा।");
        FIXED.put("Hello! How can I help?", "नमस्ते! मैं क्या मदद करूँ?");
        FIXED.put("Hi there! Nice to hear you.", "नमस्ते! आपकी आवाज़ सुनकर अच्छा लगा।");
        FIXED.put("I am feeling great, thanks for asking!", "मैं बहुत बढ़िया हूँ, पूछने के लिए धन्यवाद!");
        FIXED.put("Doing well! Hope you are too.", "सब ठीक है! आशा है आप भी ठीक हैं।");
        FIXED.put("You are welcome!", "आपका स्वागत है!");
        FIXED.put("Happy to help!", "मदद करके खुशी हुई!");
        FIXED.put("Any time!", "कभी भी!");
        FIXED.put("Okay, goodbye. See you soon!", "ठीक है, अलविदा। फिर मिलेंगे!");
        FIXED.put("Sorry, I don't know that one yet.", "माफ़ कीजिए, यह मुझे अभी नहीं आता।");
        FIXED.put("Oh, I have not learned that yet.", "अभी मैंने यह सीखा नहीं है।");
        FIXED.put("Please save your A P I key in the app first", "पहले ऐप में अपनी ए पी आई की सेव कीजिए");
        FIXED.put("What is your question?", "आपका सवाल क्या है?");
        FIXED.put("This tablet has no speech recognition service", "इस टैबलेट में आवाज़ पहचानने की सेवा नहीं है");
        FIXED.put("Sorry, I did not catch that", "माफ़ कीजिए, मैं समझ नहीं पाया");
        FIXED.put("I am not sure who that is. Say your message, then pick the person.", "मुझे पक्का नहीं कि यह कौन है। अपना संदेश बोलिए, फिर व्यक्ति चुन लीजिए।");
        FIXED.put("Choose who to send it to", "चुनिए कि किसे भेजना है");
        FIXED.put("I have reached the free limit. Try again later.", "मुफ़्त सीमा पूरी हो गई है। बाद में कोशिश करें।");
        FIXED.put("The A I service is busy. Please try again.", "ए आई सेवा व्यस्त है। फिर कोशिश करें।");
        FIXED.put("I could not get an answer. Please check the internet.", "जवाब नहीं मिला। इंटरनेट जाँच लीजिए।");
        FIXED.put("What should I remind you about?", "किस बात की याद दिलाऊँ?");
        FIXED.put("What should I write down?", "क्या लिखूँ?");
        FIXED.put("You have no notes", "आपका कोई नोट नहीं है");
        FIXED.put("Say yes to delete all your notes", "सारे नोट मिटाने के लिए यस बोलिए");
        FIXED.put("Notes deleted", "नोट मिटा दिए");
        FIXED.put("Okay, I kept them", "ठीक है, मैंने रहने दिए");
        FIXED.put("What should I calculate?", "क्या हिसाब करूँ?");
        FIXED.put("Which city are you in?", "आप किस शहर में हैं?");
        FIXED.put("Sure, let us chat. Say bye to stop.", "ज़रूर, बातें करते हैं। रोकने के लिए बाय बोलें।");
        FIXED.put("In how many minutes?", "कितने मिनट में?");
        FIXED.put("Sorry, I did not get the time. Please try again.", "समय समझ नहीं आया। फिर बोलिए।");
        FIXED.put("Noted", "लिख लिया");
        FIXED.put("Sorry, say it like twenty five times four", "ऐसे बोलिए, ट्वेंटी फ़ाइव टाइम्स फ़ोर");
        FIXED.put("I cannot divide by zero", "शून्य से भाग नहीं दे सकता");
        FIXED.put("I could not get the weather. Please check the internet.", "मौसम की जानकारी नहीं मिली। इंटरनेट जाँच लीजिए।");
        FIXED.put("Okay, bye for now", "ठीक है, अभी के लिए बाय");
        FIXED.put("I could not open that", "वह नहीं खुल पाया");
        FIXED.put("Please say a time up to fifty nine", "उनसठ तक का समय बोलिए");
        FIXED.put("Please say a time", "समय बोलिए");
        FIXED.put("That time is not valid", "यह समय सही नहीं है");
        FIXED.put("I could not set the alarm", "अलार्म नहीं लग पाया");
        FIXED.put("Torch on", "टॉर्च चालू");
        FIXED.put("Torch off", "टॉर्च बंद");
        FIXED.put("This device has no torch", "इस डिवाइस में टॉर्च नहीं है");
        FIXED.put("I could not use the torch", "टॉर्च नहीं चल पाई");
        FIXED.put("Who should I call?", "किसे कॉल करूँ?");
        FIXED.put("What should I search?", "क्या खोजूँ?");
        FIXED.put("Where do you want to go?", "आप कहाँ जाना चाहते हैं?");
        FIXED.put("Opening the camera", "कैमरा खोल रहा हूँ");
        FIXED.put("I have not said anything yet", "मैंने अभी कुछ नहीं कहा");
    }

    static String of(String english) {
        String found = FIXED.get(english);
        if (found != null) return found;
        for (String[] p : PATTERNS) {
            java.util.regex.Matcher m = Pattern.compile(p[0]).matcher(english);
            if (m.matches()) return m.replaceFirst(p[1]);
        }
        return english;
    }
}
