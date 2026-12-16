package com.hermitech.astralog.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.RandomAccessFile;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

import org.json.JSONException;
import org.junit.Test;

public class CodecAndHelpersTest {
    @Test
    public void agentRoundTrips() throws JSONException {
        Agent a = Defaults.astra();
        a.voiceMode = Agent.VoiceMode.SERVER;
        a.serverVoiceId = "v-123";
        Agent b = Codec.parseAgent(Codec.agentText(a));
        assertEquals(a.name, b.name);
        assertEquals(Agent.VoiceMode.SERVER, b.voiceMode);
        assertEquals("v-123", b.serverVoiceId);
        assertEquals(a.skills.size(), b.skills.size());
        assertEquals(a.skills.get(6).triggers, b.skills.get(6).triggers);
        assertEquals(Action.TIMER, b.skills.get(6).action);
        assertEquals(a.color, b.color);
    }

    @Test
    public void embeddedVoiceModeRoundTrips() throws JSONException {
        Agent a = Defaults.astra();
        a.voiceMode = Agent.VoiceMode.EMBEDDED;
        Agent b = Codec.parseAgent(Codec.agentText(a));
        assertEquals(Agent.VoiceMode.EMBEDDED, b.voiceMode);
    }

    @Test(expected = JSONException.class)
    public void rejectsOtherFiles() throws JSONException {
        Codec.parseAgent("{\"kind\":\"something.else\"}");
    }

    @Test
    public void logRoundTripsAndExports() throws JSONException {
        LogBook book = new LogBook();
        book.add(new LogEntry(1_000_000L, "Shipped the build #work", "a"));
        LogBook back = Codec.log(Codec.log(book));
        assertEquals(1, back.size());
        assertEquals("work", back.latest().tags.get(0));
        String md = back.toMarkdown(TimeZone.getTimeZone("UTC"));
        assertTrue(md, md.contains("Shipped the build"));
        assertEquals(1, back.search("shipped work").size());
        assertEquals(0, back.search("lunch").size());
    }

    @Test
    public void templatesDropUnknownPlaceholders() {
        java.util.Map<String, String> v = new java.util.HashMap<String, String>();
        v.put("name", "Ant");
        assertEquals("Hi Ant.", Templates.fill("Hi {name}{missing}.", v));
        assertTrue(Templates.isStatic("Hello there."));
        assertFalse(Templates.isStatic("It's {time}."));
    }

    @Test
    public void phrasePlanKeepsOnlyFixedLines() {
        Set<String> lines = PhrasePlan.staticLines(Defaults.astra());
        assertTrue(lines.contains("Logged."));
        assertTrue(lines.contains("Astra here. Tell me what to log, or ask me something."));
        for (String l : lines) assertFalse(l, l.contains("{"));
        assertFalse(lines.contains("It's {time}."));
        assertEquals(PhrasePlan.key("v", "en", "Logged."), PhrasePlan.key("v", "en", "logged"));
    }

    @Test
    public void netGuardAllowsOnlyLocal() {
        assertTrue(NetGuard.isLocal(NetGuard.parseIpv4("192.168.1.20")));
        assertTrue(NetGuard.isLocal(NetGuard.parseIpv4("10.0.0.5")));
        assertTrue(NetGuard.isLocal(NetGuard.parseIpv4("172.20.1.1")));
        assertTrue(NetGuard.isLocal(NetGuard.parseIpv4("100.101.1.1")));
        assertFalse(NetGuard.isLocal(NetGuard.parseIpv4("8.8.8.8")));
        assertFalse(NetGuard.isLocal(NetGuard.parseIpv4("172.32.0.1")));
        assertNull(NetGuard.parseIpv4("example.com"));
        assertTrue(NetGuard.isLocalName("gaming-pc.local"));
        assertFalse(NetGuard.isLocalName("evil.example.com"));
        assertEquals("http://192.168.1.20:8765", NetGuard.baseUrl("192.168.1.20", 8765));
        assertEquals("http://pc.local:9000", NetGuard.baseUrl("http://pc.local:9000/docs", 8765));
        assertEquals("http://[fe80::1]:8765", NetGuard.baseUrl("[fe80::1]", 8765));
        assertNull(NetGuard.baseUrl("https://pc.local", 8765));
        assertNull(NetGuard.baseUrl("192.168.1.20:0", 8765));
        assertNull(NetGuard.baseUrl("http://", 8765));
        assertEquals("pc.local", NetGuard.hostOf("http://pc.local:9000"));
    }

    @Test
    public void voiceServerParsesBothShapes() throws JSONException {
        List<VoiceServer.Voice> v = VoiceServer.voices(
                "{\"voices\":[{\"id\":\"a1\",\"name\":\"Ant\",\"language\":\"en\",\"trained\":true,\"dataset_minutes\":6.5}]}");
        assertEquals("Ant", v.get(0).name);
        assertTrue(v.get(0).trained);
        assertEquals(2, VoiceServer.voices("{\"data\":[\"alloy\",{\"id\":\"nova\"}]}").size());
        assertEquals("No voice", VoiceServer.errorMessage("{\"error\":{\"message\":\"No voice\"}}", 404));
        assertEquals("Busy", VoiceServer.errorMessage("{\"code\":\"busy\",\"message\":\"Busy\"}", 409));
        String req = VoiceServer.speechRequest("Hello", "a1", "en", 1.0f);
        assertTrue(req.contains("\"response_format\":\"wav\""));
        assertFalse(req.contains("speed"));
        assertEquals("RTX 4070, engine 0.11", VoiceServer.healthSummary(
                "{\"status\":\"ok\",\"engine\":{\"version\":\"0.11\",\"device\":{\"name\":\"RTX 4070\"}}}"));
        List<VoiceServer.Script> s = VoiceServer.scripts("{\"presets\":[{\"id\":\"quick\",\"title\":\"Quick\","
                + "\"trains_rvc\":false,\"parts\":[{\"index\":1,\"title\":\"One\",\"text\":\"Hello\",\"est_seconds\":60}]}]}");
        assertNotNull(s.get(0).parts.get(0));
        assertEquals("Hello", s.get(0).parts.get(0).text);
    }

    @Test
    public void wavHeaderAndPatch() throws Exception {
        File f = File.createTempFile("astra", ".wav");
        try {
            RandomAccessFile r = new RandomAccessFile(f, "rw");
            r.write(Wav.header(48000, 1, 0));
            r.write(new byte[96000]);
            Wav.patchSizes(r);
            byte[] h = new byte[44];
            r.seek(0);
            r.readFully(h);
            r.close();
            assertArrayEquals(Wav.header(48000, 1, 96000), h);
            assertEquals(1.0, Wav.seconds(h, f.length()), 1e-9);
        } finally {
            f.delete();
        }
    }
}
