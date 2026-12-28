package id.shortdroid.dt2w;

import android.accessibilityservice.AccessibilityService;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.Build;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

public class TapAccessibilityService extends AccessibilityService {
    private static volatile TapAccessibilityService instance;
    private OverlayController overlays;

    private final BroadcastReceiver refreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshOverlays();
        }
    };

    public static boolean isRunning() {
        return instance != null;
    }

    public static boolean openPowerMenu() {
        TapAccessibilityService svc = instance;
        if (svc == null) return false;
        return svc.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        overlays = new OverlayController(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);

        IntentFilter filter = new IntentFilter(Prefs.ACTION_REFRESH_OVERLAY);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(refreshReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(refreshReceiver, filter);
        }
        refreshOverlays();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        instance = null;
        if (overlays != null) overlays.removeAll();
        try {
            unregisterReceiver(refreshReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onDestroy();
    }

    private void refreshOverlays() {
        if (overlays == null) return;
        overlays.refresh(
                Prefs.isAccMode(this),
                this::triggerSleep,
                this::showVolumePanel,
                this::showShutdownMenu,
                this::showRestartMenu
        );
    }

    private void showShutdownMenu() {
        Toast.makeText(this, Prefs.t(
                "Pilih 'Matikan Daya' / 'Power Off' pada menu",
                "Tap 'Power Off' in the system menu"
        ), Toast.LENGTH_SHORT).show();
        performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
    }

    private void showRestartMenu() {
        Toast.makeText(this, Prefs.t(
                "Pilih 'Mulai Ulang' / 'Restart' pada menu",
                "Tap 'Restart' in the system menu"
        ), Toast.LENGTH_SHORT).show();
        performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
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
}
