package com.hermitech.astralog.core;

/** What a skill does besides answering. */
public enum Action {
    /** Only speaks one of its responses. */
    SAY("Say a response"),
    /** Saves the {text} slot (or the whole sentence) as a log entry. */
    LOG("Save a log entry"),
    /** Reads back today's log entries. */
    RECALL("Read today's log"),
    /** Says how many entries the log holds and the latest one. */
    LOG_STATUS("Log summary"),
    /** {time} is the current time. */
    TIME("Tell the time"),
    /** {date} is today's date. */
    DATE("Tell the date"),
    /** Works out the {expr} slot; {result} is the answer. */
    MATH("Calculate"),
    /** Starts a timer from {amount} and {unit}; {duration} reads it back. */
    TIMER("Start a timer"),
    /** Says the last answer again. */
    REPEAT("Repeat the last answer"),
    /** Lists the agent's skills. */
    HELP("List skills"),
    /** Stops listening after this answer. */
    GOODBYE("End the conversation");

    public final String label;

    Action(String label) {
        this.label = label;
    }

    public static Action parse(String s) {
        if (s != null) {
            for (Action a : values()) if (a.name().equalsIgnoreCase(s.trim())) return a;
        }
        return SAY;
    }
}
