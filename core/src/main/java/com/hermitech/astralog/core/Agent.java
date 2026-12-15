package com.hermitech.astralog.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A voice agent designed in the studio. */
public final class Agent {
    /** How replies are spoken. */
    public enum VoiceMode {
        /** The phone's own text-to-speech engine. */
        DEVICE,
        /** A voice engine hosted inside the Android app, with no network required. */
        EMBEDDED,
        /** A voice on a local voice server (mimvox or another OpenAI-style speech server), with offline phrase packs. */
        SERVER
    }

    public String id = UUID.randomUUID().toString();
    public String name = "New agent";
    public String persona = "";
    public String greeting = "Hi, I'm {agent}. What do you need?";
    public String fallback = "I didn't catch that. Say \"what can you do\" to hear my skills.";
    public String language = "en";
    public VoiceMode voiceMode = VoiceMode.DEVICE;
    public String serverVoiceId = "";
    public String serverVoiceName = "";
    public float speechRate = 1.0f;
    public float pitch = 1.0f;
    /** 0xRRGGBB accent colour of the agent's orb. */
    public int color = 0x7C5CFF;
    /** Below this score a trigger does not count. */
    public double threshold = 0.55;
    public long updatedAt = System.currentTimeMillis();
    public final List<Skill> skills = new ArrayList<Skill>();

    public Agent copy() {
        Agent a = new Agent();
        a.name = name + " copy";
        a.persona = persona;
        a.greeting = greeting;
        a.fallback = fallback;
        a.language = language;
        a.voiceMode = voiceMode;
        a.serverVoiceId = serverVoiceId;
        a.serverVoiceName = serverVoiceName;
        a.speechRate = speechRate;
        a.pitch = pitch;
        a.color = color;
        a.threshold = threshold;
        for (Skill s : skills) a.skills.add(s.copy());
        return a;
    }

    public Skill skill(String id) {
        for (Skill s : skills) if (s.id.equals(id)) return s;
        return null;
    }
}
