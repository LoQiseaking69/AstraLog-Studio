package com.hermitech.astralog.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class NumbersAndMathTest {
    @Test
    public void readsNumberWords() {
        assertEquals(25.0, Numbers.parse("twenty five"), 0);
        assertEquals(110.0, Numbers.parse("a hundred and ten"), 0);
        assertEquals(2500.0, Numbers.parse("two thousand five hundred"), 0);
        assertEquals(3.14, Numbers.parse("three point one four"), 1e-9);
        assertEquals(0.5, Numbers.parse("a half"), 0);
        assertEquals(42.0, Numbers.parse("42"), 0);
        assertNull(Numbers.parse("lunch"));
        assertNull(Numbers.parse("a"));
    }

    @Test
    public void formatsWithoutTrailingZeros() {
        assertEquals("5", Numbers.format(5.0));
        assertEquals("2.5", Numbers.format(2.5));
        assertEquals("0.3333", Numbers.format(1.0 / 3));
    }

    @Test
    public void spokenSums() {
        assertEquals(84, MathEval.eval("twelve times seven"), 1e-9);
        assertEquals(14, MathEval.eval("2 plus 3 times 4"), 1e-9);
        assertEquals(20, MathEval.eval("(2 + 3) * 4"), 1e-9);
        assertEquals(12, MathEval.eval("15 percent of 80"), 1e-9);
        assertEquals(9, MathEval.eval("square root of 81"), 1e-9);
        assertEquals(25, MathEval.eval("5 squared"), 1e-9);
        assertEquals(2.5, MathEval.eval("ten divided by four"), 1e-9);
        assertEquals(-3, MathEval.eval("negative three"), 1e-9);
    }

    @Test(expected = IllegalArgumentException.class)
    public void divisionByZeroFails() {
        MathEval.eval("one divided by zero");
    }

    @Test(expected = IllegalArgumentException.class)
    public void gibberishFails() {
        MathEval.eval("banana plus");
    }
}
