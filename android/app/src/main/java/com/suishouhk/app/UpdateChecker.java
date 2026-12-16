package com.suishouhk.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** App 内更新检查：读取站点 /apk/latest.json，自动下载并调起安装器 */
public class UpdateChecker {

    private static final long THROTTLE_MS = 20000;
    private static long lastCheckAt = 0;
    private static boolean dialogShowing = false;
    private static boolean downloading = false;

    public static int versionCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) return (int) pi.getLongVersionCode();
            return pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    public static String versionName(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName == null ? "" : pi.versionName;
        } catch (Exception e) {
            return "";
        }
    }

    public static void check(final Activity activity, final boolean manual) {
        long now = System.currentTimeMillis();
        if (!manual && now - lastCheckAt < THROTTLE_MS) return;
        lastCheckAt = now;
        final Context app = activity.getApplicationContext();
        new Thread(() -> {
            try {
                JSONObject json = Api.request(app, "GET", "/apk/latest.json", null);
                final int latestCode = json.optInt("versionCode", 0);
                final String latestName = json.optString("versionName", "");
                final String notes = json.optString("notes", "");
                final String url = json.optString("url", Api.BASE + "/apk/suishouhk.apk");
                int current = versionCode(app);
                final Activity act = activity;
                if (latestCode > current) {
                    String skipped = act.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE)
                            .getString("skip_update", "");
                    if (manual || !skipped.equals(String.valueOf(latestCode))) {
                        act.runOnUiThread(() -> showUpdateDialog(act, latestCode, latestName, notes, url));
                    }
                } else if (manual) {
                    act.runOnUiThread(() -> Toast.makeText(act, "已是最新版本", Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                if (manual) {
                    activity.runOnUiThread(() ->
                            Toast.makeText(activity, "检查更新失败，请稍后再试", Toast.LENGTH_SHORT).show());
                }
            }
        }).start();
    }

    private static void showUpdateDialog(final Activity activity, final int code, final String name,
                                         final String notes, final String url) {
        if (activity.isFinishing() || dialogShowing) return;
        dialogShowing = true;
        StringBuilder msg = new StringBuilder();
        if (notes != null && !notes.isEmpty()) msg.append(notes).append("\n\n");
        msg.append("新版本 ").append(name).append("（").append(code).append("）");
        new AlertDialog.Builder(activity)
                .setTitle("发现新版本")
                .setMessage(msg.toString())
                .setPositiveButton("立即更新", (d, w) -> {
                    dialogShowing = false;
                    startUpdate(activity, code, url);
                })
                .setNegativeButton("稍后", (d, w) -> {
                    dialogShowing = false;
                    activity.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE).edit()
                            .putString("skip_update", String.valueOf(code)).apply();
                })
                .setOnCancelListener(d -> dialogShowing = false)
                .show();
    }

    private static void startUpdate(final Activity activity, final int code, final String url) {
        if (downloading) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            lastCheckAt = 0;
            new AlertDialog.Builder(activity)
                    .setTitle("需要安装权限")
                    .setMessage("请允许「随手HK」安装未知应用，回来后点一下「检查更新」即可继续更新。")
                    .setPositiveButton("去设置", (d, w) -> {
                        try {
                            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activity.getPackageName()));
                            activity.startActivity(i);
                        } catch (Exception e) {
                            Toast.makeText(activity, "请到系统设置允许安装未知应用", Toast.LENGTH_LONG).show();
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        downloading = true;
        Toast.makeText(activity, "开始下载更新…", Toast.LENGTH_SHORT).show();
        final Context app = activity.getApplicationContext();
        new Thread(() -> {
            try {
                final File file = UpdateApkProvider.apkFile(app);
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setInstanceFollowRedirects(true);
                int codeHttp = conn.getResponseCode();
                if (codeHttp < 200 || codeHttp >= 300) {
                    throw new Exception("http " + codeHttp);
                }
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(file)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                conn.disconnect();
                activity.runOnUiThread(() -> {
                    downloading = false;
                    installApk(activity);
                });
            } catch (Exception e) {
                downloading = false;
                activity.runOnUiThread(() ->
                        Toast.makeText(activity, "更新下载失败，请稍后再试", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private static void installApk(Activity activity) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(UpdateApkProvider.APK_URI, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(activity, "打开安装器失败", Toast.LENGTH_SHORT).show();
        }
    }
}
