package com.hermitech.astralog.core;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The lines of an agent that never change, so a voice server can speak them once and the phone can play them with no
 * connection: greeting and fallback without live placeholders, and every response of every skill that has none.
 */
public final class PhrasePlan {
    private PhrasePlan() {}

    public static Set<String> staticLines(Agent agent) {
        Set<String> out = new LinkedHashSet<String>();
        java.util.Map<String, String> fixed = new java.util.HashMap<String, String>();
        fixed.put("agent", agent.name);
        java.util.Collection<String> fixedNames = fixed.keySet();
        addIfFixed(out, agent.greeting, fixed, fixedNames);
        addIfFixed(out, agent.fallback, fixed, fixedNames);
        for (Skill s : agent.skills) {
            if (!s.enabled) continue;
            for (String r : s.responses) addIfFixed(out, r, fixed, fixedNames);
        }
        out.add("Time's up.");
        out.add("I couldn't work that out.");
        out.add("How long should the timer run?");
        out.add("There's nothing in the log for today yet.");
        return out;
    }

    private static void addIfFixed(Set<String> out, String t, java.util.Map<String, String> fixed,
            java.util.Collection<String> names) {
        if (Text.isBlank(t) || !Templates.onlyUses(t, names)) return;
        out.add(Templates.fill(t, fixed));
    }

    /** The cache key of a spoken line for one voice: lines that read the same share audio. */
    public static String key(String voiceId, String language, String line) {
        String norm = voiceId + "|" + language + "|" + Text.normalize(line);
        return Integer.toHexString(norm.hashCode()) + "-" + Long.toHexString(fnv64(norm));
    }

    static long fnv64(String s) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 0x100000001b3L;
        }
        return h;
    }
}
