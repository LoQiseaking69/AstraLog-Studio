package com.hermitech.astralog.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Calendar;
import java.util.Random;
import java.util.TimeZone;

import org.junit.Before;
import org.junit.Test;

public class AgentEngineTest {
    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private LogBook log;
    private AgentEngine engine;
    private Agent astra;
    private long now;

    @Before
    public void setUp() {
        log = new LogBook();
        engine = new AgentEngine(log, UTC, new Random(7));
        astra = Defaults.astra();
        Calendar c = Calendar.getInstance(UTC);
        c.clear();
        c.set(2026, Calendar.DECEMBER, 13, 18, 5, 0);
        now = c.getTimeInMillis();
    }

    @Test
    public void logsAndRecalls() {
        Reply r = engine.respond(astra, "log fed the cat", now);
        assertEquals(Action.LOG, r.skill.action);
        assertEquals(Effect.Kind.LOGGED, r.effect.kind);
        assertEquals("Fed the cat", log.latest().text);
        engine.respond(astra, "note called mom #family", now + 1000);
        assertEquals("family", log.latest().tags.get(0));
        Reply recall = engine.respond(astra, "what did I log today", now + 2000);
        assertTrue(recall.text, recall.text.contains("Fed the cat"));
        assertTrue(recall.text, recall.text.contains("At 6:05 PM"));
    }

    @Test
    public void tellsTimeAndDate() {
        assertEquals("It's 6:05 PM.", engine.respond(astra, "what time is it", now).text);
        assertEquals("Today is Sunday, December 13.", engine.respond(astra, "what's the date", now).text);
    }

    @Test
    public void calculates() {
        Reply r = engine.respond(astra, "what is twelve times seven", now);
        assertEquals(Action.MATH, r.skill.action);
        assertTrue(r.text, r.text.contains("84"));
    }

    @Test
    public void startsTimers() {
        Reply r = engine.respond(astra, "set a timer for ten minutes please", now);
        assertEquals(Effect.Kind.TIMER, r.effect.kind);
        assertEquals(600, r.effect.seconds);
        assertTrue(r.text, r.text.contains("10 minutes"));
        Reply focus = engine.respond(Defaults.focus(), "start a 25 minute sprint", now);
        assertEquals(1500, focus.effect.seconds);
    }

    @Test
    public void repeatsTheLastAnswer() {
        String first = engine.respond(astra, "what time is it", now).text;
        assertEquals(first, engine.respond(astra, "say that again", now).text);
        assertEquals(first, engine.respond(astra, "say that again", now).text);
    }

    @Test
    public void fallsBackWhenNothingFits() {
        Reply r = engine.respond(astra, "purple monkey dishwasher", now);
        assertFalse(r.understood());
        assertEquals(Templates.fill(astra.fallback, new java.util.HashMap<String, String>()), r.text);
    }

    @Test
    public void helpListsEnabledSkills() {
        astra.skills.get(0).enabled = false;
        String help = engine.respond(astra, "what can you do", now).text;
        assertFalse(help, help.contains("log an entry"));
        assertTrue(help, help.contains("time"));
    }

    @Test
    public void goodbyeEndsConversation() {
        assertEquals(Effect.Kind.END_CONVERSATION, engine.respond(astra, "goodbye", now).effect.kind);
    }

    @Test
    public void durationsReadNaturally() {
        assertEquals("1 hour 30 minutes", AgentEngine.duration(5400));
        assertEquals("45 seconds", AgentEngine.duration(45));
    }
}
