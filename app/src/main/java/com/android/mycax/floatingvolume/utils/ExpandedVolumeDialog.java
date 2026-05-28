package com.android.mycax.floatingvolume.utils;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.cardview.widget.CardView;

import com.android.mycax.floatingvolume.R;
import com.android.mycax.floatingvolume.audio.AudioVolumeObserver;
import com.android.mycax.floatingvolume.interfaces.OnAudioVolumeChangedListener;
import com.android.mycax.floatingvolume.interfaces.OnExpandedVolumeDialogClosed;
import com.android.mycax.floatingvolume.services.MediaSessionAccessService;
import com.android.mycax.floatingvolume.views.VolumeKnobView;

import java.util.List;
import java.util.Objects;

import static android.content.Context.WINDOW_SERVICE;

public class ExpandedVolumeDialog implements OnAudioVolumeChangedListener {

    private static int OVERLAY_TYPE;
    private static final int THREE_FINGER_COUNT = 3;
    private static final int FOUR_FINGER_COUNT = 4;
    private static final float FULL_SCREEN_SWIPE_THRESHOLD_DP = 28f;
    private static final float FULL_SCREEN_TAP_SLOP_DP = 20f;
    private static final float FULL_SCREEN_VOLUME_STEP_DP = 18f;
    private static final float FULL_SCREEN_SEEK_START_DP = 90f;
    private static final float FULL_SCREEN_SEEK_STEP_DP = 42f;
    private static final long SEEK_STEP_MS = 10000L;
    private static final long FULL_SCREEN_HOLD_DRAG_DELAY_MS = 500L;

    static {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            OVERLAY_TYPE = WindowManager.LayoutParams.TYPE_PRIORITY_PHONE;
        } else {
            OVERLAY_TYPE = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        }
    }

    private final Context context;
    private final Point szWindow = new Point();

    private WindowManager mWindowManager;
    private View mFloatingWidgetView;
    private View knobContainer;
    private AudioManager audioManager;
    private AudioVolumeObserver mAudioVolumeObserverMedia;
    private VolumeKnobView volumeKnobView;
    private SharedPreferences sharedPref;
    private SharedPreferences.Editor editor;
    private OnExpandedVolumeDialogClosed onExpandedVolumeDialogClosed;
    private TimeInterpolator mMoveEdgeInterpolator;
    private boolean isDisableStaticUiEnabled;
    private boolean isUseLastPosition;
    private boolean isDockKnobBottomRight;
    private boolean isExpanded;
    private int x_init_cord;
    private int y_init_cord;
    private int x_init_margin;
    private int y_init_margin;
    private int lastAudibleVolume = 1;
    private float fullScreenGestureStartX;
    private float fullScreenGestureStartY;
    private float fullScreenSwipeThreshold;
    private float fullScreenTapSlop;
    private float fullScreenVolumeStepDistance;
    private float fullScreenSeekStartDistance;
    private float fullScreenSeekStepDistance;
    private float fullScreenGestureMaxMovement;
    private float fullScreenGestureLastDeltaX;
    private float fullScreenGestureLastDeltaY;
    private int fullScreenGestureStartVolume;
    private int fullScreenSeekSteps;
    private int fullScreenActiveSeekKeyCode;
    private int fullScreenGesturePointerCount;
    private long fullScreenGestureStartTime;
    private boolean fullScreenGesture;
    private boolean fullScreenGestureHandled;
    private boolean fullScreenVolumeGesture;
    private boolean fullScreenSeekGesture;

    public ExpandedVolumeDialog(Context context) {
        this.context = context;
    }

    public void setOnCloseListener(OnExpandedVolumeDialogClosed onExpandedVolumeDialogClosed) {
        this.onExpandedVolumeDialogClosed = onExpandedVolumeDialogClosed;
    }

    public void expandView(LayoutInflater inflater, DisplayMetrics displayMetrics) {
        mMoveEdgeInterpolator = new OvershootInterpolator(Constants.MOVE_TO_EDGE_OVERSHOOT_TENSION);
        AppUtils appUtils = new AppUtils(context);
        sharedPref = PreferenceManager.getDefaultSharedPreferences(context);
        isUseLastPosition = sharedPref.getBoolean(Constants.PREF_SAVE_LAST_POSITION, false);
        mWindowManager = (WindowManager) context.getSystemService(WINDOW_SERVICE);
        audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        isDisableStaticUiEnabled = sharedPref.getBoolean(Constants.PREF_DISABLE_FIXED_UI, false);
        isDockKnobBottomRight = sharedPref.getBoolean(Constants.PREF_DOCK_KNOB_BOTTOM_RIGHT, false);
        fullScreenSwipeThreshold = FULL_SCREEN_SWIPE_THRESHOLD_DP * context.getResources().getDisplayMetrics().density;
        fullScreenTapSlop = FULL_SCREEN_TAP_SLOP_DP * context.getResources().getDisplayMetrics().density;
        fullScreenVolumeStepDistance = FULL_SCREEN_VOLUME_STEP_DP * context.getResources().getDisplayMetrics().density;
        fullScreenSeekStartDistance = FULL_SCREEN_SEEK_START_DP * context.getResources().getDisplayMetrics().density;
        fullScreenSeekStepDistance = FULL_SCREEN_SEEK_STEP_DP * context.getResources().getDisplayMetrics().density;

        int theme = Integer.valueOf(Objects.requireNonNull(sharedPref.getString(Constants.PREF_THEME_VALUE, "1")));
        switch (theme) {
            case Constants.THEME_LIGHT:
                context.getTheme().applyStyle(R.style.AppTheme, true);
                break;
            case Constants.THEME_DARK:
                context.getTheme().applyStyle(R.style.AppTheme_Dark, true);
                break;
            case Constants.THEME_CUSTOM:
                context.getTheme().applyStyle(appUtils.getDrawableColor(), true);
                context.getTheme().applyStyle(appUtils.getAccentColor(), true);
                context.getTheme().applyStyle(appUtils.getDialogColor(), true);
                break;
            default:
                break;
        }

        addFloatingWidgetView(inflater, displayMetrics);
        implementTouchListeners();
        implementVolumeFeatures();

        isExpanded = true;
    }

    @SuppressLint("InflateParams")
    private void addFloatingWidgetView(LayoutInflater inflater, DisplayMetrics displayMetrics) {
        getWindowManagerDefaultDisplay();
        mFloatingWidgetView = inflater.inflate(R.layout.floating_layout_knob, null, false);
        knobContainer = mFloatingWidgetView.findViewById(R.id.knob_container);
        applyKnobSize();
        applyKnobOpacity();
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                OVERLAY_TYPE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);

        if (isDockKnobBottomRight) {
            params.gravity = Gravity.TOP | Gravity.START;
            setDockedBottomRightPosition();
        } else if (isDisableStaticUiEnabled) {
            params.gravity = Gravity.TOP | Gravity.START;
            if (isUseLastPosition) {
                setMovableKnobPosition(
                        sharedPref.getInt(Constants.PREF_KEY_LAST_POSITION_X_EXPANDED, 0),
                        sharedPref.getInt(Constants.PREF_KEY_LAST_POSITION_Y_EXPANDED, 0));
            } else {
                int knobSize = Integer.valueOf(Objects.requireNonNull(sharedPref.getString(Constants.PREF_KNOB_SIZE, "232")));
                setMovableKnobPosition(
                        Math.max(0, displayMetrics.widthPixels - dpToPx(knobSize + 28)),
                        Math.max(0, displayMetrics.heightPixels - dpToPx(knobSize + 88)));
            }
        } else {
            params.gravity = Gravity.TOP | Gravity.START;
            setFixedKnobPosition();
        }

        params.windowAnimations = android.R.style.Animation_Translucent;
        mWindowManager.addView(mFloatingWidgetView, params);
    }

    private void implementVolumeFeatures() {
        volumeKnobView = mFloatingWidgetView.findViewById(R.id.volumeKnob);
        volumeKnobView.setMax(Objects.requireNonNull(audioManager).getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (currentVolume > 0) {
            lastAudibleVolume = currentVolume;
        }
        volumeKnobView.setProgress(currentVolume);
        volumeKnobView.setOnVolumeChangeListener(new VolumeKnobView.OnVolumeChangeListener() {
            @Override
            public void onStartTrackingTouch() { }

            @Override
            public void onProgressChanged(int progress, boolean fromUser) {
                if (fromUser) {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                    if (progress > 0) {
                        lastAudibleVolume = progress;
                    }
                }
            }

            @Override
            public void onStopTrackingTouch() { }

            @Override
            public void onCenterButtonClick() {
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            }

            @Override
            public void onThreeFingerSwipeUp() {
                if (isGestureEnabled(Constants.PREF_GESTURE_VOLUME_UP)) {
                    adjustVolumeByStep(1);
                }
            }

            @Override
            public void onThreeFingerSwipeDown() {
                if (isGestureEnabled(Constants.PREF_GESTURE_VOLUME_DOWN)) {
                    adjustVolumeByStep(-1);
                }
            }

            @Override
            public void onThreeFingerSwipeLeft() {
                if (isGestureEnabled(Constants.PREF_GESTURE_PREVIOUS_TRACK)) {
                    dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
                }
            }

            @Override
            public void onThreeFingerSwipeRight() {
                if (isGestureEnabled(Constants.PREF_GESTURE_NEXT_TRACK)) {
                    dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);
                }
            }
        });

        mAudioVolumeObserverMedia = new AudioVolumeObserver(context);
        mAudioVolumeObserverMedia.register(AudioManager.STREAM_MUSIC, this);

        ImageView buttonClose = mFloatingWidgetView.findViewById(R.id.buttonClose);
        buttonClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeExpandedView();
            }
        });
    }

    private void implementTouchListeners() {
        mFloatingWidgetView.findViewById(R.id.root_container).setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        fullScreenGesture = false;
                        fullScreenGestureHandled = false;
                        fullScreenVolumeGesture = false;
                        fullScreenSeekGesture = false;
                        fullScreenGesturePointerCount = 0;
                        return true;
                    case MotionEvent.ACTION_POINTER_DOWN:
                        if (event.getPointerCount() >= FOUR_FINGER_COUNT) {
                            startFullScreenGesture(event, FOUR_FINGER_COUNT);
                        } else if (event.getPointerCount() >= THREE_FINGER_COUNT) {
                            startFullScreenGesture(event);
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (fullScreenGesture) {
                            handleFullScreenGestureMove(event);
                        }
                        return true;
                    case MotionEvent.ACTION_POINTER_UP:
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        finishFullScreenGesture();
                        return true;
                    default:
                        return true;
                }
            }
        });

        View dragHandle = mFloatingWidgetView.findViewById(R.id.drag_handle);
        dragHandle.setVisibility(isDisableStaticUiEnabled && !isDockKnobBottomRight ? View.VISIBLE : View.GONE);
        dragHandle.setOnTouchListener(new View.OnTouchListener() {
            @SuppressLint("ClickableViewAccessibility")
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (!isDisableStaticUiEnabled || isDockKnobBottomRight) {
                    return false;
                }

                int x_cord = (int) event.getRawX();
                int y_cord = (int) event.getRawY();

                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        x_init_cord = x_cord;
                        y_init_cord = y_cord;
                        x_init_margin = Math.round(knobContainer.getTranslationX());
                        y_init_margin = Math.round(knobContainer.getTranslationY());
                        return true;
                    case MotionEvent.ACTION_UP:
                        int x_diff = x_cord - x_init_cord;
                        int y_diff = y_cord - y_init_cord;
                        int finalXDestination = clampKnobX(x_init_margin + x_diff);
                        int finalYDestination = clampKnobY(y_init_margin + y_diff);
                        setMovableKnobPosition(finalXDestination, finalYDestination);
                        saveExpandedPosition(finalXDestination, finalYDestination);
                        if (Math.abs(x_diff) >= 5 || Math.abs(y_diff) >= 5) {
                            resetPosition(x_cord);
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int xDestination = clampKnobX(x_init_margin + (x_cord - x_init_cord));
                        int currentY = clampKnobY(y_init_margin + (y_cord - y_init_cord));
                        setMovableKnobPosition(xDestination, currentY);
                        saveExpandedPosition(xDestination, currentY);
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    @Override
    public void onAudioVolumeChanged(AudioVolumeObserver audioVolumeObserver) {
        if (audioVolumeObserver.equals(mAudioVolumeObserverMedia) && volumeKnobView != null && audioManager != null) {
            int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (currentVolume > 0) {
                lastAudibleVolume = currentVolume;
            }
            volumeKnobView.setProgress(currentVolume);
        }
    }

    public void removeExpandedView() {
        if (mFloatingWidgetView != null && mWindowManager != null) {
            mWindowManager.removeView(mFloatingWidgetView);
            mFloatingWidgetView = null;
        }
    }

    public void onConfigurationChanged(Configuration newConfig) {
        if (mFloatingWidgetView == null || mWindowManager == null) {
            return;
        }

        getWindowManagerDefaultDisplay();
        if (isDockKnobBottomRight) {
            setDockedBottomRightPosition();
        } else if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            setMovableKnobPosition(
                    clampKnobX(Math.round(knobContainer.getTranslationX())),
                    clampKnobY(Math.round(knobContainer.getTranslationY())));
        } else if (newConfig.orientation == Configuration.ORIENTATION_PORTRAIT) {
            setMovableKnobPosition(
                    clampKnobX(Math.round(knobContainer.getTranslationX())),
                    clampKnobY(Math.round(knobContainer.getTranslationY())));
        }
    }

    private void closeExpandedView() {
        isExpanded = false;
        removeExpandedView();
        if (mAudioVolumeObserverMedia != null) {
            mAudioVolumeObserverMedia.unregister();
            mAudioVolumeObserverMedia = null;
        }
        if (onExpandedVolumeDialogClosed != null) {
            onExpandedVolumeDialogClosed.notifyExpandedVolumeDialogClosed();
        }
    }

    private void resetPosition(int x_cord_now) {
        if (x_cord_now <= szWindow.x / 2) {
            moveToEdge(x_cord_now, 0);
        } else {
            moveToEdge(x_cord_now, getMaxKnobX());
        }
    }

    private void moveToEdge(int currentX, int goalPositionX) {
        final ValueAnimator animator = ValueAnimator.ofInt(currentX, goalPositionX);
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                if (isExpanded) {
                    int x = clampKnobX((Integer) animation.getAnimatedValue());
                    int y = clampKnobY(Math.round(knobContainer.getTranslationY()));
                    setMovableKnobPosition(x, y);
                    saveExpandedPosition(x, y);
                } else {
                    animator.cancel();
                }
            }
        });
        animator.setDuration(Constants.MOVE_TO_EDGE_DURATION);
        animator.setInterpolator(mMoveEdgeInterpolator);
        animator.start();
    }

    private void getWindowManagerDefaultDisplay() {
        mWindowManager.getDefaultDisplay().getSize(szWindow);
    }

    private void setFixedKnobPosition() {
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) knobContainer.getLayoutParams();
        layoutParams.gravity = getDialogPosition();
        int margin = dpToPx(18);
        layoutParams.setMargins(margin, margin, margin, margin);
        knobContainer.setLayoutParams(layoutParams);
        knobContainer.setTranslationX(0f);
        knobContainer.setTranslationY(0f);
    }

    private void setMovableKnobPosition(int x, int y) {
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) knobContainer.getLayoutParams();
        layoutParams.gravity = Gravity.TOP | Gravity.START;
        layoutParams.setMargins(0, 0, 0, 0);
        knobContainer.setLayoutParams(layoutParams);
        knobContainer.setTranslationX(clampKnobX(x));
        knobContainer.setTranslationY(clampKnobY(y));
    }

    private void setDockedBottomRightPosition() {
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) knobContainer.getLayoutParams();
        layoutParams.gravity = Gravity.BOTTOM | Gravity.END;
        layoutParams.setMargins(0, 0, 0, 0);
        knobContainer.setLayoutParams(layoutParams);

        int knobWidth = knobContainer.getWidth() > 0 ? knobContainer.getWidth() : getConfiguredKnobTotalSize();
        int knobHeight = knobContainer.getHeight() > 0 ? knobContainer.getHeight() : getConfiguredKnobTotalSize() + dpToPx(14);
        knobContainer.setTranslationX(Math.round(knobWidth * 0.28f));
        knobContainer.setTranslationY(Math.round(knobHeight * 0.34f));
    }

    private void saveExpandedPosition(int x, int y) {
        editor = PreferenceManager.getDefaultSharedPreferences(context).edit();
        editor.putInt(Constants.PREF_KEY_LAST_POSITION_X_EXPANDED, clampKnobX(x));
        editor.putInt(Constants.PREF_KEY_LAST_POSITION_Y_EXPANDED, clampKnobY(y));
        editor.apply();
    }

    private int clampKnobX(int x) {
        return Math.max(0, Math.min(x, getMaxKnobX()));
    }

    private int clampKnobY(int y) {
        return Math.max(0, Math.min(y, getMaxKnobY()));
    }

    private int getMaxKnobX() {
        int knobWidth = knobContainer != null && knobContainer.getWidth() > 0
                ? knobContainer.getWidth()
                : getConfiguredKnobTotalSize();
        return Math.max(0, szWindow.x - knobWidth);
    }

    private int getMaxKnobY() {
        int knobHeight = knobContainer != null && knobContainer.getHeight() > 0
                ? knobContainer.getHeight()
                : getConfiguredKnobTotalSize() + dpToPx(14);
        return Math.max(0, szWindow.y - knobHeight - getStatusBarHeight());
    }

    private int getConfiguredKnobTotalSize() {
        int knobSize = Integer.valueOf(Objects.requireNonNull(sharedPref.getString(Constants.PREF_KNOB_SIZE, "232")));
        return dpToPx(knobSize + 24);
    }

    private void startFullScreenGesture(MotionEvent event) {
        startFullScreenGesture(event, THREE_FINGER_COUNT);
    }

    private void startFullScreenGesture(MotionEvent event, int pointerCount) {
        fullScreenGesture = true;
        fullScreenGestureHandled = false;
        fullScreenVolumeGesture = false;
        fullScreenSeekGesture = false;
        fullScreenGesturePointerCount = pointerCount;
        fullScreenGestureMaxMovement = 0f;
        fullScreenGestureLastDeltaX = 0f;
        fullScreenGestureLastDeltaY = 0f;
        fullScreenGestureStartVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        fullScreenSeekSteps = 0;
        fullScreenActiveSeekKeyCode = 0;
        fullScreenGestureStartTime = SystemClock.uptimeMillis();
        fullScreenGestureStartX = getAverageX(event, pointerCount);
        fullScreenGestureStartY = getAverageY(event, pointerCount);
    }

    private void handleFullScreenGestureMove(MotionEvent event) {
        if ((fullScreenGestureHandled && !fullScreenVolumeGesture && !fullScreenSeekGesture)
                || event.getPointerCount() < fullScreenGesturePointerCount) {
            return;
        }

        float deltaX = getAverageX(event, fullScreenGesturePointerCount) - fullScreenGestureStartX;
        float deltaY = getAverageY(event, fullScreenGesturePointerCount) - fullScreenGestureStartY;
        float absX = Math.abs(deltaX);
        float absY = Math.abs(deltaY);
        fullScreenGestureLastDeltaX = deltaX;
        fullScreenGestureLastDeltaY = deltaY;
        fullScreenGestureMaxMovement = Math.max(fullScreenGestureMaxMovement, Math.max(absX, absY));
        if (fullScreenGesturePointerCount >= FOUR_FINGER_COUNT) {
            return;
        }
        if (!fullScreenVolumeGesture && Math.max(absX, absY) < fullScreenSwipeThreshold) {
            return;
        }

        boolean holdDrag = SystemClock.uptimeMillis() - fullScreenGestureStartTime >= FULL_SCREEN_HOLD_DRAG_DELAY_MS;
        if (!holdDrag) {
            return;
        }

        if (absY > absX) {
            updateVolumeFromThreeFingerDrag(deltaY);
        } else {
            updateSeekFromThreeFingerDrag(deltaX);
        }
    }

    private void finishFullScreenGesture() {
        if (fullScreenGesture && !fullScreenGestureHandled && fullScreenGestureMaxMovement <= fullScreenTapSlop) {
            if (fullScreenGesturePointerCount >= FOUR_FINGER_COUNT
                    && isGestureEnabled(Constants.PREF_GESTURE_FOUR_FINGER_HIDE)) {
                closeExpandedView();
            } else if (fullScreenGesturePointerCount == THREE_FINGER_COUNT
                    && isGestureEnabled(Constants.PREF_GESTURE_THREE_FINGER_TAP)) {
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            }
        } else if (fullScreenGesture && fullScreenGesturePointerCount == THREE_FINGER_COUNT && !fullScreenGestureHandled) {
            handleQuickThreeFingerSwipe();
        }
        stopActiveSeekKey();
        fullScreenGesture = false;
        fullScreenGestureHandled = false;
        fullScreenVolumeGesture = false;
        fullScreenSeekGesture = false;
        fullScreenGesturePointerCount = 0;
        fullScreenGestureMaxMovement = 0f;
        fullScreenGestureLastDeltaX = 0f;
        fullScreenGestureLastDeltaY = 0f;
        fullScreenSeekSteps = 0;
        fullScreenActiveSeekKeyCode = 0;
    }

    private void handleQuickThreeFingerSwipe() {
        float absX = Math.abs(fullScreenGestureLastDeltaX);
        float absY = Math.abs(fullScreenGestureLastDeltaY);
        if (Math.max(absX, absY) < fullScreenSwipeThreshold) {
            return;
        }

        if (absY > absX) {
            if (fullScreenGestureLastDeltaY < 0f && isGestureEnabled(Constants.PREF_GESTURE_VOLUME_UP)) {
                adjustVolumeByStep(1);
            } else if (fullScreenGestureLastDeltaY > 0f && isGestureEnabled(Constants.PREF_GESTURE_VOLUME_DOWN)) {
                adjustVolumeByStep(-1);
            }
        } else if (fullScreenGestureLastDeltaX > 0f && isGestureEnabled(Constants.PREF_GESTURE_NEXT_TRACK)) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);
        } else if (fullScreenGestureLastDeltaX < 0f && isGestureEnabled(Constants.PREF_GESTURE_PREVIOUS_TRACK)) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        }
    }

    private void updateVolumeFromThreeFingerDrag(float deltaY) {
        int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int volumeDelta = Math.round((-deltaY) / fullScreenVolumeStepDistance);
        int nextVolume = Math.max(0, Math.min(maxVolume, fullScreenGestureStartVolume + volumeDelta));

        if (nextVolume > fullScreenGestureStartVolume && !isGestureEnabled(Constants.PREF_GESTURE_VOLUME_UP)) {
            nextVolume = fullScreenGestureStartVolume;
        } else if (nextVolume < fullScreenGestureStartVolume && !isGestureEnabled(Constants.PREF_GESTURE_VOLUME_DOWN)) {
            nextVolume = fullScreenGestureStartVolume;
        }

        fullScreenGestureHandled = true;
        fullScreenVolumeGesture = true;
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVolume, AudioManager.FLAG_SHOW_UI);
        if (nextVolume > 0) {
            lastAudibleVolume = nextVolume;
        }
        volumeKnobView.setProgress(nextVolume);
    }

    private void updateSeekFromThreeFingerDrag(float deltaX) {
        if (Math.abs(deltaX) < fullScreenSeekStartDistance) {
            return;
        }

        boolean seekingForward = deltaX > 0f;
        if (seekingForward && !isGestureEnabled(Constants.PREF_GESTURE_NEXT_TRACK)) {
            return;
        }
        if (!seekingForward && !isGestureEnabled(Constants.PREF_GESTURE_PREVIOUS_TRACK)) {
            return;
        }

        int direction = seekingForward ? 1 : -1;
        int nextSteps = direction * (1 + (int) ((Math.abs(deltaX) - fullScreenSeekStartDistance) / fullScreenSeekStepDistance));
        int stepDelta = nextSteps - fullScreenSeekSteps;
        if (stepDelta == 0) {
            return;
        }

        fullScreenGestureHandled = true;
        fullScreenSeekGesture = true;

        int holdKeyCode = seekingForward ? KeyEvent.KEYCODE_MEDIA_FAST_FORWARD : KeyEvent.KEYCODE_MEDIA_REWIND;
        int stepKeyCode = seekingForward ? KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD : KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD;
        if (!seekActiveMediaBy(stepDelta * SEEK_STEP_MS)) {
            startActiveSeekKey(holdKeyCode);
            for (int i = 0; i < Math.abs(stepDelta); i++) {
                dispatchMediaKey(stepKeyCode);
            }
        }
        fullScreenSeekSteps = nextSteps;
    }

    private float getAverageX(MotionEvent event) {
        return getAverageX(event, THREE_FINGER_COUNT);
    }

    private float getAverageY(MotionEvent event) {
        return getAverageY(event, THREE_FINGER_COUNT);
    }

    private float getAverageX(MotionEvent event, int pointerCount) {
        int safePointerCount = Math.min(pointerCount, event.getPointerCount());
        float total = 0f;
        for (int i = 0; i < safePointerCount; i++) {
            total += event.getX(i);
        }
        return total / safePointerCount;
    }

    private float getAverageY(MotionEvent event, int pointerCount) {
        int safePointerCount = Math.min(pointerCount, event.getPointerCount());
        float total = 0f;
        for (int i = 0; i < safePointerCount; i++) {
            total += event.getY(i);
        }
        return total / safePointerCount;
    }

    private int getDialogPosition() {
        int dialogPosition = Integer.valueOf(Objects.requireNonNull(sharedPref.getString(Constants.PREF_DIALOG_POSTITION, "2")));
        switch (dialogPosition) {
            case Constants.DIALOG_POSITION_LEFT:
                return Gravity.CENTER_VERTICAL | Gravity.START;
            case Constants.DIALOG_POSITION_CENTER:
                return Gravity.CENTER;
            case Constants.DIALOG_POSITION_RIGHT:
                return Gravity.CENTER_VERTICAL | Gravity.END;
            case Constants.DIALOG_POSITION_TOP_LEFT:
                return Gravity.TOP | Gravity.START;
            case Constants.DIALOG_POSITION_TOP_CENTER:
                return Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            case Constants.DIALOG_POSITION_TOP_RIGHT:
                return Gravity.TOP | Gravity.END;
            case Constants.DIALOG_POSITION_BOTTOM_LEFT:
                return Gravity.BOTTOM | Gravity.START;
            case Constants.DIALOG_POSITION_BOTTOM_CENTER:
                return Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            case Constants.DIALOG_POSITION_BOTTOM_RIGHT:
                return Gravity.BOTTOM | Gravity.END;
            default:
                return Gravity.BOTTOM | Gravity.END;
        }
    }

    private int getStatusBarHeight() {
        return (int) Math.ceil(25 * context.getApplicationContext().getResources().getDisplayMetrics().density);
    }

    private int dpToPx(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    private void applyKnobSize() {
        int knobSize = Integer.valueOf(Objects.requireNonNull(sharedPref.getString(Constants.PREF_KNOB_SIZE, "232")));
        CardView knobCard = mFloatingWidgetView.findViewById(R.id.knobCard);
        knobCard.getLayoutParams().width = dpToPx(knobSize);
        knobCard.getLayoutParams().height = dpToPx(knobSize);
        knobCard.setRadius(dpToPx(knobSize) / 2f);
    }

    private void applyKnobOpacity() {
        float knobOpacity = Float.valueOf(Objects.requireNonNull(sharedPref.getString(Constants.PREF_KNOB_OPACITY, "1f")));
        CardView knobCard = mFloatingWidgetView.findViewById(R.id.knobCard);
        int cardColor = knobCard.getCardBackgroundColor().getDefaultColor();
        knobCard.setCardBackgroundColor(Color.argb(
                Math.round(knobOpacity * 255f),
                Color.red(cardColor),
                Color.green(cardColor),
                Color.blue(cardColor)
        ));

        volumeKnobView = mFloatingWidgetView.findViewById(R.id.volumeKnob);
        volumeKnobView.setBodyOpacity(knobOpacity);

        ImageView buttonClose = mFloatingWidgetView.findViewById(R.id.buttonClose);
        buttonClose.setAlpha(knobOpacity);
    }

    private void adjustVolumeByStep(int delta) {
        int direction = delta > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);

        int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (currentVolume > 0) {
            lastAudibleVolume = currentVolume;
        }
        volumeKnobView.setProgress(currentVolume);
    }

    private void dispatchMediaKey(int keyCode) {
        long eventTime = SystemClock.uptimeMillis();
        audioManager.dispatchMediaKeyEvent(new KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0));
        audioManager.dispatchMediaKeyEvent(new KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0));
    }

    private void startActiveSeekKey(int keyCode) {
        if (fullScreenActiveSeekKeyCode == keyCode) {
            return;
        }
        stopActiveSeekKey();
        long eventTime = SystemClock.uptimeMillis();
        audioManager.dispatchMediaKeyEvent(new KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0));
        fullScreenActiveSeekKeyCode = keyCode;
    }

    private void stopActiveSeekKey() {
        if (fullScreenActiveSeekKeyCode == 0) {
            return;
        }
        long eventTime = SystemClock.uptimeMillis();
        audioManager.dispatchMediaKeyEvent(new KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, fullScreenActiveSeekKeyCode, 0));
        fullScreenActiveSeekKeyCode = 0;
    }

    private boolean seekActiveMediaBy(long deltaMs) {
        try {
            MediaSessionManager mediaSessionManager =
                    (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (mediaSessionManager == null) {
                return false;
            }

            ComponentName listener = new ComponentName(context, MediaSessionAccessService.class);
            List<MediaController> controllers = mediaSessionManager.getActiveSessions(listener);
            for (MediaController controller : controllers) {
                PlaybackState playbackState = controller.getPlaybackState();
                if (playbackState == null || (playbackState.getActions() & PlaybackState.ACTION_SEEK_TO) == 0) {
                    continue;
                }

                long currentPosition = getCurrentPlaybackPosition(playbackState);
                long targetPosition = Math.max(0L, currentPosition + deltaMs);
                controller.getTransportControls().seekTo(targetPosition);
                return true;
            }
        } catch (SecurityException ignored) {
            return false;
        }
        return false;
    }

    private long getCurrentPlaybackPosition(PlaybackState playbackState) {
        long position = Math.max(0L, playbackState.getPosition());
        if (playbackState.getState() == PlaybackState.STATE_PLAYING) {
            long elapsed = SystemClock.elapsedRealtime() - playbackState.getLastPositionUpdateTime();
            position += Math.round(elapsed * playbackState.getPlaybackSpeed());
        }
        return Math.max(0L, position);
    }

    private boolean isGestureEnabled(String preferenceKey) {
        return sharedPref == null || sharedPref.getBoolean(preferenceKey, true);
    }
}
