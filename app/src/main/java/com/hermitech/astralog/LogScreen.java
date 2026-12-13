package com.hermitech.astralog;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.hermitech.astralog.core.Agent;
import com.hermitech.astralog.core.LogBook;
import com.hermitech.astralog.core.LogEntry;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** The voice log: search, read, delete, and export as Markdown. */
public final class LogScreen extends Screen {
    private LinearLayout list;
    private EditText search;

    public LogScreen(MainActivity host) {
        super(host);
    }

    @Override
    public String title() {
        return "Log";
    }

    @Override
    public String subtitle() {
        int n = App.get().store().log().size();
        return n == 1 ? "1 entry, kept on this phone" : n + " entries, kept on this phone";
    }

    @Override
    protected View build() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout page = Ui.page(c, holder);
        search = Ui.field(c, "", "Search words or #tags", false);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                fill();
            }
        });
        page.addView(search, Ui.gapBelow(c, 10));
        LinearLayout actions = Ui.row(c);
        Button export = Ui.ghost(c, "Export Markdown");
        export.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportMarkdown();
            }
        });
        Button share = Ui.ghost(c, "Share");
        share.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.shareText("AstraLog", App.get().store().log().toMarkdown(TimeZone.getDefault()));
            }
        });
        actions.addView(export, Ui.weight(1));
        actions.addView(Ui.space(c, 1), new LinearLayout.LayoutParams(Ui.dp(c, 8), 1));
        actions.addView(share, Ui.weight(1));
        page.addView(actions, Ui.gapBelow(c, 14));
        list = Ui.column(c);
        page.addView(list);
        return holder[0];
    }

    @Override
    public void onShow() {
        fill();
        host.retitle(this);
    }

    private void fill() {
        list.removeAllViews();
        LogBook log = App.get().store().log();
        String q = search.getText().toString().trim();
        List<LogEntry> entries = q.isEmpty() ? new java.util.ArrayList<LogEntry>(log.all()) : log.search(q.replace("#", ""));
        if (entries.isEmpty()) {
            list.addView(Ui.muted(c, q.isEmpty()
                    ? "Nothing logged yet. In Converse, say \"log\" and then what happened, for example \"log took my vitamins\"."
                    : "No entry matches."));
            return;
        }
        SimpleDateFormat day = new SimpleDateFormat("EEEE d MMMM", Locale.getDefault());
        SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String current = null;
        for (int i = entries.size() - 1; i >= 0; i--) {
            final LogEntry e = entries.get(i);
            String d = day.format(new Date(e.time));
            if (!d.equals(current)) {
                list.addView(Ui.label(c, d));
                current = d;
            }
            LinearLayout row = Ui.row(c);
            row.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
            row.setBackground(Ui.rounded(c, Ui.SURFACE, 12));
            TextView t = Ui.text(c, time.format(new Date(e.time)), 13, Ui.MUTED);
            t.setPadding(0, 0, Ui.dp(c, 12), 0);
            row.addView(t);
            LinearLayout body = Ui.column(c);
            body.addView(Ui.body(c, e.text));
            Agent a = agentOf(e.agentId);
            if (a != null) body.addView(Ui.text(c, "via " + a.name, 11, Ui.opaque(a.color)));
            row.addView(body, Ui.weight(1));
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    confirmDelete(e);
                    return true;
                }
            });
            list.addView(row, Ui.gapBelow(c, 6));
        }
        TextView hint = Ui.muted(c, "Hold an entry to delete it.");
        hint.setPadding(0, Ui.dp(c, 8), 0, 0);
        list.addView(hint);
    }

    private Agent agentOf(String id) {
        for (Agent a : App.get().store().agents()) if (a.id.equals(id)) return a;
        return null;
    }

    private void confirmDelete(final LogEntry e) {
        new AlertDialog.Builder(c).setTitle("Delete this entry?").setMessage(e.text)
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        App.get().store().log().remove(e.id);
                        App.get().store().saveLog();
                        fill();
                        host.retitle(LogScreen.this);
                    }
                })
                .setNegativeButton("Keep", null).show();
    }

    private void exportMarkdown() {
        final String md = App.get().store().log().toMarkdown(TimeZone.getDefault());
        String name = "astralog-" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) + ".md";
        host.createDocument("text/markdown", name, new MainActivity.DocResult() {
            @Override
            public void onUri(final Uri uri) {
                App.get().async(new App.Task<Void>() {
                    @Override
                    public Void run() throws Exception {
                        OutputStream out = c.getContentResolver().openOutputStream(uri, "wt");
                        if (out == null) throw new java.io.IOException("Couldn't write there.");
                        try {
                            out.write(md.getBytes("UTF-8"));
                        } finally {
                            out.close();
                        }
                        return null;
                    }
                }, new App.Callback<Void>() {
                    @Override
                    public void done(Void v) {
                        Ui.toast(c, "Log exported");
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
