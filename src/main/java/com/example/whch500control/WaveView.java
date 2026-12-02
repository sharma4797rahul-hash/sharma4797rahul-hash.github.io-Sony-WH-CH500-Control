package com.example.whch500control;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Animated 3D-style equalizer wave: glossy rounded bars that move while music plays. */
public class WaveView extends View {

    private static final int BARS = 15;

    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Shader[] shaders = new Shader[BARS];

    private ValueAnimator animator;
    private float phase = 0f;
    private float level = 0f;
    private boolean playing = false;

    public WaveView(Context context) {
        super(context);
        init();
    }

    public WaveView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        shinePaint.setColor(0x66FFFFFF);
        glowPaint.setColor(0x33FF5555);
    }

    public void setPlaying(boolean value) {
        if (value == playing) return;
        playing = value;
        if (playing) {
            startAnimator();
        }
        invalidate();
    }

    private void startAnimator() {
        if (animator != null && animator.isRunning()) return;

        animator = ValueAnimator.ofFloat(0f, (float) (2 * Math.PI));
        animator.setDuration(1400);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            phase = (Float) a.getAnimatedValue();
            level += ((playing ? 1f : 0f) - level) * 0.12f;

            if (!playing && level < 0.02f) {
                level = 0f;
                a.cancel();
            }
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (playing) startAnimator();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        float gap = w / (float) BARS * 0.35f;
        float barW = (w - gap * (BARS - 1)) / BARS;

        for (int i = 0; i < BARS; i++) {
            float left = i * (barW + gap);
            shaders[i] = new LinearGradient(
                    left, 0, left + barW, 0,
                    new int[]{
                            0xFF8F1F26, 0xFFFF5E57,
                            0xFFFFB199, 0xFFFF5555, 0xFF9E2222
                    },
                    new float[]{0f, 0.28f, 0.42f, 0.72f, 1f},
                    Shader.TileMode.CLAMP
            );
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float gap = w / BARS * 0.35f;
        float barW = (w - gap * (BARS - 1)) / BARS;
        float radius = barW / 2f;

        for (int i = 0; i < BARS; i++) {
            float envelope = (float) Math.sin(Math.PI * (i + 0.5f) / BARS);

            float wave = 0.5f + 0.5f * (
                    0.7f * (float) Math.sin(phase + i * 0.6f)
                    + 0.3f * (float) Math.sin(2 * phase - i * 0.9f));

            float amplitude = 0.10f
                    + level * 0.90f * (0.35f + 0.65f * envelope) * wave;

            float barH = Math.max(barW, h * amplitude);
            float left = i * (barW + gap);
            float top = (h - barH) / 2f;

            rect.set(left, top, left + barW, top + barH);

            if (level > 0.05f) {
                RectF glow = new RectF(
                        left - barW * 0.25f, top - barW * 0.25f,
                        left + barW * 1.25f, top + barH + barW * 0.25f);
                canvas.drawRoundRect(glow, radius * 1.4f, radius * 1.4f, glowPaint);
            }

            bodyPaint.setShader(shaders[i]);
            canvas.drawRoundRect(rect, radius, radius, bodyPaint);

            float shineW = barW * 0.18f;
            float shineLeft = left + barW * 0.24f;
            canvas.drawRoundRect(
                    shineLeft, top + radius * 0.5f,
                    shineLeft + shineW, top + barH - radius * 0.5f,
                    shineW / 2f, shineW / 2f, shinePaint);
        }
    }
}
