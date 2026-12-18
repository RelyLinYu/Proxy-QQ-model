package com.zero.qqmod;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** CommunityFeature 0.4.4 中与 QQ 9.3.15 对应的独立功能。 */
final class MediaFeatures {
    private static final Pattern APK1 = Pattern.compile(
            "(?i)^(.*)\\.apk((?:\\s*\\(\\d+\\))*)(\\.\\d+)(\\.rename)?$");

    static void install(final ClassLoader cl) {
        hookApk1(cl);
        hookHomePullDown(cl);
        hookForceSpeaker(cl);
        AutoGroupClockIn.init(cl);
    }

    static void convertVideoToBubble(ClassLoader cl, List elements) throws Throwable {
        if (!Cfg.on("video_to_bubble") || elements == null || elements.isEmpty()) return;
        Object original = null, video = null; String path = null;
        for (Object element : elements) {
            if (element == null) continue;
            try {
                Object value = element.getClass().getField("videoElement").get(element);
                if (value == null) continue;
                Object p = value.getClass().getField("filePath").get(value);
                if (p instanceof String && ((String) p).trim().length() > 0) {
                    original = element; video = value; path = (String) p; break;
                }
            } catch (Throwable ignored) { }
        }
        if (original == null || path == null) return;
        Object bubble = createBubbleVideo(cl, path);
        if (bubble == null) return;
        // CommunityFeature 同样保留原 VideoElement，上传流程仍由 QQ 自己处理。
        setField(bubble, "videoElement", video);
        elements.remove(original);
        elements.add(0, bubble);
    }

    private static Object createBubbleVideo(ClassLoader cl, String source) throws Throwable {
        File file = new File(source);
        if (!file.isFile()) return null;
        Class<?> wrapper = cl.loadClass("com.tencent.qqnt.kernel.nativeinterface.QQNTWrapperUtil$CppProxy");
        String md5 = String.valueOf(callStatic(wrapper, "genFileMd5Hex", source));
        if (md5.length() == 0 || "null".equals(md5)) return null;
        Object kernel = kernelMsgService(cl);
        if (kernel == null) return null;
        Class<?> pathInfo = cl.loadClass("com.tencent.qqnt.kernel.nativeinterface.RichMediaFilePathInfo");
        Object videoInfo = newPathInfo(pathInfo, 5, 2, md5, file.getName(), 1);
        String videoPath = String.valueOf(callNamed(kernel, "getRichMediaFilePathForMobileQQSend", videoInfo));
        if (videoPath.length() == 0 || "null".equals(videoPath)) return null;
        File target = new File(videoPath);
        if (!target.isFile()) {
            File parent = target.getParentFile(); if (parent != null) parent.mkdirs();
            Object copied = callStatic(wrapper, "copyFile", source, videoPath);
            if (copied instanceof Boolean && !((Boolean) copied)) return null;
        }
        Object thumbInfo = newPathInfo(pathInfo, 5, 1, md5, file.getName(), 2);
        String thumbPath = String.valueOf(callNamed(kernel, "getRichMediaFilePathForMobileQQSend", thumbInfo));
        int width = 720, height = 720, seconds = 91;
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(source);
            String duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (duration != null) seconds = Math.max(1, (int) (Long.parseLong(duration) / 1000L));
            if (thumbPath != null && thumbPath.length() > 0 && !"null".equals(thumbPath)) {
                File thumb = new File(thumbPath);
                if (!thumb.isFile()) {
                    Bitmap frame = retriever.getFrameAtTime();
                    if (frame != null) {
                        File parent = thumb.getParentFile(); if (parent != null) parent.mkdirs();
                        FileOutputStream out = new FileOutputStream(thumb);
                        try { frame.compress(Bitmap.CompressFormat.JPEG, 60, out); } finally { out.close(); }
                    }
                }
                BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(thumbPath, options);
                if (options.outWidth > 0) width = options.outWidth;
                if (options.outHeight > 0) height = options.outHeight;
            }
        } finally { try { retriever.release(); } catch (Throwable ignored) { } }
        Class<?> filterClass = cl.loadClass("com.tencent.qqnt.kernel.nativeinterface.FilterMsgElement");
        Object filter = filterClass.getDeclaredConstructor().newInstance();
        setField(filter, "filePath", videoPath); setField(filter, "videoMd5", md5);
        setField(filter, "fileSize", target.length()); setField(filter, "fileName", file.getName());
        setField(filter, "fileFormat", 2); setField(filter, "busiType", 1);
        setField(filter, "subBusiType", 1); setField(filter, "fileTime", seconds);
        setField(filter, "thumbWidth", width); setField(filter, "thumbHeight", height);
        setField(filter, "original", true); setField(filter, "videoFrom", 1);
        if (thumbPath != null && new File(thumbPath).isFile()) {
            setField(filter, "thumbMd5", String.valueOf(callStatic(wrapper, "genFileMd5Hex", thumbPath)));
            setField(filter, "thumbSize", (int) new File(thumbPath).length());
            HashMap<Integer, String> paths = new HashMap<Integer, String>(); paths.put(0, thumbPath);
            setField(filter, "thumbPath", paths);
        }
        Object msg = cl.loadClass("com.tencent.qqnt.kernel.nativeinterface.MsgElement")
                .getDeclaredConstructor().newInstance();
        setField(msg, "elementType", 49); setField(msg, "filterMsgElement", filter);
        return msg;
    }

    private static Object newPathInfo(Class<?> cls, int a, int b, String md5, String name, int e)
            throws Throwable {
        for (Constructor<?> c : cls.getDeclaredConstructors()) {
            Class<?>[] t = c.getParameterTypes(); if (t.length != 9) continue;
            c.setAccessible(true); return c.newInstance(a, b, md5, name, e, 0, null, "", true);
        }
        throw new NoSuchMethodException("RichMediaFilePathInfo(9)");
    }

    private static Object kernelMsgService(ClassLoader cl) throws Throwable {
        Object mobile = cl.loadClass("mqq.app.MobileQQ").getMethod("getMobileQQ").invoke(null);
        Object runtime = mobile.getClass().getMethod("peekAppRuntime").invoke(mobile);
        Class<?> api = cl.loadClass("com.tencent.qqnt.kernel.api.IKernelService");
        Object kernel = runtime.getClass().getMethod("getRuntimeService", Class.class, String.class)
                .invoke(runtime, api, "");
        return callNamed(kernel, "getMsgService");
    }

    private static void hookApk1(ClassLoader cl) {
        String[] names = {"com.tencent.mobileqq.filemanager.api.impl.FileUtilImpl",
                "com.tencent.mobileqq.utils.FileUtils"};
        for (String name : names) try {
            Class<?> c = cl.loadClass(name);
            for (Method m : c.getDeclaredMethods()) if ("getExtension".equals(m.getName())
                    && m.getReturnType() == String.class && m.getParameterTypes().length == 1
                    && m.getParameterTypes()[0] == String.class) {
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("apk1_as_apk") || !(p.args[0] instanceof String)) return;
                        Matcher matcher = APK1.matcher((String) p.args[0]);
                        if (matcher.matches()) p.setResult(matcher.group(4) == null ? ".apk" : ".apk.rename");
                    }
                });
            }
        } catch (Throwable t) { Hooks.dbg("APK.1 路径失败: " + name + " / " + t); }
    }

    private static void hookHomePullDown(ClassLoader cl) {
        try {
            Class<?> c = cl.loadClass("com.qqnt.widget.smartrefreshlayout.header.TwoLevelHeader");
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (m.getReturnType() == void.class && t.length == 5 && t[0] == boolean.class
                        && t[1] == float.class && t[2] == int.class && t[3] == int.class && t[4] == int.class)
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            if (Cfg.on("disable_home_pull_down") && p.args[1] instanceof Float
                                    && ((Float) p.args[1]) > 1f) p.args[1] = 1f;
                        }
                    });
            }
        } catch (Throwable t) { Hooks.dbg("禁止首页二楼 Header 路径失败: " + t); }
        try {
            Class<?> c = cl.loadClass("com.tencent.mobileqq.mini.entry.expDesktop.part.MiniAppExpDesktopPartHost");
            for (Method m : c.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (m.getReturnType() == void.class && t.length == 1 && t[0] == float.class
                        && ("onHeaderShowProgress".equals(m.getName()) || countFloatVoid(c) == 1))
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            if (Cfg.on("disable_home_pull_down")) p.args[0] = 0f;
                        }
                    });
            }
        } catch (Throwable t) { Hooks.dbg("禁止首页二楼桌面路径失败: " + t); }
    }

    private static int countFloatVoid(Class<?> c) {
        int n = 0; for (Method m : c.getDeclaredMethods()) { Class<?>[] t=m.getParameterTypes();
            if(m.getReturnType()==void.class&&t.length==1&&t[0]==float.class)n++; } return n;
    }

    private static void hookForceSpeaker(ClassLoader cl) {
        try {
            // 只在 QQ 语音播放器完成初始化后切路由。全局拦截 AudioManager/MediaPlayer
            // 会波及录音按键的提示音与通话，是上一版按住说话异常的原因。
            Class<?> base = cl.loadClass("com.tencent.mobileqq.qqaudio.audioplayer.AudioPlayerBase");
            for (Method m : base.getDeclaredMethods()) if (m.getParameterTypes().length == 0
                    && m.getReturnType() == void.class) {
                Class<?>[] ex=m.getExceptionTypes(); if(ex.length!=1||ex[0]!=java.io.IOException.class)continue;
                XposedBridge.hookMethod(m,new XC_MethodHook(){
                    @Override protected void afterHookedMethod(MethodHookParam p){
                        if(!Cfg.on("force_speaker"))return;
                        android.app.Activity a=Hooks.lastActivity(); if(a==null)return;
                        AudioManager am=(AudioManager)a.getSystemService(android.content.Context.AUDIO_SERVICE);
                        if(am!=null){am.setMode(AudioManager.MODE_NORMAL);am.setSpeakerphoneOn(true);}
                    }});
            }
        } catch (Throwable t) { Hooks.dbg("强制免提安装部分失败: " + t); }
    }

    private static Object callStatic(Class<?> c, String name, Object... args) throws Throwable {
        for (Method m : c.getDeclaredMethods()) if (Modifier.isStatic(m.getModifiers())
                && name.equals(m.getName()) && m.getParameterTypes().length == args.length) {
            m.setAccessible(true); return m.invoke(null, args);
        } throw new NoSuchMethodException(c.getName()+"#"+name);
    }
    static Object callNamed(Object o, String name, Object... args) throws Throwable {
        for (Method m : o.getClass().getMethods()) if (name.equals(m.getName())
                && m.getParameterTypes().length == args.length) { m.setAccessible(true); return m.invoke(o,args); }
        for (Method m : o.getClass().getDeclaredMethods()) if (name.equals(m.getName())
                && m.getParameterTypes().length == args.length) { m.setAccessible(true); return m.invoke(o,args); }
        throw new NoSuchMethodException(o.getClass().getName()+"#"+name);
    }
    static void setField(Object o, String name, Object value) throws Throwable {
        Field f=o.getClass().getField(name); f.setAccessible(true);
        Class<?> t=f.getType(); if(value instanceof Number){Number n=(Number)value;
            if(t==int.class)value=n.intValue(); else if(t==long.class)value=n.longValue();
            else if(t==short.class)value=n.shortValue(); else if(t==byte.class)value=n.byteValue();}
        f.set(o,value);
    }
    private MediaFeatures() { }
}
