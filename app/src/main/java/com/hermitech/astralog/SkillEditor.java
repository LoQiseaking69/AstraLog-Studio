package com.hermitech.astralog;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.hermitech.astralog.core.Action;
import com.hermitech.astralog.core.Skill;

/** A dialog that edits one skill: name, action, trigger phrases and responses. */
public final class SkillEditor {
    private SkillEditor() {}

    public interface Done {
        void saved(Skill s);

        void deleted(Skill s);
    }

    static String help(Action a) {
        switch (a) {
            case LOG:
                return "Put {text} in a trigger to catch the entry, as in “log {text}”. Responses can use {text} and {count}.";
            case RECALL:
                return "Responses can use {entries} (today's entries with times) and {count}.";
            case LOG_STATUS:
                return "Responses can use {count} and {latest}.";
            case TIME:
                return "Responses can use {time}.";
            case DATE:
                return "Responses can use {date}.";
            case MATH:
                return "Put {expr} in a trigger, as in “what is {expr}”. Responses use {result}.";
            case TIMER:
                return "Triggers need {amount:number} and may have {unit} (seconds, minutes, hours). Responses use {duration}.";
            case REPEAT:
                return "Says the last answer again; responses are not used.";
            case HELP:
                return "Responses can use {skills}, the list of enabled skills.";
            case GOODBYE:
                return "Ends hands-free listening after the response.";
            default:
                return "Responses can use {agent}, {time}, {date}, and any {slot} from the trigger.";
        }
    }

    public static void show(final Context c, final Skill skill, final boolean isNew, final Done done) {
        ScrollView scroll = new ScrollView(c);
        LinearLayout col = Ui.column(c);
        int p = Ui.dp(c, 20);
        col.setPadding(p, Ui.dp(c, 8), p, 0);
        scroll.addView(col);

        col.addView(Ui.label(c, "Name"));
        final EditText name = Ui.field(c, isNew ? "" : skill.name, "Order coffee", false);
        col.addView(name);

        col.addView(Ui.label(c, "Action"));
        final Action[] chosen = {skill.action};
        final TextView action = Ui.chip(c, chosen[0].label + "  ▾", true, Ui.ACCENT);
        final TextView hint = Ui.muted(c, help(chosen[0]));
        hint.setPadding(0, Ui.dp(c, 6), 0, 0);
        action.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Action[] all = Action.values();
                String[] labels = new String[all.length];
                for (int i = 0; i < all.length; i++) labels[i] = all[i].label;
                new AlertDialog.Builder(c).setTitle("Action")
                        .setSingleChoiceItems(labels, chosen[0].ordinal(), new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                chosen[0] = Action.values()[which];
                                action.setText(chosen[0].label + "  ▾");
                                hint.setText(help(chosen[0]));
                                d.dismiss();
                            }
                        }).show();
            }
        });
        LinearLayout actionRow = Ui.row(c);
        actionRow.addView(action);
        col.addView(actionRow);
        col.addView(hint);

        col.addView(Ui.label(c, "Triggers, one per line"));
        final EditText triggers = Ui.field(c, join(skill.triggers), "order a {drink}\nI'd like a {drink}", true);
        triggers.setMinLines(3);
        col.addView(triggers);

        col.addView(Ui.label(c, "Responses, one per line (one is picked at random)"));
        final EditText responses = Ui.field(c, join(skill.responses), "One {drink}, coming up.", true);
        responses.setMinLines(3);
        col.addView(responses);
        col.addView(Ui.space(c, 12));

        AlertDialog.Builder b = new AlertDialog.Builder(c)
                .setTitle(isNew ? "New skill" : "Edit skill")
                .setView(scroll)
                .setPositiveButton("Done", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String n = name.getText().toString().trim();
                        skill.name = n.isEmpty() ? chosen[0].label : n;
                        skill.action = chosen[0];
                        skill.triggers.clear();
                        skill.triggers.addAll(lines(triggers.getText().toString()));
                        skill.responses.clear();
                        skill.responses.addAll(lines(responses.getText().toString()));
                        done.saved(skill);
                        if (skill.triggers.isEmpty() && skill.action != Action.SAY) {
                            Ui.toast(c, "This skill has no triggers, so it never runs.");
                        }
                    }
                })
                .setNegativeButton("Cancel", null);
        if (!isNew) {
            b.setNeutralButton("Delete", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    done.deleted(skill);
                }
            });
        }
        b.show();
    }

    private static String join(java.util.List<String> l) {
        StringBuilder s = new StringBuilder();
        for (String x : l) {
            if (s.length() > 0) s.append('\n');
            s.append(x);
        }
        return s.toString();
    }

    private static java.util.List<String> lines(String text) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (String l : text.split("\n")) {
            String t = l.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }
}
