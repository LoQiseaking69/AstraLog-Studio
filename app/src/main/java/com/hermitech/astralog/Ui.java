package com.hermitech.astralog;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The app's look, built in code: deep-space surfaces, rounded cards, one accent colour per agent. */
public final class Ui {
    private Ui() {}

    public static final int BG = 0xFF0B0E1A;
    public static final int SURFACE = 0xFF151A2E;
    public static final int SURFACE_2 = 0xFF1E2540;
    public static final int LINE = 0xFF2A3256;
    public static final int TEXT = 0xFFE8EBF7;
    public static final int MUTED = 0xFF9AA3C0;
    public static final int ACCENT = 0xFF7C5CFF;
    public static final int GOOD = 0xFF22C3A6;
    public static final int WARN = 0xFFFFB547;
    public static final int BAD = 0xFFFF5C7A;

    public static final int[] SWATCHES = {0x7C5CFF, 0x22C3A6, 0xFF7A59, 0x4DA3FF, 0xF2C94C, 0xFF5C7A, 0x9BE15D, 0xC77DFF};

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }

    public static GradientDrawable rounded(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable outlined(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable d = rounded(c, fill, radiusDp);
        d.setStroke(dp(c, 1), stroke);
        return d;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** A scrolling page with padding; add views to the returned column. */
    public static LinearLayout page(Context c, ScrollView[] holder) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        LinearLayout col = column(c);
        int p = dp(c, 16);
        col.setPadding(p, p, p, dp(c, 32));
        s.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        holder[0] = s;
        return col;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        l.setBackground(rounded(c, SURFACE, 18));
        return l;
    }

    public static LinearLayout.LayoutParams gapBelow(Context c, float dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, dp);
        return lp;
    }

    public static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    public static TextView title(Context c, String s) {
        TextView t = text(c, s, 22, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    public static TextView heading(Context c, String s) {
        TextView t = text(c, s, 16, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    public static TextView label(Context c, String s) {
        TextView t = text(c, s.toUpperCase(java.util.Locale.ROOT), 11, MUTED);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(c, 10), 0, dp(c, 4));
        return t;
    }

    public static TextView body(Context c, String s) {
        return text(c, s, 14, TEXT);
    }

    public static TextView muted(Context c, String s) {
        return text(c, s, 13, MUTED);
    }

    public static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    /** A filled button in the given colour. */
    public static Button button(Context c, String s, int color) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 44));
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), rounded(c, opaque(color), 14), null));
        return b;
    }

    /** A quiet outlined button. */
    public static Button ghost(Context c, String s) {
        Button b = button(c, s, SURFACE_2);
        b.setTextColor(TEXT);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), outlined(c, SURFACE_2, LINE, 14), null));
        return b;
    }

    public static TextView chip(Context c, String s, boolean on, int color) {
        TextView t = text(c, s, 13, on ? Color.WHITE : TEXT);
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setBackground(on ? rounded(c, opaque(color), 20) : outlined(c, SURFACE_2, LINE, 20));
        t.setClickable(true);
        return t;
    }

    public static EditText field(Context c, String value, String hint, boolean multiline) {
        EditText e = new EditText(c);
        e.setText(value);
        e.setHint(hint);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF5E6788);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setBackground(outlined(c, SURFACE_2, LINE, 12));
        int p = dp(c, 12);
        e.setPadding(p, p, p, p);
        if (multiline) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(2);
            e.setGravity(Gravity.TOP | Gravity.START);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setSingleLine(true);
        }
        return e;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.topMargin = dp(c, 10);
        lp.bottomMargin = dp(c, 10);
        v.setLayoutParams(lp);
        return v;
    }

    public static View space(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, dp)));
        return v;
    }

    public static void toast(Context c, String s) {
        android.widget.Toast.makeText(c, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    public static String hex(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }
}
