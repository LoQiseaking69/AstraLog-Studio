package com.hermitech.astralog;

import android.content.Context;

import java.io.File;

/**
 * Local voice-engine boundary for the Android build.
 *
 * The desktop mimvox workers are not Android binaries, so the app must never pretend that a
 * desktop server is an embedded engine. This adapter owns the on-device runtime directory and
 * provides the seam for the Android-native mimvox backend. Until that backend is installed, the
 * caller uses Android TTS without leaving the phone.
 */
public final class EmbeddedVoiceEngine {
    private final File root;

    EmbeddedVoiceEngine(Context context) {
        root = new File(context.getFilesDir(), "mimvox-runtime");
        if (!root.exists()) root.mkdirs();
    }

    public File root() {
        return root;
    }

    /** True only when an Android-native engine marker and model directory are present. */
    public boolean installed() {
        return new File(root, "android-engine.marker").isFile()
                && new File(root, "models").isDirectory();
    }

    public String status() {
        if (installed()) return "Embedded voice engine ready";
        return "Phone voice active; embedded voice engine is not installed yet";
    }

    /**
     * Returns false until the Android-native backend is present. This keeps the integration
     * explicit and makes the fallback deterministic instead of silently contacting a server.
     */
    public boolean speak(String voiceId, String language, String text, float rate, float pitch,
                         SpeechOut.Listener listener) {
        return false;
    }
}
