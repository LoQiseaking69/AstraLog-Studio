package com.hermitech.astralog.core;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** JSON for agents (shareable .astra.json files) and the log. Bounds every list so an imported file stays sane. */
public final class Codec {
    public static final int FORMAT = 1;
    static final int MAX_SKILLS = 200;
    static final int MAX_LINES = 100;
    static final int MAX_TEXT = 4000;

    private Codec() {}

    public static JSONObject agent(Agent a) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("format", FORMAT);
        o.put("kind", "astralog.agent");
        o.put("id", a.id);
        o.put("name", a.name);
        o.put("persona", a.persona);
        o.put("greeting", a.greeting);
        o.put("fallback", a.fallback);
        o.put("language", a.language);
        o.put("voice_mode", a.voiceMode.name().toLowerCase(java.util.Locale.ROOT));
        o.put("server_voice_id", a.serverVoiceId);
        o.put("server_voice_name", a.serverVoiceName);
        o.put("speech_rate", (double) a.speechRate);
        o.put("pitch", (double) a.pitch);
        o.put("color", String.format("#%06X", a.color & 0xFFFFFF));
        o.put("threshold", a.threshold);
        o.put("updated_at", a.updatedAt);
        JSONArray skills = new JSONArray();
        for (Skill s : a.skills) {
            JSONObject j = new JSONObject();
            j.put("id", s.id);
            j.put("name", s.name);
            j.put("enabled", s.enabled);
            j.put("action", s.action.name().toLowerCase(java.util.Locale.ROOT));
            j.put("triggers", new JSONArray(s.triggers));
            j.put("responses", new JSONArray(s.responses));
            skills.put(j);
        }
        o.put("skills", skills);
        return o;
    }

    public static Agent agent(JSONObject o) throws JSONException {
        if (o.has("kind") && !"astralog.agent".equals(o.optString("kind"))) {
            throw new JSONException("not an AstraLog agent file");
        }
        Agent a = new Agent();
        a.id = text(o.optString("id", a.id), 64);
        a.name = text(o.optString("name", "Imported agent"), 80);
        a.persona = text(o.optString("persona", ""), MAX_TEXT);
        a.greeting = text(o.optString("greeting", a.greeting), MAX_TEXT);
        a.fallback = text(o.optString("fallback", a.fallback), MAX_TEXT);
        a.language = text(o.optString("language", "en"), 16);
        String voiceMode = o.optString("voice_mode");
        if ("server".equalsIgnoreCase(voiceMode)) a.voiceMode = Agent.VoiceMode.SERVER;
        else if ("embedded".equalsIgnoreCase(voiceMode)) a.voiceMode = Agent.VoiceMode.EMBEDDED;
        else a.voiceMode = Agent.VoiceMode.DEVICE;
        a.serverVoiceId = text(o.optString("server_voice_id", ""), 200);
        a.serverVoiceName = text(o.optString("server_voice_name", ""), 200);
        a.speechRate = clamp((float) o.optDouble("speech_rate", 1.0), 0.5f, 2.0f);
        a.pitch = clamp((float) o.optDouble("pitch", 1.0), 0.5f, 2.0f);
        a.color = color(o.optString("color", "#7C5CFF"));
        a.threshold = Math.max(0.2, Math.min(0.95, o.optDouble("threshold", 0.55)));
        a.updatedAt = o.optLong("updated_at", System.currentTimeMillis());
        JSONArray skills = o.optJSONArray("skills");
        if (skills != null) {
            for (int i = 0; i < Math.min(skills.length(), MAX_SKILLS); i++) {
                JSONObject j = skills.optJSONObject(i);
                if (j == null) continue;
                Skill s = new Skill(text(j.optString("name", "Skill"), 80), Action.parse(j.optString("action")));
                s.id = text(j.optString("id", s.id), 64);
                s.enabled = j.optBoolean("enabled", true);
                s.triggers.addAll(lines(j.optJSONArray("triggers")));
                s.responses.addAll(lines(j.optJSONArray("responses")));
                a.skills.add(s);
            }
        }
        return a;
    }

    public static String agentText(Agent a) {
        try {
            return agent(a).toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Agent parseAgent(String json) throws JSONException {
        return agent(new JSONObject(json));
    }

    public static JSONArray agents(List<Agent> list) throws JSONException {
        JSONArray a = new JSONArray();
        for (Agent x : list) a.put(agent(x));
        return a;
    }

    public static List<Agent> agents(JSONArray a) throws JSONException {
        List<Agent> out = new ArrayList<Agent>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(agent(o));
        }
        return out;
    }

    public static JSONArray log(LogBook book) throws JSONException {
        JSONArray a = new JSONArray();
        for (LogEntry e : book.all()) {
            JSONObject o = new JSONObject();
            o.put("id", e.id);
            o.put("time", e.time);
            o.put("text", e.text);
            o.put("agent", e.agentId);
            o.put("tags", new JSONArray(e.tags));
            a.put(o);
        }
        return a;
    }

    public static LogBook log(JSONArray a) {
        LogBook book = new LogBook();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            LogEntry e = new LogEntry();
            e.id = o.optString("id", e.id);
            e.time = o.optLong("time");
            e.text = text(o.optString("text", ""), MAX_TEXT);
            e.agentId = o.optString("agent", "");
            JSONArray tags = o.optJSONArray("tags");
            if (tags != null) for (int t = 0; t < tags.length(); t++) e.tags.add(tags.optString(t));
            book.add(e);
        }
        return book;
    }

    private static List<String> lines(JSONArray a) {
        List<String> out = new ArrayList<String>();
        if (a == null) return out;
        for (int i = 0; i < Math.min(a.length(), MAX_LINES); i++) {
            String s = a.optString(i, "").trim();
            if (!s.isEmpty()) out.add(text(s, 500));
        }
        return out;
    }

    private static String text(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static float clamp(float v, float lo, float hi) {
        if (Float.isNaN(v)) return 1f;
        return Math.max(lo, Math.min(hi, v));
    }

    static int color(String s) {
        try {
            String h = s.startsWith("#") ? s.substring(1) : s;
            return Integer.parseInt(h, 16) & 0xFFFFFF;
        } catch (RuntimeException e) {
            return 0x7C5CFF;
        }
    }
}
