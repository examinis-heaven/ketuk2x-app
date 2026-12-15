package id.shortdroid.dt2w;

import android.Manifest;
import android.animation.LayoutTransition;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private boolean updating;
    private PulseView pulseView;
    private ZonePreview zonePreview;
    private TextView tvBadge;
    private LinearLayout permCard;
    private TextView tvOverlayRow;
    private TextView tvAdminRow;
    private TextView btnOverlay;
    private TextView btnAdmin;
    private Switch swSleep;
    private Switch swVol;
    private Switch swWake;
    private Switch swPocket;
    private LinearLayout zoneRow;
    private LinearLayout volRow;
    private LinearLayout modeRow;
    private LinearLayout sensRow;
    private LinearLayout sensBox;
    private TextView tvModeNote;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncService();
        refreshState();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF090E1A);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(28));
        LayoutTransition lt = new LayoutTransition();
        lt.enableTransitionType(LayoutTransition.CHANGING);
        lt.setDuration(240);
        root.setLayoutTransition(lt);
        scroll.addView(root);

        // 1. Animated Hero Card
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable heroBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{0xFF0F2544, 0xFF121A2E});
        heroBg.setCornerRadius(dp(20));
        heroBg.setStroke(dp(1), 0xFF1E3A5F);
        hero.setBackground(heroBg);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.bottomMargin = dp(12);
        hero.setLayoutParams(hlp);
        root.addView(hero);

        pulseView = new PulseView(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(52), dp(52));
        plp.rightMargin = dp(14);
        pulseView.setLayoutParams(plp);
        pulseView.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            pulseView.burst();
        });
        hero.addView(pulseView);

        LinearLayout heroCol = new LinearLayout(this);
        heroCol.setOrientation(LinearLayout.VERTICAL);
        heroCol.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        hero.addView(heroCol);

        TextView title = new TextView(this);
        title.setText("Ketuk2x");
        title.setTextColor(0xFFF8FAFC);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        heroCol.addView(title);

        TextView sub = new TextView(this);
        sub.setText(Prefs.t("Bebas Aksesibilitas • Ramah Bank", "No Accessibility • Bank-App Safe"));
        sub.setTextColor(0xFF7DD3FC);
        sub.setTextSize(12);
        heroCol.addView(sub);

        tvBadge = new TextView(this);
        tvBadge.setTextSize(11);
        tvBadge.setTypeface(Typeface.DEFAULT_BOLD);
        tvBadge.setPadding(dp(10), dp(5), dp(10), dp(5));
        hero.addView(tvBadge);

        // 2. Permissions Card (auto-hides smoothly when all granted)
        permCard = card();
        root.addView(permCard);
        permCard.addView(secTitle(Prefs.t("Aktifkan Izin Cepat", "Quick Permission Setup")));
        tvOverlayRow = statusText();
        permCard.addView(tvOverlayRow);
        tvAdminRow = statusText();
        permCard.addView(tvAdminRow);

        btnOverlay = actionBtn(Prefs.t("Izinkan Tampil di Atas Aplikasi", "Allow Display Over Other Apps"), true, () -> {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            Toast.makeText(this, Prefs.t("Aktifkan izin untuk Ketuk2x", "Enable overlay permission for Ketuk2x"), Toast.LENGTH_SHORT).show();
        });
        permCard.addView(btnOverlay);

        btnAdmin = actionBtn(Prefs.t("Aktifkan Izin Kunci Layar", "Enable Screen Lock (Device Admin)"), false, () -> {
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(this, LockAdminReceiver.class));
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    Prefs.t("Hanya untuk mematikan layar tanpa Aksesibilitas.", "Used only to lock the screen without Accessibility."));
            startActivity(i);
        });
        permCard.addView(btnAdmin);

        // 3. Interactive Zone Preview + Sleep & Volume Controls
        LinearLayout zoneCard = card();
        root.addView(zoneCard);

        LinearLayout prevWrap = new LinearLayout(this);
        prevWrap.setOrientation(LinearLayout.HORIZONTAL);
        prevWrap.setGravity(Gravity.CENTER_VERTICAL);
        prevWrap.setPadding(0, 0, 0, dp(10));
        zoneCard.addView(prevWrap);

        zonePreview = new ZonePreview(this);
        LinearLayout.LayoutParams zlp = new LinearLayout.LayoutParams(dp(56), dp(96));
        zlp.rightMargin = dp(14);
        zonePreview.setLayoutParams(zlp);
        prevWrap.addView(zonePreview);

        LinearLayout legend = new LinearLayout(this);
        legend.setOrientation(LinearLayout.VERTICAL);
        legend.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        prevWrap.addView(legend);

        legend.addView(secTitle(Prefs.t("Peta Area Ketuk 2x", "Double-Tap Zone Map")));
        legend.addView(legendItem(Prefs.t("■ Biru", "■ Blue"), Prefs.t("Area Matikan Layar", "Screen Off Zone"), 0xFF38BDF8));
        legend.addView(legendItem(Prefs.t("■ Hijau", "■ Green"), Prefs.t("Area Sakelar Volume", "Volume Panel Zone"), 0xFF34D399));
        TextView hint = new TextView(this);
        hint.setText(Prefs.t("Ketuk area warna di layar untuk memicu aksi.", "Double-tap the highlighted edges to trigger."));
        hint.setTextColor(0xFF64748B);
        hint.setTextSize(11);
        hint.setPadding(0, dp(4), 0, 0);
        legend.addView(hint);

        zoneCard.addView(divider());

        swSleep = switchRow(zoneCard, Prefs.t("Ketuk 2x Matikan Layar", "Double-Tap Screen Off"), Prefs.t("Kunci layar cepat tanpa tombol power", "Lock screen without power button"));
        swSleep.setOnCheckedChangeListener((b, c) -> {
            if (updating) return;
            Prefs.setSleepEnabled(this, c);
            syncService();
            refreshState();
        });
        zoneRow = pillRow();
        zoneCard.addView(zoneRow);

        zoneCard.addView(divider());

        swVol = switchRow(zoneCard, Prefs.t("Ketuk 2x Sakelar Volume", "Double-Tap Volume Panel"), Prefs.t("Munculkan panel volume di tepi layar", "Show volume slider from screen edge"));
        swVol.setOnCheckedChangeListener((b, c) -> {
            if (updating) return;
            Prefs.setVolumeEnabled(this, c);
            syncService();
            refreshState();
        });
        volRow = pillRow();
        zoneCard.addView(volRow);

        // 4. Wake Card
        LinearLayout wakeCard = card();
        root.addView(wakeCard);

        swWake = switchRow(wakeCard, Prefs.t("Ketuk 2x Nyalakan Layar", "Double-Tap Wake Screen"), Prefs.t("Bangunkan HP saat layar mati", "Wake screen without power button"));
        swWake.setOnCheckedChangeListener((b, c) -> {
            if (updating) return;
            Prefs.setWakeEnabled(this, c);
            if (c && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 201);
            }
            syncService();
            refreshState();
        });

        modeRow = pillRow();
        wakeCard.addView(modeRow);

        tvModeNote = new TextView(this);
        tvModeNote.setTextColor(0xFF94A3B8);
        tvModeNote.setTextSize(12);
        tvModeNote.setPadding(0, dp(8), 0, dp(2));
        wakeCard.addView(tvModeNote);

        sensBox = new LinearLayout(this);
        sensBox.setOrientation(LinearLayout.VERTICAL);
        wakeCard.addView(sensBox);

        TextView sl = new TextView(this);
        sl.setText(Prefs.t("Sensitivitas sensor ketuk", "Tap sensor sensitivity"));
        sl.setTextColor(0xFFCBD5E1);
        sl.setTextSize(12);
        sl.setPadding(0, dp(10), 0, dp(6));
        sensBox.addView(sl);

        sensRow = pillRow();
        sensBox.addView(sensRow);

        swPocket = switchRow(sensBox, Prefs.t("Proteksi Saku", "Pocket Guard"), Prefs.t("Cegah layar menyala di dalam saku/tas", "Prevent accidental wakes in pocket/bag"));
        swPocket.setOnCheckedChangeListener((b, c) -> {
            if (updating) return;
            Prefs.setPocketGuard(this, c);
        });

        // Footer
        TextView foot = new TextView(this);
        foot.setText(Prefs.t("Ketuk2x v0.0.2 • Untuk uninstall, nonaktifkan Admin Perangkat terlebih dahulu.", "Ketuk2x v0.0.2 • To uninstall, disable Device Admin first in Settings."));
        foot.setTextColor(0xFF475569);
        foot.setTextSize(11);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(6), 0, 0);
        root.addView(foot);

        setContentView(scroll);

        // Staggered entrance animation
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(18));
            child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(320)
                    .setStartDelay(i * 55L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void syncService() {
        boolean need = Prefs.isSleepEnabled(this) || Prefs.isVolumeEnabled(this) || Prefs.isWakeEnabled(this);
        if (need) {
            if (!WakeSensorService.isRunning()) {
                Intent svc = new Intent(this, WakeSensorService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc);
                else startService(svc);
            } else {
                notifyRefresh();
            }
        } else {
            stopService(new Intent(this, WakeSensorService.class));
        }
    }

    private void refreshState() {
        boolean overlayOk = Settings.canDrawOverlays(this);
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        boolean adminOk = dpm != null && dpm.isAdminActive(new ComponentName(this, LockAdminReceiver.class));
        boolean softOff = Prefs.isSoftOffMode(this);
        boolean ready = overlayOk && (adminOk || softOff);

        pulseView.setActive(ready && WakeSensorService.isRunning());
        tvBadge.setText(ready ? Prefs.t("● AKTIF", "● ACTIVE") : "● SETUP");
        tvBadge.setTextColor(ready ? 0xFF34D399 : 0xFFFBBF24);
        GradientDrawable bdg = new GradientDrawable();
        bdg.setCornerRadius(dp(20));
        bdg.setColor(ready ? 0x2234D399 : 0x22FBBF24);
        tvBadge.setBackground(bdg);

        permCard.setVisibility(ready ? View.GONE : View.VISIBLE);
        tvOverlayRow.setText(overlayOk
                ? Prefs.t("✓ Tampil di Atas Aplikasi aktif", "✓ Display over apps enabled")
                : Prefs.t("• Tampil di Atas Aplikasi belum diizinkan", "• Display over apps not allowed"));
        tvOverlayRow.setTextColor(overlayOk ? 0xFF34D399 : 0xFFFBBF24);
        tvAdminRow.setText(adminOk
                ? Prefs.t("✓ Kunci Layar (Admin) aktif", "✓ Screen Lock (Admin) enabled")
                : Prefs.t("• Kunci Layar (Admin) belum aktif", "• Screen Lock (Admin) not enabled"));
        tvAdminRow.setTextColor(adminOk ? 0xFF34D399 : 0xFFFBBF24);
        btnOverlay.setVisibility(overlayOk ? View.GONE : View.VISIBLE);
        btnAdmin.setVisibility((adminOk || softOff) ? View.GONE : View.VISIBLE);

        updating = true;
        swSleep.setChecked(Prefs.isSleepEnabled(this));
        swVol.setChecked(Prefs.isVolumeEnabled(this));
        swWake.setChecked(Prefs.isWakeEnabled(this));
        swPocket.setChecked(Prefs.isPocketGuard(this));
        updating = false;

        rebuildZones();
        rebuildModes();
        rebuildSens();

        sensBox.setVisibility((!softOff && Prefs.isWakeEnabled(this)) ? View.VISIBLE : View.GONE);
        tvModeNote.setText(softOff
                ? Prefs.t("Layar hitam pekat (#000000) dengan kecerahan minimum. Sentuhan asli 2x langsung menyala.",
                        "Pure black screen (#000000) at min brightness. Native double-tap wakes instantly.")
                : Prefs.t("Layar mati penuh. Sensor 200Hz mendeteksi ketukan cepat 2x pada kaca HP untuk menyalakan.",
                        "Full screen off. 200Hz sensor detects quick double-taps on glass to wake."));

        zonePreview.update(
                Prefs.isSleepEnabled(this), Prefs.getTapZone(this),
                Prefs.isVolumeEnabled(this), Prefs.getVolumeZone(this)
        );
    }

    private void rebuildZones() {
        String[] labels = Prefs.isId()
                ? new String[]{"Tengah Atas", "Tepi Kanan", "Tepi Kiri"}
                : new String[]{"Top Center", "Right Edge", "Left Edge"};
        int sz = Prefs.getTapZone(this);
        int vz = Prefs.getVolumeZone(this);

        zoneRow.removeAllViews();
        for (int i = 0; i < 3; i++) {
            final int val = i;
            zoneRow.addView(pill(labels[i], sz == val, 0xFF38BDF8, () -> {
                if (Prefs.getVolumeZone(this) == val) Prefs.setVolumeZone(this, sz);
                Prefs.setTapZone(this, val);
                notifyRefresh();
                refreshState();
            }));
        }

        volRow.removeAllViews();
        for (int i = 0; i < 3; i++) {
            final int val = i;
            volRow.addView(pill(labels[i], vz == val, 0xFF34D399, () -> {
                if (Prefs.getTapZone(this) == val) Prefs.setTapZone(this, vz);
                Prefs.setVolumeZone(this, val);
                notifyRefresh();
                refreshState();
            }));
        }
    }

    private void rebuildModes() {
        modeRow.removeAllViews();
        boolean soft = Prefs.isSoftOffMode(this);
        modeRow.addView(pill(Prefs.t("Sensor Ketuk", "Tap Sensor"), !soft, 0xFF38BDF8, () -> {
            Prefs.setSoftOffMode(this, false);
            syncService();
            refreshState();
        }));
        modeRow.addView(pill(Prefs.t("Layar Hitam", "Black Screen"), soft, 0xFF38BDF8, () -> {
            Prefs.setSoftOffMode(this, true);
            syncService();
            refreshState();
        }));
    }

    private void rebuildSens() {
        sensRow.removeAllViews();
        int cur = Prefs.getSensitivity(this);
        String[] labels = Prefs.isId()
                ? new String[]{"Rendah", "Sedang", "Tinggi"}
                : new String[]{"Low", "Medium", "High"};
        for (int i = 0; i < 3; i++) {
            final int val = i;
            sensRow.addView(pill(labels[i], cur == val, 0xFF38BDF8, () -> {
                Prefs.setSensitivity(this, val);
                rebuildSens();
            }));
        }
    }

    private void notifyRefresh() {
        Intent i = new Intent(Prefs.ACTION_REFRESH_OVERLAY);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }

    private LinearLayout card() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF121A2E);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0xFF1E2B45);
        ll.setBackground(bg);
        LayoutTransition lt = new LayoutTransition();
        lt.enableTransitionType(LayoutTransition.CHANGING);
        lt.setDuration(200);
        ll.setLayoutTransition(lt);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        ll.setLayoutParams(lp);
        return ll;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(0xFF1E2B45);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(1));
        lp.topMargin = dp(10);
        lp.bottomMargin = dp(10);
        v.setLayoutParams(lp);
        return v;
    }

    private TextView secTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFF1F5F9);
        tv.setTextSize(14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, dp(6));
        return tv;
    }

    private TextView statusText() {
        TextView tv = new TextView(this);
        tv.setTextSize(13);
        tv.setPadding(0, dp(2), 0, dp(3));
        return tv;
    }

    private LinearLayout legendItem(String dot, String label, int color) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(2), 0, dp(2));
        TextView a = new TextView(this);
        a.setText(dot + "  ");
        a.setTextColor(color);
        a.setTextSize(12);
        a.setTypeface(Typeface.DEFAULT_BOLD);
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextColor(0xFFCBD5E1);
        b.setTextSize(12);
        row.addView(a);
        row.addView(b);
        return row;
    }

    private Switch switchRow(LinearLayout parent, String title, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(2), 0, dp(8));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(0xFFF8FAFC);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(0xFF94A3B8);
        d.setTextSize(12);
        col.addView(d);

        Switch sw = new Switch(this);
        row.addView(col);
        row.addView(sw);
        parent.addView(row);
        return sw;
    }

    private LinearLayout pillRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(3), dp(3), dp(3), dp(3));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0B1120);
        bg.setCornerRadius(dp(12));
        row.setBackground(bg);
        return row;
    }

    private TextView pill(String label, boolean selected, int accent, Runnable action) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(6), dp(9), dp(6), dp(9));
        tv.setTextColor(selected ? 0xFF090E1A : 0xFF94A3B8);
        if (selected) tv.setTypeface(Typeface.DEFAULT_BOLD);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(9));
        bg.setColor(selected ? accent : 0x00000000);
        tv.setBackground(bg);

        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        attachBounce(tv, action);
        return tv;
    }

    private TextView actionBtn(String text, boolean primary, Runnable action) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(primary ? 0xFF090E1A : 0xFFE2E8F0);
        tv.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(primary ? 0xFF38BDF8 : 0xFF1E293B);
        if (!primary) bg.setStroke(dp(1), 0xFF334155);
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        tv.setLayoutParams(lp);
        attachBounce(tv, action);
        return tv;
    }

    private void attachBounce(View v, Runnable action) {
        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(180)
                        .setInterpolator(new OvershootInterpolator(2f)).start();
            }
            return false;
        });
        v.setOnClickListener(view -> {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            action.run();
        });
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // Compact animated pulse icon for Hero Card
    private static final class PulseView extends View {
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ValueAnimator anim;
        private float phase;
        private int accent = 0xFF38BDF8;

        PulseView(Context c) {
            super(c);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(c.getResources().getDisplayMetrics().density * 2.2f);
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(1800);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        void setActive(boolean active) {
            accent = active ? 0xFF38BDF8 : 0xFFFBBF24;
            invalidate();
        }

        void burst() {
            animate().scaleX(1.14f).scaleY(1.14f).setDuration(110).withEndAction(() ->
                    animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(new OvershootInterpolator(2f)).start()
            ).start();
        }

        @Override
        protected void onDetachedFromWindow() {
            anim.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float maxR = Math.min(cx, cy) * 0.92f;
            float baseR = maxR * 0.34f;

            for (int i = 0; i < 2; i++) {
                float p = (phase + i * 0.5f) % 1f;
                int alpha = (int) ((1f - p) * 180);
                ring.setColor((accent & 0x00FFFFFF) | (alpha << 24));
                canvas.drawCircle(cx, cy, baseR + p * (maxR - baseR), ring);
            }
            core.setColor(accent);
            canvas.drawCircle(cx, cy, baseR, core);
            core.setColor(0xFFFFFFFF);
            canvas.drawCircle(cx, cy, baseR * 0.42f, core);
        }
    }

    // Live mini phone silhouette highlighting active Sleep & Volume tap zones
    private static final class ZonePreview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private boolean sleepOn;
        private int sleepZone;
        private boolean volOn;
        private int volZone;
        private float glow = 1f;

        ZonePreview(Context c) {
            super(c);
        }

        void update(boolean sOn, int sZone, boolean vOn, int vZone) {
            sleepOn = sOn;
            sleepZone = sZone;
            volOn = vOn;
            volZone = vZone;
            ValueAnimator a = ValueAnimator.ofFloat(0.35f, 1f);
            a.setDuration(260);
            a.addUpdateListener(v -> {
                glow = (float) v.getAnimatedValue();
                invalidate();
            });
            a.start();
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float w = getWidth();
            float h = getHeight();
            float pad = 2f * d;

            // Phone body
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF0B1120);
            rect.set(pad, pad, w - pad, h - pad);
            c.drawRoundRect(rect, 10f * d, 10f * d, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * d);
            paint.setColor(0xFF334155);
            c.drawRoundRect(rect, 10f * d, 10f * d, paint);

            paint.setStyle(Paint.Style.FILL);
            if (sleepOn) drawZone(c, w, h, d, sleepZone, 0xFF38BDF8);
            if (volOn) drawZone(c, w, h, d, volZone, 0xFF34D399);
        }

        private void drawZone(Canvas c, float w, float h, float d, int zone, int color) {
            int alpha = (int) (glow * 235);
            paint.setColor((color & 0x00FFFFFF) | (alpha << 24));
            if (zone == Prefs.ZONE_TOP) {
                rect.set(w * 0.26f, 4f * d, w * 0.74f, 10f * d);
            } else if (zone == Prefs.ZONE_RIGHT) {
                rect.set(w - 9f * d, h * 0.30f, w - 4f * d, h * 0.70f);
            } else {
                rect.set(4f * d, h * 0.30f, 9f * d, h * 0.70f);
            }
            c.drawRoundRect(rect, 3f * d, 3f * d, paint);
        }
    }
}
