package com.z7ui.timeroff;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * 纯展示页：版本、说明、更新检查、源码/博客/更多应用链接。
 * 没有开关、没有权限、没有任何 hook 逻辑；启停由 LSPosed 管理器控制。
 */
public class MainActivity extends Activity {

    private static final String MANIFEST = "https://www.z7ui.cn/apps-archive/version.json";
    private static final String SITE_BASE = "https://www.z7ui.cn/d/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.app_name);

        final float dp = getResources().getDisplayMetrics().density;
        final int pad = (int) (20 * dp);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        addText(box, R.string.app_name, 20f, true);
        addText(box, getString(R.string.version_fmt,
                versionName(), versionCode()), 13f, false);
        addText(box, "\n" + getString(R.string.main_intro), 15f, false);
        addText(box, "\n" + getString(R.string.main_howto), 15f, false);
        addText(box, "\n" + getString(R.string.main_warning), 15f, false);

        addSpace(box, dp);
        addButton(box, R.string.btn_update, v -> checkUpdate());
        addButton(box, R.string.btn_source, v -> openUrl("https://github.com/z7ui/timeroff"));
        addButton(box, R.string.btn_article,
                v -> openUrl("https://www.z7ui.cn/fpreset-1-1-7-timeroff/"));
        addButton(box, R.string.btn_more, v -> openUrl("https://www.z7ui.cn/apps/"));
        addButton(box, R.string.btn_lsposed, v -> openLsposed());

        ScrollView root = new ScrollView(this);
        root.addView(box);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        setContentView(root);
    }

    private void addText(LinearLayout box, int resId, float size, boolean bold) {
        addText(box, getString(resId), size, bold);
    }

    private void addText(LinearLayout box, String text, float size, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(size);
        tv.setTextIsSelectable(true);
        if (bold) {
            tv.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        box.addView(tv);
    }

    private void addSpace(LinearLayout box, float dp) {
        View space = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (10 * dp));
        space.setLayoutParams(lp);
        box.addView(space);
    }

    private void addButton(LinearLayout box, int label, View.OnClickListener listener) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (6 * getResources().getDisplayMetrics().density);
        btn.setLayoutParams(lp);
        box.addView(btn);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            return "?";
        }
    }

    private int versionCode() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Exception ignored) {
            return 0;
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
            Toast.makeText(this, "无法打开浏览器", Toast.LENGTH_SHORT).show();
        }
    }

    private void openLsposed() {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage("org.lsposed.manager");
            if (i == null) {
                Toast.makeText(this, R.string.toast_no_lsposed, Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(i);
        } catch (Exception ignored) {
            Toast.makeText(this, R.string.toast_no_lsposed, Toast.LENGTH_SHORT).show();
        }
    }

    private void checkUpdate() {
        new Thread(() -> {
            String version = null;
            String notes = "";
            String apk = "";
            int code = 0;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(MANIFEST).openConnection();
                conn.setConnectTimeout(7000);
                conn.setReadTimeout(7000);
                conn.setRequestProperty("User-Agent", "timeroff-updater");
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw new IllegalStateException("HTTP " + conn.getResponseCode());
                }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(
                        conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        sb.append(line);
                    }
                }
                JSONObject app = new JSONObject(sb.toString())
                        .getJSONObject("apps").getJSONObject("timeroff");
                version = app.optString("version", "");
                code = app.optInt("versionCode", 0);
                notes = app.optString("notes", "");
                apk = app.optString("apk", "");
            } catch (Exception ignored) {
                runOnUiThread(() -> Toast.makeText(this,
                        R.string.update_fail, Toast.LENGTH_SHORT).show());
                return;
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }

            final String fVersion = version;
            final String fNotes = notes;
            final String fUrl = SITE_BASE + apk.replaceFirst("\\.apk$", "");
            final int fCode = code;
            runOnUiThread(() -> {
                if (fCode <= versionCode()) {
                    Toast.makeText(this, R.string.update_latest, Toast.LENGTH_SHORT).show();
                    return;
                }
                new AlertDialog.Builder(this)
                        .setTitle(getString(R.string.update_new_title, fVersion))
                        .setMessage(fNotes)
                        .setPositiveButton(R.string.update_download, (d, w) -> openUrl(fUrl))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            });
        }, "timeroff-update").start();
    }
}
