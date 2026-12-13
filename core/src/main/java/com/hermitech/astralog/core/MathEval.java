package com.hermitech.astralog.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out a spoken sum: "twelve times seven", "15 % of 80", "2 plus 3 squared", "square root of 81".
 * Precedence: unary, power, times/divide, plus/minus. Throws IllegalArgumentException when it cannot.
 */
public final class MathEval {
    private final List<String> tok = new ArrayList<String>();
    private int pos;

    private MathEval(String spoken) {
        String s = " " + spoken.toLowerCase(java.util.Locale.ROOT) + " ";
        String[][] words = {
                {"multiplied by", "*"}, {"divided by", "/"}, {"over", "/"}, {"times", "*"}, {"x", "*"},
                {"plus", "+"}, {"add", "+"}, {"minus", "-"}, {"less", "-"}, {"to the power of", "^"},
                {"squared", "^ 2"}, {"cubed", "^ 3"}, {"percent of", "% *"}, {"percent", "%"},
                {"square root of", "sqrt"}, {"root of", "sqrt"}, {"the", ""}, {"what is", ""}, {"whats", ""},
                {"open bracket", "("}, {"close bracket", ")"}, {"negative", "neg"}};
        for (String[] w : words) s = s.replace(" " + w[0] + " ", " " + w[1] + " ");
        s = s.replace("×", "*").replace("÷", "/").replace("%", " % ").replace(",", "");
        for (String op : new String[] {"*", "/", "+", "-", "^", "(", ")"}) s = s.replace(op, " " + op + " ");
        List<String> raw = new ArrayList<String>();
        for (String t : s.trim().split("\\s+")) if (!t.isEmpty()) raw.add(t);
        // Merge runs of number words into one number token.
        StringBuilder words2 = new StringBuilder();
        for (String t : raw) {
            boolean op = "*/+-^()%".contains(t) && t.length() == 1 || "sqrt".equals(t) || "neg".equals(t);
            if (op) {
                flushWords(words2);
                tok.add(t);
            } else {
                if (words2.length() > 0) words2.append(' ');
                words2.append(t);
            }
        }
        flushWords(words2);
    }

    private void flushWords(StringBuilder w) {
        if (w.length() == 0) return;
        Double v = Numbers.parse(w.toString());
        if (v == null) throw new IllegalArgumentException("not a number: " + w);
        tok.add(Double.toString(v));
        w.setLength(0);
    }

    public static double eval(String spoken) {
        MathEval m = new MathEval(spoken);
        if (m.tok.isEmpty()) throw new IllegalArgumentException("nothing to calculate");
        double v = m.sum();
        if (m.pos != m.tok.size()) throw new IllegalArgumentException("unexpected " + m.tok.get(m.pos));
        return v;
    }

    private String peek() {
        return pos < tok.size() ? tok.get(pos) : null;
    }

    private double sum() {
        double v = product();
        while ("+".equals(peek()) || "-".equals(peek())) {
            String op = tok.get(pos++);
            double r = product();
            v = "+".equals(op) ? v + r : v - r;
        }
        return v;
    }

    private double product() {
        double v = power();
        while ("*".equals(peek()) || "/".equals(peek())) {
            String op = tok.get(pos++);
            double r = power();
            if ("/".equals(op) && r == 0) throw new IllegalArgumentException("division by zero");
            v = "*".equals(op) ? v * r : v / r;
        }
        return v;
    }

    private double power() {
        double v = unary();
        if ("^".equals(peek())) {
            pos++;
            v = Math.pow(v, power());
        }
        return v;
    }

    private double unary() {
        String t = peek();
        if ("-".equals(t) || "neg".equals(t)) {
            pos++;
            return -unary();
        }
        if ("sqrt".equals(t)) {
            pos++;
            double v = unary();
            if (v < 0) throw new IllegalArgumentException("root of a negative number");
            return Math.sqrt(v);
        }
        return percent();
    }

    private double percent() {
        double v = atom();
        while ("%".equals(peek())) {
            pos++;
            v = v / 100.0;
        }
        return v;
    }

    private double atom() {
        String t = peek();
        if (t == null) throw new IllegalArgumentException("unfinished sum");
        if ("(".equals(t)) {
            pos++;
            double v = sum();
            if (!")".equals(peek())) throw new IllegalArgumentException("missing close bracket");
            pos++;
            return v;
        }
        try {
            double v = Double.parseDouble(t);
            pos++;
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("unexpected " + t);
        }
    }
}
