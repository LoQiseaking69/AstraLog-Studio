package com.hermitech.astralog.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Matches a heard sentence against a trigger such as {@code "set a timer for {amount:number} {unit}"}.
 *
 * <p>Literal words must appear in order; a slot takes one or more words. Words heard before or after the trigger are
 * allowed but lower the score, so "hey could you set a timer for five minutes please" still matches. A slot typed
 * {@code :number} only takes words that read as a number. Words of five letters or more may be one edit off, since
 * speech recognition misspells.
 */
public final class PatternMatcher {

    public static final class Match {
        public final double score;
        /** Slot values as normalized words. */
        public final Map<String, String> slots;
        /** Slot values as they were said or typed, punctuation and case kept. */
        public final Map<String, String> raw;
        /** Literal words of the trigger, used to break ties in favour of the more specific trigger. */
        public final int literals;

        Match(double score, Map<String, String> slots, Map<String, String> raw, int literals) {
            this.score = score;
            this.slots = slots;
            this.raw = raw;
            this.literals = literals;
        }

        public boolean beats(Match other) {
            if (other == null) return true;
            if (Math.abs(score - other.score) > 1e-9) return score > other.score;
            return literals > other.literals;
        }
    }

    private static final class Part {
        final String word; // literal, or null for a slot
        final String slot;
        final boolean number;

        Part(String word, String slot, boolean number) {
            this.word = word;
            this.slot = slot;
            this.number = number;
        }
    }

    private final List<Part> parts = new ArrayList<Part>();
    private final int literals;

    public PatternMatcher(String pattern) {
        int lit = 0;
        StringBuilder text = new StringBuilder();
        int i = 0;
        while (i < pattern.length()) {
            char c = pattern.charAt(i);
            if (c == '{') {
                int end = pattern.indexOf('}', i);
                if (end < 0) {
                    text.append(pattern.substring(i));
                    break;
                }
                lit += flush(text);
                String spec = pattern.substring(i + 1, end).trim();
                String name = spec;
                boolean number = false;
                int colon = spec.indexOf(':');
                if (colon >= 0) {
                    name = spec.substring(0, colon).trim();
                    number = "number".equalsIgnoreCase(spec.substring(colon + 1).trim());
                }
                if (name.isEmpty()) name = "slot" + parts.size();
                parts.add(new Part(null, name.toLowerCase(java.util.Locale.ROOT), number));
                i = end + 1;
            } else {
                text.append(c);
                i++;
            }
        }
        lit += flush(text);
        literals = lit;
    }

    private int flush(StringBuilder text) {
        int n = 0;
        for (String w : Text.tokens(text.toString())) {
            parts.add(new Part(w, null, false));
            n++;
        }
        text.setLength(0);
        return n;
    }

    public boolean isEmpty() {
        return parts.isEmpty();
    }

    /** The best match of the pattern in the sentence, or null. */
    public Match match(String sentence) {
        Text.Words said = Text.words(sentence);
        List<String> words = said.words;
        if (parts.isEmpty() || words.isEmpty()) return null;
        Match best = null;
        for (int start = 0; start < words.size(); start++) {
            Map<String, String> slots = new LinkedHashMap<String, String>();
            Map<String, int[]> spans = new LinkedHashMap<String, int[]>();
            int[] end = new int[1];
            if (matchAt(words, start, 0, slots, spans, end)) {
                int extra = start + (words.size() - end[0]);
                int slotWords = 0;
                for (String v : slots.values()) slotWords += Text.tokens(v).size();
                double covered = literals + slotWords;
                double score = covered / (covered + extra * 0.6);
                if (literals == 0) score *= 0.5; // a bare slot matches anything
                Map<String, String> raw = new LinkedHashMap<String, String>();
                for (Map.Entry<String, int[]> e : spans.entrySet()) {
                    raw.put(e.getKey(), said.original(e.getValue()[0], e.getValue()[1]));
                }
                if (best == null || score > best.score) best = new Match(score, slots, raw, literals);
                if (extra == 0) break;
            }
        }
        return best;
    }

    private boolean matchAt(List<String> words, int wi, int pi, Map<String, String> slots, Map<String, int[]> spans,
            int[] end) {
        if (pi == parts.size()) {
            end[0] = wi;
            return true;
        }
        Part p = parts.get(pi);
        if (p.word != null) {
            if (wi < words.size() && Text.sameWord(words.get(wi), p.word)) {
                return matchAt(words, wi + 1, pi + 1, slots, spans, end);
            }
            return false;
        }
        boolean last = pi == parts.size() - 1;
        // A slot at the end, or a number, takes as much as it can; any other slot the shortest run that fits.
        boolean greedy = last || p.number;
        int n = words.size() - wi;
        for (int k = 1; k <= n; k++) {
            int stop = greedy ? words.size() - k + 1 : wi + k;
            String value = Text.join(words, wi, stop);
            if (p.number && Numbers.parse(value) == null) continue;
            slots.put(p.slot, value);
            spans.put(p.slot, new int[] {wi, stop});
            if (matchAt(words, stop, pi + 1, slots, spans, end)) return true;
            slots.remove(p.slot);
            spans.remove(p.slot);
        }
        return false;
    }
}
