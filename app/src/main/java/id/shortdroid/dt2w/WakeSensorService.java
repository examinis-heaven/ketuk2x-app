package id.shortdroid.dt2w;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.Toast;

public class WakeSensorService extends Service implements SensorEventListener {
    private static final String CHANNEL_ID = "ketuk2x_wake";
    private static final int NOTIF_ID = 101;
    private static final int ACCEL_DELAY_US = 5000;
    private static final long DOUBLE_TAP_MS = 380L;
    private static final long MIN_TAP_GAP_MS = 100L;
    private static final long MAX_TAP_GAP_MS = 550L;
    private static final long WAKE_COOLDOWN_MS = 1200L;

    private static volatile boolean running;

    private WindowManager windowManager;
    private View sleepOverlay;
    private View volumeOverlay;
    private int maxDistSq;

    private SensorManager sensorManager;
    private Sensor accelSensor;
    private Sensor proxSensor;
    private PowerManager powerManager;
    private KeyguardManager keyguardManager;
    private PowerManager.WakeLock cpuWakeLock;

    private boolean listening;
    private boolean prevInit;
    private float prevX;
    private float prevY;
    private float prevZ;
    private boolean pocketNear;
    private float proxMaxRange = 5f;

    private long firstTapMs;
    private long lastSpikeMs;
    private long lastWakeMs;

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                if (Prefs.isWakeEnabled(context) && !Prefs.isSoftOffMode(context)) {
                    startListening(true);
                } else {
                    stopListening();
                }
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                releaseCpuLock();
                boolean locked = keyguardManager != null && keyguardManager.isKeyguardLocked();
                if (locked && Prefs.isSleepEnabled(context) && !Prefs.isSoftOffMode(context)) {
                    startListening(false);
                } else {
                    stopListening();
                }
            } else if (Intent.ACTION_USER_PRESENT.equals(action)) {
                stopListening();
            }
        }
    };

    private final BroadcastReceiver refreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshOverlays();
            if (!Prefs.isWakeEnabled(context) || Prefs.isSoftOffMode(context)) {
                stopListening();
            }
            stopIfNothingEnabled();
        }
    };

    public static boolean isRunning() {
        return running;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        keyguardManager = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);

        int maxDist = ViewConfiguration.get(this).getScaledTouchSlop() * 3;
        maxDistSq = maxDist * maxDist;

        if (sensorManager != null) {
            accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            proxSensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY);
            if (proxSensor != null) {
                proxMaxRange = proxSensor.getMaximumRange();
            }
        }

        startForegroundCompact();

        IntentFilter screenFilter = new IntentFilter();
        screenFilter.addAction(Intent.ACTION_SCREEN_OFF);
        screenFilter.addAction(Intent.ACTION_SCREEN_ON);
        screenFilter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, screenFilter);

        IntentFilter refreshFilter = new IntentFilter(Prefs.ACTION_REFRESH_OVERLAY);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(refreshReceiver, refreshFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(refreshReceiver, refreshFilter);
        }

        refreshOverlays();
        if (powerManager != null && !powerManager.isInteractive()
                && Prefs.isWakeEnabled(this) && !Prefs.isSoftOffMode(this)) {
            startListening(true);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        refreshOverlays();
        if (stopIfNothingEnabled()) {
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        stopListening();
        removeOverlays();
        try {
            unregisterReceiver(screenReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        try {
            unregisterReceiver(refreshReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private boolean stopIfNothingEnabled() {
        if (!Prefs.isSleepEnabled(this) && !Prefs.isVolumeEnabled(this) && !Prefs.isWakeEnabled(this)) {
            stopSelf();
            return true;
        }
        return false;
    }

    private void startForegroundCompact() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    Prefs.t("Ketuk2x Aktif", "Ketuk2x Active"),
                    NotificationManager.IMPORTANCE_MIN
            );
            ch.setShowBadge(false);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(ch);
            }
        }

        Intent openIntent = new Intent(this, MainActivity.class);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent, piFlags);

        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        Notification notif = nb
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(Prefs.t("Ketuk2x aktif (Bebas Aksesibilitas)", "Ketuk2x active (No Accessibility)"))
                .setContentText(Prefs.t("Ketuk 2x layar, volume, & sensor bangun siap dipakai", "Double-tap screen, volume & wake sensor ready"))
                .setContentIntent(pi)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notif);
        }
    }

    private void refreshOverlays() {
        removeOverlays();
        if (windowManager == null || !Settings.canDrawOverlays(this)) {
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

    @SuppressWarnings("deprecation")
    private View createOverlay(final int zone, final Runnable onDoubleTap) {
        View v = new View(this);
        v.setBackgroundColor(0x00000000);

        final long[] lastTapTime = {0L};
        final float[] down = new float[2];
        final float[] lastTap = new float[2];

        v.setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                down[0] = event.getRawX();
                down[1] = event.getRawY();
                return true;
            } else if (action == MotionEvent.ACTION_UP) {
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
        int width = dp(26);
        int height = (int) (dm.heightPixels * 0.38f);
        int gravity = (zone == Prefs.ZONE_RIGHT ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL;

        int overlayType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                width,
                height,
                overlayType,
                flags,
                PixelFormat.TRANSLUCENT
        );
        lp.gravity = gravity;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.setFitInsetsTypes(0);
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
        if (Prefs.isSoftOffMode(this)) {
            Intent i = new Intent(this, BlackScreenActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(i);
            return;
        }

        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        ComponentName admin = new ComponentName(this, LockAdminReceiver.class);
        if (dpm != null && dpm.isAdminActive(admin)) {
            dpm.lockNow();
        } else {
            Toast.makeText(this, Prefs.t("Aktifkan izin Kunci Layar di Ketuk2x", "Enable Screen Lock permission in Ketuk2x"), Toast.LENGTH_SHORT).show();
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }
    }

    private void startListening(boolean holdCpuLock) {
        if (sensorManager == null || accelSensor == null) return;
        if (holdCpuLock && powerManager != null) {
            if (cpuWakeLock == null) {
                cpuWakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Ketuk2x:Sensor");
                cpuWakeLock.setReferenceCounted(false);
            }
            if (!cpuWakeLock.isHeld()) {
                cpuWakeLock.acquire();
            }
        }
        if (listening) return;
        listening = true;
        prevInit = false;
        pocketNear = false;
        firstTapMs = 0L;
        lastSpikeMs = 0L;

        sensorManager.registerListener(this, accelSensor, ACCEL_DELAY_US);
        if (proxSensor != null && Prefs.isPocketGuard(this)) {
            sensorManager.registerListener(this, proxSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    private void releaseCpuLock() {
        if (cpuWakeLock != null && cpuWakeLock.isHeld()) {
            cpuWakeLock.release();
        }
    }

    private void stopListening() {
        if (listening && sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        listening = false;
        releaseCpuLock();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_PROXIMITY) {
            float d = event.values[0];
            pocketNear = d < Math.min(proxMaxRange, 4.0f);
            return;
        }

        if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;

        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];

        if (!prevInit) {
            prevX = x;
            prevY = y;
            prevZ = z;
            prevInit = true;
            return;
        }

        float dx = x - prevX;
        float dy = y - prevY;
        float dz = z - prevZ;
        prevX = x;
        prevY = y;
        prevZ = z;

        float impulse = Math.max(Math.abs(dz), (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.7f);
        float threshold = Prefs.getWakeThreshold(this);

        if (impulse < threshold) return;
        if (Prefs.isPocketGuard(this) && pocketNear) return;

        long now = SystemClock.uptimeMillis();
        if (now - lastWakeMs < WAKE_COOLDOWN_MS) return;
        if (now - lastSpikeMs < MIN_TAP_GAP_MS) return;

        lastSpikeMs = now;
        if (firstTapMs > 0L && (now - firstTapMs) <= MAX_TAP_GAP_MS) {
            firstTapMs = 0L;
            lastWakeMs = now;
            boolean screenOn = powerManager != null && powerManager.isInteractive();
            if (!screenOn) {
                if (Prefs.isWakeEnabled(this) && !Prefs.isSoftOffMode(this)) {
                    wakeScreen();
                }
            } else if (keyguardManager != null && keyguardManager.isKeyguardLocked()) {
                if (Prefs.isSleepEnabled(this)) {
                    triggerSleep();
                }
            } else {
                stopListening();
            }
        } else {
            firstTapMs = now;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    @SuppressWarnings("deprecation")
    private void wakeScreen() {
        try {
            Intent i = new Intent(this, WakeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_NO_ANIMATION
                    | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            startActivity(i);
        } catch (RuntimeException ignored) {
        }
        if (powerManager != null) {
            PowerManager.WakeLock wl = powerManager.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                            | PowerManager.ACQUIRE_CAUSES_WAKEUP
                            | PowerManager.ON_AFTER_RELEASE,
                    "Ketuk2x:Wake"
            );
            wl.acquire(2000L);
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
