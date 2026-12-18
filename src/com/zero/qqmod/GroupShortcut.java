package com.zero.qqmod;

import android.content.Context;
import android.os.Bundle;

/** 社区实现“群快捷栏自定义”2.0 的内置实现。 */
final class GroupShortcut {
    interface Callback { void done(boolean ok, String message); }

    private interface Response { void accept(byte[] data); }

    static void save(final long groupCode, final String appId, final String title,
                     final String icon, final String jump, final String desc,
                     final Callback callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] queryBody = message(varint(1, groupCode), varint(2, 30003),
                            varint(3, 2));
                    byte[] query = message(varint(1, 38665), varint(2, 0), varint(3, 0),
                            bytes(4, queryBody), bytes(6, clientVersion().getBytes("UTF-8")));
                    sendRequest("OidbSvcTrpcTcp.0x9709_0", query, new Response() {
                        @Override public void accept(byte[] response) {
                            try {
                                java.util.List<byte[]> items = existingItems(response);
                                byte[] newItem = message(bytes(1, appId.getBytes("UTF-8")),
                                        varint(3, 6), bytes(4, title.getBytes("UTF-8")),
                                        bytes(5, icon.getBytes("UTF-8")),
                                        bytes(6, desc.getBytes("UTF-8")),
                                        bytes(7, jump.getBytes("UTF-8")));
                                boolean replaced = false;
                                for (int i = 0; i < items.size(); i++) {
                                    if (appId.equals(readString(items.get(i), 1))) {
                                        items.set(i, newItem);
                                        replaced = true;
                                        break;
                                    }
                                }
                                if (!replaced) items.add(newItem);
                                java.util.ArrayList<byte[]> bodyParts = new java.util.ArrayList<byte[]>();
                                bodyParts.add(varint(1, groupCode));
                                for (byte[] item : items) bodyParts.add(bytes(2, item));
                                bodyParts.add(varint(3, 1));
                                byte[] saveBody = message(bodyParts.toArray(new byte[bodyParts.size()][]));
                                byte[] save = message(varint(1, 38668), varint(2, 0), varint(3, 0),
                                        bytes(4, saveBody),
                                        bytes(6, clientVersion().getBytes("UTF-8")));
                                sendRequest("OidbSvcTrpcTcp.0x970c_0", save, new Response() {
                                    @Override public void accept(byte[] data) {
                                        if (data == null) {
                                            finish(callback, false, "保存失败或超时");
                                            return;
                                        }
                                        refresh(groupCode);
                                        finish(callback, true, "快捷栏保存成功");
                                    }
                                });
                            } catch (Throwable t) {
                                Hooks.dbg("群快捷栏组包失败: " + t);
                                finish(callback, false, "保存失败：" + shortError(t));
                            }
                        }
                    });
                } catch (Throwable t) {
                    Hooks.dbg("群快捷栏保存失败: " + t);
                    finish(callback, false, "保存失败：" + shortError(t));
                }
            }
        }, "Zero-GroupShortcut").start();
    }

    private static void finish(Callback callback, boolean ok, String message) {
        if (callback != null) callback.done(ok, message);
    }

    private static String shortError(Throwable t) {
        String text = t == null ? "未知错误" : t.getMessage();
        return text == null || text.length() == 0 ? t.getClass().getSimpleName() : text;
    }

    private static String clientVersion() {
        try {
            Context c = Cfg.ctx();
            String version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            return version == null || version.length() == 0 ? "" : "android " + version;
        } catch (Throwable ignored) { return ""; }
    }

    private static void sendRequest(String command, byte[] body, final Response receiver)
            throws Throwable {
        final Object runtime = appRuntime();
        final ClassLoader cl = runtime.getClass().getClassLoader();
        String account = String.valueOf(runtime.getClass().getMethod("getCurrentUin")
                .invoke(runtime));
        Class<?> serviceType = cl.loadClass("com.tencent.qphone.base.remote.ToServiceMsg");
        Object service = serviceType.getConstructor(String.class, String.class, String.class)
                .newInstance("mobileqq.service", account, command);
        serviceType.getMethod("putWupBuffer", byte[].class).invoke(service, packet(body));

        Class<?> servletType = cl.loadClass("mqq.app.api.impl.SSOEasyServlet");
        Class<?> intentType = cl.loadClass("mqq.app.NewIntent");
        Object intent = intentType.getConstructor(Context.class, Class.class)
                .newInstance(Cfg.ctx(), servletType);
        Class<?> observerType = cl.loadClass("mqq.observer.BusinessObserver");
        Object observer = java.lang.reflect.Proxy.newProxyInstance(cl,
                new Class<?>[]{observerType}, new java.lang.reflect.InvocationHandler() {
                    @Override public Object invoke(Object proxy, java.lang.reflect.Method method,
                                                   Object[] args) {
                        if (args != null && args.length >= 3 && args[1] instanceof Boolean
                                && args[2] instanceof Bundle) {
                            byte[] data = null;
                            try {
                                if (((Boolean) args[1]).booleanValue()) {
                                    Object from = ((Bundle) args[2]).getParcelable("FromServiceMsg");
                                    if (from != null)
                                        data = (byte[]) from.getClass().getMethod("getWupBuffer")
                                                .invoke(from);
                                }
                            } catch (Throwable t) { Hooks.dbg("群快捷栏收包失败: " + t); }
                            receiver.accept(data);
                        }
                        return null;
                    }
                });
        intentType.getMethod("setObserver", observerType).invoke(intent, observer);
        intentType.getMethod("putExtra", String.class, android.os.Parcelable.class)
                .invoke(intent, "ToServiceMsg", service);
        java.lang.reflect.Method start = findOneArg(runtime.getClass(), "startServlet");
        if (start == null) throw new NoSuchMethodException("startServlet");
        start.setAccessible(true);
        start.invoke(runtime, intent);
    }

    private static Object appRuntime() throws Throwable {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) cl = GroupShortcut.class.getClassLoader();
        Class<?> mobileType;
        try { mobileType = cl.loadClass("mqq.app.MobileQQ"); }
        catch (Throwable ignored) {
            Object activity = Hooks.lastActivity();
            cl = activity.getClass().getClassLoader();
            mobileType = cl.loadClass("mqq.app.MobileQQ");
        }
        Object mobile = mobileType.getMethod("getMobileQQ").invoke(null);
        return mobile.getClass().getMethod("peekAppRuntime").invoke(mobile);
    }

    private static java.lang.reflect.Method findOneArg(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass())
            for (java.lang.reflect.Method m : c.getDeclaredMethods())
                if (name.equals(m.getName()) && m.getParameterTypes().length == 1) return m;
        return null;
    }

    private static void refresh(long groupCode) {
        try {
            Object runtime = appRuntime();
            ClassLoader cl = runtime.getClass().getClassLoader();
            Class<?> apiType = cl.loadClass("com.tencent.mobileqq.troop.shortcut.api.ITroopShortcutApi");
            Class<?> route = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
            Object api = route.getMethod("api", Class.class).invoke(null, apiType);
            // QQ 9.3.15 exposes the Kotlin nullable Long signature. This call
            // expires the shortcut repository and dispatches ShortcutUpdateEvent,
            // which makes an already-open AIO shortcut bar reload immediately.
            apiType.getMethod("onShortcutChangePush", java.lang.Long.class)
                    .invoke(api, java.lang.Long.valueOf(groupCode));
        } catch (Throwable t) { Hooks.dbg("群快捷栏实时刷新失败: " + t); }
    }

    private static java.util.List<byte[]> existingItems(byte[] response) throws Throwable {
        java.util.ArrayList<byte[]> result = new java.util.ArrayList<byte[]>();
        if (response == null) return result;
        int offset = response.length >= 4 && response[0] == 0 && response[1] == 0 ? 4 : 0;
        byte[] outer = slice(response, offset, response.length);
        byte[] body = readBytes(outer, 4);
        if (body == null) return result;
        return readAllBytes(body, 1);
    }

    private static byte[] packet(byte[] raw) throws Throwable {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        java.io.DataOutputStream data = new java.io.DataOutputStream(out);
        data.writeInt(raw.length + 4);
        data.write(raw);
        return out.toByteArray();
    }

    private static byte[] message(byte[]... parts) throws Throwable {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        for (byte[] part : parts) if (part != null) out.write(part);
        return out.toByteArray();
    }

    private static byte[] varint(int field, long value) throws Throwable {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        writeVarint(out, ((long) field) << 3);
        writeVarint(out, value);
        return out.toByteArray();
    }

    private static byte[] bytes(int field, byte[] value) throws Throwable {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        writeVarint(out, (((long) field) << 3) | 2);
        writeVarint(out, value.length);
        out.write(value);
        return out.toByteArray();
    }

    private static void writeVarint(java.io.ByteArrayOutputStream out, long value) {
        while ((value & ~0x7fL) != 0) {
            out.write(((int) value & 0x7f) | 0x80);
            value >>>= 7;
        }
        out.write((int) value);
    }

    private static String readString(byte[] data, int field) {
        try {
            byte[] value = readBytes(data, field);
            return value == null ? "" : new String(value, "UTF-8");
        } catch (Throwable ignored) { return ""; }
    }

    private static byte[] readBytes(byte[] data, int wanted) throws Throwable {
        java.util.List<byte[]> all = readAllBytes(data, wanted);
        return all.isEmpty() ? null : all.get(0);
    }

    private static java.util.List<byte[]> readAllBytes(byte[] data, int wanted) throws Throwable {
        java.util.ArrayList<byte[]> out = new java.util.ArrayList<byte[]>();
        int[] pos = new int[]{0};
        while (pos[0] < data.length) {
            long tag = readVarint(data, pos);
            int field = (int) (tag >>> 3), wire = (int) (tag & 7);
            if (wire == 0) readVarint(data, pos);
            else if (wire == 1) pos[0] += 8;
            else if (wire == 5) pos[0] += 4;
            else if (wire == 2) {
                int length = (int) readVarint(data, pos);
                int end = pos[0] + length;
                if (length < 0 || end > data.length) break;
                if (field == wanted) out.add(slice(data, pos[0], end));
                pos[0] = end;
            } else break;
        }
        return out;
    }

    private static long readVarint(byte[] data, int[] pos) {
        long value = 0; int shift = 0;
        while (pos[0] < data.length && shift < 64) {
            int b = data[pos[0]++] & 0xff;
            value |= (long) (b & 0x7f) << shift;
            if ((b & 0x80) == 0) break;
            shift += 7;
        }
        return value;
    }

    private static byte[] slice(byte[] data, int start, int end) {
        byte[] out = new byte[Math.max(0, end - start)];
        System.arraycopy(data, start, out, 0, out.length);
        return out;
    }

    private GroupShortcut() { }
}
