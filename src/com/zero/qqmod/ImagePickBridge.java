package com.zero.qqmod;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.UUID;

/** QQ 进程与 Proxy 独立选图页之间的结果桥。 */
final class ImagePickBridge {
    interface Done { void done(boolean ok, String value); }

    static final String ACTION_RESULT = "com.zero.qqmod.PICK_IMAGE_RESULT";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean receiverInstalled;
    private static String pendingToken;
    private static String pendingKey;
    private static Done pendingDone;

    static synchronized void pickFile(Activity activity, String key, Done done) {
        Context app = Cfg.ctx();
        if (app == null || activity == null || activity.isFinishing()) {
            if (done != null) done.done(false, null);
            return;
        }
        installReceiver(app);
        pendingToken = UUID.randomUUID().toString();
        pendingKey = key;
        pendingDone = done;
        try {
            Intent launch = new Intent().setClassName("com.zero.qqmod",
                    "com.zero.qqmod.ImagePickActivity");
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            launch.putExtra("token", pendingToken);
            launch.putExtra("key", key);
            app.startActivity(launch);
        } catch (Throwable error) {
            Hooks.dbg("打开 Proxy 系统选图页失败: " + error);
            pendingToken = null;
            pendingKey = null;
            pendingDone = null;
            Toast.makeText(app, "无法打开系统相册", Toast.LENGTH_SHORT).show();
            finish(done, false, null);
        }
    }

    private static synchronized void installReceiver(Context app) {
        if (receiverInstalled) return;
        receiverInstalled = true;
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                final String token = intent.getStringExtra("token");
                final String key;
                final Done done;
                synchronized (ImagePickBridge.class) {
                    if (pendingToken == null || !pendingToken.equals(token)) return;
                    key = pendingKey;
                    done = pendingDone;
                    pendingToken = null;
                    pendingKey = null;
                    pendingDone = null;
                }
                if (!intent.getBooleanExtra("ok", false)) {
                    finish(done, false, null);
                    return;
                }
                String raw = intent.getStringExtra("uri");
                if (raw == null || raw.length() == 0) {
                    finish(done, false, null);
                    return;
                }
                final Uri uri = Uri.parse(raw);
                final Context appContext = app;
                new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            String path = copyToPrivate(appContext, uri, key);
                            finish(done, true, path);
                        } catch (Throwable error) {
                            Hooks.dbg("读取系统相册结果失败: " + error);
                            finish(done, false, null);
                        }
                    }
                }, "Proxy-ReadPickedImage").start();
            }
        };
        IntentFilter filter = new IntentFilter(ACTION_RESULT);
        if (Build.VERSION.SDK_INT >= 33)
            app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        else
            app.registerReceiver(receiver, filter);
    }

    private static String copyToPrivate(Context app, Uri uri, String key) throws Exception {
        File dir = new File(app.getFilesDir(), "zero_bubble_previews");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("mkdir failed");
        String safe = key == null ? "" : key.replaceAll("[^A-Za-z0-9._-]", "_");
        if (safe.length() == 0) safe = "preview_" + System.currentTimeMillis();
        File target = new File(dir, safe + ".jpg");
        File temp = new File(dir, safe + ".tmp");
        InputStream in = app.getContentResolver().openInputStream(uri);
        if (in == null) throw new IllegalStateException("input null");
        FileOutputStream out = new FileOutputStream(temp);
        try {
            byte[] buffer = new byte[16384];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        } finally {
            try { in.close(); } finally { out.close(); }
        }
        if (target.exists() && !target.delete()) throw new IllegalStateException("replace failed");
        if (!temp.renameTo(target)) throw new IllegalStateException("rename failed");
        return target.getAbsolutePath();
    }

    private static void finish(final Done done, final boolean ok, final String value) {
        if (done == null) return;
        MAIN.post(new Runnable() {
            @Override public void run() { done.done(ok, value); }
        });
    }

    private ImagePickBridge() { }
}
