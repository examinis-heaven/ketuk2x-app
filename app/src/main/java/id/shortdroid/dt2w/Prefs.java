package id.shortdroid.dt2w;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

public final class Prefs {
    public static final String ACTION_REFRESH_OVERLAY = "id.shortdroid.dt2w.REFRESH_OVERLAY";
    private static final String NAME = "dt2w_prefs";

    public static final int ZONE_RIGHT = 1;
    public static final int ZONE_LEFT = 2;

    public static final int SENS_LOW = 0;
    public static final int SENS_MEDIUM = 1;
    public static final int SENS_HIGH = 2;

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean isAccMode(Context c) {
        return sp(c).getBoolean("acc_mode", false);
    }

    public static void setAccMode(Context c, boolean v) {
        sp(c).edit().putBoolean("acc_mode", v).apply();
    }

    public static boolean isButtonMode(Context c) {
        return sp(c).getBoolean("btn_mode", false);
    }

    public static void setButtonMode(Context c, boolean v) {
        sp(c).edit().putBoolean("btn_mode", v).apply();
    }

    public static int getBtnPos(Context c, String key, int def) {
        return sp(c).getInt(key, def);
    }

    public static void saveBtnPos(Context c, String keyX, int x, String keyY, int y) {
        sp(c).edit().putInt(keyX, x).putInt(keyY, y).apply();
    }

    public static boolean isSleepEnabled(Context c) {
        return sp(c).getBoolean("sleep_on", true);
    }

    public static void setSleepEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("sleep_on", v).apply();
    }

    public static boolean isWakeEnabled(Context c) {
        return sp(c).getBoolean("wake_on", true);
    }

    public static void setWakeEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("wake_on", v).apply();
    }

    public static boolean isSoftOffMode(Context c) {
        return sp(c).getBoolean("soft_off", false);
    }

    public static void setSoftOffMode(Context c, boolean v) {
        sp(c).edit().putBoolean("soft_off", v).apply();
    }

    public static int getTapZone(Context c) {
        int z = sp(c).getInt("tap_zone", ZONE_LEFT);
        return z == ZONE_RIGHT ? ZONE_RIGHT : ZONE_LEFT;
    }

    public static void setTapZone(Context c, int v) {
        sp(c).edit().putInt("tap_zone", v == ZONE_RIGHT ? ZONE_RIGHT : ZONE_LEFT).apply();
    }

    public static int getSensitivity(Context c) {
        return sp(c).getInt("sens", SENS_MEDIUM);
    }

    public static void setSensitivity(Context c, int v) {
        sp(c).edit().putInt("sens", v).apply();
    }

    public static boolean isPocketGuard(Context c) {
        return sp(c).getBoolean("pocket_guard", true);
    }

    public static void setPocketGuard(Context c, boolean v) {
        sp(c).edit().putBoolean("pocket_guard", v).apply();
    }

    public static boolean isVolumeEnabled(Context c) {
        return sp(c).getBoolean("vol_on", true);
    }

    public static void setVolumeEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("vol_on", v).apply();
    }

    public static boolean isShutdownEnabled(Context c) {
        return sp(c).getBoolean("shutdown_on", sp(c).getBoolean("power_menu_on", false));
    }

    public static void setShutdownEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("shutdown_on", v).apply();
    }

    public static boolean isRestartEnabled(Context c) {
        return sp(c).getBoolean("restart_on", sp(c).getBoolean("power_menu_on", false));
    }

    public static void setRestartEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("restart_on", v).apply();
    }

    public static int getVolumeZone(Context c) {
        int z = sp(c).getInt("vol_zone", ZONE_RIGHT);
        return z == ZONE_LEFT ? ZONE_LEFT : ZONE_RIGHT;
    }

    public static void setVolumeZone(Context c, int v) {
        sp(c).edit().putInt("vol_zone", v == ZONE_LEFT ? ZONE_LEFT : ZONE_RIGHT).apply();
    }

    public static boolean isId() {
        String l = Locale.getDefault().getLanguage();
        return "id".equalsIgnoreCase(l) || "in".equalsIgnoreCase(l);
    }

    public static String t(String idText, String enText) {
        return isId() ? idText : enText;
    }

    public static float getWakeThreshold(Context c) {
        int s = getSensitivity(c);
        if (s == SENS_HIGH) return 0.45f;
        if (s == SENS_LOW) return 1.50f;
        return 0.85f;
    }
}
