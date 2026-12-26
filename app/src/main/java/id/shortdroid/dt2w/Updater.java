package id.shortdroid.dt2w;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

public final class Updater {
    private static final String API_URL = "https://api.github.com/repos/examinis-heaven/ketuk2x-app/releases/latest";

    public static final class ReleaseInfo {
        public final String tag;
        public final String url;
        public final String notes;

        ReleaseInfo(String tag, String url, String notes) {
            this.tag = tag;
            this.url = url;
            this.notes = notes;
        }
    }

    public interface CheckCallback {
        void onResult(ReleaseInfo update, String error);
    }

    public interface DownloadCallback {
        void onProgress(int percent);
        void onDone(boolean ok, String error);
    }

    public static String currentVersion(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "0.0.0";
        } catch (Exception e) {
            return "0.0.0";
        }
    }

    public static void check(Context c, CheckCallback cb) {
        final String cur = currentVersion(c);
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(API_URL).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("User-Agent", "Ketuk2x");
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                int code = conn.getResponseCode();
                if (code != 200) {
                    main.post(() -> cb.onResult(null, "HTTP " + code));
                    return;
                }
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[2048];
                int n;
                try (InputStream is = conn.getInputStream()) {
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                }
                JSONObject json = new JSONObject(bos.toString("UTF-8"));
                String tag = json.optString("tag_name", "");
                String notes = json.optString("body", "").trim();
                String apkUrl = null;
                JSONArray assets = json.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a != null && a.optString("name", "").endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url", null);
                            break;
                        }
                    }
                }
                if (apkUrl != null && isNewer(tag, cur)) {
                    ReleaseInfo info = new ReleaseInfo(tag, apkUrl, notes);
                    main.post(() -> cb.onResult(info, null));
                } else {
                    main.post(() -> cb.onResult(null, null));
                }
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Error";
                main.post(() -> cb.onResult(null, msg));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    public static void downloadAndInstall(Context c, String urlStr, DownloadCallback cb) {
        final Context app = c.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = openFollowingRedirects(urlStr);
                int code = conn.getResponseCode();
                if (code != 200) {
                    main.post(() -> cb.onDone(false, "HTTP " + code));
                    return;
                }
                int total = conn.getContentLength();
                File out = new File(app.getCacheDir(), "update.apk");
                byte[] buf = new byte[4096];
                int read;
                int done = 0;
                int lastPct = -1;
                try (InputStream is = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
                    while ((read = is.read(buf)) > 0) {
                        fos.write(buf, 0, read);
                        done += read;
                        if (total > 0) {
                            int pct = (int) ((done * 100L) / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                final int p = pct;
                                main.post(() -> cb.onProgress(p));
                            }
                        }
                    }
                }
                main.post(() -> {
                    cb.onDone(true, null);
                    launchInstaller(c);
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Error";
                main.post(() -> cb.onDone(false, msg));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    public static void launchInstaller(Context c) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !c.getPackageManager().canRequestPackageInstalls()) {
            Intent perm = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + c.getPackageName()));
            perm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(perm);
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(ApkFileProvider.APK_URI, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        c.startActivity(i);
    }

    private static HttpURLConnection openFollowingRedirects(String urlStr) throws Exception {
        String current = urlStr;
        for (int i = 0; i < 5; i++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("User-Agent", "Ketuk2x");
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String next = conn.getHeaderField("Location");
                conn.disconnect();
                if (next == null) break;
                current = next;
                continue;
            }
            return conn;
        }
        throw new Exception("Too many redirects");
    }

    static boolean isNewer(String remoteTag, String localVer) {
        int[] r = parseVer(remoteTag);
        int[] l = parseVer(localVer);
        for (int i = 0; i < 3; i++) {
            if (r[i] != l[i]) return r[i] > l[i];
        }
        return false;
    }

    private static int[] parseVer(String s) {
        int[] out = new int[3];
        if (s == null) return out;
        String clean = s.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) clean = clean.substring(1);
        String[] parts = clean.split("\\.");
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            try {
                out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9].*", ""));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }
}
