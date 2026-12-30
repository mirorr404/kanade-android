package io.github.mirorr404.kanade;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentCallbacks2;
import android.content.Intent;
import android.os.IBinder;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import io.github.shirabenetwork.kanade.KanadeClient;
import io.github.shirabenetwork.kanade.KanadeConfig;
import io.github.shirabenetwork.kanade.KanadeException;
import io.github.shirabenetwork.kanade.KanadeLimits;
import io.github.shirabenetwork.kanade.KanadeLogLevel;
import io.github.shirabenetwork.kanade.KanadeServer;
import io.github.shirabenetwork.kanade.KanadeSocks5;

public class KanadeService extends Service {
    static volatile boolean running = false;
    static volatile String status = "未运行";
    private static final ArrayDeque<String> LOG = new ArrayDeque<>();
    static Runnable listener;

    private volatile KanadeClient client;

    static synchronized void log(String line) {
        LOG.addLast(line);
        while (LOG.size() > 300) LOG.removeFirst();
        Runnable r = listener;
        if (r != null) r.run();
    }

    static synchronized String logText() { return String.join("\n", LOG); }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) {
            stopClient();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(1, notification("正在连接…"));
        new Thread(this::startClient, "kanade-start").start();
        return START_STICKY;
    }

    private void startClient() {
        try {
            Map<String, String> cfg = new Store(this).load();
            String link = cfg.getOrDefault("link", "").trim();
            KanadeServer server = null;
            if (link.isEmpty()) {
                int port = parsePort(cfg.getOrDefault("port", "443"));
                String sni = cfg.getOrDefault("sni", "").trim();
                server = new KanadeServer(
                        cfg.getOrDefault("server", "").trim(),
                        cfg.getOrDefault("username", "").trim(),
                        cfg.getOrDefault("password", ""),
                        port, null, sni.isEmpty() ? null : sni, null);
            }
            KanadeClient.setLog(KanadeLogLevel.INFO,
                    (level, message) -> log(level + " " + message));
            // Upstream 0.4.1-beta: Android does not tell apps how much memory is
            // too much, so set at least a connection cap and an idle timeout
            // (upstream Android example: 200 connections, 10 minutes idle).
            // The memory limit caps the whole process, so it stays unset (0).
            KanadeLimits limits = new KanadeLimits(200, 10 * 60_000L, 0);
            KanadeConfig config = new KanadeConfig(server,
                    List.of(new KanadeSocks5(1080, "127.0.0.1", null, null)),
                    Collections.emptyList(), Collections.emptyList(),
                    null, link.isEmpty() ? null : link, null, null, limits);
            log("正在连接服务器（最长 15 秒）…");
            client = KanadeClient.start(config, 15000);
            running = true;
            status = "运行中，SOCKS5 127.0.0.1:" + client.socks5Port(0);
            log(status + "，库版本 " + KanadeClient.getVersion() + "，连接上限 200，空闲超时 10 分钟");
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.notify(1, notification(status));
        } catch (KanadeException e) {
            running = false;
            status = "连接失败：" + e.getError() + " " + e.getMessage();
            log(status);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        } catch (Exception e) {
            running = false;
            status = "启动失败：" + e.getMessage();
            log(status);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
        Runnable r = listener;
        if (r != null) r.run();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        KanadeClient c = client;
        if (c == null) return;
        long quietMillis;
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            quietMillis = 0;
        } else if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            quietMillis = 60_000;
        } else {
            return;
        }
        // release() blocks until the memory is free; keep it off this thread.
        new Thread(() -> {
            try {
                int closed = c.release(quietMillis);
                if (closed > 0) log("系统回收内存，已释放 " + closed + " 条连接");
            } catch (Exception ignored) { }
        }, "kanade-release").start();
    }

    private synchronized void stopClient() {
        if (client != null) {
            try { client.close(); } catch (Exception ignored) { }
            client = null;
        }
        running = false;
        status = "未运行";
        log("已停止");
        Runnable r = listener;
        if (r != null) r.run();
    }

    private static int parsePort(String s) {
        try {
            int p = Integer.parseInt(s.trim());
            return (p >= 1 && p <= 65535) ? p : 443;
        } catch (Exception e) { return 443; }
    }

    private Notification notification(String text) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "kanade", "Kanade", NotificationManager.IMPORTANCE_LOW));
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, "kanade")
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentTitle("Kanade 实验版")
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }
}
