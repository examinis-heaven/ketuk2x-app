package id.shortdroid.dt2w;

import android.accessibilityservice.AccessibilityService;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.os.Build;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

public class TapAccessibilityService extends AccessibilityService {
    private static final long DOUBLE_TAP_MS = 380L;
    private static volatile boolean running;

    private WindowManager windowManager;
    private View sleepOverlay;
    private View volumeOverlay;
    private int touchSlop;
    private int maxDistSq;

    private final BroadcastReceiver refreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshOverlays();
        }
    };

    public static boolean isRunning() {
        return running;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        running = true;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        int maxDist = touchSlop * 3;
        maxDistSq = maxDist * maxDist;

        IntentFilter filter = new IntentFilter(Prefs.ACTION_REFRESH_OVERLAY);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(refreshReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(refreshReceiver, filter);
        }
        refreshOverlays();
        ensureWakeService();
    }

    private void ensureWakeService() {
        if (Prefs.isWakeEnabled(this) && !Prefs.isSoftOffMode(this) && !WakeSensorService.isRunning()) {
            Intent svc = new Intent(this, WakeSensorService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svc);
            } else {
                startService(svc);
            }
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        running = false;
        removeOverlays();
        try {
            unregisterReceiver(refreshReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onDestroy();
    }

    private void refreshOverlays() {
        removeOverlays();
        if (windowManager == null) {
            return;
        }

        boolean sleepOn = Prefs.isSleepEnabled(this);
        boolean volOn = Prefs.isVolumeEnabled(this);
        int sleepZone = Prefs.getTapZone(this);
        int volZone = Prefs.getVolumeZone(this);

        if (sleepOn) {
            sleepOverlay = createOverlay(sleepZone, this::triggerSleep);
        }
        if (volOn && (!sleepOn || volZone != sleepZone)) {
            volumeOverlay = createOverlay(volZone, this::showVolumePanel);
        }
    }

    private View createOverlay(final int zone, final Runnable onDoubleTap) {
        View v = new View(this);
        v.setBackgroundColor(0x00000000);

        final long[] lastTapTime = {0L};
        final float[] down = new float[2];
        final float[] lastTap = new float[2];
        final boolean[] swiped = {false};

        v.setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                down[0] = event.getRawX();
                down[1] = event.getRawY();
                swiped[0] = false;
                return true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                float dy = event.getRawY() - down[1];
                if (zone == Prefs.ZONE_TOP && !swiped[0] && dy > touchSlop * 2.5f) {
                    swiped[0] = true;
                    lastTapTime[0] = 0L;
                    performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
                }
                return true;
            } else if (action == MotionEvent.ACTION_UP) {
                if (swiped[0]) {
                    return true;
                }
                float dxDown = event.getRawX() - down[0];
                float dyDown = event.getRawY() - down[1];
                if (dxDown * dxDown + dyDown * dyDown > maxDistSq) {
                    return true;
                }
                long now = SystemClock.uptimeMillis();
                float dx = event.getRawX() - lastTap[0];
                float dy = event.getRawY() - lastTap[1];
                if (now - lastTapTime[0] <= DOUBLE_TAP_MS && (dx * dx + dy * dy) <= maxDistSq) {
                    lastTapTime[0] = 0L;
                    onDoubleTap.run();
                } else {
                    lastTapTime[0] = now;
                    lastTap[0] = event.getRawX();
                    lastTap[1] = event.getRawY();
                }
                return true;
            }
            return false;
        });

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int width;
        int height;
        int gravity;

        if (zone == Prefs.ZONE_RIGHT || zone == Prefs.ZONE_LEFT) {
            width = dp(20);
            height = (int) (dm.heightPixels * 0.36f);
            gravity = (zone == Prefs.ZONE_RIGHT ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL;
        } else {
            width = WindowManager.LayoutParams.MATCH_PARENT;
            height = Math.max(getStatusBarHeight(), dp(28));
            gravity = Gravity.TOP | Gravity.START;
        }

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
        );
        lp.gravity = gravity;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        try {
            windowManager.addView(v, lp);
            return v;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private void removeOverlays() {
        sleepOverlay = removeOne(sleepOverlay);
        volumeOverlay = removeOne(volumeOverlay);
    }

    private View removeOne(View v) {
        if (v != null && windowManager != null) {
            try {
                windowManager.removeView(v);
            } catch (RuntimeException ignored) {
            }
        }
        return null;
    }

    private void showVolumePanel() {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (am != null) {
            am.adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI);
        }
    }

    private void triggerSleep() {
        ensureWakeService();
        if (Prefs.isSoftOffMode(this)) {
            Intent i = new Intent(this, BlackScreenActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(i);
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
        } else {
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
            ComponentName admin = new ComponentName(this, LockAdminReceiver.class);
            if (dpm != null && dpm.isAdminActive(admin)) {
                dpm.lockNow();
            }
        }
    }

    private int getStatusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(28);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
