package com.hermitech.astralog;

import android.content.Context;
import android.content.SharedPreferences;

import com.hermitech.astralog.core.NetGuard;
import com.hermitech.astralog.core.VoiceServer;

/** Small preferences kept in the app's private storage. */
public final class Settings {
    private final SharedPreferences p;

    Settings(Context c) {
        p = c.getSharedPreferences("astralog", Context.MODE_PRIVATE);
    }

    /** The base URL ("http://host:port") or "" when none is set. */
    public String serverUrl() {
        return p.getString("server_url", "");
    }

    /** Stores a normalized base URL; returns false when the input is not usable. */
    public boolean setServer(String input) {
        if (input == null || input.trim().isEmpty()) {
            p.edit().putString("server_url", "").apply();
            return true;
        }
        String url = NetGuard.baseUrl(input, VoiceServer.DEFAULT_PORT);
        if (url == null) return false;
        p.edit().putString("server_url", url).apply();
        return true;
    }

    public String serverToken() {
        return p.getString("server_token", "");
    }

    public void setServerToken(String token) {
        p.edit().putString("server_token", token == null ? "" : token.trim()).apply();
    }

    /** Refuse cloud recognizers: only on-device speech recognition is used. */
    public boolean onDeviceOnly() {
        return p.getBoolean("on_device_only", true);
    }

    public void setOnDeviceOnly(boolean v) {
        p.edit().putBoolean("on_device_only", v).apply();
    }

    /** Listen again after each answer. */
    public boolean handsFree() {
        return p.getBoolean("hands_free", false);
    }

    public void setHandsFree(boolean v) {
        p.edit().putBoolean("hands_free", v).apply();
    }

    public boolean consentSeen() {
        return p.getBoolean("consent_seen", false);
    }

    public void setConsentSeen() {
        p.edit().putBoolean("consent_seen", true).apply();
    }

    public String activeAgent() {
        return p.getString("active_agent", "");
    }

    public void setActiveAgent(String id) {
        p.edit().putString("active_agent", id).apply();
    }

    public String labLanguage() {
        return p.getString("lab_language", "en");
    }

    public void setLabLanguage(String code) {
        p.edit().putString("lab_language", code).apply();
    }
}
