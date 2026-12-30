package io.github.mirorr404.kanade;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private EditText link, server, port, sni, username, password;
    private TextView statusView, logView;
    private Button toggle;
    private Store store;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        store = new Store(this);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Kanade 实验版（上游 0.4.2-beta）\nSOCKS5 127.0.0.1:1080，无 TUN；兼容 0.3.1 服务器");
        title.setTextSize(16);
        root.addView(title);

        link = field(root, "kanade:// 链接（填了优先用链接）", false);
        server = field(root, "服务器域名", false);
        port = field(root, "端口（默认 443）", false);
        port.setInputType(InputType.TYPE_CLASS_NUMBER);
        sni = field(root, "SNI（可空）", false);
        username = field(root, "用户名", false);
        password = field(root, "密码", true);

        Map<String, String> cfg = store.load();
        link.setText(cfg.getOrDefault("link", ""));
        server.setText(cfg.getOrDefault("server", ""));
        port.setText(cfg.getOrDefault("port", "443"));
        sni.setText(cfg.getOrDefault("sni", ""));
        username.setText(cfg.getOrDefault("username", ""));
        password.setText(cfg.getOrDefault("password", ""));

        toggle = new Button(this);
        toggle.setOnClickListener(v -> toggle());
        root.addView(toggle);

        Button license = new Button(this);
        license.setText("许可证");
        license.setOnClickListener(v -> showLicense());
        root.addView(license);

        statusView = new TextView(this);
        statusView.setPadding(0, dp(12), 0, dp(6));
        root.addView(statusView);

        logView = new TextView(this);
        logView.setTextSize(12);
        logView.setTextIsSelectable(true);
        ScrollView logScroll = new ScrollView(this);
        logScroll.addView(logView);
        root.addView(logScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        ScrollView outer = new ScrollView(this);
        outer.addView(root);
        setContentView(outer);

        KanadeService.listener = () -> runOnUiThread(this::refresh);
        refresh();
    }

    @Override protected void onDestroy() {
        KanadeService.listener = null;
        super.onDestroy();
    }

    private EditText field(LinearLayout root, String hint, boolean secret) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        if (secret) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(e);
        return e;
    }

    private void toggle() {
        Intent i = new Intent(this, KanadeService.class);
        if (KanadeService.running) {
            i.setAction("stop");
            startService(i);
        } else {
            Map<String, String> cfg = new HashMap<>();
            cfg.put("link", link.getText().toString().trim());
            cfg.put("server", server.getText().toString().trim());
            cfg.put("port", port.getText().toString().trim());
            cfg.put("sni", sni.getText().toString().trim());
            cfg.put("username", username.getText().toString().trim());
            cfg.put("password", password.getText().toString());
            store.save(cfg);
            KanadeService.status = "正在连接…";
            startForegroundService(i);
        }
        refresh();
    }

    private void refresh() {
        statusView.setText("状态：" + KanadeService.status);
        toggle.setText(KanadeService.running ? "停止" : "启动");
        logView.setText(KanadeService.logText());
    }

    private void showLicense() {
        StringBuilder sb = new StringBuilder();
        for (String name : new String[]{"kanade/NOTICE", "kanade/LICENSE", "kanade/COPYING"}) {
            try (InputStream in = getAssets().open(name)) {
                sb.append("==== ").append(name).append(" ====\n")
                  .append(new String(in.readAllBytes(), StandardCharsets.UTF_8)).append("\n\n");
            } catch (Exception e) {
                sb.append(name).append(" 读取失败\n\n");
            }
        }
        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextSize(11);
        tv.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this).setTitle("许可证").setView(sv)
                .setPositiveButton("关闭", null).show();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
