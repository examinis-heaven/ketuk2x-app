package id.shortdroid.dt2w;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.os.Build;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;

public final class OverlayController {
    private static final long DOUBLE_TAP_MS = 380L;

    private final Context ctx;
    private final WindowManager wm;
    private final int overlayType;
    private final int touchSlop;
    private final int maxDistSq;

    private static final int BTN_SLEEP = 0;
    private static final int BTN_VOL = 1;
    private static final int BTN_SHUTDOWN = 2;
    private static final int BTN_RESTART = 3;

    private View sleepView;
    private View volView;
    private View shutdownView;
    private View restartView;

    public OverlayController(Context context, int type) {
        ctx = context;
        wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        overlayType = type;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        int maxDist = touchSlop * 3;
        maxDistSq = maxDist * maxDist;
    }

    public void refresh(boolean enabled, Runnable onSleep, Runnable onVolume, Runnable onShutdown, Runnable onRestart) {
        removeAll();
        if (!enabled || wm == null) return;

        boolean sleepOn = Prefs.isSleepEnabled(ctx);
        boolean volOn = Prefs.isVolumeEnabled(ctx);
        boolean shutdownOn = Prefs.isShutdownEnabled(ctx);
        boolean restartOn = Prefs.isRestartEnabled(ctx);
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int size = dp(44);

        if (Prefs.isButtonMode(ctx)) {
            if (sleepOn) {
                int defX = dp(10);
                int defY = (int) (dm.heightPixels * 0.40f);
                sleepView = addFloatingButton(BTN_SLEEP, "sx", "sy", defX, defY, size, onSleep);
            }
            if (volOn) {
                int defX = dm.widthPixels - size - dp(10);
                int defY = (int) (dm.heightPixels * 0.40f);
                volView = addFloatingButton(BTN_VOL, "vx", "vy", defX, defY, size, onVolume);
            }
        } else {
            int sleepZone = Prefs.getTapZone(ctx);
            int volZone = Prefs.getVolumeZone(ctx);
            if (sleepOn) {
                sleepView = addEdgeStrip(sleepZone, onSleep);
            }
            if (volOn && (!sleepOn || volZone != sleepZone)) {
                volView = addEdgeStrip(volZone, onVolume);
            }
        }

        if (shutdownOn && onShutdown != null) {
            int defX = dp(10);
            int defY = (int) (dm.heightPixels * 0.54f);
            shutdownView = addFloatingButton(BTN_SHUTDOWN, "dx", "dy", defX, defY, size, onShutdown);
        }
        if (restartOn && onRestart != null) {
            int defX = dm.widthPixels - size - dp(10);
            int defY = (int) (dm.heightPixels * 0.54f);
            restartView = addFloatingButton(BTN_RESTART, "rx", "ry", defX, defY, size, onRestart);
        }
    }

    public void removeAll() {
        sleepView = removeOne(sleepView);
        volView = removeOne(volView);
        shutdownView = removeOne(shutdownView);
        restartView = removeOne(restartView);
    }

    private View addEdgeStrip(int zone, Runnable onDoubleTap) {
        View v = new View(ctx);
        v.setBackgroundColor(0x00000000);

        final long[] lastTapTime = {0L};
        final float[] down = new float[2];
        final float[] lastTap = new float[2];

        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                down[0] = ev.getRawX();
                down[1] = ev.getRawY();
                return true;
            } else if (a == MotionEvent.ACTION_UP) {
                float dxd = ev.getRawX() - down[0];
                float dyd = ev.getRawY() - down[1];
                if (dxd * dxd + dyd * dyd > maxDistSq) return true;
                long now = SystemClock.uptimeMillis();
                float dx = ev.getRawX() - lastTap[0];
                float dy = ev.getRawY() - lastTap[1];
                if (now - lastTapTime[0] <= DOUBLE_TAP_MS && (dx * dx + dy * dy) <= maxDistSq) {
                    lastTapTime[0] = 0L;
                    onDoubleTap.run();
                } else {
                    lastTapTime[0] = now;
                    lastTap[0] = ev.getRawX();
                    lastTap[1] = ev.getRawY();
                }
                return true;
            }
            return false;
        });

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        WindowManager.LayoutParams lp = baseParams(dp(26), (int) (dm.heightPixels * 0.38f));
        lp.gravity = (zone == Prefs.ZONE_RIGHT ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL;

        try {
            wm.addView(v, lp);
            return v;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private View addFloatingButton(int btnType, String keyX, String keyY, int defX, int defY, int size, Runnable onTap) {
        BubbleView v = new BubbleView(ctx, btnType);
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        WindowManager.LayoutParams lp = baseParams(size, size);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = clamp(Prefs.getBtnPos(ctx, keyX, defX), 0, Math.max(0, dm.widthPixels - size));
        lp.y = clamp(Prefs.getBtnPos(ctx, keyY, defY), dp(24), Math.max(dp(24), dm.heightPixels - size - dp(24)));

        final int[] startPos = new int[2];
        final float[] downRaw = new float[2];
        final boolean[] dragging = {false};

        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                startPos[0] = lp.x;
                startPos[1] = lp.y;
                downRaw[0] = ev.getRawX();
                downRaw[1] = ev.getRawY();
                dragging[0] = false;
                view.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80).start();
                return true;
            } else if (a == MotionEvent.ACTION_MOVE) {
                float dx = ev.getRawX() - downRaw[0];
                float dy = ev.getRawY() - downRaw[1];
                if (!dragging[0] && (dx * dx + dy * dy) > touchSlop * touchSlop) {
                    dragging[0] = true;
                }
                if (dragging[0]) {
                    lp.x = clamp(startPos[0] + Math.round(dx), 0, Math.max(0, dm.widthPixels - size));
                    lp.y = clamp(startPos[1] + Math.round(dy), dp(16), Math.max(dp(16), dm.heightPixels - size - dp(16)));
                    try {
                        wm.updateViewLayout(view, lp);
                    } catch (RuntimeException ignored) {
                    }
                }
                return true;
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(180)
                        .setInterpolator(new OvershootInterpolator(2f)).start();
                if (dragging[0]) {
                    Prefs.saveBtnPos(ctx, keyX, lp.x, keyY, lp.y);
                } else if (a == MotionEvent.ACTION_UP) {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    onTap.run();
                }
                return true;
            }
            return false;
        });

        try {
            wm.addView(v, lp);
            return v;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private WindowManager.LayoutParams baseParams(int w, int h) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                w, h, overlayType, flags, PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.setFitInsetsTypes(0);
        }
        return lp;
    }

    private View removeOne(View v) {
        if (v != null && wm != null) {
            try {
                wm.removeView(v);
            } catch (RuntimeException ignored) {
            }
        }
        return null;
    }

    private int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private int dp(int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    // Crisp vector-drawn glass floating button (zero PNG/XML resource overhead)
    private static final class BubbleView extends View {
        private final int btnType;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        private final Path speaker = new Path();

        BubbleView(Context c, int type) {
            super(c);
            btnType = type;
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float r = Math.min(cx, cy) - 2f * d;
            int accent = btnType == BTN_SLEEP ? 0xFF38BDF8
                    : (btnType == BTN_VOL ? 0xFF34D399
                    : (btnType == BTN_SHUTDOWN ? 0xFFEF4444 : 0xFFF59E0B));

            // Glass circle background
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xCC0F172A);
            c.drawCircle(cx, cy, r, p);

            // Colored glowing border
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f * d);
            p.setColor(accent);
            c.drawCircle(cx, cy, r, p);

            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(2.2f * d);
            p.setColor(0xFFF8FAFC);

            if (btnType == BTN_SLEEP || btnType == BTN_SHUTDOWN) {
                float ir = r * 0.38f;
                arc.set(cx - ir, cy - ir, cx + ir, cy + ir);
                c.drawArc(arc, -55f, 290f, false, p);
                if (btnType == BTN_SHUTDOWN) {
                    p.setColor(accent);
                }
                c.drawLine(cx, cy - ir * 1.15f, cx, cy - ir * 0.1f, p);
            } else if (btnType == BTN_RESTART) {
                // Restart circular arrow + center dot
                float ir = r * 0.39f;
                arc.set(cx - ir, cy - ir, cx + ir, cy + ir);
                c.drawArc(arc, -40f, 275f, false, p);
                float ax = cx + (float) (ir * Math.cos(Math.toRadians(-40.0)));
                float ay = cy + (float) (ir * Math.sin(Math.toRadians(-40.0)));
                c.drawLine(ax, ay, ax - 3.6f * d, ay - 1.0f * d, p);
                c.drawLine(ax, ay, ax - 0.5f * d, ay - 4.0f * d, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(accent);
                c.drawCircle(cx, cy, 2.5f * d, p);
            } else {
                // Speaker icon + sound wave
                float s = r * 0.36f;
                p.setStyle(Paint.Style.FILL);
                speaker.reset();
                speaker.moveTo(cx - s * 1.05f, cy - s * 0.45f);
                speaker.lineTo(cx - s * 0.45f, cy - s * 0.45f);
                speaker.lineTo(cx + s * 0.15f, cy - s * 1.0f);
                speaker.lineTo(cx + s * 0.15f, cy + s * 1.0f);
                speaker.lineTo(cx - s * 0.45f, cy + s * 0.45f);
                speaker.lineTo(cx - s * 1.05f, cy + s * 0.45f);
                speaker.close();
                c.drawPath(speaker, p);

                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.8f * d);
                p.setColor(accent);
                arc.set(cx + s * 0.1f, cy - s * 0.55f, cx + s * 0.85f, cy + s * 0.55f);
                c.drawArc(arc, -50f, 100f, false, p);
            }
        }
    }
}
