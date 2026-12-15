package com.hermitech.astralog;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Locale;

/** Listening, the phrase cache, and what the app does with your data. */
public final class SettingsScreen extends Screen {
    private TextView cacheLine;

    public SettingsScreen(MainActivity host) {
        super(host);
    }

    @Override
    public String title() {
        return "Settings";
    }

    @Override
    protected View build() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout page = Ui.page(c, holder);

        LinearLayout listen = Ui.card(c);
        listen.addView(Ui.heading(c, "Listening"));
        listen.addView(toggle("Prefer on-device recognition",
                "Asks the recognizer to stay offline. On Android 12 and later with an on-device model, nothing leaves the phone.",
                App.get().settings().onDeviceOnly(), new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean on) {
                        App.get().settings().setOnDeviceOnly(on);
                    }
                }));
        TextView mode = Ui.muted(c, "This phone: " + host.speechIn().mode(App.get().settings().onDeviceOnly()) + ".");
        mode.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        listen.addView(mode);
        Button speech = Ui.ghost(c, "Open the phone's voice settings");
        speech.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    host.startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
                } catch (Exception e) {
                    host.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                }
            }
        });
        listen.addView(speech);
        page.addView(listen, Ui.gapBelow(c, 12));

        LinearLayout cache = Ui.card(c);
        cache.addView(Ui.heading(c, "Offline phrase packs"));
        cacheLine = Ui.muted(c, "");
        cacheLine.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 8));
        cache.addView(cacheLine);
        Button clear = Ui.ghost(c, "Clear phrase packs");
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(c).setTitle("Clear every phrase pack?")
                        .setMessage("Agents with server voices will speak with the phone's voice until you render them again.")
                        .setPositiveButton("Clear", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                App.get().phrases().clear();
                                showCache();
                            }
                        }).setNegativeButton("Keep", null).show();
            }
        });
        cache.addView(clear);
        page.addView(cache, Ui.gapBelow(c, 12));
        showCache();

        LinearLayout local = Ui.card(c);
        local.addView(Ui.heading(c, "Embedded voice engine"));
        local.addView(Ui.muted(c, App.get().embeddedVoice().status()
                + ". The local path does not need a network connection."));
        page.addView(local, Ui.gapBelow(c, 12));

        LinearLayout about = Ui.card(c);
        about.addView(Ui.heading(c, "About"));
        TextView text = Ui.muted(c, "AstraLog Studio 0.1.0 by HermiTech.\n\n"
                + "Agents, the log, voice runtime and phrase packs stay in this app's private storage. The embedded "
                + "voice path is local; the legacy server path is optional.\n\n"
                + "mimvox is a separate program by its own author, under the PolyForm Noncommercial licence. "
                + "AstraLog Studio contains none of its code; it talks to mimvox's local HTTP API. Voices made with "
                + "mimvox's OmniVoice model are for non-commercial use only.\n\n"
                + "Clone only your own voice, or a voice whose owner gave you explicit permission.");
        text.setPadding(0, Ui.dp(c, 4), 0, 0);
        about.addView(text);
        page.addView(about);
        return holder[0];
    }

    private void showCache() {
        PhraseCache p = App.get().phrases();
        cacheLine.setText(String.format(Locale.US, "%d lines, %.1f MB on this phone.", p.count(), p.bytes() / 1048576.0));
    }

    private View toggle(String title, String detail, boolean on, CompoundButton.OnCheckedChangeListener l) {
        LinearLayout row = Ui.row(c);
        LinearLayout text = Ui.column(c);
        text.addView(Ui.body(c, title));
        text.addView(Ui.text(c, detail, 12, Ui.MUTED));
        row.addView(text, Ui.weight(1));
        Switch s = new Switch(c);
        s.setChecked(on);
        s.setOnCheckedChangeListener(l);
        row.addView(s);
        return row;
    }
}
