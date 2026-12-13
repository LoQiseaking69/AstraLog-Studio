package com.hermitech.astralog.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PatternMatcherTest {
    @Test
    public void exactLiteralScoresOne() {
        PatternMatcher.Match m = new PatternMatcher("what time is it").match("What time is it?");
        assertNotNull(m);
        assertEquals(1.0, m.score, 1e-9);
    }

    @Test
    public void trailingSlotTakesTheRest() {
        PatternMatcher.Match m = new PatternMatcher("log {text}").match("log fed the cat at noon");
        assertEquals("fed the cat at noon", m.slots.get("text"));
    }

    @Test
    public void numberSlotsAndExtraWords() {
        PatternMatcher.Match m = new PatternMatcher("set a timer for {amount:number} {unit}")
                .match("hey could you set a timer for twenty five minutes");
        assertNotNull(m);
        assertEquals("twenty five", m.slots.get("amount"));
        assertEquals("minutes", m.slots.get("unit"));
        assertTrue(m.score < 1.0 && m.score > 0.6);
    }

    @Test
    public void numberSlotRejectsWords() {
        assertNull(new PatternMatcher("timer for {amount:number} {unit}").match("timer for lunch break"));
    }

    @Test
    public void toleratesOneTypoInLongWords() {
        assertNotNull(new PatternMatcher("remember that {text}").match("remeber that the keys are in the drawer"));
        assertNull(new PatternMatcher("log {text}").match("dog walked"));
    }

    @Test
    public void middleSlotIsShortestThatFits() {
        PatternMatcher.Match m = new PatternMatcher("move {thing} to {place}").match("move the red box to the attic");
        assertEquals("the red box", m.slots.get("thing"));
        assertEquals("the attic", m.slots.get("place"));
    }
}
