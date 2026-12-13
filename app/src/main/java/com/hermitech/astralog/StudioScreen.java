package com.hermitech.astralog;

import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.hermitech.astralog.core.Agent;
import com.hermitech.astralog.core.Codec;
import com.hermitech.astralog.core.Defaults;
import com.hermitech.astralog.core.PhrasePlan;

import java.io.InputStream;
import java.util.Set;

/** The list of agents: create, import, open the editor, start a conversation. */
public final class StudioScreen extends Screen {
    private LinearLayout list;

    public StudioScreen(MainActivity host) {
        super(host);
    }

    @Override
    public String title() {
        return "Studio";
    }

    @Override
    public String subtitle() {
        return "Design voice agents that run on this phone";
    }

    @Override
    protected View build() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout page = Ui.page(c, holder);
        LinearLayout actions = Ui.row(c);
        Button create = Ui.button(c, "New agent", Ui.ACCENT);
        create.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Agent a = new Agent();
                a.name = "Agent " + (App.get().store().agents().size() + 1);
                a.persona = "";
                a.skills.add(Defaults.astra().skills.get(8)); // Help
                a.skills.add(Defaults.astra().skills.get(7)); // Repeat
                host.push(new AgentEditorScreen(host, a, true));
            }
        });
        actions.addView(create, Ui.weight(1));
        actions.addView(Ui.space(c, 1), new LinearLayout.LayoutParams(Ui.dp(c, 10), 1));
        Button imp = Ui.ghost(c, "Import file");
        imp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openDocument("*/*", new MainActivity.DocResult() {
                    @Override
                    public void onUri(Uri uri) {
                        importFrom(uri);
                    }
                });
            }
        });
        actions.addView(imp, Ui.weight(1));
        page.addView(actions, Ui.gapBelow(c, 16));
        list = Ui.column(c);
        page.addView(list);
        return holder[0];
    }

    @Override
    public void onShow() {
        fill();
    }

    private void fill() {
        list.removeAllViews();
        for (final Agent a : App.get().store().agents()) {
            LinearLayout card = Ui.card(c);
            LinearLayout head = Ui.row(c);
            View dot = new View(c);
            dot.setBackground(Ui.rounded(c, Ui.opaque(a.color), 7));
            head.addView(dot, new LinearLayout.LayoutParams(Ui.dp(c, 14), Ui.dp(c, 14)));
            TextView name = Ui.heading(c, a.name);
            name.setPadding(Ui.dp(c, 10), 0, 0, 0);
            head.addView(name, Ui.weight(1));
            card.addView(head);
            if (!a.persona.isEmpty()) {
                TextView p = Ui.muted(c, a.persona);
                p.setPadding(0, Ui.dp(c, 6), 0, 0);
                card.addView(p);
            }
            int enabled = 0;
            for (com.hermitech.astralog.core.Skill s : a.skills) if (s.enabled) enabled++;
            String voice;
            if (a.voiceMode == Agent.VoiceMode.SERVER && !a.serverVoiceId.isEmpty()) {
                Set<String> lines = PhrasePlan.staticLines(a);
                int have = 0;
                for (String l : lines) if (App.get().phrases().get(a.serverVoiceId, a.language, l) != null) have++;
                voice = "voice " + (a.serverVoiceName.isEmpty() ? a.serverVoiceId : a.serverVoiceName)
                        + " · " + have + "/" + lines.size() + " lines offline";
            } else {
                voice = "phone voice";
            }
            TextView meta = Ui.text(c, enabled + " skills · " + a.language + " · " + voice, 12, Ui.MUTED);
            meta.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 10));
            card.addView(meta);
            LinearLayout buttons = Ui.row(c);
            Button talk = Ui.button(c, "Talk", a.color);
            talk.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    App.get().settings().setActiveAgent(a.id);
                    host.selectTab(0);
                }
            });
            Button edit = Ui.ghost(c, "Edit");
            edit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    host.push(new AgentEditorScreen(host, a, false));
                }
            });
            buttons.addView(talk, Ui.weight(1));
            buttons.addView(Ui.space(c, 1), new LinearLayout.LayoutParams(Ui.dp(c, 10), 1));
            buttons.addView(edit, Ui.weight(1));
            card.addView(buttons);
            list.addView(card, Ui.gapBelow(c, 12));
        }
        TextView hint = Ui.muted(c, "Agents are .astra.json files: export one from its editor to back it up or share it.");
        hint.setPadding(0, Ui.dp(c, 8), 0, 0);
        list.addView(hint, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void importFrom(final Uri uri) {
        App.get().async(new App.Task<Agent>() {
            @Override
            public Agent run() throws Exception {
                InputStream in = c.getContentResolver().openInputStream(uri);
                if (in == null) throw new java.io.IOException("Couldn't open that file.");
                try {
                    String text = Store.readAll(in);
                    if (text.length() > 2_000_000) throw new java.io.IOException("That file is too large to be an agent.");
                    return Codec.parseAgent(text);
                } finally {
                    in.close();
                }
            }
        }, new App.Callback<Agent>() {
            @Override
            public void done(Agent a) {
                if (App.get().store().agent(a.id) != null && App.get().store().agent(a.id).id.equals(a.id)) {
                    a.id = java.util.UUID.randomUUID().toString(); // keep both
                }
                App.get().store().put(a);
                fill();
                Ui.toast(c, "Imported " + a.name);
            }

            @Override
            public void failed(Exception e) {
                Ui.toast(c, "Not an agent file: " + App.explain(e));
            }
        });
    }
}
