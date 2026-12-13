package com.hermitech.astralog.core;

import java.util.Locale;

/**
 * Keeps the voice server on the local network: the app talks only to loopback, private, link-local and
 * carrier-grade NAT (Tailscale) addresses, so recordings and text never go to the internet.
 */
public final class NetGuard {
    private NetGuard() {}

    /** Checks the raw address bytes (4 for IPv4, 16 for IPv6). */
    public static boolean isLocal(byte[] ip) {
        if (ip == null) return false;
        if (ip.length == 4) {
            int a = ip[0] & 0xFF, b = ip[1] & 0xFF;
            return a == 10 || a == 127 || (a == 172 && b >= 16 && b <= 31) || (a == 192 && b == 168)
                    || (a == 169 && b == 254) || (a == 100 && b >= 64 && b <= 127);
        }
        if (ip.length == 16) {
            boolean loop = true;
            for (int i = 0; i < 15; i++) if (ip[i] != 0) loop = false;
            if (loop && ip[15] == 1) return true;
            int first = ip[0] & 0xFF, second = ip[1] & 0xFF;
            if ((first & 0xFE) == 0xFC) return true; // fc00::/7 unique local
            if (first == 0xFE && (second & 0xC0) == 0x80) return true; // fe80::/10 link local
            boolean mapped = true;
            for (int i = 0; i < 10; i++) if (ip[i] != 0) mapped = false;
            if (mapped && (ip[10] & 0xFF) == 0xFF && (ip[11] & 0xFF) == 0xFF) {
                return isLocal(new byte[] {ip[12], ip[13], ip[14], ip[15]});
            }
        }
        return false;
    }

    /** A dotted IPv4 literal as bytes, or null. */
    public static byte[] parseIpv4(String host) {
        String[] p = host.trim().split("\\.");
        if (p.length != 4) return null;
        byte[] out = new byte[4];
        for (int i = 0; i < 4; i++) {
            try {
                if (p[i].isEmpty() || p[i].length() > 3) return null;
                int v = Integer.parseInt(p[i]);
                if (v < 0 || v > 255) return null;
                out[i] = (byte) v;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return out;
    }

    /** Host names that only resolve on the local network, before resolving them. */
    public static boolean isLocalName(String host) {
        String h = host.trim().toLowerCase(Locale.ROOT);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        return "localhost".equals(h) || h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home.arpa")
                || h.endsWith(".internal") || h.endsWith(".ts.net") || h.indexOf('.') < 0 && !h.isEmpty();
    }

    /** "192.168.1.20", "192.168.1.20:8765", "http://pc.local:8765/" to a base URL, or null when not usable. */
    public static String baseUrl(String input, int defaultPort) {
        if (input == null) return null;
        String s = input.trim();
        if (s.isEmpty()) return null;
        if (s.startsWith("https://")) return null; // the voice server speaks plain HTTP on the LAN
        if (s.startsWith("http://")) s = s.substring(7);
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        String host = s;
        int port = defaultPort;
        if (s.startsWith("[")) {
            int close = s.indexOf(']');
            if (close < 0) return null;
            host = s.substring(1, close);
            String rest = s.substring(close + 1);
            if (rest.startsWith(":")) port = port(rest.substring(1));
        } else {
            int colon = s.lastIndexOf(':');
            if (colon >= 0 && s.indexOf(':') == colon) {
                host = s.substring(0, colon);
                port = port(s.substring(colon + 1));
            }
        }
        if (port <= 0 || host.isEmpty()) return null;
        boolean v6 = host.indexOf(':') >= 0;
        return "http://" + (v6 ? "[" + host + "]" : host) + ":" + port;
    }

    public static String hostOf(String baseUrl) {
        String s = baseUrl.substring("http://".length());
        if (s.startsWith("[")) return s.substring(1, s.indexOf(']'));
        return s.substring(0, s.lastIndexOf(':'));
    }

    private static int port(String s) {
        try {
            int p = Integer.parseInt(s.trim());
            return p > 0 && p < 65536 ? p : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
