package com.hermitech.astralog.core;

import java.util.Collections;
import java.util.Map;

/** What an agent answers to one sentence. */
public final class Reply {
    public final String text;
    /** The skill that answered, or null for the fallback. */
    public final Skill skill;
    public final double score;
    public final Map<String, String> slots;
    public final Effect effect;

    public Reply(String text, Skill skill, double score, Map<String, String> slots, Effect effect) {
        this.text = text;
        this.skill = skill;
        this.score = score;
        this.slots = slots == null ? Collections.<String, String>emptyMap() : slots;
        this.effect = effect == null ? Effect.NONE : effect;
    }

    public boolean understood() {
        return skill != null;
    }
}
