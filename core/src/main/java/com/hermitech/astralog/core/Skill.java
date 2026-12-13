package com.hermitech.astralog.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One thing an agent understands: trigger phrases, the action it takes and the lines it may answer with. */
public final class Skill {
    public String id = UUID.randomUUID().toString();
    public String name = "New skill";
    public boolean enabled = true;
    public Action action = Action.SAY;
    public final List<String> triggers = new ArrayList<String>();
    public final List<String> responses = new ArrayList<String>();

    public Skill() {}

    public Skill(String name, Action action) {
        this.name = name;
        this.action = action;
    }

    public Skill trigger(String... t) {
        for (String s : t) triggers.add(s);
        return this;
    }

    public Skill respond(String... r) {
        for (String s : r) responses.add(s);
        return this;
    }

    public Skill copy() {
        Skill s = new Skill(name, action);
        s.enabled = enabled;
        s.triggers.addAll(triggers);
        s.responses.addAll(responses);
        return s;
    }
}
