package com.hermitech.astralog;

import com.hermitech.astralog.core.NetGuard;
import com.hermitech.astralog.core.VoiceServer;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;

/**
 * Talks to a voice server on the local network: any server with an OpenAI-style {@code /v1/audio/speech} for
 * speaking, and a mimvox server's {@code /health}, {@code /rpc} and {@code /files} for the voice lab.
 * Every call runs on a background thread. Every address is checked: only local ones are used.
 */
public final class ServerClient {
    private static final int MAX_RESPONSE_BYTES = 32 * 1024 * 1024;
    private final String base;
    private final String token;

    public ServerClient(String base, String token) {
        this.base = base == null ? "" : base;
        this.token = token == null ? "" : token;
    }

    public boolean configured() {
        return !base.isEmpty();
    }

    /** Throws when the server's address is not on the local network. */
    private void checkLocal() throws IOException {
        if (base.isEmpty()) throw new IOException("Add your voice server's address in Voice Lab first.");
        String host = NetGuard.hostOf(base);
        InetAddress[] all = InetAddress.getAllByName(host);
        for (InetAddress a : all) {
            if (!NetGuard.isLocal(a.getAddress())) {
                throw new IOException(host + " is not on your local network, so AstraLog won't send anything there.");
            }
        }
    }

    private HttpURLConnection open(String path, String method, int timeoutMs) throws IOException {
        checkLocal();
        HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(5000);
        c.setReadTimeout(timeoutMs);
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setRequestProperty("Accept", "application/json, audio/wav, application/octet-stream");
        if (!token.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + token);
        return c;
    }

    private static byte[] body(HttpURLConnection c) throws IOException {
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        byte[] data = in == null ? new byte[0] : readAll(in);
        if (code >= 400) {
            throw new IOException(VoiceServer.errorMessage(new String(data, "UTF-8"), code));
        }
        if (code >= 300) throw new IOException("The server redirected (HTTP " + code + "); use its direct address.");
        return data;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_RESPONSE_BYTES) throw new IOException("Voice server response is too large.");
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private byte[] postJson(String path, String json, int timeoutMs) throws IOException {
        HttpURLConnection c = open(path, "POST", timeoutMs);
        try {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            byte[] b = json.getBytes("UTF-8");
            c.setFixedLengthStreamingMode(b.length);
            OutputStream out = c.getOutputStream();
            out.write(b);
            out.close();
            return body(c);
        } finally {
            c.disconnect();
        }
    }

    /** One line describing the server (GPU and engine version for mimvox). */
    public String health() throws IOException {
        HttpURLConnection c = open("/health", "GET", 15000);
        try {
            String s = new String(body(c), "UTF-8");
            String summary = VoiceServer.healthSummary(s);
            return summary == null ? "reachable" : summary;
        } finally {
            c.disconnect();
        }
    }

    public List<VoiceServer.Voice> voices() throws Exception {
        HttpURLConnection c = open("/v1/audio/voices", "GET", 20000);
        try {
            return VoiceServer.voices(new String(body(c), "UTF-8"));
        } finally {
            c.disconnect();
        }
    }

    /** WAV bytes of the line spoken in the voice. Long lines can take minutes on a CPU-only server. */
    public byte[] speech(String text, String voice, String language, float speed) throws Exception {
        return postJson("/v1/audio/speech", VoiceServer.speechRequest(text, voice, language, speed), 10 * 60 * 1000);
    }

    /** A mimvox engine method; returns its result object. */
    public JSONObject rpc(String method, JSONObject params) throws Exception {
        byte[] b = postJson("/rpc", VoiceServer.rpc(method, params), 120000);
        String s = new String(b, "UTF-8").trim();
        return s.isEmpty() ? new JSONObject() : new JSONObject(s);
    }

    /** Uploads a file to the server's upload folder; returns the server-side path to pass to methods. */
    public String upload(File file, String name) throws Exception {
        HttpURLConnection c = open("/files?name=" + URLEncoder.encode(name, "UTF-8"), "POST", 120000);
        try {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/octet-stream");
            c.setFixedLengthStreamingMode(file.length());
            OutputStream out = c.getOutputStream();
            InputStream in = new FileInputStream(file);
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            } finally {
                in.close();
                out.close();
            }
            JSONObject o = new JSONObject(new String(body(c), "UTF-8"));
            String path = o.optString("path", "");
            if (path.isEmpty()) throw new IOException("The server kept no path for the upload.");
            return path;
        } finally {
            c.disconnect();
        }
    }
}
