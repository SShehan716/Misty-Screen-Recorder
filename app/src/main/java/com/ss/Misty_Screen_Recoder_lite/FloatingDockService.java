package com.ss.Misty_Screen_Recoder_lite;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

import java.util.Locale;

/**
 * Floating recording controls, modelled on the bubbles of popular recorders:
 *
 * - Collapsed: a small dark bubble with a pulsing REC dot and the live timer.
 *   It snaps to the nearest screen edge and, after a few idle seconds, tucks
 *   half off-screen and fades so it stays out of the way of games.
 * - Tap: expands into a pill (pause/resume, stop, hide) that opens towards the
 *   middle of the screen. It collapses after a few seconds or on a tap outside.
 * - Drag: a "Hide" target appears at the bottom; dropping the bubble on it hides
 *   the controls for the rest of this recording.
 *
 * Timer and pause state come from {@link RecordingController}, which owns the
 * recorder, so they stay correct whatever started or paused the recording.
 */
public class FloatingDockService extends Service {

    private static final String PREF_ON_RIGHT = "dock_on_right";
    private static final String PREF_Y_FRACTION = "dock_y_fraction";
    private static final long TUCK_DELAY_MS = 3000;
    private static final long PANEL_TIMEOUT_MS = 5000;
    private static final long TICK_MS = 500;

    private WindowManager windowManager;
    private RecordingController recording;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private View root;
    private WindowManager.LayoutParams params;
    private View bubble, bubbleDot, panel, panelDot, controls;
    private TextView bubbleTime, panelTime, savingText;
    private ImageView pauseButton;
    private ObjectAnimator dotPulse;

    private View dismissView;
    private View dismissCircle;
    private WindowManager.LayoutParams dismissParams;
    private boolean dismissShown, dismissHot;

    private boolean expanded, tucked, saving, onRight, lastPaused;
    private ValueAnimator moveAnimator;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshState();
            handler.postDelayed(this, TICK_MS);
        }
    };
    private final Runnable tuckRunnable = this::tuck;
    private final Runnable collapseRunnable = this::collapse;

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !android.provider.Settings.canDrawOverlays(this)) {
            LogUtils.e("FloatingDockService", "Overlay permission not granted, stopping service");
            stopSelf();
            return;
        }
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (windowManager == null) {
            stopSelf();
            return;
        }
        recording = RecordingController.get(this);
        try {
            addDock();
        } catch (Exception e) {
            LogUtils.e("FloatingDockService", "Error adding floating dock: " + e.getMessage(), e);
            stopSelf();
        }
    }

    private static int overlayType() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private void addDock() {
        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        // lets the bubble tuck partly off-screen
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        // tap outside the panel collapses it
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;

        root = LayoutInflater.from(this).inflate(R.layout.floating_dock, null);
        bubble = root.findViewById(R.id.dock_bubble);
        bubbleDot = root.findViewById(R.id.dock_bubble_dot);
        bubbleTime = root.findViewById(R.id.dock_bubble_time);
        panel = root.findViewById(R.id.dock_panel);
        panelDot = root.findViewById(R.id.dock_panel_dot);
        panelTime = root.findViewById(R.id.dock_panel_time);
        controls = root.findViewById(R.id.dock_controls);
        savingText = root.findViewById(R.id.dock_saving);
        pauseButton = root.findViewById(R.id.dock_pause);
        View stopButton = root.findViewById(R.id.dock_stop);
        View hideButton = root.findViewById(R.id.dock_hide);

        dotPulse = ObjectAnimator.ofFloat(bubbleDot, View.ALPHA, 1f, 0.25f);
        dotPulse.setDuration(800);
        dotPulse.setRepeatCount(ValueAnimator.INFINITE);
        dotPulse.setRepeatMode(ValueAnimator.REVERSE);
        dotPulse.start();

        bubble.setOnTouchListener(new BubbleTouchListener());
        // The bubble lives at the screen edge, where gesture navigation's Back
        // swipe starts. Claim its area so dragging it doesn't trigger Back.
        excludeFromSystemGestures(bubble);
        excludeFromSystemGestures(panel);

        root.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE && expanded && !saving) {
                collapse();
                return true;
            }
            return false;
        });

        pauseButton.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (recording.isPaused()) {
                recording.resume();
            } else {
                recording.pause();
            }
            refreshState();
            restartPanelTimeout();
        });

        stopButton.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            saving = true;
            handler.removeCallbacks(collapseRunnable);
            controls.setVisibility(View.GONE);
            savingText.setVisibility(View.VISIBLE);
            panelDot.setVisibility(View.GONE);
            panelTime.setVisibility(View.GONE);
            placePanel();
            recording.stop();
            // RecordingController closes the dock once the file is saved. If
            // nothing was recording any more, close it ourselves.
            handler.postDelayed(() -> {
                if (!recording.isRecording() && !recording.isStopPending()) stopSelf();
            }, 1500);
        });

        hideButton.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            hideForThisRecording();
        });

        // Restore the last position (side + relative height)
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        onRight = prefs.getBoolean(PREF_ON_RIGHT, true);
        params.y = clampY((int) (area().height() * prefs.getFloat(PREF_Y_FRACTION, 0.3f)));
        params.x = edgeX(onRight, false);

        windowManager.addView(root, params);
        refreshState();
        handler.post(tick);
        scheduleTuck();
        LogUtils.d("FloatingDockService", "Floating dock view added to window manager successfully");
    }

    private static void excludeFromSystemGestures(View view) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                v.setSystemGestureExclusionRects(
                        java.util.Collections.singletonList(new Rect(0, 0, r - l, b - t))));
    }

    // ---- State -----------------------------------------------------------------

    private void refreshState() {
        if (root == null) return;
        String time = formatElapsed(recording.getElapsedMs());
        bubbleTime.setText(time);
        // "1:02:03" needs smaller figures to stay inside the circle
        bubbleTime.setTextSize(TypedValue.COMPLEX_UNIT_DIP, time.length() > 5 ? 11 : 13);
        panelTime.setText(time);

        boolean paused = recording.isPaused();
        if (paused != lastPaused) {
            lastPaused = paused;
            int dot = paused ? R.drawable.dock_dot_paused : R.drawable.rec_dot;
            bubbleDot.setBackgroundResource(dot);
            panelDot.setBackgroundResource(dot);
            pauseButton.setImageResource(paused ? R.drawable.ic_play_arrow : R.drawable.ic_pause);
            pauseButton.setContentDescription(getString(paused ? R.string.dock_resume : R.string.dock_pause));
            if (paused) {
                dotPulse.pause();
                bubbleDot.setAlpha(1f);
            } else {
                dotPulse.resume();
            }
        }
    }

    static String formatElapsed(long ms) {
        long total = ms / 1000;
        long h = total / 3600, m = (total % 3600) / 60, s = total % 60;
        return h > 0
                ? String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.US, "%02d:%02d", m, s);
    }

    // ---- Expand / collapse --------------------------------------------------------

    private void expand() {
        if (expanded) return;
        expanded = true;
        handler.removeCallbacks(tuckRunnable);
        cancelMove();
        tucked = false;
        root.setAlpha(1f);
        bubble.setVisibility(View.GONE);
        panel.setVisibility(View.VISIBLE);
        placePanel();
        restartPanelTimeout();
    }

    private void collapse() {
        if (!expanded || saving) return;
        expanded = false;
        handler.removeCallbacks(collapseRunnable);
        panel.setVisibility(View.GONE);
        bubble.setVisibility(View.VISIBLE);
        params.x = edgeX(onRight, false);
        updateLayout();
        scheduleTuck();
    }

    /** Opens the pill towards the middle of the screen so it never runs off-screen. */
    private void placePanel() {
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int margin = dp(6);
        params.x = onRight ? area().width() - panel.getMeasuredWidth() - margin : margin;
        updateLayout();
    }

    private void restartPanelTimeout() {
        handler.removeCallbacks(collapseRunnable);
        handler.postDelayed(collapseRunnable, PANEL_TIMEOUT_MS);
    }

    // ---- Tuck (idle) ------------------------------------------------------------------

    private void scheduleTuck() {
        handler.removeCallbacks(tuckRunnable);
        handler.postDelayed(tuckRunnable, TUCK_DELAY_MS);
    }

    /** Slides the idle bubble half behind the edge and fades it. */
    private void tuck() {
        if (expanded || saving || tucked || root == null) return;
        tucked = true;
        animateX(edgeX(onRight, true));
        root.animate().alpha(0.7f).setDuration(250).start();
    }

    /**
     * Touch on a tucked bubble: make it opaque but leave it where it is.
     * Moving the window under the finger at touch-down drops the drag; the
     * drag/snap or the panel opening moves it instead.
     */
    private void wake() {
        if (!tucked) return;
        tucked = false;
        cancelMove();
        root.animate().cancel();
        root.setAlpha(1f);
    }

    // ---- Geometry -----------------------------------------------------------------------

    /**
     * The area the overlay is laid out in, in screen coordinates: the screen
     * minus the system bars and cutout. params.x/y are relative to its top-left
     * (in landscape the navigation bar can be on the left, so this matters).
     */
    private Rect area() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.view.WindowMetrics metrics = windowManager.getCurrentWindowMetrics();
            Rect b = metrics.getBounds();
            android.graphics.Insets in = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
            return new Rect(b.left + in.left, b.top + in.top, b.right - in.right, b.bottom - in.bottom);
        }
        // Older versions: the app-visible display size (excludes the nav bar),
        // minus an approximate status bar.
        DisplayMetrics m = getResources().getDisplayMetrics();
        return new Rect(0, dp(24), m.widthPixels, m.heightPixels);
    }

    private int bubbleSize() {
        return dp(56);
    }

    private int edgeX(boolean right, boolean tuckedAway) {
        int size = bubbleSize();
        if (tuckedAway) {
            return right ? area().width() - size / 2 : -size / 2;
        }
        int margin = dp(6);
        return right ? area().width() - size - margin : margin;
    }

    /** Keeps the bubble inside the area between the status and navigation bars. */
    private int clampY(int y) {
        int min = dp(8);
        int max = area().height() - bubbleSize() - dp(8);
        return Math.max(min, Math.min(max, y));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void updateLayout() {
        if (root == null || windowManager == null) return;
        try {
            windowManager.updateViewLayout(root, params);
        } catch (IllegalArgumentException ignored) {
            // view already removed
        }
    }

    private void animateX(int targetX) {
        cancelMove();
        moveAnimator = ValueAnimator.ofInt(params.x, targetX);
        moveAnimator.setDuration(220);
        moveAnimator.setInterpolator(new DecelerateInterpolator());
        moveAnimator.addUpdateListener(a -> {
            params.x = (int) a.getAnimatedValue();
            updateLayout();
        });
        moveAnimator.start();
    }

    private void cancelMove() {
        if (moveAnimator != null) {
            moveAnimator.cancel();
            moveAnimator = null;
        }
    }

    private void savePosition() {
        PreferenceManager.getDefaultSharedPreferences(this).edit()
                .putBoolean(PREF_ON_RIGHT, onRight)
                .putFloat(PREF_Y_FRACTION, params.y / (float) area().height())
                .apply();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Rotation (e.g. a game switching to landscape): keep the side and the
        // relative height, and re-clamp to the new screen.
        if (root == null) return;
        float fraction = PreferenceManager.getDefaultSharedPreferences(this).getFloat(PREF_Y_FRACTION, 0.3f);
        params.y = clampY((int) (area().height() * fraction));
        if (expanded) {
            placePanel();
        } else {
            tucked = false;
            root.setAlpha(1f);
            params.x = edgeX(onRight, false);
            updateLayout();
            scheduleTuck();
        }
    }

    // ---- Drag + drop-to-hide ---------------------------------------------------------------

    private final class BubbleTouchListener implements View.OnTouchListener {
        private final int touchSlop = ViewConfiguration.get(FloatingDockService.this).getScaledTouchSlop();
        private float downRawX, downRawY;
        private int startX, startY;
        private boolean dragging;

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    handler.removeCallbacks(tuckRunnable);
                    wake();
                    downRawX = e.getRawX();
                    downRawY = e.getRawY();
                    startX = params.x;
                    startY = params.y;
                    dragging = false;
                    v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(90).start();
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - downRawX;
                    float dy = e.getRawY() - downRawY;
                    if (!dragging && Math.hypot(dx, dy) > touchSlop) {
                        dragging = true;
                        v.animate().scaleX(1f).scaleY(1f).setDuration(90).start();
                        showDismissTarget();
                    }
                    if (dragging) {
                        params.x = startX + (int) dx;
                        params.y = startY + (int) dy;
                        updateLayout();
                        setDismissHot(isOverDismiss(e.getRawX(), e.getRawY()));
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(90).start();
                    if (dragging) {
                        boolean drop = dismissHot;
                        hideDismissTarget();
                        if (drop) {
                            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                            hideForThisRecording();
                            return true;
                        }
                        onRight = params.x + bubbleSize() / 2 > area().width() / 2;
                        params.y = clampY(params.y);
                        animateX(edgeX(onRight, false));
                        savePosition();
                        scheduleTuck();
                    } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        v.performClick();
                        expand();
                    } else {
                        animateX(edgeX(onRight, false));
                        scheduleTuck();
                    }
                    return true;
                default:
                    return false;
            }
        }
    }

    private void showDismissTarget() {
        if (dismissShown) return;
        if (dismissView == null) {
            dismissView = LayoutInflater.from(this).inflate(R.layout.floating_dock_dismiss, null);
            dismissCircle = dismissView.findViewById(R.id.dock_dismiss_circle);
            dismissParams = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    dp(190), // room for the circle to grow
                    overlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT);
            dismissParams.gravity = Gravity.BOTTOM;
            // Down to the screen edge, behind the navigation bar
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) dismissParams.setFitInsetsTypes(0);
        }
        try {
            windowManager.addView(dismissView, dismissParams);
            dismissShown = true;
            dismissView.setAlpha(0f);
            dismissView.animate().alpha(1f).setDuration(150).start();
        } catch (Exception e) {
            LogUtils.w("FloatingDockService", "Could not show dismiss target: " + e.getMessage());
        }
    }

    private void hideDismissTarget() {
        setDismissHot(false);
        if (!dismissShown) return;
        dismissShown = false;
        try {
            windowManager.removeView(dismissView);
        } catch (Exception ignored) {
            // already removed
        }
    }

    private boolean isOverDismiss(float rawX, float rawY) {
        if (!dismissShown) return false;
        // Touch and view positions are both relative to the whole screen
        int[] at = new int[2];
        dismissCircle.getLocationOnScreen(at);
        float half = dismissCircle.getWidth() * dismissCircle.getScaleX() / 2;
        return Math.hypot(rawX - at[0] - half, rawY - at[1] - half) < dp(80);
    }

    private void setDismissHot(boolean hot) {
        if (hot == dismissHot || dismissCircle == null) return;
        dismissHot = hot;
        dismissCircle.setBackgroundResource(hot ? R.drawable.dock_dismiss_active_bg : R.drawable.dock_dismiss_bg);
        dismissCircle.animate().scaleX(hot ? 1.2f : 1f).scaleY(hot ? 1.2f : 1f).setDuration(120).start();
        if (hot) dismissCircle.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    /** Recording continues; it can still be stopped from the notification or the tile. */
    private void hideForThisRecording() {
        recording.onDockHidden();
        Toast.makeText(this, R.string.dock_hidden_toast, Toast.LENGTH_LONG).show();
        stopSelf();
    }

    // ---- Lifecycle ---------------------------------------------------------------------------

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        cancelMove();
        if (dotPulse != null) {
            dotPulse.cancel();
            dotPulse = null;
        }
        hideDismissTarget();
        if (root != null && windowManager != null) {
            try {
                windowManager.removeView(root);
            } catch (Exception e) {
                LogUtils.e("FloatingDockService", "Error removing floating view: " + e.getMessage());
            }
        }
        root = null;
        windowManager = null;
        LogUtils.d("FloatingDockService", "FloatingDockService cleanup completed");
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
