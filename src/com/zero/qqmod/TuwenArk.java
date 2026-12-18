package com.zero.qqmod;

import java.io.ByteArrayOutputStream;

/** 社区实现“获取图文卡”的 QQ 9.3.15 原生 OIDB 实现。 */
final class TuwenArk {
    interface Callback { void done(boolean ok, String message); }

    static void send(final int appId, final String title, final String desc,
                     final String prompt, final String jumpUrl, final String preview,
                     final Callback callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    ClassLoader cl = Hooks.hostClassLoader();
                    if (cl == null || !Hooks.hasCurrentChat())
                        throw new IllegalStateException("请先进入聊天页面");
                    int chatType = Hooks.currentChatType();
                    long target = targetUin(cl, chatType, Hooks.currentPeerUid());
                    byte[] detail = msg(num(1, 1), str(10, empty(title) ? "分享" : title),
                            str(11, desc), str(12, prompt),
                            str(13, empty(jumpUrl) ? "https://qq.com" : jumpUrl),
                            str(14, preview));
                    byte[] main = msg(num(1, appId), num(2, 1), num(3, 0),
                            bytes(5, num(1, chatType - 1)), num(11, target), bytes(12, detail));
                    byte[] route = msg(num(1, chatType - 1), num(2, target));
                    byte[] body = msg(bytes(1, main), bytes(2, route));
                    byte[] request = msg(num(1, 3522), num(2, 34), bytes(4, body),
                            str(6, "android 9.3.15"));
                    sendRaw(cl, "OidbSvc.0xdc2_34", request);
                    finish(callback, true, "图文卡请求已提交");
                } catch (Throwable t) {
                    Hooks.dbg("图文卡发送失败: " + t);
                    finish(callback, false, "发送失败：" + shortError(t));
                }
            }
        }, "Zero-TuwenArk").start();
    }

    private static long targetUin(ClassLoader cl, int chatType, String peer) throws Throwable {
        if (chatType == 2) return Long.parseLong(peer);
        Class<?> route = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
        Class<?> apiType = cl.loadClass("com.tencent.relation.common.api.IRelationNTUinAndUidApi");
        Object api = route.getMethod("api", Class.class).invoke(null, apiType);
        return Long.parseLong(String.valueOf(api.getClass()
                .getMethod("getUinFromUid", String.class).invoke(api, peer)));
    }

    private static void sendRaw(ClassLoader cl, String command, byte[] data) throws Throwable {
        Object mobile = cl.loadClass("mqq.app.MobileQQ").getMethod("getMobileQQ").invoke(null);
        Object runtime = mobile.getClass().getMethod("peekAppRuntime").invoke(mobile);
        String account = String.valueOf(runtime.getClass().getMethod("getCurrentUin").invoke(runtime));
        Class<?> type = cl.loadClass("com.tencent.qphone.base.remote.ToServiceMsg");
        Object message = type.getConstructor(String.class, String.class, String.class)
                .newInstance("mobileqq.service", account, command);
        type.getMethod("putWupBuffer", byte[].class).invoke(message, data);
        type.getMethod("addAttribute", String.class, Object.class)
                .invoke(message, "req_pb_protocol_flag", Boolean.TRUE);
        java.lang.reflect.Method send = null;
        for (Class<?> c = runtime.getClass(); c != null && send == null; c = c.getSuperclass())
            for (java.lang.reflect.Method m : c.getDeclaredMethods())
                if ("sendToService".equals(m.getName()) && m.getParameterTypes().length == 1) { send = m; break; }
        if (send == null) throw new NoSuchMethodException("sendToService");
        send.setAccessible(true); send.invoke(runtime, message);
    }

    private static void finish(final Callback cb, final boolean ok, final String message) {
        android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        main.post(new Runnable() { @Override public void run() { if (cb != null) cb.done(ok, message); } });
    }
    private static boolean empty(String s) { return s == null || s.trim().length() == 0; }
    private static String shortError(Throwable t) {
        String s = t == null ? null : t.getMessage();
        return s == null || s.length() == 0 ? (t == null ? "未知错误" : t.getClass().getSimpleName()) : s;
    }
    private static byte[] msg(byte[]... values) throws Throwable {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] v : values) out.write(v); return out.toByteArray();
    }
    private static byte[] num(int field, long value) throws Throwable {
        ByteArrayOutputStream out = new ByteArrayOutputStream(); write(out, ((long) field) << 3); write(out, value); return out.toByteArray();
    }
    private static byte[] str(int field, String value) throws Throwable { return bytes(field, (value == null ? "" : value).getBytes("UTF-8")); }
    private static byte[] bytes(int field, byte[] value) throws Throwable {
        ByteArrayOutputStream out = new ByteArrayOutputStream(); write(out, (((long) field) << 3) | 2); write(out, value.length); out.write(value); return out.toByteArray();
    }
    private static void write(ByteArrayOutputStream out, long value) {
        while ((value & ~0x7fL) != 0) { out.write(((int) value & 0x7f) | 0x80); value >>>= 7; } out.write((int) value);
    }
    private TuwenArk() { }
}
