package de.robv.android.xposed;

/**
 * 编译期 API stub：仅用于 javac 通过。
 * 运行时这些类由 Xposed 框架（FPA 的 xp89/xp100/xp101 兼容层）提供，
 * 本文件对应的 class 不会被打进模块 APK。
 */
public interface IXposedHookLoadPackage {
    void handleLoadPackage(de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam lpparam) throws Throwable;
}
