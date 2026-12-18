package com.zero.qqmod;

import android.app.Activity;

/** Builds a native NT Ark element and submits it to the currently open conversation. */
public final class ArkBuilder {
    public static void sendCurrent(Activity activity, String json) throws Throwable {
        if (!Hooks.hasCurrentChat()) throw new IllegalStateException("请先进入聊天页面");
        send(activity, json, Hooks.currentChatType(), Hooks.currentPeerUid(), Hooks.currentGuildId());
    }

    public static void send(Activity activity, String json, int chatType, String peerUid,
                            String guildId) throws Throwable {
        if (activity == null || activity.isFinishing())
            throw new IllegalStateException("当前 QQ 页面不可用");
        if (chatType == 0 || peerUid == null || peerUid.length() == 0)
            throw new IllegalStateException("拿不到当前会话");
        ClassLoader cl = activity.getClassLoader();
        Class<?> modelType = cl.loadClass("com.tencent.qqnt.msg.data.a");
        Object model = modelType.newInstance();
        java.lang.reflect.Method parse = null;
        for (java.lang.reflect.Method method : modelType.getDeclaredMethods()) {
            Class<?>[] args = method.getParameterTypes();
            if (args.length == 1 && args[0] == String.class
                    && method.getReturnType() == boolean.class) { parse = method; break; }
        }
        if (parse == null) throw new NoSuchMethodException("ArkMsgModel.parse(String)");
        parse.setAccessible(true);
        if (!Boolean.TRUE.equals(parse.invoke(model, json)))
            throw new IllegalArgumentException("QQ 无法解析这段 Ark JSON");

        Class<?> qRoute = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
        Class<?> utilApi = cl.loadClass("com.tencent.qqnt.msg.api.IMsgUtilApi");
        Object util = qRoute.getMethod("api", Class.class).invoke(null, utilApi);
        java.lang.reflect.Method createArk = null;
        for (java.lang.reflect.Method method : util.getClass().getMethods()) {
            Class<?>[] args = method.getParameterTypes();
            if ("createArkElement".equals(method.getName()) && args.length == 1
                    && args[0].isAssignableFrom(modelType)) { createArk = method; break; }
        }
        if (createArk == null) throw new NoSuchMethodException("IMsgUtilApi.createArkElement");
        Object element = createArk.invoke(util, model);

        Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                .getMethod("getMobileQQ").invoke(null);
        Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
        Class<?> kernelApi = cl.loadClass("com.tencent.qqnt.kernel.api.IKernelService");
        Object kernel = runtime.getClass().getMethod("getRuntimeService", Class.class, String.class)
                .invoke(runtime, kernelApi, "");
        Object wrapper = kernel.getClass().getMethod("getMsgService").invoke(kernel);
        Object service = wrapper.getClass().getMethod("getService").invoke(wrapper);
        Class<?> contactType = cl.loadClass(
                "com.tencent.qqnt.kernelpublic.nativeinterface.Contact");
        Object contact = contactType.getConstructor(int.class, String.class, String.class)
                .newInstance(chatType, peerUid, guildId == null ? "" : guildId);
        java.util.ArrayList<Object> elements = new java.util.ArrayList<Object>();
        elements.add(element);
        Object unique = call(service, "generateMsgUniqueId", chatType, System.currentTimeMillis());
        call(service, "sendMsg", unique, contact, elements,
                new java.util.HashMap<Object, Object>(), null);
    }

    public static String extract(Object record) {
        if (record == null) return null;
        try {
            Object raw = record.getClass().getField("elements").get(record);
            if (!(raw instanceof java.util.List)) return null;
            for (Object element : (java.util.List) raw) {
                if (element == null) continue;
                Object ark = element.getClass().getField("arkElement").get(element);
                if (ark == null) continue;
                Object bytes = ark.getClass().getField("bytesData").get(ark);
                if (bytes instanceof String && ((String) bytes).length() > 0) return (String) bytes;
            }
        } catch (Throwable ignored) { }
        return null;
    }

    public static int chatType(Object record) {
        try { return record.getClass().getField("chatType").getInt(record); }
        catch (Throwable ignored) { return 0; }
    }
    public static String peerUid(Object record) {
        try { return String.valueOf(record.getClass().getField("peerUid").get(record)); }
        catch (Throwable ignored) { return ""; }
    }
    public static String guildId(Object record) {
        try { return String.valueOf(record.getClass().getField("guildId").get(record)); }
        catch (Throwable ignored) { return ""; }
    }

    private static Object call(Object target, String name, Object... args) throws Throwable {
        for (java.lang.reflect.Method method : target.getClass().getMethods()) {
            if (!name.equals(method.getName()) || method.getParameterTypes().length != args.length) continue;
            try { method.setAccessible(true); return method.invoke(target, args); }
            catch (IllegalArgumentException ignored) { }
        }
        throw new NoSuchMethodException(name);
    }

    private ArkBuilder() { }
}
