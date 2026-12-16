package com.hermitech.astralog;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The single activity: a top bar, the current screen and four tabs. */
public final class MainActivity extends Activity {
    private static final int REQ_MIC = 1;
    private static final int REQ_DOC = 100;
    private static final String STATE_TAB = "astralog.selected_tab";

    private FrameLayout content;
    private TextView titleView;
    private TextView subtitleView;
    private TextView backView;
    private final List<TextView> tabs = new ArrayList<TextView>();
    private Screen[] roots;
    private final List<Screen> stack = new ArrayList<Screen>();
    private int tab;
    private Runnable afterMic;
    private Runnable micDenied;
    private DocResult docResult;
    private SpeechOut speechOut;
    private SpeechIn speechIn;

    public interface DocResult {
        void onUri(Uri uri);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        speechOut = new SpeechOut(this);
        speechIn = new SpeechIn(this);

        LinearLayout shell = Ui.column(this);
        shell.setBackgroundColor(Ui.BG);
        shell.setFitsSystemWindows(true);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 6));
        backView = Ui.text(this, "‹", 30, Ui.TEXT);
        backView.setContentDescription("Back");
        backView.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 14), Ui.dp(this, 4));
        backView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });
        bar.addView(backView);
        LinearLayout titles = Ui.column(this);
        titleView = Ui.title(this, "");
        subtitleView = Ui.muted(this, "");
        titles.addView(titleView);
        titles.addView(subtitleView);
        bar.addView(titles, Ui.weight(1));
        TextView settings = Ui.text(this, "⚙", 22, Ui.MUTED);
        settings.setContentDescription("Settings");
        settings.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        settings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                push(new SettingsScreen(MainActivity.this));
            }
        });
        bar.addView(settings);
        shell.addView(bar);

        content = new FrameLayout(this);
        shell.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout nav = Ui.row(this);
        nav.setBackgroundColor(Ui.SURFACE);
        nav.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        String[][] names = {{"◉", "Converse"}, {"✦", "Studio"}, {"♪", "Voice Lab"}, {"☰", "Log"}};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView t = Ui.text(this, names[i][0] + "\n" + names[i][1], 12, Ui.MUTED);
            t.setContentDescription(names[i][1]);
            t.setMinHeight(Ui.dp(this, 52));
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(index);
                }
            });
            tabs.add(t);
            nav.addView(t, Ui.weight(1));
        }
        shell.addView(nav);
        setContentView(shell);

        roots = new Screen[] {new ConverseScreen(this), new StudioScreen(this), new VoiceLabScreen(this), new LogScreen(this)};
        int initialTab = state == null ? 0 : Math.max(0, Math.min(3, state.getInt(STATE_TAB, 0)));
        selectTab(initialTab);
        if (!App.get().settings().consentSeen()) showConsent();
        showLastCrash();
    }

    private void showLastCrash() {
        java.io.File f = App.get().crashFile();
        if (!f.exists()) return;
        final String text;
        try {
            text = Store.read(f);
        } catch (java.io.IOException e) {
            return;
        } finally {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        new AlertDialog.Builder(this)
                .setTitle("AstraLog Studio closed unexpectedly last time")
                .setMessage(text.length() > 1500 ? text.substring(0, 1500) + "…" : text)
                .setPositiveButton("Share report", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        shareText("AstraLog Studio crash report", text);
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    public SpeechOut speechOut() {
        return speechOut;
    }

    public SpeechIn speechIn() {
        return speechIn;
    }

    private void showConsent() {
        new AlertDialog.Builder(this)
                .setTitle("Your voice, your device")
                .setMessage("AstraLog Studio runs agents on this phone. Listening uses the phone's on-device "
                        + "recognizer, and nothing is sent to the internet.\n\n"
                        + "Voice Lab can clone a voice on a voice server on your own network, such as mimvox. "
                        + "Clone only your own voice or a voice whose owner gave you explicit permission, and "
                        + "follow your voice server's licence: mimvox and its OmniVoice voices are for "
                        + "non-commercial use only.")
                .setCancelable(false)
                .setPositiveButton("I understand", null)
                .show();
        App.get().settings().setConsentSeen();
    }

    public void selectTab(int index) {
        if (roots == null || index < 0 || index >= roots.length) return;
        if (index == tab && !stack.isEmpty()) while (!stack.isEmpty()) popQuietly();
        while (!stack.isEmpty()) popQuietly();
        if (roots[tab] != null && index != tab) roots[tab].onHide();
        tab = index;
        for (int i = 0; i < tabs.size(); i++) {
            TextView t = tabs.get(i);
            boolean on = i == index;
            t.setTextColor(on ? Ui.TEXT : Ui.MUTED);
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            t.setBackground(on ? Ui.rounded(this, Ui.SURFACE_2, 14) : null);
        }
        show(roots[index]);
    }

    private Screen top() {
        return stack.isEmpty() ? roots[tab] : stack.get(stack.size() - 1);
    }

    private void show(Screen s) {
        content.removeAllViews();
        View v = s.view();
        if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
        content.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        titleView.setText(s.title());
        String sub = s.subtitle();
        subtitleView.setText(sub);
        subtitleView.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
        backView.setVisibility(stack.isEmpty() ? View.GONE : View.VISIBLE);
        s.onShow();
    }

    /** Shows a screen on top of the current one. */
    public void push(Screen s) {
        top().onHide();
        stack.add(s);
        show(s);
    }

    /** Closes the top pushed screen. */
    public void pop() {
        if (stack.isEmpty()) return;
        popQuietly();
        show(top());
    }

    private void popQuietly() {
        Screen s = stack.remove(stack.size() - 1);
        s.onHide();
        s.onDestroy();
    }

    /** Re-shows a screen that rebuilt itself, when it is on top. */
    void refresh(Screen s) {
        if (top() == s) show(s);
    }

    /** Updates the bar when a screen's title or subtitle changed. */
    public void retitle(Screen s) {
        if (top() != s) return;
        titleView.setText(s.title());
        String sub = s.subtitle();
        subtitleView.setText(sub);
        subtitleView.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onBackPressed() {
        if (top().onBack()) return;
        if (!stack.isEmpty()) {
            pop();
            return;
        }
        if (tab != 0) {
            selectTab(0);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        out.putInt(STATE_TAB, tab);
        super.onSaveInstanceState(out);
    }

    /** Runs {@code then} once the microphone permission is granted. */
    public void withMic(Runnable then, Runnable denied) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            then.run();
            return;
        }
        afterMic = then;
        micDenied = denied;
        requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, REQ_MIC);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != REQ_MIC) return;
        Runnable ok = afterMic, no = micDenied;
        afterMic = null;
        micDenied = null;
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (granted && ok != null) ok.run();
        else if (!granted && no != null) no.run();
    }

    /** Opens a JSON or text file chosen by the user. */
    public void openDocument(String mime, DocResult result) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        docResult = result;
        startActivityForResult(i, REQ_DOC);
    }

    /** Asks where to save a new file. */
    public void createDocument(String mime, String name, DocResult result) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_TITLE, name);
        docResult = result;
        startActivityForResult(i, REQ_DOC);
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != REQ_DOC) return;
        DocResult r = docResult;
        docResult = null;
        if (result == RESULT_OK && data != null && data.getData() != null && r != null) r.onUri(data.getData());
    }

    /** Shares text with another app (a notes app, a messenger) through the system share sheet. */
    public void shareText(String subject, String text) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, subject));
    }

    @Override
    protected void onPause() {
        super.onPause();
        speechIn.cancel();
    }

    @Override
    protected void onDestroy() {
        if (roots != null) for (Screen s : roots) s.onDestroy();
        speechIn.cancel();
        speechOut.shutdown();
        super.onDestroy();
    }
}
