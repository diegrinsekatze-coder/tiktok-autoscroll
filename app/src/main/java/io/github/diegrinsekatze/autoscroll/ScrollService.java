package io.github.diegrinsekatze.autoscroll;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import java.util.Random;
import java.util.Set;

// Wischt in TikTok nach Ablauf des Intervalls automatisch zum nächsten Video.
// Overlay: Tippen = Start/Pause, lange drücken = sofort weiter, ziehen = verschieben.
public class ScrollService extends AccessibilityService
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    static final Set<String> TIKTOK = Set.of(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.zhiliaoapp.musically.go");

    // Fenster, die kein echter App-Wechsel sind
    private static final Set<String> IGNORED = Set.of(
            "com.android.systemui",
            "com.samsung.android.app.cocktailbarservice",
            "com.samsung.android.honeyboard",
            "com.google.android.inputmethod.latin");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private SharedPreferences prefs;
    private WindowManager wm;
    private TextView overlay;
    private WindowManager.LayoutParams lp;

    private boolean inTikTok;
    private boolean screenOn = true;
    private int remaining;
    private long lastOwnSwipe;

    // Overlay-Touch
    private float downRawX, downRawY;
    private int startX, startY;
    private boolean dragging, longPressed;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!isRunning()) {
                updateOverlay();
                return;
            }
            remaining--;
            if (remaining <= 0) {
                swipe();
                remaining = nextInterval();
            }
            updateOverlay();
            handler.postDelayed(this, 1000);
        }
    };

    private final Runnable longPress = () -> {
        longPressed = true;
        if (overlay != null) overlay.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        swipe();
        remaining = nextInterval();
        updateOverlay();
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            screenOn = !Intent.ACTION_SCREEN_OFF.equals(i.getAction());
            refresh();
        }
    };

    @Override
    protected void onServiceConnected() {
        prefs = Prefs.get(this);
        prefs.registerOnSharedPreferenceChangeListener(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, f, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(screenReceiver, f);
        }
        remaining = nextInterval();
        refresh();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (prefs == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();

        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (pkg.equals(getPackageName()) || IGNORED.contains(pkg)
                    || pkg.contains("inputmethod") || pkg.contains("keyboard")) return;
            boolean now = TIKTOK.contains(pkg);
            if (now != inTikTok) {
                inTikTok = now;
                if (now) remaining = nextInterval();
                refresh();
            }
        } else if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED
                && inTikTok && TIKTOK.contains(pkg)
                && prefs.getBoolean(Prefs.RESET_ON_MANUAL, true)) {
            // Manuell gewischt: Countdown neu starten
            if (Math.abs(e.getScrollDeltaY()) >= dp(40)
                    && SystemClock.uptimeMillis() - lastOwnSwipe > 1500) {
                remaining = nextInterval();
                updateOverlay();
            }
        }
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (Prefs.INTERVAL.equals(key) || Prefs.JITTER.equals(key)) remaining = nextInterval();
        if (Prefs.X.equals(key) || Prefs.Y.equals(key)) return;
        refresh();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        removeOverlay();
        try {
            unregisterReceiver(screenReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onDestroy();
    }

    // ---- Steuerung ----

    private boolean isRunning() {
        return prefs.getBoolean(Prefs.ENABLED, false) && inTikTok && screenOn;
    }

    private void refresh() {
        handler.removeCallbacks(tick);
        boolean showOverlay = inTikTok && screenOn && prefs.getBoolean(Prefs.OVERLAY, true);
        if (showOverlay) createOverlay(); else removeOverlay();
        if (isRunning()) {
            if (remaining <= 0) remaining = nextInterval();
            handler.postDelayed(tick, 1000);
        }
        updateOverlay();
    }

    private int nextInterval() {
        int base = prefs.getInt(Prefs.INTERVAL, Prefs.DEFAULT_INTERVAL);
        if (!prefs.getBoolean(Prefs.JITTER, false)) return base;
        double factor = 0.8 + random.nextDouble() * 0.4; // ±20 %
        return Math.max(2, (int) Math.round(base * factor));
    }

    private void swipe() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null
                || !TIKTOK.contains(root.getPackageName().toString())) return;

        DisplayMetrics m = getResources().getDisplayMetrics();
        float x = m.widthPixels * 0.4f; // links der Like-/Kommentar-Spalte
        Path path = new Path();
        path.moveTo(x, m.heightPixels * 0.72f);
        path.lineTo(x, m.heightPixels * 0.28f);

        GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 220))
                .build();
        lastOwnSwipe = SystemClock.uptimeMillis();
        dispatchGesture(g, null, null);
    }

    // ---- Overlay ----

    private void createOverlay() {
        if (overlay != null) {
            clampOverlay();
            return;
        }
        int size = dp(52);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0x99000000);
        bg.setStroke(dp(2), 0xCCFFFFFF);

        overlay = new TextView(this);
        overlay.setBackground(bg);
        overlay.setTextColor(Color.WHITE);
        overlay.setGravity(Gravity.CENTER);
        overlay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        overlay.setOnTouchListener(this::onOverlayTouch);

        lp = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        DisplayMetrics m = getResources().getDisplayMetrics();
        lp.x = prefs.getInt(Prefs.X, m.widthPixels - size - dp(12));
        lp.y = prefs.getInt(Prefs.Y, (int) (m.heightPixels * 0.30f));
        clampLayout();
        wm.addView(overlay, lp);
    }

    private void removeOverlay() {
        if (overlay == null) return;
        handler.removeCallbacks(longPress);
        try {
            wm.removeView(overlay);
        } catch (IllegalArgumentException ignored) {
        }
        overlay = null;
    }

    // Nach Auf-/Zuklappen des Fold im sichtbaren Bereich halten
    private void clampOverlay() {
        if (overlay == null) return;
        int oldX = lp.x, oldY = lp.y;
        clampLayout();
        if (oldX != lp.x || oldY != lp.y) wm.updateViewLayout(overlay, lp);
    }

    private void clampLayout() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        lp.x = Math.max(0, Math.min(lp.x, m.widthPixels - lp.width));
        lp.y = Math.max(0, Math.min(lp.y, m.heightPixels - lp.height));
    }

    private void updateOverlay() {
        if (overlay == null) return;
        overlay.setText(isRunning() ? String.valueOf(Math.max(remaining, 0)) : "▶");
    }

    private boolean onOverlayTouch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = e.getRawX();
                downRawY = e.getRawY();
                startX = lp.x;
                startY = lp.y;
                dragging = false;
                longPressed = false;
                handler.postDelayed(longPress, 600);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getRawX() - downRawX, dy = e.getRawY() - downRawY;
                if (!dragging && Math.hypot(dx, dy) > ViewConfiguration.get(this).getScaledTouchSlop()) {
                    dragging = true;
                    handler.removeCallbacks(longPress);
                }
                if (dragging) {
                    lp.x = startX + (int) dx;
                    lp.y = startY + (int) dy;
                    clampLayout();
                    wm.updateViewLayout(overlay, lp);
                }
                return true;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(longPress);
                if (dragging) {
                    prefs.edit().putInt(Prefs.X, lp.x).putInt(Prefs.Y, lp.y).apply();
                } else if (!longPressed) {
                    boolean on = !prefs.getBoolean(Prefs.ENABLED, false);
                    if (on) remaining = nextInterval();
                    prefs.edit().putBoolean(Prefs.ENABLED, on).apply();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                return true;
            default:
                return false;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
