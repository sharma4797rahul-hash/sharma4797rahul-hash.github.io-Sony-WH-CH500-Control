package com.example.whch500control;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Lightweight Quantum Waves visualizer: three flowing neon ribbons.
 * It uses Canvas paths instead of a large number of animated bars.
 */
public class WaveView extends View {
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint[] ribbonPaints = new Paint[3];
    private final Path path = new Path();

    private ValueAnimator animator;
    private float phase;
    private boolean playing;

    public WaveView(Context context) {
        super(context);
        init();
    }

    public WaveView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        glowPaint.setStrokeJoin(Paint.Join.ROUND);

        int[] colors = {
                0xFF087BFF,
                0xFF00E5FF,
                0xFF8AF5FF
        };

        for (int i = 0; i < ribbonPaints.length; i++) {
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(dp(2.4f - i * 0.25f));
            paint.setColor(colors[i]);
            ribbonPaints[i] = paint;
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    public void setPlaying(boolean value) {
        if (playing == value) return;
        playing = value;

        if (playing) {
            startAnimator();
        } else if (animator != null) {
            animator.cancel();
            animator = null;
        }
        invalidate();
    }

    private void startAnimator() {
        if (animator != null && animator.isRunning()) return;

        animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        animator.setDuration(2600);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(animation -> {
            phase = (Float) animation.getAnimatedValue();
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
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;

        float center = height * 0.5f;
        float amplitude = height * (playing ? 0.23f : 0.10f);
        float speed = playing ? phase : 0.35f;

        for (int layer = 0; layer < 3; layer++) {
            float layerOffset = layer * 0.95f;
            float layerAmplitude = amplitude * (1f - layer * 0.19f);
            float baseline = center + (layer - 1) * height * 0.10f;

            path.reset();
            path.moveTo(0f, baseline);

            final int segments = 6;
            for (int segment = 0; segment < segments; segment++) {
                float x0 = width * segment / segments;
                float x1 = width * (segment + 1) / segments;
                float span = x1 - x0;

                float y1 = baseline + (float) Math.sin(
                        speed + segment * 0.88f + layerOffset)
                        * layerAmplitude;
                float y2 = baseline + (float) Math.sin(
                        speed + (segment + 0.5f) * 0.88f + layerOffset)
                        * layerAmplitude;

                path.cubicTo(
                        x0 + span * 0.30f, y1,
                        x0 + span * 0.70f, y2,
                        x1, baseline + (float) Math.sin(
                                speed + (segment + 1) * 0.88f + layerOffset)
                                * layerAmplitude);
            }

            Paint paint = ribbonPaints[layer];
            paint.setAlpha(playing ? 235 : 105);
            paint.setShader(new LinearGradient(
                    0f, 0f, width, 0f,
                    new int[]{0x00087BFF, 0xFF087BFF, 0xFF00E5FF,
                            0xFF795CFF, 0x008AF5FF},
                    null, Shader.TileMode.CLAMP));

            glowPaint.setShader(paint.getShader());
            glowPaint.setStrokeWidth(dp(8f - layer));
            glowPaint.setAlpha(playing ? 42 : 15);
            canvas.drawPath(path, glowPaint);
            canvas.drawPath(path, paint);
        }
    }
}
