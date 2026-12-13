package com.hermitech.astralog;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** A scrolling bar graph of recent input levels, for recording takes. */
public final class LevelView extends View {
    private final float[] history = new float[64];
    private int head;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int color = Ui.ACCENT;

    public LevelView(Context c) {
        super(c);
    }

    public void setColor(int rgb) {
        color = Ui.opaque(rgb);
    }

    /** Linear RMS 0..1; shown on a rough decibel scale. */
    public void push(double rms) {
        double db = 20 * Math.log10(Math.max(rms, 1e-5));
        float v = (float) Math.max(0, Math.min(1, (db + 60) / 60));
        history[head] = v;
        head = (head + 1) % history.length;
        invalidate();
    }

    public void reset() {
        java.util.Arrays.fill(history, 0f);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float bw = w / history.length;
        for (int i = 0; i < history.length; i++) {
            float v = history[(head + i) % history.length];
            float bh = Math.max(Ui.dp(getContext(), 2), v * h);
            paint.setColor(v > 0.92f ? Ui.BAD : color);
            paint.setAlpha(90 + (int) (165 * i / (float) history.length));
            r.set(i * bw + bw * 0.2f, (h - bh) / 2f, (i + 1) * bw - bw * 0.2f, (h + bh) / 2f);
            c.drawRoundRect(r, bw, bw, paint);
        }
    }
}
