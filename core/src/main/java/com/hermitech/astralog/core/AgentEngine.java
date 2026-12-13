package com.hermitech.astralog.core;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;

/** Runs an agent: picks the skill whose trigger fits best, does its action and fills a response. Fully offline. */
public final class AgentEngine {
    private final LogBook log;
    private final TimeZone zone;
    private final Random random;
    private String lastReply = "";

    public AgentEngine(LogBook log, TimeZone zone, Random random) {
        this.log = log;
        this.zone = zone;
        this.random = random;
    }

    public String lastReply() {
        return lastReply;
    }

    public String greeting(Agent agent, long now) {
        String g = Templates.fill(agent.greeting, base(agent, now));
        lastReply = g;
        return g;
    }

    /** Every skill whose trigger fits, best first; only those that pass the agent's threshold. */
    public List<Scored> ranked(Agent agent, String sentence) {
        List<Scored> out = new ArrayList<Scored>();
        for (Skill s : agent.skills) {
            if (!s.enabled) continue;
            Scored mine = null;
            for (String t : s.triggers) {
                PatternMatcher.Match m = new PatternMatcher(t).match(sentence);
                if (m == null || m.score < agent.threshold) continue;
                if (mine == null || m.beats(mine.match)) mine = new Scored(s, t, m);
            }
            if (mine != null) out.add(mine);
        }
        Collections.sort(out, new Comparator<Scored>() {
            @Override
            public int compare(Scored a, Scored b) {
                return a.match.beats(b.match) ? -1 : b.match.beats(a.match) ? 1 : 0;
            }
        });
        return out;
    }

    /** The best skill for the sentence; null when none passes the agent's threshold. */
    public Scored best(Agent agent, String sentence) {
        List<Scored> r = ranked(agent, sentence);
        return r.isEmpty() ? null : r.get(0);
    }

    public static final class Scored {
        public final Skill skill;
        public final String trigger;
        public final PatternMatcher.Match match;

        Scored(Skill skill, String trigger, PatternMatcher.Match match) {
            this.skill = skill;
            this.trigger = trigger;
            this.match = match;
        }
    }

    public Reply respond(Agent agent, String sentence, long now) {
        if (Text.isBlank(sentence)) return remember(new Reply(Templates.fill(agent.fallback, base(agent, now)), null, 0, null, null));
        Scored best = null;
        for (Scored candidate : ranked(agent, sentence)) {
            // A sum that does not work out is not a sum: let the next skill have the sentence.
            if (candidate.skill.action == Action.MATH && !computes(candidate, sentence)) continue;
            best = candidate;
            break;
        }
        if (best == null) {
            return remember(new Reply(Templates.fill(agent.fallback, base(agent, now)), null, 0, null, null));
        }
        Skill skill = best.skill;
        Map<String, String> values = base(agent, now);
        values.putAll(best.match.slots);
        values.put("heard", sentence.trim());
        Effect effect = Effect.NONE;
        String override = null;
        switch (skill.action) {
            case LOG: {
                String text = best.match.raw.get("text");
                if (Text.isBlank(text)) text = sentence.trim();
                text = capitalize(text.trim());
                LogEntry e = log.add(new LogEntry(now, text, agent.id));
                values.put("text", text);
                values.put("count", Integer.toString(log.size()));
                effect = new Effect(Effect.Kind.LOGGED, 0, e);
                break;
            }
            case RECALL: {
                List<LogEntry> today = log.onDay(now, zone);
                values.put("count", Integer.toString(today.size()));
                if (today.isEmpty()) {
                    override = "There's nothing in the log for today yet.";
                } else {
                    SimpleDateFormat f = timeFormat();
                    StringBuilder b = new StringBuilder();
                    int from = Math.max(0, today.size() - 5);
                    for (int i = from; i < today.size(); i++) {
                        LogEntry e = today.get(i);
                        b.append(" At ").append(f.format(new Date(e.time))).append(", ").append(trimEnd(e.text)).append('.');
                    }
                    values.put("entries", b.toString().trim());
                    if (today.size() > 5) values.put("entries", "The latest five." + " " + b.toString().trim());
                }
                break;
            }
            case LOG_STATUS: {
                values.put("count", Integer.toString(log.size()));
                LogEntry last = log.latest();
                values.put("latest", last == null ? "nothing yet" : trimEnd(last.text));
                break;
            }
            case MATH: {
                String expr = best.match.slots.get("expr");
                if (Text.isBlank(expr)) expr = sentence;
                try {
                    values.put("result", Numbers.format(MathEval.eval(expr)));
                } catch (IllegalArgumentException ex) {
                    override = "I couldn't work that out.";
                }
                break;
            }
            case TIMER: {
                long seconds = timerSeconds(best.match.slots);
                if (seconds <= 0) {
                    override = "How long should the timer run?";
                } else {
                    values.put("duration", duration(seconds));
                    effect = new Effect(Effect.Kind.TIMER, seconds, null);
                }
                break;
            }
            case REPEAT:
                override = lastReply.isEmpty() ? "I haven't said anything yet." : lastReply;
                break;
            case HELP:
                values.put("skills", skillList(agent));
                break;
            case GOODBYE:
                effect = new Effect(Effect.Kind.END_CONVERSATION, 0, null);
                break;
            default:
                break;
        }
        String text = override != null ? override : pick(skill, values);
        if (Text.isBlank(text)) text = defaultLine(skill.action, values);
        Reply r = new Reply(text, skill, best.match.score, best.match.slots, effect);
        if (skill.action == Action.REPEAT) return r;
        return remember(r);
    }

    private static boolean computes(Scored s, String sentence) {
        String expr = s.match.slots.get("expr");
        try {
            MathEval.eval(Text.isBlank(expr) ? sentence : expr);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private Reply remember(Reply r) {
        lastReply = r.text;
        return r;
    }

    private String pick(Skill skill, Map<String, String> values) {
        if (skill.responses.isEmpty()) return "";
        String t = skill.responses.get(random.nextInt(skill.responses.size()));
        return Templates.fill(t, values);
    }

    private static String defaultLine(Action a, Map<String, String> v) {
        switch (a) {
            case LOG: return "Logged.";
            case RECALL: return "Today: " + v.get("entries");
            case LOG_STATUS: return "The log has " + v.get("count") + " entries.";
            case TIME: return "It's " + v.get("time") + ".";
            case DATE: return "Today is " + v.get("date") + ".";
            case MATH: return "That's " + v.get("result") + ".";
            case TIMER: return "Timer set for " + v.get("duration") + ".";
            case HELP: return "I can " + v.get("skills") + ".";
            case GOODBYE: return "Goodbye.";
            default: return "Okay.";
        }
    }

    private Map<String, String> base(Agent agent, long now) {
        Map<String, String> v = new HashMap<String, String>();
        v.put("agent", agent.name);
        v.put("time", timeFormat().format(new Date(now)));
        SimpleDateFormat d = new SimpleDateFormat("EEEE, MMMM d", Locale.US);
        d.setTimeZone(zone);
        v.put("date", d.format(new Date(now)));
        v.put("count", Integer.toString(log.size()));
        return v;
    }

    private SimpleDateFormat timeFormat() {
        SimpleDateFormat f = new SimpleDateFormat("h:mm a", Locale.US);
        f.setTimeZone(zone);
        return f;
    }

    static long timerSeconds(Map<String, String> slots) {
        String amount = slots.get("amount");
        if (amount == null) amount = slots.get("minutes");
        Double n = amount == null ? null : Numbers.parse(amount);
        if (n == null || n <= 0) return 0;
        String unit = slots.get("unit");
        if (unit == null) unit = slots.containsKey("minutes") ? "minutes" : "minutes";
        unit = Text.normalize(unit);
        double mult = 60;
        if (unit.startsWith("sec")) mult = 1;
        else if (unit.startsWith("hour") || unit.startsWith("hr")) mult = 3600;
        long s = Math.round(n * mult);
        return Math.min(s, 24L * 3600);
    }

    static String duration(long seconds) {
        long h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60;
        StringBuilder b = new StringBuilder();
        if (h > 0) b.append(h).append(h == 1 ? " hour" : " hours");
        if (m > 0) b.append(b.length() > 0 ? " " : "").append(m).append(m == 1 ? " minute" : " minutes");
        if (s > 0) b.append(b.length() > 0 ? " " : "").append(s).append(s == 1 ? " second" : " seconds");
        return b.toString();
    }

    private static String skillList(Agent agent) {
        StringBuilder b = new StringBuilder();
        int n = 0, total = 0;
        for (Skill s : agent.skills) if (s.enabled) total++;
        for (Skill s : agent.skills) {
            if (!s.enabled) continue;
            n++;
            if (b.length() > 0) b.append(n == total ? ", and " : ", ");
            b.append(s.name.toLowerCase(Locale.ROOT));
        }
        return b.length() == 0 ? "nothing yet" : b.toString();
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String trimEnd(String s) {
        String t = s.trim();
        while (t.endsWith(".") || t.endsWith("!")) t = t.substring(0, t.length() - 1);
        return t;
    }
}
