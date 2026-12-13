package com.hermitech.astralog.core;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/** The voice log: entries newest last. Not thread-safe; the app touches it from the main thread. */
public final class LogBook {
    private final List<LogEntry> entries = new ArrayList<LogEntry>();

    public List<LogEntry> all() {
        return Collections.unmodifiableList(entries);
    }

    public int size() {
        return entries.size();
    }

    public LogEntry add(LogEntry e) {
        entries.add(e);
        Collections.sort(entries, new Comparator<LogEntry>() {
            @Override
            public int compare(LogEntry a, LogEntry b) {
                return a.time < b.time ? -1 : a.time == b.time ? 0 : 1;
            }
        });
        return e;
    }

    public boolean remove(String id) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id.equals(id)) {
                entries.remove(i);
                return true;
            }
        }
        return false;
    }

    public void clear() {
        entries.clear();
    }

    public LogEntry latest() {
        return entries.isEmpty() ? null : entries.get(entries.size() - 1);
    }

    /** Entries made on the same calendar day as {@code now} in {@code zone}. */
    public List<LogEntry> onDay(long now, TimeZone zone) {
        Calendar c = Calendar.getInstance(zone, Locale.ROOT);
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long start = c.getTimeInMillis();
        c.add(Calendar.DAY_OF_MONTH, 1);
        long end = c.getTimeInMillis();
        List<LogEntry> out = new ArrayList<LogEntry>();
        for (LogEntry e : entries) if (e.time >= start && e.time < end) out.add(e);
        return out;
    }

    /** Entries whose text or tags contain every word of the query. */
    public List<LogEntry> search(String query) {
        List<String> words = Text.tokens(query);
        List<LogEntry> out = new ArrayList<LogEntry>();
        for (LogEntry e : entries) {
            String hay = Text.normalize(e.text) + " " + Text.normalize(join(e.tags));
            boolean all = true;
            for (String w : words) {
                if (!hay.contains(w)) {
                    all = false;
                    break;
                }
            }
            if (all) out.add(e);
        }
        return out;
    }

    /** Words written or said as "hashtag work" / "#work". */
    public static Set<String> tagsOf(String text) {
        Set<String> tags = new LinkedHashSet<String>();
        if (text == null) return tags;
        String[] raw = text.split("\\s+");
        for (int i = 0; i < raw.length; i++) {
            String w = raw[i];
            if (w.startsWith("#") && w.length() > 1) {
                tags.add(Text.normalize(w.substring(1)));
            } else if ("hashtag".equalsIgnoreCase(w) && i + 1 < raw.length) {
                tags.add(Text.normalize(raw[i + 1]));
            }
        }
        tags.remove("");
        return tags;
    }

    /** The log as Markdown, one section per day. */
    public String toMarkdown(TimeZone zone) {
        SimpleDateFormat day = new SimpleDateFormat("EEEE d MMMM yyyy", Locale.US);
        SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.US);
        day.setTimeZone(zone);
        time.setTimeZone(zone);
        StringBuilder b = new StringBuilder("# AstraLog\n");
        String current = null;
        for (LogEntry e : entries) {
            String d = day.format(new Date(e.time));
            if (!d.equals(current)) {
                b.append("\n## ").append(d).append("\n\n");
                current = d;
            }
            b.append("- ").append(time.format(new Date(e.time))).append("  ").append(e.text.replace('\n', ' '));
            if (!e.tags.isEmpty()) b.append("  `").append(join(e.tags)).append('`');
            b.append('\n');
        }
        return b.toString();
    }

    private static String join(List<String> l) {
        StringBuilder b = new StringBuilder();
        for (String s : l) {
            if (b.length() > 0) b.append(' ');
            b.append('#').append(s);
        }
        return b.toString();
    }
}
