package com.hermitech.astralog.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads numbers said in digits or English words ("twenty five", "a hundred and ten", "2.5"). */
public final class Numbers {
    private Numbers() {}

    private static final Map<String, Integer> SMALL = new HashMap<String, Integer>();
    private static final Map<String, Integer> SCALE = new HashMap<String, Integer>();

    static {
        String[] units = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
                "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
        for (int i = 0; i < units.length; i++) SMALL.put(units[i], i);
        String[] tens = {"twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
        for (int i = 0; i < tens.length; i++) SMALL.put(tens[i], 20 + 10 * i);
        SMALL.put("a", 1);
        SMALL.put("an", 1);
        SMALL.put("oh", 0);
        SCALE.put("hundred", 100);
        SCALE.put("thousand", 1000);
        SCALE.put("million", 1000000);
    }

    /** The number the whole phrase says, or null when it is not a number. */
    public static Double parse(String phrase) {
        List<String> t = Text.tokens(phrase);
        if (t.isEmpty()) return null;
        if (t.size() == 1) {
            String s = t.get(0);
            try {
                return Double.valueOf(s);
            } catch (NumberFormatException ignored) {
                // fall through to words
            }
        }
        if (t.size() == 2 && "half".equals(t.get(1)) && ("a".equals(t.get(0)) || "one".equals(t.get(0)))) return 0.5;
        long total = 0, current = 0;
        boolean any = false;
        Double fraction = null;
        for (int i = 0; i < t.size(); i++) {
            String w = t.get(i);
            if ("and".equals(w) && any) continue;
            if ("point".equals(w) && any && i + 1 < t.size()) {
                StringBuilder digits = new StringBuilder();
                for (int j = i + 1; j < t.size(); j++) {
                    Integer d = SMALL.get(t.get(j));
                    if (d == null || d > 9) return null;
                    digits.append(d);
                }
                fraction = Double.valueOf("0." + digits);
                break;
            }
            Integer small = SMALL.get(w);
            if (small != null) {
                if (("a".equals(w) || "an".equals(w)) && (i + 1 >= t.size() || !SCALE.containsKey(t.get(i + 1)))) {
                    return null;
                }
                current += small;
                any = true;
                continue;
            }
            Integer scale = SCALE.get(w);
            if (scale != null && any) {
                if (scale == 100) {
                    current = (current == 0 ? 1 : current) * 100;
                } else {
                    total += (current == 0 ? 1 : current) * scale;
                    current = 0;
                }
                continue;
            }
            try {
                current += Long.parseLong(w);
                any = true;
                continue;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        if (!any) return null;
        double v = total + current;
        if (fraction != null) v += fraction;
        return v;
    }

    /** "5" for 5.0, "2.5" for 2.5, at most four decimals. */
    public static String format(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "not a number";
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return Long.toString((long) v);
        String s = String.format(java.util.Locale.ROOT, "%.4f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }
}
