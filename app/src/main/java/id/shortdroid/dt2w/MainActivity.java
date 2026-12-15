package id.shortdroid.dt2w;

import android.Manifest;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQ_NOTIF = 201;

    private boolean updatingUi;
    private TextView tvOverlayStatus;
    private TextView tvAdminStatus;
    private TextView tvServiceStatus;
    private Button btnOverlayPerm;
    private Button btnAdminPerm;
    private Switch swSleep;
    private Switch swVolume;
    private Switch swWake;
    private Switch swPocket;
    private LinearLayout modeRow;
    private LinearLayout zoneRow;
    private LinearLayout volZoneRow;
    private LinearLayout sensRow;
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
        scroll.setBackgroundColor(0xFF0F172A);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(22), dp(18), dp(28));
        scroll.addView(root);

        // Header
        TextView title = new TextView(this);
        title.setText("Ketuk2x");
        title.setTextColor(0xFFF8FAFC);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Bebas Aksesibilitas • Ramah Aplikasi Bank");
        subtitle.setTextColor(0xFF38BDF8);
        subtitle.setTextSize(13);
        subtitle.setPadding(0, dp(2), 0, dp(16));
        root.addView(subtitle);

        // Card 1: Status & Permissions
        LinearLayout permCard = card();
        root.addView(permCard);

        permCard.addView(sectionTitle("Izin & Status (Tanpa Aksesibilitas)"));
        tvOverlayStatus = statusLine();
        permCard.addView(tvOverlayStatus);
        tvAdminStatus = statusLine();
        permCard.addView(tvAdminStatus);
        tvServiceStatus = statusLine();
        permCard.addView(tvServiceStatus);

        btnOverlayPerm = primaryButton("Izinkan Tampil di Atas Aplikasi");
        btnOverlayPerm.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
            Toast.makeText(this, "Aktifkan izin Tampil di atas aplikasi untuk Ketuk2x", Toast.LENGTH_LONG).show();
        });
        permCard.addView(btnOverlayPerm);

        btnAdminPerm = secondaryButton("Aktifkan Izin Kunci Layar (Device Admin)");
        btnAdminPerm.setOnClickListener(v -> {
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(this, LockAdminReceiver.class));
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Digunakan hanya untuk mematikan layar saat ketuk 2x tanpa memerlukan Aksesibilitas.");
            startActivity(i);
        });
        permCard.addView(btnAdminPerm);

        // Card 2: Double-tap Sleep
        LinearLayout sleepCard = card();
        root.addView(sleepCard);

        swSleep = switchRow(sleepCard, "Ketuk 2x Matikan Layar", "Ketuk 2x di tengah atas atau tepi layar");
        swSleep.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            Prefs.setSleepEnabled(this, checked);
            syncService();
            refreshState();
        });

        sleepCard.addView(smallLabel("Area ketuk matikan layar:"));
        zoneRow = chipRow();
        sleepCard.addView(zoneRow);

        // Card 3: Double-tap Volume
        LinearLayout volCard = card();
        root.addView(volCard);

        swVolume = switchRow(volCard, "Ketuk 2x Sakelar Volume", "Munculkan panel volume tanpa menekan tombol fisik");
        swVolume.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            Prefs.setVolumeEnabled(this, checked);
            syncService();
            refreshState();
        });

        volCard.addView(smallLabel("Area ketuk volume:"));
        volZoneRow = chipRow();
        volCard.addView(volZoneRow);

        // Card 4: Double-tap Wake
        LinearLayout wakeCard = card();
        root.addView(wakeCard);

        swWake = switchRow(wakeCard, "Ketuk 2x Nyalakan Layar", "Nyalakan layar saat mati tanpa tombol power");
        swWake.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            Prefs.setWakeEnabled(this, checked);
            if (checked) {
                requestNotifPermissionIfNeeded();
            }
            syncService();
            refreshState();
        });

        wakeCard.addView(smallLabel("Mode nyalakan layar:"));
        modeRow = chipRow();
        wakeCard.addView(modeRow);

        tvModeNote = new TextView(this);
        tvModeNote.setTextColor(0xFF94A3B8);
        tvModeNote.setTextSize(12);
        tvModeNote.setPadding(0, dp(8), 0, dp(6));
        wakeCard.addView(tvModeNote);

        wakeCard.addView(smallLabel("Sensitivitas sensor ketuk:"));
        sensRow = chipRow();
        wakeCard.addView(sensRow);

        swPocket = switchRow(wakeCard, "Proteksi Saku (Proximity)", "Cegah layar menyala sendiri di dalam saku/tas");
        swPocket.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            Prefs.setPocketGuard(this, checked);
        });

        // Tips card
        LinearLayout tipCard = card();
        root.addView(tipCard);
        tipCard.addView(sectionTitle("Catatan Penting"));
        TextView tip = new TextView(this);
        tip.setText(
                "• 100% bebas Aksesibilitas: aman dibuka bersamaan dengan aplikasi bank (BCA, Livin', BRImo, dll).\n"
                        + "• Area Atas berada di tengah atas layar sehingga sisi kiri & kanan tetap bebas untuk tarik notifikasi.\n"
                        + "• Jika suatu saat ingin uninstall, nonaktifkan izin Admin Perangkat terlebih dahulu."
        );
        tip.setTextColor(0xFFCBD5E1);
        tip.setTextSize(12);
        tip.setLineSpacing(dp(3), 1f);
        tipCard.addView(tip);

        setContentView(scroll);
    }

    private void syncService() {
        boolean needService = Prefs.isSleepEnabled(this)
                || Prefs.isVolumeEnabled(this)
                || Prefs.isWakeEnabled(this);
        if (needService) {
            if (!WakeSensorService.isRunning()) {
                Intent svc = new Intent(this, WakeSensorService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(svc);
                } else {
                    startService(svc);
                }
            } else {
                notifyOverlayRefresh();
            }
        } else {
            stopService(new Intent(this, WakeSensorService.class));
        }
    }

    private void refreshState() {
        boolean overlayOk = Settings.canDrawOverlays(this);
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        boolean adminOk = dpm != null && dpm.isAdminActive(new ComponentName(this, LockAdminReceiver.class));
        boolean svcOn = WakeSensorService.isRunning();
        boolean softOff = Prefs.isSoftOffMode(this);

        tvOverlayStatus.setText(overlayOk
                ? "● Tampil di Atas Aplikasi: AKTIF"
                : "○ Tampil di Atas Aplikasi: BELUM DIIZINKAN");
        tvOverlayStatus.setTextColor(overlayOk ? 0xFF4ADE80 : 0xFFFBBF24);

        tvAdminStatus.setText(adminOk
                ? "● Izin Kunci Layar (Admin): AKTIF"
                : (softOff ? "● Izin Kunci Layar: OPSIONAL (Mode Layar Hitam)" : "○ Izin Kunci Layar (Admin): BELUM AKTIF"));
        tvAdminStatus.setTextColor(adminOk ? 0xFF4ADE80 : (softOff ? 0xFF38BDF8 : 0xFFFBBF24));

        tvServiceStatus.setText(svcOn
                ? "● Layanan Ketuk2x: BERJALAN"
                : "○ Layanan Ketuk2x: NONAKTIF");
        tvServiceStatus.setTextColor(svcOn ? 0xFF4ADE80 : 0xFF94A3B8);

        btnOverlayPerm.setVisibility(overlayOk ? View.GONE : View.VISIBLE);
        btnAdminPerm.setVisibility((adminOk || softOff) ? View.GONE : View.VISIBLE);

        updatingUi = true;
        swSleep.setChecked(Prefs.isSleepEnabled(this));
        swVolume.setChecked(Prefs.isVolumeEnabled(this));
        swWake.setChecked(Prefs.isWakeEnabled(this));
        swPocket.setChecked(Prefs.isPocketGuard(this));
        updatingUi = false;

        rebuildZoneChips();
        rebuildVolZoneChips();
        rebuildModeChips();
        rebuildSensChips();

        tvModeNote.setText(softOff
                ? "Layar dibuat hitam pekat (#000000) dengan kecerahan minimum. Sentuhan asli 2x di mana saja langsung menyalakan layar."
                : "Layar mati penuh seperti tombol power. Sensor akselerometer 200Hz mendeteksi ketukan cepat 2x pada layar untuk membangunkan.");
    }

    private void rebuildZoneChips() {
        zoneRow.removeAllViews();
        int cur = Prefs.getTapZone(this);
        String[] labels = {"Tengah Atas", "Tepi Kanan", "Tepi Kiri"};
        for (int i = 0; i < labels.length; i++) {
            final int val = i;
            zoneRow.addView(chip(labels[i], cur == val, () -> {
                if (Prefs.getVolumeZone(this) == val) {
                    Prefs.setVolumeZone(this, cur);
                }
                Prefs.setTapZone(this, val);
                notifyOverlayRefresh();
                rebuildZoneChips();
                rebuildVolZoneChips();
            }));
        }
    }

    private void rebuildVolZoneChips() {
        volZoneRow.removeAllViews();
        int cur = Prefs.getVolumeZone(this);
        String[] labels = {"Tengah Atas", "Tepi Kanan", "Tepi Kiri"};
        for (int i = 0; i < labels.length; i++) {
            final int val = i;
            volZoneRow.addView(chip(labels[i], cur == val, () -> {
                if (Prefs.getTapZone(this) == val) {
                    Prefs.setTapZone(this, cur);
                }
                Prefs.setVolumeZone(this, val);
                notifyOverlayRefresh();
                rebuildZoneChips();
                rebuildVolZoneChips();
            }));
        }
    }

    private void rebuildModeChips() {
        modeRow.removeAllViews();
        boolean softOff = Prefs.isSoftOffMode(this);
        modeRow.addView(chip("Sensor Ketuk", !softOff, () -> {
            Prefs.setSoftOffMode(this, false);
            syncService();
            refreshState();
        }));
        modeRow.addView(chip("Layar Hitam", softOff, () -> {
            Prefs.setSoftOffMode(this, true);
            syncService();
            refreshState();
        }));
    }

    private void rebuildSensChips() {
        sensRow.removeAllViews();
        int cur = Prefs.getSensitivity(this);
        String[] labels = {"Rendah", "Sedang", "Tinggi"};
        for (int i = 0; i < labels.length; i++) {
            final int val = i;
            sensRow.addView(chip(labels[i], cur == val, () -> {
                Prefs.setSensitivity(this, val);
                rebuildSensChips();
            }));
        }
    }

    private void notifyOverlayRefresh() {
        Intent i = new Intent(Prefs.ACTION_REFRESH_OVERLAY);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }

    private void requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            }
        }
    }

    private LinearLayout card() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1E293B);
        bg.setCornerRadius(dp(14));
        ll.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        ll.setLayoutParams(lp);
        return ll;
    }

    private TextView sectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFF1F5F9);
        tv.setTextSize(15);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, dp(8));
        return tv;
    }

    private TextView statusLine() {
        TextView tv = new TextView(this);
        tv.setTextSize(13);
        tv.setPadding(0, dp(2), 0, dp(4));
        return tv;
    }

    private TextView smallLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFCBD5E1);
        tv.setTextSize(12);
        tv.setPadding(0, dp(10), 0, dp(6));
        return tv;
    }

    private Switch switchRow(LinearLayout parent, String title, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(0xFFF8FAFC);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(0xFF94A3B8);
        d.setTextSize(12);
        textCol.addView(d);

        Switch sw = new Switch(this);
        row.addView(textCol);
        row.addView(sw);
        parent.addView(row);
        return sw;
    }

    private LinearLayout chipRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private TextView chip(String label, boolean selected, Runnable onClick) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), dp(8), dp(10), dp(8));
        tv.setTextColor(selected ? 0xFF0F172A : 0xFFE2E8F0);
        if (selected) tv.setTypeface(Typeface.DEFAULT_BOLD);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(selected ? 0xFF38BDF8 : 0xFF334155);
        tv.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(6);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> onClick.run());
        return tv;
    }

    private Button primaryButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFF0F172A);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF38BDF8);
        bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    private Button secondaryButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFFE2E8F0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF334155);
        bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
