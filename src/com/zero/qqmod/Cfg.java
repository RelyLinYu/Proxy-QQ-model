package com.zero.qqmod;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;

/**
 * 配置存到宿主（QQ）自己的私有 SharedPreferences 里。
 * 这样模块进程内读写和界面里读写是同一份，不需要 XSharedPreferences，
 * 也不需要跨进程文件权限。
 */
public final class Cfg {

    private static SharedPreferences sp;
    private static Context appCtx;
    private static boolean bridgeRegistered;
    private static Boolean ballOverride;
    private static final String ACTION_CONFIG = "com.zero.qqmod.CONFIG_CHANGED";
    private static final String[] SNAPSHOT_VALUE_KEYS = {
            "image_controller_fixed", "image_controller_direct", "image_controller_px",
            "repeat_trigger", "repeat_icon_b64", "translator_marker", "translator_language",
            "bubble_redirect", "bubble_favorites", "auto_fire_groups", "auto_fire_time", "auto_fire_message",
            "auto_group_clock_groups", "ui_light_theme", "pb_custom_templates",
            "compat_fingerprint", "compat_report", "compat_restart_required",
            "safe_mode_next", "safe_mode_active", "startup_incomplete", "startup_incomplete_count"
    };

    public static void init(Context ctx) {
        if (sp == null && ctx != null) {
            appCtx = ctx.getApplicationContext();
            sp = appCtx.getSharedPreferences("zero_cfg", Context.MODE_PRIVATE);
        }
        Ui.applyTheme("1".equals(value("ui_light_theme", "0")));
    }

    public static Context ctx() {
        return appCtx;
    }

    public static boolean on(String id) {
        return sp != null && sp.getBoolean("f_" + id, false);
    }

    public static void setOn(String id, boolean v) {
        // 主功能开关必须先同步落盘。设置页和 QQ 进程可能紧接着互相广播/读取，
        // apply() 的异步窗口会让旧值短暂复活，图片控制器表现为明明关闭却又拦截选图。
        if (sp != null) sp.edit().putBoolean("f_" + id, v)
                .putLong("config_updated_at", System.currentTimeMillis()).commit();
        sendChange("on", id, String.valueOf(v));
        // 泡泡菜单运行在 QQ 进程，sendChange 不会绕一圈广播回来；直接通知当前
        // 页面重绑可见条目，让所有无需重启的功能立即读取新开关。
        if ("com.tencent.mobileqq".equals(appCtx == null ? "" : appCtx.getPackageName()))
            Hooks.onFeatureToggle(id);
        if ("auto_fire".equals(id) && "com.tencent.mobileqq".equals(
                appCtx == null ? "" : appCtx.getPackageName())) AutoFire.reschedule();
        if ("auto_group_clock".equals(id) && "com.tencent.mobileqq".equals(
                appCtx == null ? "" : appCtx.getPackageName())) {
            AutoGroupClockIn.reschedule();
            if (v) AutoGroupClockIn.fallbackNow();
        }
        if ("bubble_redirect".equals(id) && "com.tencent.mobileqq".equals(
                appCtx == null ? "" : appCtx.getPackageName()))
            BubbleRedirect.onConfigChanged(id);
    }

    public static boolean pinned(String id) {
        return sp != null && sp.getBoolean("s_" + id, false);
    }

    public static void setPinned(String id, boolean v) {
        if (sp != null) sp.edit().putBoolean("s_" + id, v)
                .putLong("config_updated_at", System.currentTimeMillis()).commit();
        sendChange("pin", id, String.valueOf(v));
    }

    public static boolean ballEnabled() {
        return ballOverride != null ? ballOverride.booleanValue()
                : sp != null && sp.getBoolean("menu_ball_enabled", false);
    }

    public static void setBallEnabled(boolean value) {
        ballOverride = value;
        if (sp != null) sp.edit().putBoolean("menu_ball_enabled", value)
                .putLong("config_updated_at", System.currentTimeMillis()).commit();
        if (appCtx != null) {
            Intent intent = new Intent("com.zero.qqmod.BALL_STATE");
            intent.setPackage("com.tencent.mobileqq");
            intent.putExtra("enabled", value);
            appCtx.sendBroadcast(intent);
        }
    }

    public static boolean bubbleEnabled() {
        return sp != null && sp.getBoolean("menu_bubble_enabled", false);
    }

    public static void setBubbleEnabled(boolean value) {
        if (sp != null) sp.edit().putBoolean("menu_bubble_enabled", value)
                .putLong("config_updated_at", System.currentTimeMillis()).commit();
    }

    public static boolean inBall(String id) {
        // 兼容旧版星标：首次升级时，已收藏的功能继续出现在悬浮球菜单。
        return sp != null && sp.getBoolean("ball_" + id, pinned(id));
    }

    public static void setInBall(String id, boolean value) {
        if (sp != null) sp.edit().putBoolean("ball_" + id, value)
                .putLong("config_updated_at", System.currentTimeMillis()).commit();
        sendChange("ball", id, String.valueOf(value));
    }

    public static boolean inBubble(String id) {
        return sp != null && sp.getBoolean("bubble_" + id, false);
    }

    public static void setInBubble(String id, boolean value) {
        if (sp != null) sp.edit().putBoolean("bubble_" + id, value)
                .putLong("config_updated_at", System.currentTimeMillis()).commit();
        sendChange("bubble", id, String.valueOf(value));
    }

    public static void clearMenu(boolean bubble) {
        if (sp == null) return;
        SharedPreferences.Editor editor = sp.edit();
        for (Feature feature : Features.ALL)
            editor.putBoolean((bubble ? "bubble_" : "ball_") + feature.id, false);
        editor.putLong("config_updated_at", System.currentTimeMillis()).commit();
    }

    public static String value(String id, String def) {
        return sp == null ? def : sp.getString("v_" + id, def);
    }

    public static int valueInt(String id, int def) {
        String s = value(id, null);
        if (s == null) return def;
        try {
            return Integer.parseInt(s);
        } catch (Throwable t) {
            return def;
        }
    }

    public static void setValue(String id, String v) {
        if (sp != null) sp.edit().putString("v_" + id, v)
                .putLong("config_updated_at", System.currentTimeMillis()).commit();
        sendChange("value", id, v);
        if (id != null && id.startsWith("auto_fire") && "com.tencent.mobileqq".equals(
                appCtx == null ? "" : appCtx.getPackageName())) AutoFire.reschedule();
        if ("bubble_redirect".equals(id) && "com.tencent.mobileqq".equals(
                appCtx == null ? "" : appCtx.getPackageName()))
            BubbleRedirect.onConfigChanged(id);
    }

    /** QQ 进程注册接收器，接住独立全屏设置页发回来的配置变化。 */
    public static void registerBridge(Context context) {
        if (bridgeRegistered || context == null
                || !"com.tencent.mobileqq".equals(context.getPackageName())) return;
        bridgeRegistered = true;
        android.content.BroadcastReceiver receiver = new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                if ("com.zero.qqmod.BALL_STATE".equals(intent.getAction())) {
                    ballOverride = intent.getBooleanExtra("enabled", false);
                    if (!ballOverride.booleanValue()) BallView.detach();
                    else {
                        android.app.Activity activity = Hooks.lastActivity();
                        if (activity != null) BallView.attach(activity);
                    }
                    return;
                }
                if (!ACTION_CONFIG.equals(intent.getAction()) || sp == null) return;
                String kind = intent.getStringExtra("kind");
                String id = intent.getStringExtra("id");
                String value = intent.getStringExtra("value");
                if (id == null) return;
                SharedPreferences.Editor editor = sp.edit();
                if ("on".equals(kind)) editor.putBoolean("f_" + id, Boolean.parseBoolean(value));
                else if ("pin".equals(kind)) editor.putBoolean("s_" + id, Boolean.parseBoolean(value));
                else if ("ball".equals(kind)) editor.putBoolean("ball_" + id, Boolean.parseBoolean(value));
                else if ("bubble".equals(kind)) editor.putBoolean("bubble_" + id, Boolean.parseBoolean(value));
                else if ("value".equals(kind)) editor.putString("v_" + id, value);
                else return;
                editor.putLong("config_updated_at", System.currentTimeMillis()).commit();
                if ("auto_fire".equals(id) || id.startsWith("auto_fire_"))
                    AutoFire.reschedule();
                if ("auto_group_clock".equals(id) || id.startsWith("auto_group_clock_"))
                    { AutoGroupClockIn.reschedule(); AutoGroupClockIn.fallbackNow(); }
                if ("value".equals(kind) && "repeat_icon_b64".equals(id))
                    Hooks.refreshRepeatIcons();
                if ("bubble_redirect".equals(id)) BubbleRedirect.onConfigChanged(id);
                if ("on".equals(kind)) Hooks.onFeatureToggle(id);
            }
        };
        IntentFilter filter = new IntentFilter(ACTION_CONFIG);
        filter.addAction("com.zero.qqmod.BALL_STATE");
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.getApplicationContext().registerReceiver(
                    receiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            context.getApplicationContext().registerReceiver(receiver, filter);
        }
    }

    /** 把 QQ 当前配置附到启动 Intent，供 Zero 独立 Activity 初始化。 */
    public static void putSnapshot(Intent intent) {
        if (intent == null) return;
        intent.putExtra("config_updated_at", sp == null ? 0L
                : sp.getLong("config_updated_at", 0L));
        for (Feature f : Features.ALL) {
            intent.putExtra("on_" + f.id, on(f.id));
            intent.putExtra("pin_" + f.id, pinned(f.id));
            intent.putExtra("ball_" + f.id, inBall(f.id));
            intent.putExtra("bubble_" + f.id, inBubble(f.id));
            intent.putExtra("value_" + f.id, value(f.id, f.pDefault));
        }
        for (String key : SNAPSHOT_VALUE_KEYS)
            intent.putExtra("custom_" + key, value(key, ""));
    }

    /** 独立 Activity 使用 QQ 传来的快照刷新自己的 UI 数据。 */
    public static void applySnapshot(Intent intent) {
        if (intent == null || sp == null) return;
        long incoming = intent.getLongExtra("config_updated_at", 0L);
        long local = sp.getLong("config_updated_at", 0L);
        // Intent 来自当前 QQ 进程；它才是实际 Hook 使用的配置。模块设置页本地
        // 副本的时间戳不能阻止同步，否则覆盖安装或重启后会随机显示旧开关。
        SharedPreferences.Editor editor = sp.edit();
        for (Feature f : Features.ALL) {
            if (intent.hasExtra("on_" + f.id))
                editor.putBoolean("f_" + f.id, intent.getBooleanExtra("on_" + f.id, false));
            if (intent.hasExtra("pin_" + f.id))
                editor.putBoolean("s_" + f.id, intent.getBooleanExtra("pin_" + f.id, false));
            if (intent.hasExtra("ball_" + f.id))
                editor.putBoolean("ball_" + f.id, intent.getBooleanExtra("ball_" + f.id, false));
            if (intent.hasExtra("bubble_" + f.id))
                editor.putBoolean("bubble_" + f.id, intent.getBooleanExtra("bubble_" + f.id, false));
            if (intent.hasExtra("value_" + f.id))
                editor.putString("v_" + f.id, intent.getStringExtra("value_" + f.id));
        }
        for (String key : SNAPSHOT_VALUE_KEYS)
            if (intent.hasExtra("custom_" + key))
                editor.putString("v_" + key, intent.getStringExtra("custom_" + key));
        editor.putLong("config_updated_at", incoming > 0L ? incoming : local).commit();
    }

    private static void sendChange(String kind, String id, String value) {
        if (appCtx == null || "com.tencent.mobileqq".equals(appCtx.getPackageName())) return;
        Intent intent = new Intent(ACTION_CONFIG);
        intent.setPackage("com.tencent.mobileqq");
        intent.putExtra("kind", kind);
        intent.putExtra("id", id);
        intent.putExtra("value", value);
        appCtx.sendBroadcast(intent);
    }

    public static int enabledCount() {
        int n = 0;
        for (Feature f : Features.ALL)
            if (!"group_shortcut".equals(f.id) && !"ark_builder".equals(f.id)
                    && !"auto_play_video".equals(f.id) && on(f.id)) n++;
        return n;
    }

    public static int pinnedCount() {
        int n = 0;
        for (Feature f : Features.ALL) if (pinned(f.id)) n++;
        return n;
    }

    private Cfg() {
    }
}
