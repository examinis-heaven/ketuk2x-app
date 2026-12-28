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
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private boolean updating;
    private boolean downloadingUpdate;
    private Updater.ReleaseInfo latestRelease;
    private PulseView pulseView;
    private ZonePreview zonePreview;
    private TextView tvSub;
    private TextView tvBadge;

    private LinearLayout updateCard;
    private TextView tvUpdateTitle;
    private TextView tvUpdateNotes;
    private TextView btnUpdateNow;
    private TextView btnCheckUpdate;

    private LinearLayout permModeRow;
    private TextView tvPermDesc;
    private TextView tvPermStatus;
    private TextView btnOverlay;
    private TextView btnAdmin;
    private TextView btnAcc;

    private LinearLayout triggerModeRow;
    private LinearLayout prevWrap;
    private TextView tvBtnHint;
    private Switch swSleep;
    private Switch swVol;
    private Switch swShutdown;
    private Switch swRestart;
    private Switch swWake;
    private Switch swPocket;
    private LinearLayout powerQuickRow;
    private TextView btnShutdownNow;
    private TextView btnRestartNow;
    private LinearLayout zoneRow;
    private LinearLayout volRow;
    private LinearLayout modeRow;
    private LinearLayout sensRow;
    private LinearLayout sensBox;
    private TextView tvModeNote;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        buildUi();
        applyFullscreen();
        syncService();
        checkUpdates(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyFullscreen();
        syncService();
        refreshState();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyFullscreen();
        }
    }

    @SuppressWarnings("deprecation")
    private void applyFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController ctrl = getWindow().getInsetsController();
            if (ctrl != null) {
                ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ctrl.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            );
        }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF090E1A);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(28), dp(16), dp(32));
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

        tvSub = new TextView(this);
        tvSub.setTextColor(0xFF7DD3FC);
        tvSub.setTextSize(12);
        heroCol.addView(tvSub);

        tvBadge = new TextView(this);
        tvBadge.setTextSize(11);
        tvBadge.setTypeface(Typeface.DEFAULT_BOLD);
        tvBadge.setPadding(dp(10), dp(5), dp(10), dp(5));
        hero.addView(tvBadge);

        // 1b. Auto-Update Banner (hidden until a newer GitHub Release is detected)
        updateCard = new LinearLayout(this);
        updateCard.setOrientation(LinearLayout.VERTICAL);
        updateCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable ubg = new GradientDrawable();
        ubg.setColor(0xFF0C2A24);
        ubg.setCornerRadius(dp(18));
        ubg.setStroke(dp(1), 0xFF34D399);
        updateCard.setBackground(ubg);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-1, -2);
        ulp.bottomMargin = dp(12);
        updateCard.setLayoutParams(ulp);
        updateCard.setVisibility(View.GONE);
        root.addView(updateCard);

        tvUpdateTitle = secTitle("");
        tvUpdateTitle.setTextColor(0xFF34D399);
        updateCard.addView(tvUpdateTitle);

        tvUpdateNotes = new TextView(this);
        tvUpdateNotes.setTextColor(0xFFCBD5E1);
        tvUpdateNotes.setTextSize(12);
        tvUpdateNotes.setMaxLines(4);
        updateCard.addView(tvUpdateNotes);

        btnUpdateNow = actionBtn(Prefs.t("Unduh & Pasang Pembaruan", "Download & Install Update"), true, this::startUpdateDownload);
        updateCard.addView(btnUpdateNow);

        // 2. Permission Mode Selector + Detailed Explanation
        LinearLayout permCard = card();
        root.addView(permCard);
        permCard.addView(secTitle(Prefs.t("Mode Izin", "Permission Mode")));

        permModeRow = pillRow();
        permCard.addView(permModeRow);

        tvPermDesc = new TextView(this);
        tvPermDesc.setTextColor(0xFFCBD5E1);
        tvPermDesc.setTextSize(12);
        tvPermDesc.setLineSpacing(dp(3), 1f);
        tvPermDesc.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable descBg = new GradientDrawable();
        descBg.setColor(0xFF0B1120);
        descBg.setCornerRadius(dp(12));
        tvPermDesc.setBackground(descBg);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = dp(8);
        tvPermDesc.setLayoutParams(dlp);
        permCard.addView(tvPermDesc);

        tvPermStatus = statusText();
        tvPermStatus.setPadding(0, dp(8), 0, dp(2));
        permCard.addView(tvPermStatus);

        btnOverlay = actionBtn(Prefs.t("Izinkan Tampil di Atas Aplikasi", "Allow Display Over Other Apps"), true, () -> {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            Toast.makeText(this, Prefs.t("Aktifkan izin untuk Ketuk2x", "Enable overlay permission for Ketuk2x"), Toast.LENGTH_SHORT).show();
        });
        permCard.addView(btnOverlay);

        btnAdmin = actionBtn(Prefs.t("Aktifkan Izin Kunci Layar (Admin)", "Enable Screen Lock (Device Admin)"), false, () -> {
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(this, LockAdminReceiver.class));
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    Prefs.t("Hanya untuk mematikan layar tanpa Aksesibilitas.", "Used only to lock the screen without Accessibility."));
            startActivity(i);
        });
        permCard.addView(btnAdmin);

        btnAcc = actionBtn(Prefs.t("Aktifkan Layanan Aksesibilitas", "Enable Accessibility Service"), true, () -> {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Toast.makeText(this, Prefs.t("Pilih Ketuk2x lalu aktifkan", "Select Ketuk2x and enable"), Toast.LENGTH_LONG).show();
        });
        permCard.addView(btnAcc);

        // 3. Sleep & Volume Controls (2 Trigger Modes: Edge Area vs Floating Button)
        LinearLayout zoneCard = card();
        root.addView(zoneCard);

        zoneCard.addView(secTitle(Prefs.t("Gaya Tombol (Layar & Volume)", "Trigger Style (Screen & Volume)")));
        triggerModeRow = pillRow();
        zoneCard.addView(triggerModeRow);

        prevWrap = new LinearLayout(this);
        prevWrap.setOrientation(LinearLayout.HORIZONTAL);
        prevWrap.setGravity(Gravity.CENTER_VERTICAL);
        prevWrap.setPadding(0, dp(12), 0, dp(4));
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
        hint.setText(Prefs.t("Ketuk cepat 2x di tepi layar berwarna.", "Double-tap the highlighted edges."));
        hint.setTextColor(0xFF64748B);
        hint.setTextSize(11);
        hint.setPadding(0, dp(4), 0, 0);
        legend.addView(hint);

        tvBtnHint = new TextView(this);
        tvBtnHint.setText(Prefs.t(
                "Tombol khusus muncul melayang di layar (Biru = Matikan Layar, Hijau = Volume, Merah = Shutdown, Oranye = Restart). Ketuk 1x untuk memicu, atau tahan & geser untuk memindahkan posisi.",
                "Floating buttons appear on screen (Blue = Screen Off, Green = Volume, Red = Shutdown, Amber = Restart). Tap once to trigger, or drag anywhere to reposition."
        ));
        tvBtnHint.setTextColor(0xFF94A3B8);
        tvBtnHint.setTextSize(12);
        tvBtnHint.setLineSpacing(dp(2), 1f);
        tvBtnHint.setPadding(0, dp(10), 0, dp(4));
        zoneCard.addView(tvBtnHint);

        zoneCard.addView(divider());

        swSleep = switchRow(zoneCard, Prefs.t("Matikan Layar", "Screen Off"), Prefs.t("Kunci layar cepat tanpa tombol power", "Lock screen without power button"));
        swSleep.setOnCheckedChangeListener((b, c) -> {
            if (updating) return;
            Prefs.setSleepEnabled(this, c);
            syncService();
            refreshState();
        });
        zoneRow = pillRow();
        zoneCard.addView(zoneRow);

        zoneCard.addView(divider());

        swVol = switchRow(zoneCard, Prefs.t("Sakelar Volume", "Volume Panel"), Prefs.t("Munculkan panel volume tanpa tombol fisik", "Show volume slider without physical keys"));
        swVol.setOnCheckedChangeListener((b, c) -> {
            if (updating) return;
            Prefs.setVolumeEnabled(this, c);
            syncService();
            refreshState();
        });
        volRow = pillRow();
        zoneCard.addView(volRow);

        zoneCard.addView(divider());

        swShutdown = switchRow(zoneCard,
                Prefs.t("Tombol Shutdown (Opsional)", "Shutdown Button (Optional)"),
                Prefs.t("Tampilkan tombol Merah melayang & pintasan Matikan Daya", "Show floating Red button & Power Off shortcut"));
        swShutdown.setOnCheckedChangeListener((b, c) -> {
            if (updating) return;
            Prefs.setShutdownEnabled(this, c);
            if (c && !TapAccessibilityService.isRunning()) {
                Toast.makeText(this, Prefs.t(
                        "Aktifkan Aksesibilitas agar tombol Shutdown bisa membuka menu daya",
                        "Enable Accessibility so Shutdown can open the power menu"
                ), Toast.LENGTH_LONG).show();
            }
            syncService();
            refreshState();
        });

        swRestart = switchRow(zoneCard,
                Prefs.t("Tombol Restart (Opsional)", "Restart Button (Optional)"),
                Prefs.t("Tampilkan tombol Oranye melayang & pintasan Mulai Ulang", "Show floating Amber button & Restart shortcut"));
        swRestart.setOnCheckedChangeListener((b, c) -> {
            if (updating) return;
            Prefs.setRestartEnabled(this, c);
            if (c && !TapAccessibilityService.isRunning()) {
                Toast.makeText(this, Prefs.t(
                        "Aktifkan Aksesibilitas agar tombol Restart bisa membuka menu daya",
                        "Enable Accessibility so Restart can open the power menu"
                ), Toast.LENGTH_LONG).show();
            }
            syncService();
            refreshState();
        });

        powerQuickRow = new LinearLayout(this);
        powerQuickRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qrlp = new LinearLayout.LayoutParams(-1, -2);
        qrlp.topMargin = dp(4);
        powerQuickRow.setLayoutParams(qrlp);
        zoneCard.addView(powerQuickRow);

        btnShutdownNow = tintedBtn(Prefs.t("⏻ Shutdown", "⏻ Shutdown"), 0xFFEF4444, () -> triggerPowerAction(false));
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(0, -2, 1f);
        sblp.rightMargin = dp(6);
        btnShutdownNow.setLayoutParams(sblp);
        powerQuickRow.addView(btnShutdownNow);

        btnRestartNow = tintedBtn(Prefs.t("↻ Restart", "↻ Restart"), 0xFFF59E0B, () -> triggerPowerAction(true));
        LinearLayout.LayoutParams rblp = new LinearLayout.LayoutParams(0, -2, 1f);
        btnRestartNow.setLayoutParams(rblp);
        powerQuickRow.addView(btnRestartNow);

        // 4. Wake Card (Sensor / Black Screen only)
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

        // Footer + Manual Update Check
        btnCheckUpdate = actionBtn(
                Prefs.t("Cek Pembaruan (v" + Updater.currentVersion(this) + ")", "Check for Updates (v" + Updater.currentVersion(this) + ")"),
                false,
                () -> checkUpdates(false)
        );
        root.addView(btnCheckUpdate);

        TextView foot = new TextView(this);
        foot.setText(Prefs.t(
                "Pembaruan otomatis via GitHub Releases • Jika memakai Admin Perangkat, nonaktifkan dulu sebelum uninstall.",
                "Auto-updates via GitHub Releases • If Device Admin is enabled, disable it first before uninstalling."
        ));
        foot.setTextColor(0xFF475569);
        foot.setTextSize(11);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(10), 0, 0);
        root.addView(foot);

        setContentView(scroll);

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

    private void triggerPowerAction(boolean isRestart) {
        if (TapAccessibilityService.openPowerMenu()) {
            Toast.makeText(this, isRestart
                    ? Prefs.t("Pilih 'Mulai Ulang' / 'Restart' pada menu", "Tap 'Restart' in the system menu")
                    : Prefs.t("Pilih 'Matikan Daya' / 'Power Off' pada menu", "Tap 'Power Off' in the system menu"),
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, Prefs.t(
                    "Aktifkan Aksesibilitas Ketuk2x terlebih dahulu",
                    "Enable Ketuk2x Accessibility first"
            ), Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }

    private void syncService() {
        boolean needFloating = !Prefs.isAccMode(this)
                && (Prefs.isSleepEnabled(this) || Prefs.isVolumeEnabled(this)
                || Prefs.isShutdownEnabled(this) || Prefs.isRestartEnabled(this));
        boolean needWake = Prefs.isWakeEnabled(this) && !Prefs.isSoftOffMode(this);
        if (needFloating || needWake) {
            if (!WakeSensorService.isRunning()) {
                Intent svc = new Intent(this, WakeSensorService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc);
                else startService(svc);
            }
        } else {
            stopService(new Intent(this, WakeSensorService.class));
        }
        notifyRefresh();
    }

    private void refreshState() {
        boolean accMode = Prefs.isAccMode(this);
        boolean btnMode = Prefs.isButtonMode(this);
        boolean softOff = Prefs.isSoftOffMode(this);
        boolean overlayOk = Settings.canDrawOverlays(this);
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        boolean adminOk = dpm != null && dpm.isAdminActive(new ComponentName(this, LockAdminReceiver.class));
        boolean accOk = TapAccessibilityService.isRunning();

        boolean ready = accMode
                ? (accOk && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P || adminOk || softOff))
                : (overlayOk && (adminOk || softOff));

        tvSub.setText(accMode
                ? Prefs.t("Mode Aksesibilitas • Sidik Jari & Layar Kunci", "Accessibility Mode • Biometrics & Lock Screen")
                : Prefs.t("Mode Mengambang • Ramah Aplikasi Bank", "Floating Mode • Bank-App Safe"));

        pulseView.setActive(ready);
        tvBadge.setText(ready ? Prefs.t("● AKTIF", "● ACTIVE") : "● SETUP");
        tvBadge.setTextColor(ready ? 0xFF34D399 : 0xFFFBBF24);
        GradientDrawable bdg = new GradientDrawable();
        bdg.setCornerRadius(dp(20));
        bdg.setColor(ready ? 0x2234D399 : 0x22FBBF24);
        tvBadge.setBackground(bdg);

        // Permission mode explanation & buttons
        if (accMode) {
            tvPermDesc.setText(Prefs.t(
                    "✓ Kelebihan: Sidik jari/wajah tetap langsung bisa dipakai setelah layar dimatikan, area/tombol tetap tampil di Layar Kunci, tidak perlu Device Admin.\n"
                            + "! Catatan: Sebagian aplikasi bank (BCA, Livin', BRImo) dapat meminta Aksesibilitas dimatikan sementara. Di Android 13+, izinkan 'Setelan dibatasi' di Info Aplikasi jika terkunci.",
                    "✓ Pros: Fingerprint/face unlock works right after locking, overlays/buttons stay active on Lock Screen, no Device Admin needed.\n"
                            + "! Note: Some banking apps may ask you to pause Accessibility. On Android 13+, allow 'Restricted settings' in App Info if blocked."
            ));
            tvPermStatus.setText(accOk
                    ? Prefs.t("✓ Layanan Aksesibilitas: AKTIF", "✓ Accessibility Service: ACTIVE")
                    : Prefs.t("• Layanan Aksesibilitas: BELUM AKTIF", "• Accessibility Service: NOT ENABLED"));
            tvPermStatus.setTextColor(accOk ? 0xFF34D399 : 0xFFFBBF24);
            btnOverlay.setVisibility(View.GONE);
            btnAcc.setVisibility(accOk ? View.GONE : View.VISIBLE);
            btnAdmin.setVisibility((Build.VERSION.SDK_INT < Build.VERSION_CODES.P && !adminOk && !softOff) ? View.VISIBLE : View.GONE);
        } else {
            tvPermDesc.setText(Prefs.t(
                    "✓ Kelebihan: 100% aman dipakai bareng aplikasi mobile banking tanpa peringatan, bebas 'Setelan dibatasi' di Android 13–15.\n"
                            + "! Catatan: Di beberapa HP, kunci lewat Admin meminta PIN/pola saat dibuka; di Layar Kunci matikan layar pakai ketuk 2x sensor.",
                    "✓ Pros: 100% safe alongside banking apps with no warnings, avoids Android 13–15 Restricted Settings.\n"
                            + "! Note: Locking via Device Admin may ask for PIN/pattern on unlock; lock from Lock Screen uses double-tap sensor."
            ));
            String st = (overlayOk ? Prefs.t("✓ Mengambang aktif", "✓ Overlay active") : Prefs.t("• Mengambang belum diizinkan", "• Overlay not allowed"))
                    + "  |  "
                    + (adminOk ? Prefs.t("✓ Admin aktif", "✓ Admin active") : (softOff ? Prefs.t("✓ Admin opsional", "✓ Admin optional") : Prefs.t("• Admin belum aktif", "• Admin not active")));
            tvPermStatus.setText(st);
            tvPermStatus.setTextColor(ready ? 0xFF34D399 : 0xFFFBBF24);
            btnAcc.setVisibility(View.GONE);
            btnOverlay.setVisibility(overlayOk ? View.GONE : View.VISIBLE);
            btnAdmin.setVisibility((adminOk || softOff) ? View.GONE : View.VISIBLE);
        }

        boolean shutdownOn = Prefs.isShutdownEnabled(this);
        boolean restartOn = Prefs.isRestartEnabled(this);
        updating = true;
        swSleep.setChecked(Prefs.isSleepEnabled(this));
        swVol.setChecked(Prefs.isVolumeEnabled(this));
        swShutdown.setChecked(shutdownOn);
        swRestart.setChecked(restartOn);
        swWake.setChecked(Prefs.isWakeEnabled(this));
        swPocket.setChecked(Prefs.isPocketGuard(this));
        updating = false;

        btnShutdownNow.setVisibility(shutdownOn ? View.VISIBLE : View.GONE);
        btnRestartNow.setVisibility(restartOn ? View.VISIBLE : View.GONE);
        powerQuickRow.setVisibility((shutdownOn || restartOn) ? View.VISIBLE : View.GONE);

        rebuildPermModes();
        rebuildTriggerModes();
        rebuildZones();
        rebuildModes();
        rebuildSens();

        prevWrap.setVisibility(btnMode ? View.GONE : View.VISIBLE);
        tvBtnHint.setVisibility(btnMode ? View.VISIBLE : View.GONE);
        zoneRow.setVisibility(btnMode ? View.GONE : View.VISIBLE);
        volRow.setVisibility(btnMode ? View.GONE : View.VISIBLE);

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

    private void rebuildPermModes() {
        permModeRow.removeAllViews();
        boolean acc = Prefs.isAccMode(this);
        permModeRow.addView(pill(Prefs.t("Mengambang (Bank)", "Floating (Bank)"), !acc, 0xFF38BDF8, () -> {
            Prefs.setAccMode(this, false);
            syncService();
            refreshState();
        }));
        permModeRow.addView(pill(Prefs.t("Aksesibilitas", "Accessibility"), acc, 0xFF38BDF8, () -> {
            Prefs.setAccMode(this, true);
            syncService();
            refreshState();
        }));
    }

    private void rebuildTriggerModes() {
        triggerModeRow.removeAllViews();
        boolean btn = Prefs.isButtonMode(this);
        triggerModeRow.addView(pill(Prefs.t("Area Tepi", "Edge Area"), !btn, 0xFF38BDF8, () -> {
            Prefs.setButtonMode(this, false);
            notifyRefresh();
            refreshState();
        }));
        triggerModeRow.addView(pill(Prefs.t("Tombol Khusus", "Floating Button"), btn, 0xFF34D399, () -> {
            Prefs.setButtonMode(this, true);
            notifyRefresh();
            refreshState();
        }));
    }

    private void rebuildZones() {
        int[] vals = {Prefs.ZONE_LEFT, Prefs.ZONE_RIGHT};
        String[] labels = Prefs.isId()
                ? new String[]{"Tepi Kiri", "Tepi Kanan"}
                : new String[]{"Left Edge", "Right Edge"};
        int sz = Prefs.getTapZone(this);
        int vz = Prefs.getVolumeZone(this);

        zoneRow.removeAllViews();
        for (int i = 0; i < 2; i++) {
            final int val = vals[i];
            zoneRow.addView(pill(labels[i], sz == val, 0xFF38BDF8, () -> {
                if (Prefs.getVolumeZone(this) == val) Prefs.setVolumeZone(this, sz);
                Prefs.setTapZone(this, val);
                notifyRefresh();
                refreshState();
            }));
        }

        volRow.removeAllViews();
        for (int i = 0; i < 2; i++) {
            final int val = vals[i];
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

    private void checkUpdates(boolean silent) {
        if (!silent) {
            btnCheckUpdate.setText(Prefs.t("Memeriksa pembaruan...", "Checking for updates..."));
        }
        Updater.check(this, (info, err) -> {
            btnCheckUpdate.setText(Prefs.t(
                    "Cek Pembaruan (v" + Updater.currentVersion(this) + ")",
                    "Check for Updates (v" + Updater.currentVersion(this) + ")"
            ));
            if (info != null) {
                latestRelease = info;
                tvUpdateTitle.setText(Prefs.t("Pembaruan Tersedia: ", "Update Available: ") + info.tag);
                tvUpdateNotes.setText(info.notes.isEmpty()
                        ? Prefs.t("Versi baru siap diunduh dari GitHub Releases.", "A new version is ready from GitHub Releases.")
                        : info.notes);
                updateCard.setVisibility(View.VISIBLE);
            } else if (!silent) {
                Toast.makeText(this, err != null
                        ? Prefs.t("Gagal cek pembaruan: ", "Update check failed: ") + err
                        : Prefs.t("Sudah versi terbaru (v" + Updater.currentVersion(this) + ")",
                                "Already up to date (v" + Updater.currentVersion(this) + ")"),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void startUpdateDownload() {
        if (latestRelease == null || downloadingUpdate) return;
        downloadingUpdate = true;
        btnUpdateNow.setText(Prefs.t("Mengunduh... 0%", "Downloading... 0%"));
        Updater.downloadAndInstall(this, latestRelease.url, new Updater.DownloadCallback() {
            @Override
            public void onProgress(int percent) {
                btnUpdateNow.setText(Prefs.t("Mengunduh... ", "Downloading... ") + percent + "%");
            }

            @Override
            public void onDone(boolean ok, String error) {
                downloadingUpdate = false;
                if (ok) {
                    btnUpdateNow.setText(Prefs.t("Pasang Pembaruan", "Install Update"));
                } else {
                    btnUpdateNow.setText(Prefs.t("Coba Unduh Lagi", "Retry Download"));
                    Toast.makeText(MainActivity.this,
                            Prefs.t("Unduhan gagal: ", "Download failed: ") + error,
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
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
        tv.setTextSize(12);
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

    private TextView tintedBtn(String text, int accent, Runnable action) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(accent);
        tv.setPadding(dp(12), dp(11), dp(12), dp(11));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor((accent & 0x00FFFFFF) | 0x22000000);
        bg.setStroke(dp(1), (accent & 0x00FFFFFF) | 0x88000000);
        tv.setBackground(bg);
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
            if (zone == Prefs.ZONE_RIGHT) {
                rect.set(w - 9f * d, h * 0.30f, w - 4f * d, h * 0.70f);
            } else {
                rect.set(4f * d, h * 0.30f, 9f * d, h * 0.70f);
            }
            c.drawRoundRect(rect, 3f * d, 3f * d, paint);
        }
    }
}
