package com.hermitech.astralog;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.hermitech.astralog.core.Agent;
import com.hermitech.astralog.core.VoiceServer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Connects to a voice server on the local network. With mimvox: lists your cloned voices, plays samples and records
 * a new voice from the phone, part by part, using the reading scripts the server provides.
 */
public final class VoiceLabScreen extends Screen {
    private TextView status;
    private LinearLayout voiceList;
    private EditText sample;
    private TextView languageChip;
    private LinearLayout scriptList;
    private final List<String[]> languages = new ArrayList<String[]>();

    public VoiceLabScreen(MainActivity host) {
        super(host);
    }

    @Override
    public String title() {
        return "Voice Lab";
    }

    @Override
    public String subtitle() {
        return "Local engine first · optional LAN compatibility";
    }

    @Override
    protected View build() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout page = Ui.page(c, holder);

        LinearLayout local = Ui.card(c);
        local.addView(Ui.heading(c, "On this phone"));
        local.addView(Ui.muted(c, App.get().embeddedVoice().status()
                + ". Agents can use the phone voice without configuring a server."));
        page.addView(local, Ui.gapBelow(c, 12));

        LinearLayout server = Ui.card(c);
        server.addView(Ui.heading(c, "Voice server"));
        TextView how = Ui.muted(c, "Works with mimvox on your PC: in mimvox open Settings, API, turn it on for the local "
                + "network and copy the token. Or run mimvox-server --bind 0.0.0.0:8765. Any server with an "
                + "OpenAI-style /v1/audio/speech also works for speaking. Only local addresses are allowed.");
        how.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        server.addView(how);
        server.addView(Ui.label(c, "Address"));
        String current = App.get().settings().serverUrl();
        final EditText address = Ui.field(c, current.replace("http://", ""), "192.168.1.20:8765", false);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        server.addView(address);
        server.addView(Ui.label(c, "Token"));
        final EditText token = Ui.field(c, App.get().settings().serverToken(), "paste the API token", false);
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        server.addView(token, Ui.gapBelow(c, 10));
        Button connect = Ui.button(c, "Save and test", Ui.ACCENT);
        connect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!App.get().settings().setServer(address.getText().toString())) {
                    status.setTextColor(Ui.BAD);
                    status.setText("That address doesn't look right. Use host:port, for example 192.168.1.20:8765.");
                    return;
                }
                App.get().settings().setServerToken(token.getText().toString());
                test();
            }
        });
        server.addView(connect);
        status = Ui.muted(c, current.isEmpty() ? "Not set up yet." : "Saved: " + current);
        status.setPadding(0, Ui.dp(c, 8), 0, 0);
        server.addView(status);
        page.addView(server, Ui.gapBelow(c, 12));

        LinearLayout voices = Ui.card(c);
        LinearLayout vh = Ui.row(c);
        vh.addView(Ui.heading(c, "Voices"), Ui.weight(1));
        Button refresh = Ui.ghost(c, "Refresh");
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadVoices();
            }
        });
        vh.addView(refresh);
        voices.addView(vh);
        voices.addView(Ui.label(c, "Sample line"));
        sample = Ui.field(c, "This is my voice, speaking from my own computer.", "", true);
        voices.addView(sample, Ui.gapBelow(c, 8));
        voiceList = Ui.column(c);
        voices.addView(voiceList);
        page.addView(voices, Ui.gapBelow(c, 12));

        LinearLayout create = Ui.card(c);
        create.addView(Ui.heading(c, "Record a new voice (mimvox)"));
        TextView note = Ui.muted(c, "Read the server's script into the phone, part by part. Each take goes to your PC, "
                + "which checks it and builds the voice. Record only your own voice, or one whose owner agreed.");
        note.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 8));
        create.addView(note);
        create.addView(Ui.label(c, "Language"));
        languageChip = Ui.chip(c, App.get().settings().labLanguage() + "  ▾", true, Ui.ACCENT);
        languageChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickLanguage();
            }
        });
        LinearLayout lr = Ui.row(c);
        lr.addView(languageChip);
        create.addView(lr);
        create.addView(Ui.label(c, "Script"));
        scriptList = Ui.column(c);
        scriptList.addView(Ui.muted(c, "Connect to load the scripts."));
        create.addView(scriptList);
        page.addView(create);
        return holder[0];
    }

    @Override
    public void onShow() {
        if (App.get().server().configured() && voiceList.getChildCount() == 0) {
            loadVoices();
            loadScripts();
        }
    }

    private void test() {
        status.setTextColor(Ui.MUTED);
        status.setText("Connecting…");
        final ServerClient s = App.get().server();
        App.get().async(new App.Task<String>() {
            @Override
            public String run() throws Exception {
                return s.health();
            }
        }, new App.Callback<String>() {
            @Override
            public void done(String v) {
                status.setTextColor(Ui.GOOD);
                status.setText("Connected: " + v);
                loadVoices();
                loadScripts();
            }

            @Override
            public void failed(Exception e) {
                status.setTextColor(Ui.BAD);
                status.setText(App.explain(e));
            }
        });
    }

    private void loadVoices() {
        final ServerClient s = App.get().server();
        if (!s.configured()) return;
        voiceList.removeAllViews();
        voiceList.addView(Ui.muted(c, "Loading…"));
        App.get().async(new App.Task<List<VoiceServer.Voice>>() {
            @Override
            public List<VoiceServer.Voice> run() throws Exception {
                return s.voices();
            }
        }, new App.Callback<List<VoiceServer.Voice>>() {
            @Override
            public void done(List<VoiceServer.Voice> list) {
                voiceList.removeAllViews();
                if (list.isEmpty()) voiceList.addView(Ui.muted(c, "No voices yet. Record one below."));
                for (final VoiceServer.Voice v : list) {
                    LinearLayout row = Ui.row(c);
                    row.setPadding(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8));
                    row.setBackground(Ui.rounded(c, Ui.SURFACE_2, 12));
                    LinearLayout t = Ui.column(c);
                    t.addView(Ui.body(c, v.name));
                    StringBuilder meta = new StringBuilder(v.language.isEmpty() ? "voice" : v.language);
                    if (v.minutes > 0) meta.append(String.format(java.util.Locale.US, " · %.1f min recorded", v.minutes));
                    if (v.trained) meta.append(" · trained");
                    t.addView(Ui.text(c, meta.toString(), 12, Ui.MUTED));
                    row.addView(t, Ui.weight(1));
                    Button play = Ui.ghost(c, "▶");
                    play.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View b) {
                            playSample(v);
                        }
                    });
                    row.addView(play);
                    voiceList.addView(row, Ui.gapBelow(c, 8));
                }
            }

            @Override
            public void failed(Exception e) {
                voiceList.removeAllViews();
                voiceList.addView(Ui.muted(c, App.explain(e)));
            }
        });
    }

    private void playSample(VoiceServer.Voice v) {
        Agent probe = new Agent();
        probe.voiceMode = Agent.VoiceMode.SERVER;
        probe.serverVoiceId = v.id;
        probe.serverVoiceName = v.name;
        if (!v.language.isEmpty()) probe.language = v.language;
        String line = sample.getText().toString().trim();
        if (line.isEmpty()) line = "Hello.";
        Ui.toast(c, "Speaking with " + v.name + "… the first line can take a while.");
        host.speechOut().speak(probe, line, new SpeechOut.Listener() {
            @Override
            public void onSpeaking() {
            }

            @Override
            public void onDone() {
            }

            @Override
            public void onNote(String note) {
                Ui.toast(c, note);
            }
        });
    }

    private void loadScripts() {
        final ServerClient s = App.get().server();
        if (!s.configured()) return;
        final String lang = App.get().settings().labLanguage();
        scriptList.removeAllViews();
        scriptList.addView(Ui.muted(c, "Loading scripts…"));
        App.get().async(new App.Task<JSONObject>() {
            @Override
            public JSONObject run() throws Exception {
                JSONObject p = new JSONObject();
                p.put("language", lang);
                return s.rpc("presets.list", p);
            }
        }, new App.Callback<JSONObject>() {
            @Override
            public void done(JSONObject result) {
                languages.clear();
                JSONArray langs = result.optJSONArray("languages");
                if (langs != null) {
                    for (int i = 0; i < langs.length(); i++) {
                        JSONObject l = langs.optJSONObject(i);
                        if (l != null) languages.add(new String[] {l.optString("code"), l.optString("name"), l.optString("native")});
                    }
                }
                List<VoiceServer.Script> scripts;
                try {
                    scripts = VoiceServer.scripts(result.toString());
                } catch (Exception e) {
                    scripts = new ArrayList<VoiceServer.Script>();
                }
                scriptList.removeAllViews();
                if (scripts.isEmpty()) {
                    scriptList.addView(Ui.muted(c, "This server has no recording scripts. Voices can still be used for speaking."));
                }
                for (final VoiceServer.Script sc : scripts) {
                    LinearLayout row = Ui.column(c);
                    row.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
                    row.setBackground(Ui.rounded(c, Ui.SURFACE_2, 12));
                    double secs = 0;
                    for (VoiceServer.Part p : sc.parts) secs += p.estSeconds;
                    row.addView(Ui.body(c, sc.title + String.format(java.util.Locale.US, "  ·  %d parts, about %.0f min",
                            sc.parts.size(), Math.max(1, secs / 60))));
                    row.addView(Ui.text(c, sc.description, 12, Ui.MUTED));
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            startRecording(sc, lang);
                        }
                    });
                    scriptList.addView(row, Ui.gapBelow(c, 8));
                }
            }

            @Override
            public void failed(Exception e) {
                scriptList.removeAllViews();
                scriptList.addView(Ui.muted(c, "Recording scripts need a mimvox server: " + App.explain(e)));
            }
        });
    }

    private void pickLanguage() {
        if (languages.isEmpty()) {
            Ui.toast(c, "Connect to a mimvox server to see its languages.");
            return;
        }
        String[] names = new String[languages.size()];
        for (int i = 0; i < names.length; i++) {
            String[] l = languages.get(i);
            names[i] = l[1] + (l[2].isEmpty() || l[2].equals(l[1]) ? "" : " · " + l[2]) + "  (" + l[0] + ")";
        }
        new AlertDialog.Builder(c).setTitle("Recording language").setItems(names, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                String code = languages.get(which)[0];
                App.get().settings().setLabLanguage(code);
                languageChip.setText(code + "  ▾");
                loadScripts();
            }
        }).show();
    }

    private void startRecording(final VoiceServer.Script script, final String language) {
        if (script.parts.isEmpty()) {
            Ui.toast(c, "That script has no parts to read.");
            return;
        }
        final EditText name = Ui.field(c, "", "My voice", false);
        LinearLayout box = Ui.column(c);
        box.setPadding(Ui.dp(c, 20), Ui.dp(c, 8), Ui.dp(c, 20), 0);
        box.addView(Ui.muted(c, script.title + ": " + script.parts.size() + " parts. You can stop between parts and "
                + "come back later from mimvox on your PC."));
        box.addView(Ui.space(c, 10));
        box.addView(name);
        new AlertDialog.Builder(c).setTitle("Name the voice").setView(box)
                .setPositiveButton("Start", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String n = name.getText().toString().trim();
                        host.push(new RecordScreen(host, script, n.isEmpty() ? "My voice" : n, language));
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }
}
