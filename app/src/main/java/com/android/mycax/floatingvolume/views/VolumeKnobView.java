package com.android.mycax.floatingvolume.views;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.android.mycax.floatingvolume.R;

public class VolumeKnobView extends View {
    private static final float START_ANGLE = 135f;
    private static final float SWEEP_ANGLE = 270f;
    private static final int THREE_FINGER_COUNT = 3;
    private static final float THREE_FINGER_SWIPE_THRESHOLD_DP = 28f;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bevelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint indicatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private int max = 100;
    private int progress;
    private int accentColor;
    private int accentEndColor;
    private int trackColor;
    private int labelColor;
    private int cardColor;
    private boolean darkTheme;
    private float bodyOpacity = 1f;
    private float centerX;
    private float centerY;
    private float radius;
    private float trackWidth;
    private float centerButtonRadius;
    private float gestureRotationDegrees = START_ANGLE;
    private boolean trackingTouch;
    private boolean centerButtonPressed;
    private boolean threeFingerGesture;
    private boolean threeFingerGestureHandled;
    private float downX;
    private float downY;
    private float threeFingerStartX;
    private float threeFingerStartY;
    private float threeFingerSwipeThreshold;
    private OnVolumeChangeListener onVolumeChangeListener;

    public interface OnVolumeChangeListener {
        void onStartTrackingTouch();
        void onProgressChanged(int progress, boolean fromUser);
        void onStopTrackingTouch();
        void onCenterButtonClick();
        void onThreeFingerSwipeUp();
        void onThreeFingerSwipeDown();
        void onThreeFingerSwipeLeft();
        void onThreeFingerSwipeRight();
    }

    public VolumeKnobView(Context context) {
        super(context);
        init(context);
    }

    public VolumeKnobView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public VolumeKnobView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        accentColor = resolveColor(context, androidx.appcompat.R.attr.colorAccent, Color.parseColor("#148DFF"));
        accentEndColor = Color.parseColor("#9D35FF");
        labelColor = resolveColor(context, R.attr.drawable_color, Color.parseColor("#1F2937"));
        cardColor = resolveColor(context, R.attr.card_color, Color.WHITE);
        darkTheme = luminance(cardColor) < 0.45f;
        trackColor = darkTheme ? Color.parseColor("#293241") : Color.parseColor("#D7DEE8");

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(trackColor);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(accentColor);

        progressGlowPaint.setStyle(Paint.Style.STROKE);
        progressGlowPaint.setStrokeCap(Paint.Cap.ROUND);
        progressGlowPaint.setColor(accentEndColor);
        progressGlowPaint.setAlpha(70);

        indicatorPaint.setStyle(Paint.Style.FILL);
        indicatorPaint.setColor(darkTheme ? Color.parseColor("#F8FAFC") : Color.WHITE);
        indicatorPaint.setShadowLayer(6f, 0f, 1f,
                darkTheme ? Color.argb(150, 0, 0, 0) : Color.argb(90, 20, 80, 180));

        titlePaint.setColor(darkTheme ? Color.parseColor("#A7B0C0") : Color.parseColor("#6B7280"));
        titlePaint.setTextAlign(Paint.Align.CENTER);

        valuePaint.setColor(labelColor);
        valuePaint.setFakeBoldText(true);
        valuePaint.setTextAlign(Paint.Align.CENTER);

        subtitlePaint.setColor(darkTheme ? Color.parseColor("#B58CFF") : Color.parseColor("#7C3AED"));
        subtitlePaint.setTextAlign(Paint.Align.CENTER);
        threeFingerSwipeThreshold = THREE_FINGER_SWIPE_THRESHOLD_DP * context.getResources().getDisplayMetrics().density;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setOnVolumeChangeListener(OnVolumeChangeListener listener) {
        onVolumeChangeListener = listener;
    }

    public void setMax(int value) {
        max = Math.max(1, value);
        progress = Math.min(progress, max);
        invalidate();
    }

    public void setProgress(int value) {
        updateProgressInternal(value, false);
    }

    public int getProgress() {
        return progress;
    }

    public void setGestureRotationDegrees(float angleDegrees) {
        gestureRotationDegrees = normalizeAngle(angleDegrees);
        invalidate();
    }

    public void setBodyOpacity(float opacity) {
        bodyOpacity = Math.max(0.1f, Math.min(opacity, 1f));
        int alpha = Math.round(bodyOpacity * 255f);
        innerPaint.setAlpha(alpha);
        centerPaint.setAlpha(alpha);
        bevelPaint.setAlpha(alpha);
        trackPaint.setAlpha(alpha);
        progressPaint.setAlpha(alpha);
        progressGlowPaint.setAlpha(Math.round(bodyOpacity * 70f));
        titlePaint.setAlpha(alpha);
        valuePaint.setAlpha(alpha);
        subtitlePaint.setAlpha(alpha);
        indicatorPaint.setAlpha(alpha);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        centerX = w / 2f;
        centerY = h / 2f;
        radius = Math.min(w, h) * 0.5f;
        trackWidth = radius * 0.14f;

        trackPaint.setStrokeWidth(trackWidth);
        progressPaint.setStrokeWidth(trackWidth);
        progressGlowPaint.setStrokeWidth(trackWidth * 1.28f);

        float outerRadius = radius - (trackWidth * 0.6f);
        arcBounds.set(centerX - outerRadius, centerY - outerRadius, centerX + outerRadius, centerY + outerRadius);
        centerButtonRadius = radius * 0.47f;

        Shader ringShader = new SweepGradient(
                centerX,
                centerY,
                new int[]{accentColor, darkTheme ? Color.parseColor("#64D7FF") : Color.parseColor("#45B8FF"), accentEndColor, accentColor},
                new float[]{0f, 0.38f, 0.78f, 1f}
        );
        progressPaint.setShader(ringShader);
        progressGlowPaint.setShader(ringShader);

        innerPaint.setShader(new RadialGradient(
                centerX,
                centerY,
                radius * 0.8f,
                darkTheme
                        ? new int[]{Color.parseColor("#2A3342"), Color.parseColor("#111827"), Color.parseColor("#05070A")}
                        : new int[]{Color.WHITE, Color.parseColor("#EEF3FA"), Color.parseColor("#DDE5F0")},
                new float[]{0.0f, 0.62f, 1f},
                Shader.TileMode.CLAMP
        ));
        centerPaint.setShader(new RadialGradient(
                centerX,
                centerY,
                centerButtonRadius,
                darkTheme
                        ? new int[]{Color.parseColor("#364254"), Color.parseColor("#141B27"), Color.parseColor("#05070A")}
                        : new int[]{Color.WHITE, Color.parseColor("#F5F7FB"), Color.parseColor("#CFD8E6")},
                new float[]{0.0f, 0.70f, 1f},
                Shader.TileMode.CLAMP
        ));
        bevelPaint.setStyle(Paint.Style.STROKE);
        bevelPaint.setStrokeWidth(Math.max(2f, radius * 0.018f));
        bevelPaint.setShader(new LinearGradient(
                centerX - centerButtonRadius,
                centerY - centerButtonRadius,
                centerX + centerButtonRadius,
                centerY + centerButtonRadius,
                darkTheme
                        ? new int[]{Color.parseColor("#4B5A70"), Color.parseColor("#0B1020")}
                        : new int[]{Color.WHITE, Color.parseColor("#C7D2E2")},
                null,
                Shader.TileMode.CLAMP
        ));

        titlePaint.setTextSize(radius * 0.11f);
        valuePaint.setTextSize(radius * 0.30f);
        subtitlePaint.setTextSize(radius * 0.115f);
        setBodyOpacity(bodyOpacity);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        canvas.drawCircle(centerX, centerY, radius * 0.82f, innerPaint);
        canvas.drawCircle(centerX, centerY, centerButtonRadius, centerPaint);
        canvas.drawCircle(centerX, centerY, centerButtonRadius, bevelPaint);

        canvas.drawArc(arcBounds, START_ANGLE, SWEEP_ANGLE, false, trackPaint);
        canvas.drawArc(arcBounds, START_ANGLE, getProgressSweep(), false, progressGlowPaint);
        canvas.drawArc(arcBounds, START_ANGLE, getProgressSweep(), false, progressPaint);

        float indicatorAngle = trackingTouch ? START_ANGLE + getProgressSweep() : gestureRotationDegrees;
        float indicatorRadius = (arcBounds.width() / 2f);
        float angleRadians = (float) Math.toRadians(indicatorAngle - 90f);
        float indicatorX = centerX + (float) Math.cos(angleRadians) * indicatorRadius;
        float indicatorY = centerY + (float) Math.sin(angleRadians) * indicatorRadius;
        canvas.drawCircle(indicatorX, indicatorY, trackWidth * 0.50f, indicatorPaint);

        canvas.drawText("MEDIA", centerX, centerY - (radius * 0.18f), titlePaint);
        canvas.drawText(String.valueOf(getVolumePercent()), centerX, centerY + (radius * 0.06f), valuePaint);
        canvas.drawText("%", centerX + (radius * 0.20f), centerY + (radius * 0.06f), titlePaint);
        canvas.drawText("PLAY / PAUSE", centerX, centerY + (radius * 0.24f), subtitlePaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                threeFingerGesture = false;
                threeFingerGestureHandled = false;
                downX = event.getX();
                downY = event.getY();
                centerButtonPressed = isCenterButtonHit(downX, downY);
                if (centerButtonPressed) {
                    trackingTouch = false;
                    invalidate();
                    return true;
                }
                trackingTouch = true;
                if (onVolumeChangeListener != null) {
                    onVolumeChangeListener.onStartTrackingTouch();
                }
                updateProgressFromTouch(event.getX(), event.getY());
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                if (event.getPointerCount() >= THREE_FINGER_COUNT) {
                    startThreeFingerGesture(event);
                    return true;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (threeFingerGesture) {
                    handleThreeFingerMove(event);
                    return true;
                }
                if (centerButtonPressed) {
                    return true;
                }
                updateProgressFromTouch(event.getX(), event.getY());
                return true;
            case MotionEvent.ACTION_UP:
                if (centerButtonPressed) {
                    if (isTap(event.getX(), event.getY()) && onVolumeChangeListener != null) {
                        onVolumeChangeListener.onCenterButtonClick();
                    }
                    centerButtonPressed = false;
                    invalidate();
                    return true;
                }
            case MotionEvent.ACTION_CANCEL:
                if (trackingTouch && onVolumeChangeListener != null) {
                    onVolumeChangeListener.onStopTrackingTouch();
                }
                trackingTouch = false;
                centerButtonPressed = false;
                threeFingerGesture = false;
                threeFingerGestureHandled = false;
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (threeFingerGesture && event.getPointerCount() <= THREE_FINGER_COUNT) {
                    threeFingerGesture = false;
                    threeFingerGestureHandled = false;
                    trackingTouch = false;
                    centerButtonPressed = false;
                    return true;
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void startThreeFingerGesture(MotionEvent event) {
        threeFingerGesture = true;
        threeFingerGestureHandled = false;
        trackingTouch = false;
        centerButtonPressed = false;
        threeFingerStartX = getAverageX(event);
        threeFingerStartY = getAverageY(event);
        if (onVolumeChangeListener != null) {
            onVolumeChangeListener.onStopTrackingTouch();
        }
    }

    private void handleThreeFingerMove(MotionEvent event) {
        if (threeFingerGestureHandled || event.getPointerCount() < THREE_FINGER_COUNT) {
            return;
        }

        float deltaX = getAverageX(event) - threeFingerStartX;
        float deltaY = getAverageY(event) - threeFingerStartY;
        float absX = Math.abs(deltaX);
        float absY = Math.abs(deltaY);
        if (Math.max(absX, absY) < threeFingerSwipeThreshold || onVolumeChangeListener == null) {
            return;
        }

        threeFingerGestureHandled = true;
        if (absY > absX) {
            if (deltaY < 0f) {
                onVolumeChangeListener.onThreeFingerSwipeUp();
            } else {
                onVolumeChangeListener.onThreeFingerSwipeDown();
            }
        } else if (deltaX > 0f) {
            onVolumeChangeListener.onThreeFingerSwipeRight();
        } else {
            onVolumeChangeListener.onThreeFingerSwipeLeft();
        }
    }

    private float getAverageX(MotionEvent event) {
        float total = 0f;
        for (int i = 0; i < THREE_FINGER_COUNT; i++) {
            total += event.getX(i);
        }
        return total / THREE_FINGER_COUNT;
    }

    private float getAverageY(MotionEvent event) {
        float total = 0f;
        for (int i = 0; i < THREE_FINGER_COUNT; i++) {
            total += event.getY(i);
        }
        return total / THREE_FINGER_COUNT;
    }

    private void updateProgressFromTouch(float touchX, float touchY) {
        float angle = (float) Math.toDegrees(Math.atan2(touchY - centerY, touchX - centerX)) + 90f;
        if (angle < 0f) {
            angle += 360f;
        }
        if (angle < START_ANGLE) {
            angle += 360f;
        }
        float clampedAngle = Math.max(START_ANGLE, Math.min(angle, START_ANGLE + SWEEP_ANGLE));
        int nextProgress = Math.round(((clampedAngle - START_ANGLE) / SWEEP_ANGLE) * max);
        updateProgressInternal(nextProgress, true);
    }

    private void updateProgressInternal(int value, boolean fromUser) {
        int nextProgress = Math.max(0, Math.min(value, max));
        if (nextProgress == progress) {
            return;
        }
        progress = nextProgress;
        invalidate();
        if (onVolumeChangeListener != null) {
            onVolumeChangeListener.onProgressChanged(progress, fromUser);
        }
    }

    private float getProgressSweep() {
        return (progress / (float) max) * SWEEP_ANGLE;
    }

    private int getVolumePercent() {
        return Math.round((progress / (float) max) * 100f);
    }

    private boolean isCenterButtonHit(float touchX, float touchY) {
        float dx = touchX - centerX;
        float dy = touchY - centerY;
        return Math.hypot(dx, dy) <= centerButtonRadius;
    }

    private boolean isTap(float touchX, float touchY) {
        return Math.abs(touchX - downX) < (trackWidth * 0.5f)
                && Math.abs(touchY - downY) < (trackWidth * 0.5f);
    }

    private static float normalizeAngle(float angleDegrees) {
        float normalized = angleDegrees + 90f;
        while (normalized < 0f) {
            normalized += 360f;
        }
        while (normalized >= 360f) {
            normalized -= 360f;
        }
        return normalized;
    }

    private static int resolveColor(Context context, int attr, int fallback) {
        TypedArray typedArray = context.obtainStyledAttributes(new int[]{attr});
        try {
            return typedArray.getColor(0, fallback);
        } finally {
            typedArray.recycle();
        }
    }

    private static int blend(int startColor, int endColor, float ratio) {
        float inverseRatio = 1f - ratio;
        int alpha = Math.round((Color.alpha(startColor) * inverseRatio) + (Color.alpha(endColor) * ratio));
        int red = Math.round((Color.red(startColor) * inverseRatio) + (Color.red(endColor) * ratio));
        int green = Math.round((Color.green(startColor) * inverseRatio) + (Color.green(endColor) * ratio));
        int blue = Math.round((Color.blue(startColor) * inverseRatio) + (Color.blue(endColor) * ratio));
        return Color.argb(alpha, red, green, blue);
    }

    private static float luminance(int color) {
        return ((0.299f * Color.red(color)) + (0.587f * Color.green(color)) + (0.114f * Color.blue(color))) / 255f;
    }
}
