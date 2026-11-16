package com.oswram.tiksaver_mobil;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

@SuppressWarnings({"ReassignedVariable", "ForLoopReplaceableByWhile", "unused"})
public class AudioWaveformView extends View {
    public interface OnWaveformSeekListener {
        void onSeekPreview(int progressPercent);
        void onSeekCommitted(int progressPercent);
    }

    private static final int BAR_COUNT = 38;
    private static final float[] BASE_HEIGHTS = new float[]{
            0.28f, 0.45f, 0.65f, 0.40f, 0.80f, 0.55f, 0.92f, 0.60f, 0.35f, 0.72f,
            0.88f, 0.50f, 0.96f, 0.68f, 0.42f, 0.78f, 0.62f, 0.90f, 0.48f, 0.84f,
            0.56f, 0.95f, 0.70f, 0.38f, 0.76f, 0.86f, 0.52f, 0.91f, 0.64f, 0.44f,
            0.82f, 0.58f, 0.74f, 0.46f, 0.66f, 0.50f, 0.36f, 0.26f
    };

    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();

    private int progress = 0; // 0 to 100
    private boolean isPlaying = false;
    private boolean isUserTouchSeeking = false;
    private float animPhase = 0f;
    private OnWaveformSeekListener seekListener;

    public AudioWaveformView(Context context) {
        super(context);
        init(context);
    }

    public AudioWaveformView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AudioWaveformView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        activePaint.setColor(ContextCompat.getColor(context, R.color.tik_brand));
        activePaint.setStyle(Paint.Style.FILL);

        inactivePaint.setColor(ContextCompat.getColor(context, R.color.line_divider));
        inactivePaint.setStyle(Paint.Style.FILL);
    }

    public void updateThemeColors(int activeColor, int inactiveColor) {
        activePaint.setColor(activeColor);
        inactivePaint.setColor(inactiveColor);
        invalidate();
    }

    public void setOnWaveformSeekListener(OnWaveformSeekListener listener) {
        this.seekListener = listener;
    }

    public void setProgress(int progress) {
        this.progress = Math.max(0, Math.min(100, progress));
        invalidate();
    }

    public int getProgress() {
        return progress;
    }

    public void setPlaying(boolean playing) {
        if (this.isPlaying != playing) {
            this.isPlaying = playing;
            invalidate();
        }
    }

    public boolean isUserSeeking() {
        return isUserTouchSeeking;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        int height = getHeight() - getPaddingTop() - getPaddingBottom();
        if (width <= 0 || height <= 0) {
            return;
        }

        float totalSlotWidth = (float) width / BAR_COUNT;
        float barWidth = Math.max(2f, totalSlotWidth * 0.58f);
        float cornerRadius = barWidth / 2f;
        float centerY = getPaddingTop() + (height / 2f);
        float minBarHeight = Math.max(4f, height * 0.16f);

        float activeExactBar = (progress / 100f) * BAR_COUNT;

        for (int i = 0; i < BAR_COUNT; i++) {
            float baseRatio = BASE_HEIGHTS[i % BASE_HEIGHTS.length];
            float dynamicRatio = baseRatio;

            if (isPlaying) {
                float wave1 = (float) Math.sin(animPhase + i * 0.55f);
                float wave2 = (float) Math.cos(animPhase * 1.35f - i * 0.35f);
                float modulation = 0.72f + 0.28f * ((wave1 + wave2) * 0.5f);
                dynamicRatio = Math.max(0.18f, Math.min(1.0f, baseRatio * modulation + 0.12f * Math.abs(wave1)));
            }

            float barHeight = Math.max(minBarHeight, height * dynamicRatio);
            float left = getPaddingLeft() + (i * totalSlotWidth) + ((totalSlotWidth - barWidth) / 2f);
            float top = centerY - (barHeight / 2f);
            float right = left + barWidth;
            float bottom = centerY + (barHeight / 2f);

            barRect.set(left, top, right, bottom);
            Paint paintToUse = (i < activeExactBar) ? activePaint : inactivePaint;
            canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, paintToUse);
        }

        if (isPlaying) {
            animPhase += 0.24f;
            postInvalidateDelayed(45L);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) {
            return false;
        }

        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                isUserTouchSeeking = true;
                updateTouchProgress(event.getX(), false);
                return true;

            case MotionEvent.ACTION_MOVE:
                updateTouchProgress(event.getX(), false);
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isUserTouchSeeking = false;
                updateTouchProgress(event.getX(), true);
                getParent().requestDisallowInterceptTouchEvent(false);
                performClick();
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void updateTouchProgress(float touchX, boolean committed) {
        int availableWidth = getWidth() - getPaddingLeft() - getPaddingRight();
        if (availableWidth <= 0) {
            return;
        }
        float relativeX = touchX - getPaddingLeft();
        int newProgress = Math.round((relativeX / availableWidth) * 100f);
        newProgress = Math.max(0, Math.min(100, newProgress));
        setProgress(newProgress);

        if (seekListener != null) {
            if (committed) {
                seekListener.onSeekCommitted(newProgress);
            } else {
                seekListener.onSeekPreview(newProgress);
            }
        }
    }
}
