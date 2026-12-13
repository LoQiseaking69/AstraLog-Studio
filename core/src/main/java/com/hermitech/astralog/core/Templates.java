package com.hermitech.astralog.core;

import java.util.Map;

/** Fills {name} placeholders. Unknown placeholders are left out, never read aloud as braces. */
public final class Templates {
    private Templates() {}

    public static String fill(String template, Map<String, String> values) {
        if (template == null) return "";
        StringBuilder b = new StringBuilder(template.length() + 32);
        int i = 0;
        while (i < template.length()) {
            char c = template.charAt(i);
            int end = c == '{' ? template.indexOf('}', i) : -1;
            if (end > i) {
                String key = template.substring(i + 1, end).trim().toLowerCase(java.util.Locale.ROOT);
                int colon = key.indexOf(':');
                if (colon >= 0) key = key.substring(0, colon);
                String v = values.get(key);
                if (v != null) b.append(v);
                i = end + 1;
            } else {
                b.append(c);
                i++;
            }
        }
        return b.toString().replaceAll("\\s{2,}", " ").replaceAll("\\s+([,.!?])", "$1").trim();
    }

    /** True when the template has no placeholder, so its audio can be made ahead of time. */
    public static boolean isStatic(String template) {
        return template != null && template.indexOf('{') < 0;
    }

    /** True when every placeholder is one of the given names. */
    public static boolean onlyUses(String template, java.util.Collection<String> names) {
        int i = template.indexOf('{');
        while (i >= 0) {
            int end = template.indexOf('}', i);
            if (end < 0) return true;
            String key = template.substring(i + 1, end).trim().toLowerCase(java.util.Locale.ROOT);
            if (!names.contains(key)) return false;
            i = template.indexOf('{', end);
        }
        return true;
    }
}
