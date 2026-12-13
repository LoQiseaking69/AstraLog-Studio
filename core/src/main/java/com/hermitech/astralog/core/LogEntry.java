package com.hermitech.astralog.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One spoken log entry. */
public final class LogEntry {
    public String id = UUID.randomUUID().toString();
    public long time;
    public String text;
    public String agentId = "";
    public final List<String> tags = new ArrayList<String>();

    public LogEntry() {}

    public LogEntry(long time, String text, String agentId) {
        this.time = time;
        this.text = text;
        this.agentId = agentId == null ? "" : agentId;
        tags.addAll(LogBook.tagsOf(text));
    }
}
