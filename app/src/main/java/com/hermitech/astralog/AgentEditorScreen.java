package com.hermitech.astralog;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import com.hermitech.astralog.core.Agent;
import com.hermitech.astralog.core.AgentEngine;
import com.hermitech.astralog.core.Codec;
import com.hermitech.astralog.core.LogBook;
import com.hermitech.astralog.core.PhrasePlan;
import com.hermitech.astralog.core.Reply;
import com.hermitech.astralog.core.Skill;
import com.hermitech.astralog.core.Text;
import com.hermitech.astralog.core.VoiceServer;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;

/** Edits one agent: identity, lines, voice, skills, a test console and the offline phrase pack. */
public final class AgentEditorScreen extends Screen {
    private final Agent original;
    private final Agent a;
    private final boolean isNew;
    private final String startJson;
    private LinearLayout skillList;
    private TextView voiceLabel;
    private TextView packLabel;
    private Button packButton;
    private LinearLayout serverBox;
    private volatile boolean packCancel;
    private boolean packRunning;

    public AgentEditorScreen(MainActivity host, Agent agent, boolean isNew) {
        super(host);
        this.original = agent;
        this.isNew = isNew;
        Agent copy;
        try {
            copy = Codec.parseAgent(Codec.agentText(agent));
        } catch (Exception e) {
            copy = agent;
        }
        this.a = copy;
        this.startJson = isNew ? "" : Codec.agentText(a);
    }

    @Override
    public String title() {
        return isNew ? "New agent" : a.name;
    }

    @Override
    public String subtitle() {
        return "Changes are kept when you tap Save";
    }

    @Override
    protected View build() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout page = Ui.page(c, holder);

        // Identity
        LinearLayout id = Ui.card(c);
        id.addView(Ui.label(c, "Name"));
        id.addView(bind(Ui.field(c, a.name, "Astra", false), new Setter() {
            @Override
            public void set(String v) {
                a.name = v.trim().isEmpty() ? "Agent" : v.trim();
            }
        }));
        id.addView(Ui.label(c, "Persona (for you; shown in the studio)"));
        id.addView(bind(Ui.field(c, a.persona, "What this agent is for", true), new Setter() {
            @Override
            public void set(String v) {
                a.persona = v.trim();
            }
        }));
        id.addView(Ui.label(c, "Colour"));
        final LinearLayout swatches = Ui.row(c);
        fillSwatches(swatches);
        id.addView(swatches);
        page.addView(id, Ui.gapBelow(c, 12));

        // Lines
        LinearLayout lines = Ui.card(c);
        lines.addView(Ui.heading(c, "What it says"));
        lines.addView(Ui.label(c, "Greeting ({agent} is its name)"));
        lines.addView(bind(Ui.field(c, a.greeting, "Hi, I'm {agent}.", true), new Setter() {
            @Override
            public void set(String v) {
                a.greeting = v.trim();
            }
        }));
        lines.addView(Ui.label(c, "When nothing matches"));
        lines.addView(bind(Ui.field(c, a.fallback, "I didn't catch that.", true), new Setter() {
            @Override
            public void set(String v) {
                a.fallback = v.trim();
            }
        }));
        page.addView(lines, Ui.gapBelow(c, 12));

        page.addView(voiceCard(), Ui.gapBelow(c, 12));
        page.addView(skillsCard(), Ui.gapBelow(c, 12));
        page.addView(consoleCard(), Ui.gapBelow(c, 12));

        // Save and file actions
        Button save = Ui.button(c, "Save", a.color);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
                host.pop();
            }
        });
        page.addView(save, Ui.gapBelow(c, 10));
        LinearLayout more = Ui.row(c);
        Button export = Ui.ghost(c, "Export");
        export.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportFile();
            }
        });
        Button share = Ui.ghost(c, "Share");
        share.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.shareText(a.name + ".astra.json", Codec.agentText(a));
            }
        });
        Button dup = Ui.ghost(c, "Duplicate");
        dup.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Agent copy = a.copy();
                App.get().store().put(copy);
                Ui.toast(c, "Saved " + copy.name);
            }
        });
        more.addView(export, Ui.weight(1));
        more.addView(Ui.space(c, 1), new LinearLayout.LayoutParams(Ui.dp(c, 8), 1));
        more.addView(share, Ui.weight(1));
        more.addView(Ui.space(c, 1), new LinearLayout.LayoutParams(Ui.dp(c, 8), 1));
        more.addView(dup, Ui.weight(1));
        page.addView(more, Ui.gapBelow(c, 10));
        if (!isNew) {
            Button delete = Ui.button(c, "Delete agent", Ui.BAD);
            delete.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    new AlertDialog.Builder(c).setTitle("Delete " + a.name + "?")
                            .setMessage("Its skills go too. Log entries it made stay in the log.")
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    App.get().store().remove(original);
                                    host.pop();
                                }
                            })
                            .setNegativeButton("Keep", null).show();
                }
            });
            page.addView(delete);
        }
        return holder[0];
    }

    private interface Setter {
        void set(String v);
    }

    private EditText bind(EditText e, final Setter s) {
        e.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence t, int st, int co, int af) {
            }

            @Override
            public void onTextChanged(CharSequence t, int st, int be, int co) {
            }

            @Override
            public void afterTextChanged(Editable t) {
                s.set(t.toString());
            }
        });
        return e;
    }

    private void fillSwatches(final LinearLayout row) {
        row.removeAllViews();
        for (final int color : Ui.SWATCHES) {
            View v = new View(c);
            boolean on = (a.color & 0xFFFFFF) == color;
            v.setBackground(on ? Ui.outlined(c, Ui.opaque(color), 0xFFFFFFFF, 16) : Ui.rounded(c, Ui.opaque(color), 16));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 32), Ui.dp(c, 32));
            lp.rightMargin = Ui.dp(c, 8);
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    a.color = color;
                    fillSwatches(row);
                }
            });
            row.addView(v, lp);
        }
    }

    // ---- Voice ----

    private View voiceCard() {
        LinearLayout card = Ui.card(c);
        card.addView(Ui.heading(c, "Voice"));
        card.addView(Ui.label(c, "Language code (en, de, uk, es…)"));
        card.addView(bind(Ui.field(c, a.language, "en", false), new Setter() {
            @Override
            public void set(String v) {
                String t = v.trim().toLowerCase(Locale.ROOT);
                a.language = t.isEmpty() ? "en" : t;
            }
        }));
        card.addView(Ui.label(c, "Speaks with"));
        final LinearLayout modes = Ui.row(c);
        serverBox = Ui.column(c);
        fillModes(modes);
        card.addView(modes);

        voiceLabel = Ui.body(c, "");
        voiceLabel.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 6));
        serverBox.addView(voiceLabel);
        Button choose = Ui.ghost(c, "Choose a server voice");
        choose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseServerVoice();
            }
        });
        serverBox.addView(choose, Ui.gapBelow(c, 8));
        packLabel = Ui.muted(c, "");
        serverBox.addView(packLabel);
        packButton = Ui.button(c, "Render offline phrase pack", Ui.GOOD);
        packButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (packRunning) packCancel = true;
                else renderPack();
            }
        });
        LinearLayout.LayoutParams lp = Ui.gapBelow(c, 4);
        lp.topMargin = Ui.dp(c, 6);
        serverBox.addView(packButton, lp);
        card.addView(serverBox);
        updateVoiceViews();

        card.addView(Ui.label(c, "Speed"));
        card.addView(slider(50, 200, Math.round(a.speechRate * 100), new Slid() {
            @Override
            public void to(int v) {
                a.speechRate = v / 100f;
            }
        }));
        card.addView(Ui.label(c, "Pitch (phone voice)"));
        card.addView(slider(50, 200, Math.round(a.pitch * 100), new Slid() {
            @Override
            public void to(int v) {
                a.pitch = v / 100f;
            }
        }));
        Button preview = Ui.ghost(c, "Preview greeting");
        preview.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String line = new AgentEngine(new LogBook(), TimeZone.getDefault(), new Random()).greeting(a, System.currentTimeMillis());
                host.speechOut().speak(a, line, new SpeechOut.Listener() {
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
        });
        LinearLayout.LayoutParams plp = Ui.gapBelow(c, 0);
        plp.topMargin = Ui.dp(c, 10);
        card.addView(preview, plp);
        return card;
    }

    private interface Slid {
        void to(int v);
    }

    private SeekBar slider(final int min, int max, int value, final Slid s) {
        SeekBar bar = new SeekBar(c);
        bar.setMax(max - min);
        bar.setProgress(Math.max(0, Math.min(max - min, value - min)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar b, int p, boolean user) {
                s.to(p + min);
            }

            @Override
            public void onStartTrackingTouch(SeekBar b) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar b) {
            }
        });
        return bar;
    }

    private void fillModes(final LinearLayout modes) {
        modes.removeAllViews();
        String[] names = {"Phone voice", "Embedded voice", "Server voice"};
        Agent.VoiceMode[] values = {Agent.VoiceMode.DEVICE, Agent.VoiceMode.EMBEDDED, Agent.VoiceMode.SERVER};
        for (int i = 0; i < values.length; i++) {
            final Agent.VoiceMode m = values[i];
            TextView chip = Ui.chip(c, names[i], a.voiceMode == m, a.color);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    a.voiceMode = m;
                    fillModes(modes);
                    updateVoiceViews();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(c, 8);
            modes.addView(chip, lp);
        }
    }

    private void updateVoiceViews() {
        if (serverBox == null) return;
        boolean server = a.voiceMode == Agent.VoiceMode.SERVER;
        boolean embedded = a.voiceMode == Agent.VoiceMode.EMBEDDED;
        serverBox.setVisibility(server || embedded ? View.VISIBLE : View.GONE);
        if (a.voiceMode == Agent.VoiceMode.EMBEDDED) {
            voiceLabel.setText("Embedded engine: " + App.get().embeddedVoice().status());
            packLabel.setText("This mode never contacts a server. Install the Android engine and models into Voice Lab when available.");
            packButton.setVisibility(View.GONE);
            return;
        }
        packButton.setVisibility(View.VISIBLE);
        if (!server) return;
        if (a.serverVoiceId.isEmpty()) {
            voiceLabel.setText("No server voice chosen yet. Set up your server in Voice Lab, then choose one here.");
            packLabel.setText("");
            packButton.setEnabled(false);
            return;
        }
        voiceLabel.setText("Voice: " + (a.serverVoiceName.isEmpty() ? a.serverVoiceId : a.serverVoiceName));
        Set<String> lines = PhrasePlan.staticLines(a);
        int have = 0;
        for (String l : lines) if (App.get().phrases().get(a.serverVoiceId, a.language, l) != null) have++;
        packLabel.setText(have + " of " + lines.size() + " fixed lines are on the phone. Lines with live values "
                + "(times, sums, your log) are spoken by the server when it's reachable, or by the phone's voice.");
        packButton.setEnabled(true);
        if (!packRunning) packButton.setText(have == lines.size() ? "Phrase pack complete" : "Render offline phrase pack");
    }

    private void chooseServerVoice() {
        final ServerClient server = App.get().server();
        if (!server.configured()) {
            Ui.toast(c, "Add your voice server in Voice Lab first.");
            return;
        }
        Ui.toast(c, "Loading voices…");
        App.get().async(new App.Task<List<VoiceServer.Voice>>() {
            @Override
            public List<VoiceServer.Voice> run() throws Exception {
                return server.voices();
            }
        }, new App.Callback<List<VoiceServer.Voice>>() {
            @Override
            public void done(final List<VoiceServer.Voice> voices) {
                if (voices.isEmpty()) {
                    Ui.toast(c, "The server has no voices yet. Make one in Voice Lab.");
                    return;
                }
                String[] names = new String[voices.size()];
                for (int i = 0; i < names.length; i++) {
                    VoiceServer.Voice v = voices.get(i);
                    names[i] = v.name + (v.language.isEmpty() ? "" : "  (" + v.language + (v.trained ? ", trained" : "") + ")");
                }
                new AlertDialog.Builder(c).setTitle("Server voice").setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        VoiceServer.Voice v = voices.get(which);
                        a.serverVoiceId = v.id;
                        a.serverVoiceName = v.name;
                        if (!v.language.isEmpty()) a.language = v.language;
                        updateVoiceViews();
                    }
                }).show();
            }

            @Override
            public void failed(Exception e) {
                Ui.toast(c, App.explain(e));
            }
        });
    }

    private void renderPack() {
        final ServerClient server = App.get().server();
        if (!server.configured() || a.serverVoiceId.isEmpty()) return;
        final List<String> todo = new ArrayList<String>();
        for (String l : PhrasePlan.staticLines(a)) {
            if (App.get().phrases().get(a.serverVoiceId, a.language, l) == null) todo.add(l);
        }
        if (todo.isEmpty()) {
            Ui.toast(c, "Every fixed line is already on the phone.");
            return;
        }
        packRunning = true;
        packCancel = false;
        packButton.setText("Rendering… tap to stop");
        final String voice = a.serverVoiceId, lang = a.language;
        final float speed = a.speechRate;
        App.get().io(new Runnable() {
            @Override
            public void run() {
                int done = 0;
                String error = null;
                for (String line : todo) {
                    if (packCancel) break;
                    try {
                        App.get().phrases().put(voice, lang, line, server.speech(line, voice, lang, speed));
                        done++;
                        final int n = done;
                        App.get().main(new Runnable() {
                            @Override
                            public void run() {
                                packButton.setText("Rendering " + n + " of " + todo.size() + "… tap to stop");
                            }
                        });
                    } catch (Exception e) {
                        error = App.explain(e);
                        break;
                    }
                }
                final String err = error;
                final int total = done;
                App.get().main(new Runnable() {
                    @Override
                    public void run() {
                        packRunning = false;
                        updateVoiceViews();
                        Ui.toast(c, err != null ? "Stopped: " + err : "Rendered " + total + " lines.");
                    }
                });
            }
        });
    }

    // ---- Skills ----

    private View skillsCard() {
        LinearLayout card = Ui.card(c);
        card.addView(Ui.heading(c, "Skills"));
        TextView hint = Ui.muted(c, "Triggers are phrases it listens for. {name} catches words; {amount:number} catches a number.");
        hint.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 8));
        card.addView(hint);
        skillList = Ui.column(c);
        card.addView(skillList);
        fillSkills();
        Button add = Ui.ghost(c, "Add skill");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Skill s = new Skill();
                SkillEditor.show(c, s, true, new SkillEditor.Done() {
                    @Override
                    public void saved(Skill s) {
                        a.skills.add(s);
                        fillSkills();
                    }

                    @Override
                    public void deleted(Skill s) {
                    }
                });
            }
        });
        LinearLayout.LayoutParams lp = Ui.gapBelow(c, 0);
        lp.topMargin = Ui.dp(c, 8);
        card.addView(add, lp);
        TextView threshold = Ui.label(c, "How sure before answering");
        card.addView(threshold);
        card.addView(slider(20, 95, (int) Math.round(a.threshold * 100), new Slid() {
            @Override
            public void to(int v) {
                a.threshold = v / 100.0;
            }
        }));
        return card;
    }

    private void fillSkills() {
        skillList.removeAllViews();
        for (int i = 0; i < a.skills.size(); i++) {
            final Skill s = a.skills.get(i);
            LinearLayout row = Ui.row(c);
            row.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 10));
            row.setBackground(Ui.rounded(c, Ui.SURFACE_2, 12));
            LinearLayout text = Ui.column(c);
            text.addView(Ui.body(c, s.name));
            String first = s.triggers.isEmpty() ? "no triggers yet" : "“" + s.triggers.get(0) + "”"
                    + (s.triggers.size() > 1 ? " +" + (s.triggers.size() - 1) : "");
            text.addView(Ui.text(c, s.action.label + " · " + first, 12, Ui.MUTED));
            row.addView(text, Ui.weight(1));
            Switch on = new Switch(c);
            on.setChecked(s.enabled);
            on.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton b, boolean checked) {
                    s.enabled = checked;
                }
            });
            row.addView(on);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    SkillEditor.show(c, s, false, new SkillEditor.Done() {
                        @Override
                        public void saved(Skill edited) {
                            fillSkills();
                        }

                        @Override
                        public void deleted(Skill gone) {
                            a.skills.remove(gone);
                            fillSkills();
                        }
                    });
                }
            });
            skillList.addView(row, Ui.gapBelow(c, 8));
        }
    }

    // ---- Test console ----

    private View consoleCard() {
        LinearLayout card = Ui.card(c);
        card.addView(Ui.heading(c, "Test console"));
        TextView hint = Ui.muted(c, "Type what someone might say. Nothing is logged and no timer starts here.");
        hint.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 8));
        card.addView(hint);
        final EditText input = Ui.field(c, "", "set a timer for ten minutes", false);
        card.addView(input, Ui.gapBelow(c, 8));
        final TextView out = Ui.text(c, "", 13, Ui.TEXT);
        out.setTypeface(android.graphics.Typeface.MONOSPACE);
        out.setTextIsSelectable(true);
        Button run = Ui.ghost(c, "Test");
        run.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                out.setText(test(input.getText().toString()));
            }
        });
        card.addView(run, Ui.gapBelow(c, 8));
        card.addView(out);
        return card;
    }

    private String test(String said) {
        if (Text.isBlank(said)) return "Type a sentence first.";
        AgentEngine scratch = new AgentEngine(new LogBook(), TimeZone.getDefault(), new Random(1));
        StringBuilder b = new StringBuilder();
        List<AgentEngine.Scored> ranked = scratch.ranked(a, said);
        if (ranked.isEmpty()) b.append("No skill passes ").append(Math.round(a.threshold * 100)).append("%.\n");
        int n = 0;
        for (AgentEngine.Scored s : ranked) {
            if (n++ == 3) break;
            b.append(String.format(Locale.US, "%3.0f%%  %s  ← \"%s\"\n", s.match.score * 100, s.skill.name, s.trigger));
            for (Map.Entry<String, String> e : s.match.raw.entrySet()) {
                b.append("      {").append(e.getKey()).append("} = ").append(e.getValue()).append('\n');
            }
        }
        Reply r = scratch.respond(a, said, System.currentTimeMillis());
        b.append("\nReply: ").append(r.text);
        if (r.effect.kind != com.hermitech.astralog.core.Effect.Kind.NONE) {
            b.append("\nEffect: ").append(r.effect.kind.name().toLowerCase(Locale.ROOT).replace('_', ' '));
            if (r.effect.seconds > 0) b.append(" (").append(r.effect.seconds).append(" s)");
        }
        return b.toString();
    }

    // ---- Saving ----

    private void save() {
        App.get().store().put(a);
        // Agents keep their identity; the store replaced the old object with this copy.
        Ui.toast(c, "Saved " + a.name);
    }

    private boolean dirty() {
        return isNew || !Codec.agentText(a).equals(startJson);
    }

    @Override
    public boolean onBack() {
        if (!dirty()) return false;
        new AlertDialog.Builder(c).setTitle("Save changes to " + a.name + "?")
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        save();
                        host.pop();
                    }
                })
                .setNegativeButton("Discard", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        host.pop();
                    }
                })
                .setNeutralButton("Keep editing", null).show();
        return true;
    }

    @Override
    public void onHide() {
        packCancel = true;
        host.speechOut().stop();
    }

    private void exportFile() {
        host.createDocument("application/json", a.name.replaceAll("[^A-Za-z0-9 _-]", "") + ".astra.json",
                new MainActivity.DocResult() {
                    @Override
                    public void onUri(final Uri uri) {
                        final String text = Codec.agentText(a);
                        App.get().async(new App.Task<Void>() {
                            @Override
                            public Void run() throws Exception {
                                OutputStream out = c.getContentResolver().openOutputStream(uri, "wt");
                                if (out == null) throw new java.io.IOException("Couldn't write there.");
                                try {
                                    out.write(text.getBytes("UTF-8"));
                                } finally {
                                    out.close();
                                }
                                return null;
                            }
                        }, new App.Callback<Void>() {
                            @Override
                            public void done(Void v) {
                                Ui.toast(c, "Exported " + a.name);
                            }

                            @Override
                            public void failed(Exception e) {
                                Ui.toast(c, App.explain(e));
                            }
                        });
                    }
                });
    }
}
