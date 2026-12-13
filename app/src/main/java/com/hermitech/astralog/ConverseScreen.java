package com.hermitech.astralog;

import android.content.Context;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.hermitech.astralog.core.Agent;
import com.hermitech.astralog.core.AgentEngine;
import com.hermitech.astralog.core.Effect;
import com.hermitech.astralog.core.Reply;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TimeZone;

/** Talk to an agent: tap the orb, speak, hear the answer. Typing works too. */
public final class ConverseScreen extends Screen {
    private Agent agent;
    private AgentEngine engine;
    private OrbView orb;
    private TextView stateText;
    private TextView partial;
    private LinearLayout transcript;
    private ScrollView transcriptScroll;
    private LinearLayout chips;
    private LinearLayout timerRow;
    private TextView handsFreeChip;
    private boolean ended;
    private final List<Timer> timers = new ArrayList<Timer>();
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            tickTimers();
        }
    };

    private final class Timer {
        final long endAt;
        final String label;
        final TextView view;

        Timer(long endAt, String label, TextView view) {
            this.endAt = endAt;
            this.label = label;
            this.view = view;
        }
    }

    public ConverseScreen(MainActivity host) {
        super(host);
        engine = new AgentEngine(App.get().store().log(), TimeZone.getDefault(), new Random());
    }

    @Override
    public String title() {
        return agent == null ? "Converse" : agent.name;
    }

    @Override
    public String subtitle() {
        return modeLine();
    }

    private String modeLine() {
        if (agent == null) return "";
        String ear = host.speechIn().mode(App.get().settings().onDeviceOnly());
        String voice = agent.voiceMode == Agent.VoiceMode.SERVER && !agent.serverVoiceId.isEmpty()
                ? "voice: " + (agent.serverVoiceName.isEmpty() ? agent.serverVoiceId : agent.serverVoiceName)
                : "phone voice";
        return ear + " · " + voice;
    }

    @Override
    protected View build() {
        LinearLayout root = Ui.column(c);

        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        chips = Ui.row(c);
        chips.setPadding(Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 12), Ui.dp(c, 4));
        hs.addView(chips);
        root.addView(hs);

        orb = new OrbView(c);
        orb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleListening();
            }
        });
        root.addView(orb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 220)));

        stateText = Ui.muted(c, "Tap the orb to talk");
        stateText.setGravity(Gravity.CENTER);
        root.addView(stateText);
        partial = Ui.text(c, "", 15, Ui.TEXT);
        partial.setGravity(Gravity.CENTER);
        partial.setPadding(Ui.dp(c, 24), Ui.dp(c, 4), Ui.dp(c, 24), 0);
        root.addView(partial);

        timerRow = Ui.row(c);
        timerRow.setPadding(Ui.dp(c, 12), Ui.dp(c, 6), Ui.dp(c, 12), 0);
        root.addView(timerRow);

        transcriptScroll = new ScrollView(c);
        transcript = Ui.column(c);
        transcript.setPadding(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8));
        transcriptScroll.addView(transcript);
        root.addView(transcriptScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout input = Ui.row(c);
        input.setPadding(Ui.dp(c, 12), Ui.dp(c, 6), Ui.dp(c, 12), Ui.dp(c, 10));
        handsFreeChip = Ui.chip(c, "Hands-free", App.get().settings().handsFree(), Ui.GOOD);
        handsFreeChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean on = !App.get().settings().handsFree();
                App.get().settings().setHandsFree(on);
                handsFreeChip.setTextColor(on ? 0xFFFFFFFF : Ui.TEXT);
                handsFreeChip.setBackground(on ? Ui.rounded(c, Ui.GOOD, 20) : Ui.outlined(c, Ui.SURFACE_2, Ui.LINE, 20));
                Ui.toast(c, on ? "I'll listen again after each answer." : "Tap the orb each time.");
            }
        });
        input.addView(handsFreeChip);
        final EditText box = Ui.field(c, "", "Type a message", false);
        box.setImeOptions(EditorInfo.IME_ACTION_SEND);
        LinearLayout.LayoutParams lp = Ui.weight(1);
        lp.leftMargin = Ui.dp(c, 8);
        lp.rightMargin = Ui.dp(c, 8);
        input.addView(box, lp);
        Button send = Ui.button(c, "Send", Ui.ACCENT);
        View.OnClickListener sendIt = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String t = box.getText().toString().trim();
                if (t.isEmpty()) return;
                box.setText("");
                handle(t);
            }
        };
        send.setOnClickListener(sendIt);
        final View.OnClickListener sendRef = sendIt;
        box.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                sendRef.onClick(v);
                return true;
            }
        });
        input.addView(send);
        root.addView(input);
        return root;
    }

    @Override
    public void onShow() {
        List<Agent> agents = App.get().store().agents();
        Agent wanted = App.get().store().agent(App.get().settings().activeAgent());
        if (agent == null || !agents.contains(agent) || wanted != agent) select(wanted, true);
        else fillChips();
        host.retitle(this);
    }

    @Override
    public void onHide() {
        host.speechIn().cancel();
        host.speechOut().stop();
        if (orb != null) orb.setState(OrbView.State.IDLE);
    }

    private void fillChips() {
        chips.removeAllViews();
        for (final Agent a : App.get().store().agents()) {
            TextView chip = Ui.chip(c, a.name, a == agent, a.color);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (a != agent) select(a, true);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(c, 8);
            chips.addView(chip, lp);
        }
    }

    private void select(Agent a, boolean greet) {
        host.speechIn().cancel();
        host.speechOut().stop();
        agent = a;
        ended = false;
        if (a == null) return;
        App.get().settings().setActiveAgent(a.id);
        orb.setColor(a.color);
        orb.setState(OrbView.State.IDLE);
        transcript.removeAllViews();
        fillChips();
        host.retitle(this);
        if (greet) bubble(engine.greeting(a, System.currentTimeMillis()), false, a.persona.isEmpty() ? null : a.persona);
        stateText.setText("Tap the orb to talk");
    }

    private void toggleListening() {
        if (agent == null) return;
        if (host.speechIn().active()) {
            host.speechIn().stop();
            return;
        }
        host.speechOut().stop();
        host.withMic(new Runnable() {
            @Override
            public void run() {
                listen();
            }
        }, new Runnable() {
            @Override
            public void run() {
                stateText.setText("Microphone permission is off. Type below instead.");
            }
        });
    }

    private void listen() {
        ended = false;
        orb.setState(OrbView.State.LISTENING);
        stateText.setText("Starting…");
        partial.setText("");
        host.speechIn().listen(agent.language, App.get().settings().onDeviceOnly(), new SpeechIn.Listener() {
            @Override
            public void onListening() {
                stateText.setText("Listening… tap the orb to stop");
            }

            @Override
            public void onLevel(float level) {
                orb.setLevel(level);
            }

            @Override
            public void onPartial(String text) {
                partial.setText(text);
            }

            @Override
            public void onHeard(String text) {
                partial.setText("");
                handle(text);
            }

            @Override
            public void onNothing(String message) {
                orb.setState(OrbView.State.IDLE);
                partial.setText("");
                stateText.setText(message);
            }
        });
    }

    private void handle(String said) {
        if (agent == null) return;
        bubble(said, true, null);
        Reply r = engine.respond(agent, said, System.currentTimeMillis());
        String meta = r.understood()
                ? r.skill.name + String.format(Locale.US, " · %.0f%%", r.score * 100)
                : "no skill matched";
        if (r.effect.kind == Effect.Kind.LOGGED) {
            App.get().store().saveLog();
            meta += " · saved to the log";
        }
        if (r.effect.kind == Effect.Kind.TIMER) startTimer(r.effect.seconds, r.skill.name);
        bubble(r.text, false, meta);
        ended = r.effect.kind == Effect.Kind.END_CONVERSATION;
        say(r.text, !ended);
    }

    private void say(String text, final boolean mayListenAgain) {
        orb.setState(OrbView.State.THINKING);
        stateText.setText("Speaking…");
        host.speechOut().speak(agent, text, new SpeechOut.Listener() {
            @Override
            public void onSpeaking() {
                orb.setState(OrbView.State.SPEAKING);
            }

            @Override
            public void onDone() {
                orb.setState(OrbView.State.IDLE);
                stateText.setText("Tap the orb to talk");
                if (mayListenAgain && App.get().settings().handsFree() && !ended) toggleListening();
            }

            @Override
            public void onNote(String note) {
                stateText.setText(note);
            }
        });
    }

    private void bubble(String text, boolean mine, String meta) {
        LinearLayout wrap = Ui.column(c);
        wrap.setGravity(mine ? Gravity.END : Gravity.START);
        TextView t = Ui.text(c, text, 15, Ui.TEXT);
        t.setTextIsSelectable(true);
        t.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 10));
        int color = mine ? Ui.SURFACE_2 : (Ui.opaque(agent.color) & 0x00FFFFFF) | 0x33000000;
        t.setBackground(Ui.rounded(c, color, 16));
        t.setMaxWidth(Math.round(c.getResources().getDisplayMetrics().widthPixels * 0.8f));
        wrap.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (meta != null) {
            TextView m = Ui.text(c, meta, 11, Ui.MUTED);
            m.setPadding(Ui.dp(c, 6), Ui.dp(c, 2), 0, 0);
            wrap.addView(m);
        }
        transcript.addView(wrap, Ui.gapBelow(c, 10));
        transcriptScroll.post(new Runnable() {
            @Override
            public void run() {
                transcriptScroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void startTimer(long seconds, String label) {
        final TextView chip = Ui.chip(c, "", true, agent.color);
        final Timer timer = new Timer(System.currentTimeMillis() + seconds * 1000, label, chip);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                timers.remove(timer);
                timerRow.removeView(chip);
                Ui.toast(c, "Timer cancelled");
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(c, 8);
        timerRow.addView(chip, lp);
        timers.add(timer);
        App.get().cancelMain(tick);
        tickTimers();
    }

    private void tickTimers() {
        long now = System.currentTimeMillis();
        List<Timer> done = new ArrayList<Timer>();
        for (Timer t : timers) {
            long left = Math.max(0, (t.endAt - now + 999) / 1000);
            t.view.setText(String.format(Locale.US, "⏱ %s %d:%02d  ✕", t.label, left / 60, left % 60));
            if (left == 0) done.add(t);
        }
        for (Timer t : done) {
            timers.remove(t);
            timerRow.removeView(t.view);
            timerDone(t);
        }
        if (!timers.isEmpty()) App.get().mainDelayed(tick, 1000 - (now % 1000));
    }

    private void timerDone(Timer t) {
        Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null && v.hasVibrator()) v.vibrate(VibrationEffect.createWaveform(new long[] {0, 400, 200, 400}, -1));
        if (agent == null) return;
        bubble("Time's up.", false, t.label + " finished");
        if (!host.speechIn().active()) say("Time's up.", false);
    }

    @Override
    public void onDestroy() {
        App.get().cancelMain(tick);
    }
}
