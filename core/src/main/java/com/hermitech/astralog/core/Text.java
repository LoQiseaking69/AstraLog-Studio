package com.hermitech.astralog.core;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Text helpers shared by the matcher and the phrase cache. */
public final class Text {
    private Text() {}

    /** Lower case, accents kept, punctuation turned into spaces, runs of spaces collapsed. */
    public static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder b = new StringBuilder(n.length());
        boolean space = false;
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            boolean keep = Character.isLetterOrDigit(c) || c == '\'' || c == '.' && i > 0 && i + 1 < n.length()
                    && Character.isDigit(n.charAt(i - 1)) && Character.isDigit(n.charAt(i + 1));
            if (keep) {
                if (c == '\'') continue; // "what's" -> "whats"
                b.append(c);
                space = false;
            } else if (!space && b.length() > 0) {
                b.append(' ');
                space = true;
            }
        }
        int end = b.length();
        while (end > 0 && b.charAt(end - 1) == ' ') end--;
        return b.substring(0, end);
    }

    public static List<String> tokens(String s) {
        List<String> out = new ArrayList<String>();
        String n = normalize(s);
        if (n.isEmpty()) return out;
        for (String t : n.split(" ")) if (!t.isEmpty()) out.add(t);
        return out;
    }

    /** Normalized words of a sentence, each with the index of the whitespace-separated original word it came from. */
    public static final class Words {
        public final List<String> words = new ArrayList<String>();
        public final List<Integer> origin = new ArrayList<Integer>();
        public final String[] raw;

        Words(String sentence) {
            String t = sentence == null ? "" : sentence.trim();
            raw = t.isEmpty() ? new String[0] : t.split("\\s+");
            for (int i = 0; i < raw.length; i++) {
                for (String w : tokens(raw[i])) {
                    words.add(w);
                    origin.add(i);
                }
            }
        }

        /** The original text behind normalized words [from, to). */
        public String original(int from, int to) {
            if (from >= to) return "";
            int a = origin.get(from), b = origin.get(to - 1);
            StringBuilder out = new StringBuilder();
            for (int i = a; i <= b; i++) {
                if (out.length() > 0) out.append(' ');
                out.append(raw[i]);
            }
            return out.toString();
        }
    }

    public static Words words(String sentence) {
        return new Words(sentence);
    }

    public static String join(List<String> tokens, int from, int to) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (b.length() > 0) b.append(' ');
            b.append(tokens.get(i));
        }
        return b.toString();
    }

    /** Levenshtein distance, stopping early once it passes max. */
    public static int distance(String a, String b, int max) {
        int la = a.length(), lb = b.length();
        if (Math.abs(la - lb) > max) return max + 1;
        int[] prev = new int[lb + 1], cur = new int[lb + 1];
        for (int j = 0; j <= lb; j++) prev[j] = j;
        for (int i = 1; i <= la; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= lb; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                rowMin = Math.min(rowMin, cur[j]);
            }
            if (rowMin > max) return max + 1;
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[lb];
    }

    /** Two spoken words are the same when equal, or one edit apart for words of five letters or more. */
    public static boolean sameWord(String heard, String expected) {
        if (heard.equals(expected)) return true;
        if (expected.length() < 5 || heard.length() < 5) return false;
        return distance(heard, expected, 1) <= 1;
    }

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
