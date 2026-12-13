package com.hermitech.astralog.core;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The wire format of a local voice server: the OpenAI-style {@code POST /v1/audio/speech} that many local TTS servers
 * speak, plus the optional voice-lab endpoints of a mimvox server ({@code /health}, {@code /rpc}, {@code /files}).
 * Pure functions only; the app does the HTTP.
 */
public final class VoiceServer {
    private VoiceServer() {}

    public static final int DEFAULT_PORT = 8765;
    public static final int MAX_INPUT_CHARS = 4096;

    /** A voice the server offers. */
    public static final class Voice {
        public final String id;
        public final String name;
        public final String language;
        public final boolean trained;
        public final double minutes;

        public Voice(String id, String name, String language, boolean trained, double minutes) {
            this.id = id;
            this.name = name;
            this.language = language;
            this.trained = trained;
            this.minutes = minutes;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** A reading script the server suggests for recording a voice. */
    public static final class Script {
        public final String id;
        public final String title;
        public final String description;
        public final boolean trains;
        public final List<Part> parts = new ArrayList<Part>();

        Script(String id, String title, String description, boolean trains) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.trains = trains;
        }
    }

    public static final class Part {
        public final int index;
        public final String title;
        public final String text;
        public final double estSeconds;

        public Part(int index, String title, String text, double estSeconds) {
            this.index = index;
            this.title = title;
            this.text = text;
            this.estSeconds = estSeconds;
        }
    }

    /** Body of POST /v1/audio/speech. */
    public static String speechRequest(String text, String voice, String language, float speed) throws JSONException {
        if (Text.isBlank(text)) throw new IllegalArgumentException("nothing to say");
        String input = text.length() > MAX_INPUT_CHARS ? text.substring(0, MAX_INPUT_CHARS) : text;
        JSONObject o = new JSONObject();
        o.put("model", "mimvox");
        o.put("input", input);
        o.put("voice", voice);
        o.put("response_format", "wav");
        if (!Text.isBlank(language)) o.put("language", language);
        if (speed > 0 && Math.abs(speed - 1f) > 0.01f) o.put("speed", Math.max(0.8, Math.min(1.3, speed)));
        return o.toString();
    }

    /** Body of POST /rpc. */
    public static String rpc(String method, JSONObject params) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("method", method);
        o.put("params", params == null ? new JSONObject() : params);
        return o.toString();
    }

    /** Reads GET /v1/audio/voices: either {"voices":[...]} or OpenAI-style {"data":[...]} or a bare array. */
    public static List<Voice> voices(String body) throws JSONException {
        String t = body.trim();
        JSONArray a;
        if (t.startsWith("[")) {
            a = new JSONArray(t);
        } else {
            JSONObject o = new JSONObject(t);
            a = o.optJSONArray("voices");
            if (a == null) a = o.optJSONArray("data");
            if (a == null) a = new JSONArray();
        }
        List<Voice> out = new ArrayList<Voice>();
        for (int i = 0; i < a.length(); i++) {
            Object item = a.get(i);
            if (item instanceof String) {
                out.add(new Voice((String) item, (String) item, "", false, 0));
                continue;
            }
            JSONObject v = a.optJSONObject(i);
            if (v == null) continue;
            String id = v.optString("id", v.optString("voice_id", v.optString("name", "")));
            if (id.isEmpty()) continue;
            out.add(new Voice(id, v.optString("name", id), v.optString("language", ""), v.optBoolean("trained"),
                    v.optDouble("dataset_minutes", 0)));
        }
        return out;
    }

    /** Reads a presets.list result. */
    public static List<Script> scripts(String body) throws JSONException {
        JSONObject o = new JSONObject(body);
        JSONArray a = o.optJSONArray("presets");
        List<Script> out = new ArrayList<Script>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject p = a.optJSONObject(i);
            if (p == null) continue;
            Script s = new Script(p.optString("id"), p.optString("title", p.optString("id")),
                    p.optString("description", ""), p.optBoolean("trains_rvc"));
            JSONArray parts = p.optJSONArray("parts");
            if (parts != null) {
                for (int j = 0; j < parts.length(); j++) {
                    JSONObject q = parts.optJSONObject(j);
                    if (q == null) continue;
                    s.parts.add(new Part(q.optInt("index", j + 1), q.optString("title", "Part " + (j + 1)),
                            q.optString("text", ""), q.optDouble("est_seconds", 60)));
                }
            }
            out.add(s);
        }
        return out;
    }

    /** "NVIDIA GeForce RTX 4070, engine 0.11.2" from GET /health; null when not that shape. */
    public static String healthSummary(String body) {
        try {
            JSONObject o = new JSONObject(body);
            JSONObject engine = o.optJSONObject("engine");
            if (engine == null) return o.optString("status", "ok");
            JSONObject dev = engine.optJSONObject("device");
            String device = dev == null ? "" : dev.optString("name", dev.optString("backend", ""));
            String version = engine.optString("version", "");
            StringBuilder b = new StringBuilder();
            if (!device.isEmpty()) b.append(device);
            if (!version.isEmpty()) b.append(b.length() > 0 ? ", " : "").append("engine ").append(version);
            return b.length() == 0 ? "ok" : b.toString();
        } catch (JSONException e) {
            return null;
        }
    }

    /** The message of an error body in either the engine's or OpenAI's shape. */
    public static String errorMessage(String body, int status) {
        try {
            JSONObject o = new JSONObject(body);
            JSONObject e = o.optJSONObject("error");
            if (e != null) return e.optString("message", "HTTP " + status);
            String m = o.optString("message", "");
            if (!m.isEmpty()) return m;
        } catch (JSONException ignored) {
            // not JSON
        }
        if (status == 401) return "The server wants a token (copy it from the server's API settings).";
        if (status == 403) return "The server refused this device. Turn on a token for network access.";
        return "HTTP " + status;
    }
}
