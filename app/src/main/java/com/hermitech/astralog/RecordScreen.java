package com.hermitech.astralog;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.hermitech.astralog.core.VoiceServer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Locale;

/** Records a server script part by part on the phone and sends each take to the voice server. */
public final class RecordScreen extends Screen {
    private final VoiceServer.Script script;
    private final String voiceName;
    private final String language;
    private final WavRecorder recorder = new WavRecorder();
    private String voiceId;
    private int part;
    private int uploaded;
    private File take;

    private TextView partTitle;
    private TextView partText;
    private TextView clock;
    private TextView verdict;
    private LevelView level;
    private Button recordButton;
    private Button playButton;
    private Button sendButton;

    public RecordScreen(MainActivity host, VoiceServer.Script script, String voiceName, String language) {
        super(host);
        this.script = script;
        this.voiceName = voiceName;
        this.language = language;
    }

    @Override
    public String title() {
        return voiceName;
    }

    @Override
    public String subtitle() {
        return script.title + " · part " + (part + 1) + " of " + script.parts.size();
    }

    @Override
    protected View build() {
        LinearLayout root = Ui.column(c);
        int p = Ui.dp(c, 16);
        root.setPadding(p, Ui.dp(c, 4), p, p);
        partTitle = Ui.heading(c, "");
        root.addView(partTitle);
        ScrollView sv = new ScrollView(c);
        partText = Ui.text(c, "", 19, Ui.TEXT);
        partText.setLineSpacing(0, 1.35f);
        partText.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        sv.addView(partText);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        level = new LevelView(c);
        root.addView(level, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 48)));
        clock = Ui.muted(c, "");
        root.addView(clock);
        verdict = Ui.text(c, "", 13, Ui.MUTED);
        verdict.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 8));
        root.addView(verdict);

        LinearLayout buttons = Ui.row(c);
        recordButton = Ui.button(c, "● Record", Ui.BAD);
        recordButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleRecord();
            }
        });
        playButton = Ui.ghost(c, "▶ Play");
        playButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (take != null) host.speechOut().playFile(take, new SpeechOut.Listener() {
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
        sendButton = Ui.button(c, "Send take", Ui.GOOD);
        sendButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                send();
            }
        });
        buttons.addView(recordButton, Ui.weight(1));
        buttons.addView(Ui.space(c, 1), new LinearLayout.LayoutParams(Ui.dp(c, 8), 1));
        buttons.addView(playButton, Ui.weight(1));
        buttons.addView(Ui.space(c, 1), new LinearLayout.LayoutParams(Ui.dp(c, 8), 1));
        buttons.addView(sendButton, Ui.weight(1));
        root.addView(buttons);
        showPart();
        return root;
    }

    private void showPart() {
        VoiceServer.Part pt = script.parts.get(part);
        partTitle.setText(pt.title);
        partText.setText(pt.text);
        clock.setText(String.format(Locale.US, "Read at an easy pace, about %.0f seconds. A quiet room helps.", pt.estSeconds));
        verdict.setText("");
        take = null;
        level.reset();
        playButton.setEnabled(false);
        sendButton.setEnabled(false);
        host.retitle(this);
    }

    private void toggleRecord() {
        if (recorder.recording()) {
            try {
                take = recorder.stop();
                recordButton.setText("● Record again");
                playButton.setEnabled(true);
                sendButton.setEnabled(true);
            } catch (Exception e) {
                verdict.setTextColor(Ui.BAD);
                verdict.setText(App.explain(e));
            }
            host.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            return;
        }
        host.withMic(new Runnable() {
            @Override
            public void run() {
                startRecording();
            }
        }, new Runnable() {
            @Override
            public void run() {
                verdict.setText("Microphone permission is off.");
            }
        });
    }

    private void startRecording() {
        host.speechOut().stop();
        File dir = new File(c.getCacheDir(), "takes");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File target = new File(dir, "part" + (part + 1) + ".wav");
        try {
            recorder.start(target, new WavRecorder.Listener() {
                @Override
                public void onLevel(final double lvl, final double seconds) {
                    App.get().main(new Runnable() {
                        @Override
                        public void run() {
                            level.push(lvl);
                            clock.setText(String.format(Locale.US, "Recording  %d:%02d", (int) seconds / 60, (int) seconds % 60));
                        }
                    });
                }
            });
            host.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            recordButton.setText("■ Stop");
            playButton.setEnabled(false);
            sendButton.setEnabled(false);
            verdict.setText("");
        } catch (Exception e) {
            verdict.setTextColor(Ui.BAD);
            verdict.setText(App.explain(e));
        }
    }

    private void send() {
        if (take == null) return;
        final ServerClient s = App.get().server();
        final File file = take;
        final int index = script.parts.get(part).index;
        final double expected = script.parts.get(part).estSeconds;
        sendButton.setEnabled(false);
        recordButton.setEnabled(false);
        verdict.setTextColor(Ui.MUTED);
        verdict.setText("Sending to your PC and checking the take…");
        App.get().async(new App.Task<JSONObject>() {
            @Override
            public JSONObject run() throws Exception {
                if (voiceId == null) {
                    JSONObject p = new JSONObject();
                    p.put("name", voiceName);
                    p.put("preset", script.id);
                    p.put("language", language);
                    JSONObject made = s.rpc("voices.create", p);
                    JSONObject voice = made.optJSONObject("voice");
                    if (voice == null || voice.optString("id").isEmpty()) throw new java.io.IOException("The server didn't make the voice.");
                    voiceId = voice.optString("id");
                }
                String path = s.upload(file, "part" + index + ".wav");
                JSONObject p = new JSONObject();
                p.put("voice_id", voiceId);
                p.put("part_index", index);
                p.put("path", path);
                p.put("expected_s", expected);
                return s.rpc("dataset.add", p);
            }
        }, new App.Callback<JSONObject>() {
            @Override
            public void done(JSONObject r) {
                recordButton.setEnabled(true);
                JSONObject pt = r.optJSONObject("part");
                String v = pt == null ? "ok" : pt.optString("verdict", "ok");
                StringBuilder msg = new StringBuilder();
                JSONArray issues = pt == null ? null : pt.optJSONArray("issues");
                if (issues != null) for (int i = 0; i < issues.length(); i++) msg.append("\n• ").append(issues.optString(i));
                if ("bad".equals(v)) {
                    verdict.setTextColor(Ui.BAD);
                    verdict.setText("The server can't use this take. Record it again." + msg);
                    sendButton.setEnabled(true);
                    return;
                }
                verdict.setTextColor("warn".equals(v) ? Ui.WARN : Ui.GOOD);
                verdict.setText(("warn".equals(v) ? "Kept, with notes:" : "Kept.") + msg);
                uploaded++;
                next();
            }

            @Override
            public void failed(Exception e) {
                recordButton.setEnabled(true);
                sendButton.setEnabled(true);
                verdict.setTextColor(Ui.BAD);
                verdict.setText(App.explain(e));
            }
        });
    }

    private void next() {
        if (part + 1 < script.parts.size()) {
            App.get().mainDelayed(new Runnable() {
                @Override
                public void run() {
                    part++;
                    recordButton.setText("● Record");
                    showPart();
                }
            }, 1200);
            return;
        }
        finish();
    }

    private void finish() {
        AlertDialog.Builder b = new AlertDialog.Builder(c).setTitle(voiceName + " is recorded");
        if (script.trains) {
            b.setMessage("All parts are on your PC. Training makes it sound most like you; it runs on the PC and can "
                    + "take a while (hours without a graphics card). The voice already works without training.")
                    .setPositiveButton("Start training", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            train();
                        }
                    })
                    .setNegativeButton("Not now", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            host.pop();
                        }
                    });
        } else {
            b.setMessage("The voice is ready. Pick it for an agent in Studio, under Voice.")
                    .setPositiveButton("Done", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            host.pop();
                        }
                    });
        }
        b.setCancelable(false).show();
    }

    private void train() {
        final ServerClient s = App.get().server();
        App.get().async(new App.Task<JSONObject>() {
            @Override
            public JSONObject run() throws Exception {
                JSONObject p = new JSONObject();
                p.put("voice_id", voiceId);
                return s.rpc("train.start", p);
            }
        }, new App.Callback<JSONObject>() {
            @Override
            public void done(JSONObject r) {
                Ui.toast(c, "Training started on your PC. Follow it in mimvox.");
                host.pop();
            }

            @Override
            public void failed(Exception e) {
                Ui.toast(c, "Training didn't start: " + App.explain(e));
                host.pop();
            }
        });
    }

    @Override
    public boolean onBack() {
        if (recorder.recording()) {
            Ui.toast(c, "Stop the recording first.");
            return true;
        }
        if (uploaded > 0 && part + 1 < script.parts.size()) {
            new AlertDialog.Builder(c).setTitle("Stop here?")
                    .setMessage(uploaded + " of " + script.parts.size() + " parts are on your PC. You can finish the rest in mimvox.")
                    .setPositiveButton("Stop", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            host.pop();
                        }
                    })
                    .setNegativeButton("Keep recording", null).show();
            return true;
        }
        return false;
    }

    @Override
    public void onHide() {
        if (recorder.recording()) {
            try {
                recorder.stop();
            } catch (Exception ignored) {
                // leaving the screen
            }
        }
        host.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        host.speechOut().stop();
    }
}
