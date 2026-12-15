package id.shortdroid.dt2w;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

public class WakeSensorService extends Service implements SensorEventListener {
    private static final String CHANNEL_ID = "ketuk2x_wake";
    private static final int NOTIF_ID = 101;
    private static final int ACCEL_DELAY_US = 5000;
    private static final long MIN_TAP_GAP_MS = 100L;
    private static final long MAX_TAP_GAP_MS = 550L;
    private static final long WAKE_COOLDOWN_MS = 1200L;

    private static volatile boolean running;

    private SensorManager sensorManager;
    private Sensor accelSensor;
    private Sensor proxSensor;
    private PowerManager powerManager;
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
                startListening();
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                stopListening();
            }
        }
    };

    public static boolean isRunning() {
        return running;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        if (sensorManager != null) {
            accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            proxSensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY);
            if (proxSensor != null) {
                proxMaxRange = proxSensor.getMaximumRange();
            }
        }

        startForegroundCompact();

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screenReceiver, filter);

        if (powerManager != null && !powerManager.isInteractive()) {
            startListening();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Prefs.isWakeEnabled(this) || Prefs.isSoftOffMode(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        stopListening();
        try {
            unregisterReceiver(screenReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void startForegroundCompact() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Ketuk 2x Nyalakan Layar",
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
                .setContentTitle("Ketuk2x aktif")
                .setContentText("Ketuk cepat 2x pada layar saat mati untuk menyalakan")
                .setContentIntent(pi)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notif);
        }
    }

    private void startListening() {
        if (listening || sensorManager == null || accelSensor == null) return;
        listening = true;
        prevInit = false;
        pocketNear = false;
        firstTapMs = 0L;
        lastSpikeMs = 0L;

        if (powerManager != null) {
            if (cpuWakeLock == null) {
                cpuWakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Ketuk2x:Sensor");
                cpuWakeLock.setReferenceCounted(false);
            }
            if (!cpuWakeLock.isHeld()) {
                cpuWakeLock.acquire();
            }
        }

        sensorManager.registerListener(this, accelSensor, ACCEL_DELAY_US);
        if (proxSensor != null && Prefs.isPocketGuard(this)) {
            sensorManager.registerListener(this, proxSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
        Log.i("Ketuk2x", "Sensor listening started (200Hz, th=" + Prefs.getWakeThreshold(this) + ")");
    }

    private void stopListening() {
        if (!listening) return;
        listening = false;
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        if (cpuWakeLock != null && cpuWakeLock.isHeld()) {
            cpuWakeLock.release();
        }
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

        // Sharp sample-to-sample impulse detects light glass taps at any angle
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
            Log.i("Ketuk2x", "Double-tap detected! impulse=" + impulse + " -> waking screen");
            wakeScreen();
        } else {
            firstTapMs = now;
            Log.i("Ketuk2x", "First tap impulse=" + impulse);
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
        } catch (RuntimeException e) {
            Log.w("Ketuk2x", "WakeActivity start failed: " + e.getMessage());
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
}
