package com.mobile.radiosmobile.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

public class WavySlider extends View {

    public interface OnChangeListener {
        void onValueChange(@NonNull WavySlider slider, float value, boolean fromUser);
    }

    private final List<OnChangeListener> listeners = new ArrayList<>();

    private float value = 0f;
    private float valueFrom = 0f;
    private float valueTo = 1f;

    private float waveAmplitude = 6f;
    private float waveLength = 80f;
    private float trackThickness = 10f;
    private float thumbRadius = 20f;
    private float edgeFadeWidth = 40f;

    private Paint trackPaint;
    private Paint remainingPaint;
    private Paint thumbPaint;
    private Path wavePath;

    private float phase = 0f;
    private float currentAmplitude = 0f;
    private ValueAnimator amplitudeAnimator;
    private long lastTime = 0;
    private boolean isAnimating = false;
    private boolean isAnimationReversed = true;
    private boolean isLive = false;

    public WavySlider(Context context) {
        super(context);
        init();
    }

    public WavySlider(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(trackThickness);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(0xFFFFFFFF); // Default white

        remainingPaint = new Paint(trackPaint);
        remainingPaint.setColor(0x40FFFFFF); // 25% opacity white

        thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        thumbPaint.setStyle(Paint.Style.FILL);
        thumbPaint.setColor(0xFFFFFFFF);

        wavePath = new Path();
    }

    public void setValue(float value) {
        if (Float.isNaN(value)) return;
        this.value = Math.max(valueFrom, Math.min(valueTo, value));
        invalidate();
    }

    public float getValue() {
        return value;
    }

    public void setValueTo(float valueTo) {
        if (Float.isNaN(valueTo) || valueTo <= valueFrom) {
            this.valueTo = valueFrom + 1.0f;
        } else {
            this.valueTo = valueTo;
        }
        this.value = Math.max(valueFrom, Math.min(this.valueTo, this.value));
        invalidate();
    }

    public void addOnChangeListener(@NonNull OnChangeListener listener) {
        listeners.add(listener);
    }

    public void setAnimating(boolean animating) {
        if (isAnimating == animating) return;
        isAnimating = animating;

        if (amplitudeAnimator != null) amplitudeAnimator.cancel();

        amplitudeAnimator = ValueAnimator.ofFloat(currentAmplitude, isAnimating ? waveAmplitude : 0f);
        amplitudeAnimator.setDuration(500); // 500ms for smooth transition
        amplitudeAnimator.addUpdateListener(animation -> {
            currentAmplitude = (float) animation.getAnimatedValue();
            invalidate();
        });
        amplitudeAnimator.start();

        if (isAnimating) {
            lastTime = System.currentTimeMillis();
            invalidate();
        }
    }

    /**
     * Activa o desactiva el sentit invertit de l'animació de l'ona.
     */
    public void setAnimationReversed(boolean reversed) {
        if (this.isAnimationReversed == reversed) return;
        this.isAnimationReversed = reversed;
        invalidate();
    }

    public boolean isAnimationReversed() {
        return isAnimationReversed;
    }

    public void setLive(boolean live) {
        if (this.isLive == live) return;
        this.isLive = live;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int minHeight = (int) (waveAmplitude * 2 + thumbRadius * 2 + getPaddingTop() + getPaddingBottom());
        setMeasuredDimension(resolveSize(200, widthMeasureSpec), resolveSize(minHeight, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        long currentTime = System.currentTimeMillis();
        if (isAnimating) {
            if (lastTime != 0) {
                long deltaTime = currentTime - lastTime;
                // Canvia el sentit del moviment segons la propietat isAnimationReversed
                float direction = isAnimationReversed ? 1.0f : -1.0f;
                phase += direction * (deltaTime / 1000f) * 5.0f;
            }
            lastTime = currentTime;
        }

        float width = getWidth() - getPaddingLeft() - getPaddingRight();
        float height = getHeight() / 2f;

        float range = valueTo - valueFrom;
        float progressFraction = isLive ? 1.0f : ((range <= 0) ? 0 : (value - valueFrom) / range);
        float progressX = getPaddingLeft() + (width * progressFraction);

        // 1. Draw Wavy Progress Path
        wavePath.reset();
        wavePath.moveTo(getPaddingLeft(), height);

        float step = 2f;
        for (float x = getPaddingLeft(); x <= progressX; x += step) {
            float y = height;
            if (currentAmplitude != 0 || phase != 0) {
                y = (float) (height + currentAmplitude * Math.sin((2 * Math.PI * x / waveLength) + phase));
            }
            wavePath.lineTo(x, y);
        }
        // Ensure it ends exactly at progressX
        float lastY = height;
        if (currentAmplitude != 0 || phase != 0) {
            lastY = (float) (height + currentAmplitude * Math.sin((2 * Math.PI * progressX / waveLength) + phase));
        }
        wavePath.lineTo(progressX, lastY);
        canvas.drawPath(wavePath, trackPaint);

        // 2. Draw Remaining Straight Track
        if (!isLive && progressX < (getWidth() - getPaddingRight())) {
            canvas.drawLine(progressX, height, getWidth() - getPaddingRight(), height, remainingPaint);
        }

        // 3. Draw Thumb
        if (!isLive) {
            canvas.drawCircle(progressX, height, thumbRadius, thumbPaint);
        }

        // 4. Handle Animation Phase
        if (isAnimating || currentAmplitude > 0) {
            invalidate();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (isLive) return false; // Disable touch for live streams
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                float x = event.getX();
                float width = getWidth() - getPaddingLeft() - getPaddingRight();
                float progressFraction = Math.max(0, Math.min(1, (x - getPaddingLeft()) / width));
                value = valueFrom + progressFraction * (valueTo - valueFrom);
                for (OnChangeListener listener : listeners) {
                    listener.onValueChange(this, value, true);
                }
                invalidate();
                return true;
        }
        return super.onTouchEvent(event);
    }

    public void setTrackColor(int color) {
        trackPaint.setColor(color);
        thumbPaint.setColor(color);
        remainingPaint.setColor((color & 0x00FFFFFF) | 0x40000000); // 25% alpha
        updateShaders();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateShaders();
    }

    private void updateShaders() {
        int width = getWidth();
        if (width <= 0) return;

        int color = trackPaint.getColor();
        int transparentColor = color & 0x00FFFFFF;

        float stop1 = Math.min(edgeFadeWidth / width, 0.4f);
        float stop2 = 1f - stop1;

        LinearGradient gradient = new LinearGradient(
                0, 0, width, 0,
                new int[]{transparentColor, color, color, transparentColor},
                new float[]{0f, stop1, stop2, 1f},
                Shader.TileMode.CLAMP
        );
        trackPaint.setShader(gradient);
        thumbPaint.setShader(gradient);

        int remColor = remainingPaint.getColor();
        int remTransparentColor = remColor & 0x00FFFFFF;
        LinearGradient remGradient = new LinearGradient(
                0, 0, width, 0,
                new int[]{remTransparentColor, remColor, remColor, remTransparentColor},
                new float[]{0f, stop1, stop2, 1f},
                Shader.TileMode.CLAMP
        );
        remainingPaint.setShader(remGradient);
    }
}