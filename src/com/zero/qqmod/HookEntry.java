package com.zero.qqmod;

import android.app.Activity;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {

    private static final String QQ = "com.tencent.mobileqq";
    private static final String BUILD = "1.1.2-tinker-loader";
    private static de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam savedLpparam;
    private static ClassLoader hostClassLoader;
    private static boolean hooksInstalled = false;

    @Override
    public void handleLoadPackage(LoadPackageParam lp) {
        // 最先打一条，方便判断模块到底有没有被框架加载起来
        XposedBridge.log("[Zero] build=" + BUILD + " handleLoadPackage pkg="
                + lp.packageName + " proc=" + lp.processName);

        if (!QQ.equals(lp.packageName)) return;

        XposedBridge.log("[Zero] 已挂载 process=" + lp.processName);
        savedLpparam = lp;
        hostClassLoader = lp.classLoader;
        captureTinkerClassLoader(lp.classLoader);

        // 尽早拿到 Context 并装功能 hook：
        // attachBaseContext 定义在 ContextWrapper 上（Application 里 hook 不到），
        // 所以改挂 Instrumentation.callApplicationOnCreate，拿到 Application 当 Context。
        try {
            de.robv.android.xposed.XposedHelpers.findAndHookMethod(
                    android.app.Instrumentation.class, "callApplicationOnCreate",
                    android.app.Application.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (param.args != null && param.args.length > 0
                                        && param.args[0] instanceof android.content.Context) {
                                    Cfg.init((android.content.Context) param.args[0]);
                                    Cfg.registerBridge((android.content.Context) param.args[0]);
                                    boolean safe=Compatibility.prepare((android.content.Context)param.args[0]);
                                    Hooks.dbg((android.content.Context) param.args[0],
                                            "Zero v" + moduleVersion() + " 已加载，process="
                                                    + android.app.Application.getProcessName());
                                }
                                if(!Compatibility.safeActive())installHooksOnce();
                            } catch (Throwable t) {
                                XposedBridge.log("[Zero] Application 时机安装失败: " + t);
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log("[Zero] hook callApplicationOnCreate 失败: " + t);
        }

        try {
            hookResume();
        } catch (Throwable t) {
            XposedBridge.log("[Zero] hookResume 失败: " + t);
        }
    }

    /**
     * 直接读已安装的模块包版本。FPA 会按包名加载磁盘上的 APK，
     * 日志里带真实版本号才能确认这一轮装的包确实被加载，而不是旧缓存。
     */
    private static String moduleVersion() {
        try {
            android.content.Context c = Cfg.ctx();
            if (c != null) {
                android.content.pm.PackageInfo info = c.getPackageManager()
                        .getPackageInfo("com.zero.qqmod", 0);
                return info.versionName + "(" + info.versionCode + ")";
            }
        } catch (Throwable ignored) {
        }
        return BUILD;
    }

    /** 功能 hook 只装一次，配置就绪后调用。 */
    static void installHooksOnce() {
        if (hooksInstalled || savedLpparam == null) return;
        hooksInstalled = true;
        try {
            Hooks.install(savedLpparam, hostClassLoader);
        } catch (Throwable t) {
            XposedBridge.log("[Zero] Hooks.install 失败: " + t);
        }
    }

    /**
     * QQ 9.3.15 会在 QFixApplicationImplProxy.attachBaseContext 期间创建热更新
     * DelegateLastClassLoader。聊天组件由这份 Loader 加载；使用 FPA 最初给出的
     * PathClassLoader 会 Hook 到基础 APK 中不会执行的同名类。捕获流程与 社区实现 一致。
     */
    private static void captureTinkerClassLoader(ClassLoader initialLoader) {
        try {
            Class<?> proxy = initialLoader.loadClass(
                    "com.tencent.common.app.QFixApplicationImplProxy");
            java.lang.reflect.Method attach = proxy.getDeclaredMethod(
                    "attachBaseContext", android.content.Context.class);
            final java.util.List<XC_MethodHook.Unhook> constructorHooks =
                    new java.util.ArrayList<XC_MethodHook.Unhook>();
            XposedBridge.hookMethod(attach, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    for (java.lang.reflect.Constructor<?> constructor
                            : dalvik.system.BaseDexClassLoader.class.getDeclaredConstructors()) {
                        constructorHooks.add(XposedBridge.hookMethod(constructor, new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam p) {
                                if (!(p.thisObject instanceof ClassLoader)) return;
                                ClassLoader loader = (ClassLoader) p.thisObject;
                                String desc = String.valueOf(loader);
                                if ((desc.contains("com.tencent.")
                                        || desc.contains("TinkerClassLoader")
                                        || desc.contains("DelegateLastClassLoader"))
                                        && !desc.contains("com.zero.qqmod")) {
                                    hostClassLoader = loader;
                                    XposedBridge.log("[Zero] 捕获到 QQ 热更 ClassLoader: " + desc);
                                }
                            }
                        }));
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    for (XC_MethodHook.Unhook unhook : constructorHooks) {
                        try { unhook.unhook(); } catch (Throwable ignored) { }
                    }
                    constructorHooks.clear();
                    if (hostClassLoader == initialLoader && param.args != null
                            && param.args.length > 0 && param.args[0] instanceof android.content.Context) {
                        ClassLoader contextLoader = ((android.content.Context) param.args[0]).getClassLoader();
                        if (contextLoader != null) hostClassLoader = contextLoader;
                    }
                    XposedBridge.log("[Zero] 最终宿主 ClassLoader: " + hostClassLoader);
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("[Zero] 热更 ClassLoader 捕获安装失败，使用初始 Loader: " + t);
        }
    }

    /** 监听 Activity 恢复，用于记录当前页面并注入设置入口。 */
    private void hookResume() {
        HostImagePicker.install();
        // 1) 桥接到 Instrumentation：所有 Activity 恢复都会经过这里，不受 onResume 是否重写影响
        try {
            de.robv.android.xposed.XposedHelpers.findAndHookMethod(
                    android.app.Instrumentation.class, "callActivityOnResume",
                    Activity.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            onActivityShown(param.args != null && param.args.length > 0
                                    ? param.args[0] : null);
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log("[Zero] Instrumentation hook 失败: " + t);
        }

        // 2) 兜底：直接 hook Activity.onResume（覆盖没有重写的界面）
        XposedBridge.hookAllMethods(Activity.class, "onResume", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                onActivityShown(param.thisObject);
            }
        });

        // Zero 弹层没有进入 Android Activity 返回栈，必须在 QQ 处理返回前先关闭它。
        XposedBridge.hookAllMethods(Activity.class, "onBackPressed", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.thisObject instanceof Activity
                        && Panel.closeTopOverlay((Activity) param.thisObject)) {
                    param.setResult(null);
                }
            }
        });
    }

    private void onActivityShown(Object o) {
        try {
            if (!(o instanceof Activity)) return;
            Activity a = (Activity) o;
            if (!QQ.equals(a.getPackageName())) return;
            if (a.isFinishing()) return;
            Cfg.init(a);
            Hooks.setLastActivity(a);
            Hooks.refreshHeaderAnonymize(a);
            Compatibility.markHealthy();

            // 配置要拿到 Context 才能读，所以功能 hook 推迟到第一个 Activity 起来之后再装
            if(!Compatibility.safeActive())installHooksOnce();

            if (Cfg.ballEnabled()) BallView.attach(a); else BallView.detach();
            // 设置页使用 QQ 自己的 Adapter 配置对象插入原生行，不是浮层。
            Hooks.tryInsertNativeForActivity(a);
        } catch (Throwable ignored) {
        }
    }
}
