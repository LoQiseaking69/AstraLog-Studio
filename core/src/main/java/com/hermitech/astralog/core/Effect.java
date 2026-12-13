package com.hermitech.astralog.core;

/** Something the app does after an answer, besides speaking it. */
public final class Effect {
    public enum Kind { NONE, LOGGED, TIMER, END_CONVERSATION }

    public static final Effect NONE = new Effect(Kind.NONE, 0, null);

    public final Kind kind;
    /** Timer length in seconds. */
    public final long seconds;
    /** The entry a LOG skill saved. */
    public final LogEntry entry;

    public Effect(Kind kind, long seconds, LogEntry entry) {
        this.kind = kind;
        this.seconds = seconds;
        this.entry = entry;
    }
}
