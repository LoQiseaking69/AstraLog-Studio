package com.hermitech.astralog;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** The agent's presence: a breathing orb that ripples while listening and pulses while speaking. */
public final class OrbView extends View {
    public enum State { IDLE, LISTENING, THINKING, SPEAKING }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator clock;
    private State state = State.IDLE;
    private int color = Ui.ACCENT;
    private float level;
    private float shownLevel;
    private float t;

    public OrbView(Context c) {
        super(c);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.dp(c, 2));
        clock = ValueAnimator.ofFloat(0f, 1f);
        clock.setDuration(4000);
        clock.setRepeatCount(ValueAnimator.INFINITE);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                t = (Float) a.getAnimatedValue();
                shownLevel += (level - shownLevel) * 0.25f;
                invalidate();
            }
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        clock.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        clock.cancel();
        super.onDetachedFromWindow();
    }

    public void setColor(int rgb) {
        color = Ui.opaque(rgb);
        invalidate();
    }

    public void setState(State s) {
        state = s;
        if (s == State.IDLE) level = 0;
    }

    public State state() {
        return state;
    }

    /** 0..1, from the microphone or the voice. */
    public void setLevel(float l) {
        level = Math.max(0f, Math.min(1f, l));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float base = Math.min(w, h) * 0.26f;
        double phase = t * Math.PI * 2;
        float breathe = (float) Math.sin(phase) * 0.03f;
        float pulse;
        switch (state) {
            case LISTENING:
                pulse = 0.08f + shownLevel * 0.25f;
                break;
            case SPEAKING:
                pulse = 0.06f + (float) Math.abs(Math.sin(phase * 6)) * 0.12f;
                break;
            case THINKING:
                pulse = 0.04f;
                break;
            default:
                pulse = 0f;
        }
        float r = base * (1f + breathe + pulse);

        // Rings travelling outward
        int rings = state == State.IDLE ? 2 : 4;
        for (int i = 0; i < rings; i++) {
            float p = (t * (state == State.LISTENING ? 2.5f : 1f) + i / (float) rings) % 1f;
            float rr = r * (1.05f + p * 0.9f);
            ring.setColor(color);
            ring.setAlpha((int) (140 * (1f - p) * (state == State.IDLE ? 0.4f : 1f)));
            canvas.drawCircle(cx, cy, rr, ring);
        }
        // Thinking: a satellite going round
        if (state == State.THINKING) {
            float a = (float) (phase * 3);
            fill.setShader(null);
            fill.setColor(0xFFFFFFFF);
            canvas.drawCircle(cx + (float) Math.cos(a) * r * 1.3f, cy + (float) Math.sin(a) * r * 1.3f, Ui.dp(getContext(), 4), fill);
        }
        // Glow and core
        fill.setShader(new RadialGradient(cx, cy, r * 1.6f, new int[] {(color & 0x00FFFFFF) | 0x66000000, 0x00000000},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * 1.6f, fill);
        int light = blend(color, 0xFFFFFFFF, 0.45f);
        fill.setShader(new RadialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.3f, new int[] {light, color, blend(color, 0xFF000000, 0.55f)},
                new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r, fill);
        fill.setShader(null);
    }

    private static int blend(int a, int b, float f) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | ((int) (ar + (br - ar) * f) << 16) | ((int) (ag + (bg - ag) * f) << 8) | (int) (ab + (bb - ab) * f);
    }
}
