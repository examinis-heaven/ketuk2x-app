package id.shortdroid.dt2w;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;

public class BlackScreenActivity extends Activity {
    private static final long DOUBLE_TAP_MS = 400L;
    private long lastTapTime;
    private float lastX;
    private float lastY;
    private int maxDistSq;

    private final BroadcastReceiver screenOffReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = 0.01f;
        getWindow().setAttributes(lp);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        int slop = ViewConfiguration.get(this).getScaledTouchSlop() * 3;
        maxDistSq = slop * slop;

        View blackView = new View(this);
        blackView.setBackgroundColor(Color.BLACK);
        blackView.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                long now = SystemClock.uptimeMillis();
                float dx = event.getX() - lastX;
                float dy = event.getY() - lastY;
                if (now - lastTapTime <= DOUBLE_TAP_MS && (dx * dx + dy * dy) <= maxDistSq) {
                    lastTapTime = 0L;
                    finish();
                    overridePendingTransition(0, 0);
                    return true;
                }
                lastTapTime = now;
                lastX = event.getX();
                lastY = event.getY();
            }
            return true;
        });

        setContentView(blackView);
        hideSystemUi();
        registerReceiver(screenOffReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUi();
        }
    }

    @Override
    public void onBackPressed() {
        // Ignore back button while in soft-off black screen; wake via double-tap
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemUi() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
    }
}
