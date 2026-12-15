package id.shortdroid.dt2w;

import android.Manifest;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
    private TextView tvAccStatus;
    private TextView tvWakeStatus;
    private Button btnAccPerm;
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
        if (Prefs.isWakeEnabled(this) && !Prefs.isSoftOffMode(this) && !WakeSensorService.isRunning()) {
            startWakeService();
        }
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
        subtitle.setText("Ketuk cepat 2x untuk layar & sakelar volume");
        subtitle.setTextColor(0xFF94A3B8);
        subtitle.setTextSize(13);
        subtitle.setPadding(0, dp(2), 0, dp(16));
        root.addView(subtitle);

        // Card 1: Status & Permissions
        LinearLayout permCard = card();
        root.addView(permCard);

        permCard.addView(sectionTitle("Status Layanan"));
        tvAccStatus = statusLine();
        permCard.addView(tvAccStatus);
        tvWakeStatus = statusLine();
        permCard.addView(tvWakeStatus);

        btnAccPerm = primaryButton("Aktifkan Layanan Aksesibilitas");
        btnAccPerm.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Toast.makeText(this, "Pilih 'Ketuk2x Matikan Layar' lalu aktifkan", Toast.LENGTH_LONG).show();
        });
        permCard.addView(btnAccPerm);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            btnAdminPerm = secondaryButton("Aktifkan Izin Kunci Layar (Android 7/8)");
            btnAdminPerm.setOnClickListener(v -> {
                Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(this, LockAdminReceiver.class));
                i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Diperlukan untuk mematikan layar di Android 7/8.");
                startActivity(i);
            });
            permCard.addView(btnAdminPerm);
        }

        // Card 2: Double-tap Sleep
        LinearLayout sleepCard = card();
        root.addView(sleepCard);

        swSleep = switchRow(sleepCard, "Ketuk 2x Matikan Layar", "Ketuk 2x di area pilihan (geser turun tetap buka notifikasi)");
        swSleep.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            Prefs.setSleepEnabled(this, checked);
            notifyOverlayRefresh();
        });

        sleepCard.addView(smallLabel("Area ketuk matikan layar:"));
        zoneRow = chipRow();
        sleepCard.addView(zoneRow);

        // Card 2b: Double-tap Volume
        LinearLayout volCard = card();
        root.addView(volCard);

        swVolume = switchRow(volCard, "Ketuk 2x Sakelar Volume", "Ketuk 2x cepat di area pilihan untuk memunculkan panel volume");
        swVolume.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            Prefs.setVolumeEnabled(this, checked);
            notifyOverlayRefresh();
        });

        volCard.addView(smallLabel("Area ketuk volume:"));
        volZoneRow = chipRow();
        volCard.addView(volZoneRow);

        // Card 3: Double-tap Wake
        LinearLayout wakeCard = card();
        root.addView(wakeCard);

        swWake = switchRow(wakeCard, "Ketuk 2x Nyalakan Layar", "Nyalakan layar tanpa menekan tombol power");
        swWake.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            Prefs.setWakeEnabled(this, checked);
            if (checked) {
                requestNotifPermissionIfNeeded();
                if (!Prefs.isSoftOffMode(this)) {
                    startWakeService();
                }
            } else {
                stopWakeService();
            }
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
                "• Android 13+: jika Aksesibilitas terkunci, buka Info Aplikasi > titik tiga kanan atas > Izinkan setelan terbatas.\n"
                        + "• Mode Sensor Ketuk: layar benar-benar mati, ketuk cepat 2x agak mantap pada kaca layar untuk menyalakan.\n"
                        + "• Mode Layar Hitam: cocok untuk layar AMOLED, ketuk 2x sentuhan asli di mana saja langsung menyala."
        );
        tip.setTextColor(0xFFCBD5E1);
        tip.setTextSize(12);
        tip.setLineSpacing(dp(3), 1f);
        tipCard.addView(tip);

        setContentView(scroll);
    }

    private void refreshState() {
        boolean accOn = TapAccessibilityService.isRunning();
        boolean wakeOn = WakeSensorService.isRunning();
        boolean softOff = Prefs.isSoftOffMode(this);

        tvAccStatus.setText(accOn
                ? "● Matikan Layar (Aksesibilitas): AKTIF"
                : "○ Matikan Layar (Aksesibilitas): BELUM AKTIF");
        tvAccStatus.setTextColor(accOn ? 0xFF4ADE80 : 0xFFFBBF24);

        if (softOff) {
            tvWakeStatus.setText("● Nyalakan Layar: MODE LAYAR HITAM (AMOLED)");
            tvWakeStatus.setTextColor(0xFF38BDF8);
        } else {
            tvWakeStatus.setText(wakeOn
                    ? "● Nyalakan Layar (Sensor Ketuk): AKTIF"
                    : "○ Nyalakan Layar (Sensor Ketuk): NONAKTIF");
            tvWakeStatus.setTextColor(wakeOn ? 0xFF4ADE80 : 0xFF94A3B8);
        }

        btnAccPerm.setVisibility(accOn ? View.GONE : View.VISIBLE);

        if (btnAdminPerm != null) {
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
            boolean adminActive = dpm != null && dpm.isAdminActive(new ComponentName(this, LockAdminReceiver.class));
            btnAdminPerm.setVisibility(adminActive ? View.GONE : View.VISIBLE);
        }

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
                : "Layar mati penuh seperti tombol power. Sensor akselerometer mendeteksi ketukan cepat 2x pada layar/bodi HP untuk membangunkan.");
    }

    private void rebuildZoneChips() {
        zoneRow.removeAllViews();
        int cur = Prefs.getTapZone(this);
        String[] labels = {"Status Bar", "Tepi Kanan", "Tepi Kiri"};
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
        String[] labels = {"Status Bar", "Tepi Kanan", "Tepi Kiri"};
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
            if (Prefs.isWakeEnabled(this)) {
                startWakeService();
            }
            refreshState();
        }));
        modeRow.addView(chip("Layar Hitam", softOff, () -> {
            Prefs.setSoftOffMode(this, true);
            stopWakeService();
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

    private void startWakeService() {
        Intent svc = new Intent(this, WakeSensorService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(svc);
        } else {
            startService(svc);
        }
    }

    private void stopWakeService() {
        stopService(new Intent(this, WakeSensorService.class));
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
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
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
