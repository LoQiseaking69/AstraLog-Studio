package com.hermitech.astralog;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;

/** Speech recognition, on the device when the phone offers it. Use from the main thread only. */
public final class SpeechIn {
    public interface Listener {
        void onListening();

        void onLevel(float level);

        void onPartial(String text);

        void onHeard(String text);

        /** Nothing was heard, or recognition failed; message is for the screen. */
        void onNothing(String message);
    }

    private final Context context;
    private SpeechRecognizer recognizer;
    private boolean onDevice;
    private boolean active;

    public SpeechIn(Context context) {
        this.context = context.getApplicationContext();
    }

    /** True when this phone has any recognizer at all. */
    public boolean available() {
        return SpeechRecognizer.isRecognitionAvailable(context) || onDeviceAvailable();
    }

    public boolean onDeviceAvailable() {
        return Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
    }

    /** A short description of how listening works on this phone. */
    public String mode(boolean onDeviceOnly) {
        if (onDeviceAvailable()) return "on-device recognition";
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return "no speech recognizer installed";
        return onDeviceOnly ? "offline-preferred recognition" : "system recognition";
    }

    public boolean active() {
        return active;
    }

    public void listen(String language, boolean onDeviceOnly, final Listener l) {
        cancel();
        boolean useOnDevice = onDeviceAvailable();
        if (!useOnDevice && !SpeechRecognizer.isRecognitionAvailable(context)) {
            l.onNothing("This phone has no speech recognizer. Type instead, or install one (Google's speech services work offline once its language pack is downloaded).");
            return;
        }
        if (useOnDevice) {
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context);
        } else {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context);
        }
        onDevice = useOnDevice;
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                l.onListening();
            }

            @Override
            public void onBeginningOfSpeech() {
            }

            @Override
            public void onRmsChanged(float rmsdB) {
                // rmsdB runs about -2..10
                l.onLevel(Math.max(0f, Math.min(1f, (rmsdB + 2f) / 12f)));
            }

            @Override
            public void onBufferReceived(byte[] buffer) {
            }

            @Override
            public void onEndOfSpeech() {
            }

            @Override
            public void onError(int error) {
                active = false;
                l.onNothing(describe(error));
            }

            @Override
            public void onResults(Bundle results) {
                active = false;
                String best = first(results);
                if (best == null || best.trim().isEmpty()) l.onNothing("I didn't hear anything.");
                else l.onHeard(best);
            }

            @Override
            public void onPartialResults(Bundle partial) {
                String p = first(partial);
                if (p != null && !p.isEmpty()) l.onPartial(p);
            }

            @Override
            public void onEvent(int eventType, Bundle params) {
            }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        if (language != null && !language.isEmpty()) i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
        if (onDeviceOnly || !useOnDevice) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        active = true;
        recognizer.startListening(i);
    }

    public void stop() {
        if (recognizer != null && active) recognizer.stopListening();
    }

    public void cancel() {
        active = false;
        if (recognizer != null) {
            recognizer.cancel();
            recognizer.destroy();
            recognizer = null;
        }
    }

    private static String first(Bundle b) {
        if (b == null) return null;
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return r == null || r.isEmpty() ? null : r.get(0);
    }

    private String describe(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "I didn't hear anything.";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "Microphone permission is off.";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return "The recognizer wanted the internet. Download the offline language pack in the phone's speech settings.";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return "The recognizer is busy. Try again.";
            case 12: // ERROR_LANGUAGE_NOT_SUPPORTED
            case 13: // ERROR_LANGUAGE_UNAVAILABLE
                return "That language isn't available " + (onDevice ? "on the device" : "offline") + " yet.";
            default:
                return "Recognition stopped (code " + error + ").";
        }
    }
}
