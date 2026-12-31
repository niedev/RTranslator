package nie.translator.rtranslator.tools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Set;

import nie.translator.rtranslator.R;

public final class RegionalVoice {
    private RegionalVoice() {}

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("offlineVoices", Context.MODE_PRIVATE);
    }

    private static String key(Locale locale) {
        try {
            return locale.getISO3Language();
        } catch (MissingResourceException unknown) {
            return locale.getLanguage();
        }
    }

    private static boolean usable(Voice voice) {
        return voice != null && voice.getLocale() != null && !voice.isNetworkConnectionRequired()
                && (voice.getFeatures() == null ||
                !voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED));
    }

    static Voice selected(Context context, TextToSpeech engine, Locale language) {
        String code = key(language);
        String name = preferences(context).getString(code, null);
        if (name == null) return null;
        Set<Voice> voices = engine.getVoices();
        if (voices != null) {
            for (Voice voice : voices) {
                if (usable(voice) && name.equals(voice.getName()) && code.equals(key(voice.getLocale()))) {
                    return voice;
                }
            }
        }
        return null;
    }

    public static void show(Activity activity) {
        TextToSpeech[] engine = new TextToSpeech[1];
        android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        engine[0] = new TextToSpeech(activity.getApplicationContext(), status -> main.post(() -> {
            ArrayList<Voice> available = new ArrayList<>();
            try {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (status == TextToSpeech.SUCCESS) {
                    Set<Voice> voices = engine[0].getVoices();
                    if (voices != null) {
                        for (Voice voice : voices) if (usable(voice)) available.add(voice);
                    }
                }
            } finally {
                engine[0].shutdown();
            }
            if (available.isEmpty()) {
                Toast.makeText(activity, R.string.no_regional_voice, Toast.LENGTH_LONG).show();
                return;
            }
            Collections.sort(available, (a, b) -> a.getLocale().getDisplayName()
                    .compareToIgnoreCase(b.getLocale().getDisplayName()));
            SharedPreferences prefs = preferences(activity);
            String[] labels = new String[available.size()];
            for (int i = 0; i < labels.length; i++) {
                Voice voice = available.get(i);
                Locale locale = voice.getLocale();
                boolean chosen = voice.getName().equals(prefs.getString(key(locale), null));
                labels[i] = (chosen ? "✓ " : "") + locale.getDisplayName() + " · " + voice.getName();
            }
            new AlertDialog.Builder(activity).setTitle(R.string.regional_voice)
                    .setItems(labels, (dialog, index) -> {
                        Voice voice = available.get(index);
                        String code = key(voice.getLocale());
                        if (voice.getName().equals(prefs.getString(code, null))) {
                            prefs.edit().remove(code).apply();
                        } else {
                            prefs.edit().putString(code, voice.getName()).apply();
                        }
                    })
                    .setNegativeButton(android.R.string.cancel, null).show();
        }));
    }
}
