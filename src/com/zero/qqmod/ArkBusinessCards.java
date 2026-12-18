package com.zero.qqmod;

import java.io.ByteArrayOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** 社区实现 的 OidbSvc.0xb77_9 业务卡构造链路及已脱敏预设。 */
final class ArkBusinessCards {
    static final String IMAGE = "https://qq.com/sample.gif";
    static final String[][] TYPES = {
            {"穿越火线卡片", "cf"}, {"大众点评卡片", "dzdp"},
            {"地下城卡片", "dnf"}, {"卡噗卡片", "kapu"},
            {"王者荣耀卡片", "wzry"}
    };

    static String[] presetNames(String type) {
        if ("wzry".equals(type)) return new String[]{"英雄分享", "战绩分享", "视频卡"};
        return new String[]{"默认预设"};
    }

    static String preset(String type, int index) {
        try {
            JSONObject root = base(app(type), appId(type), view(type), token(type, index));
            JSONObject data = new JSONObject();
            if ("dzdp".equals(type)) {
                root.put("desc", "大众点评").put("prompt", "大众点评");
                root.getJSONObject("extra").put("uin", 10001);
                root.getJSONObject("config").put("autosize", 1);
                JSONObject shop = new JSONObject();
                shop.put("shopName", "标题").put("branchName", "副标题")
                        .put("shopAddress", "地址文字").put("avgPrice", "人均价格")
                        .put("distance", "距离文字").put("reviewCnt", "评价数量")
                        .put("shopId", "111").put("shopPower", 60)
                        .put("defaultPic", IMAGE).put("picList", new JSONArray()
                                .put(IMAGE).put(IMAGE).put(IMAGE));
                data.put("Restaurant.ShopData", shop);
                root.put("meta", new JSONObject().put("Restaurant.Search", data));
            } else if ("kapu".equals(type)) {
                root.put("desc", "").put("prompt", "卡片外显");
                data.put("actionType", 1).put("avatarHead", IMAGE)
                        .put("describe", "标题").put("subText", "副标题")
                        .put("remarksLogo", "左下角小图")
                        .put("jumpUrl", "mqqapi://openhalfscreenweb/?height=1920&url=https%3A%2F%2Fqq.com");
                root.put("meta", new JSONObject().put("data", data));
            } else {
                root.put("desc", "游戏分享").put("prompt", "卡片外显");
                JSONObject share = new JSONObject();
                share.put("appid", String.valueOf(appId(type))).put("openId", "10001")
                        .put("scene", index == 1 ? "14" : "12").put("url", "https://qq.com")
                        .put("cardUrl", IMAGE).put("roleInfo", new JSONObject()
                                .put("avatar", IMAGE).put("roleName", "标题").put("partition", "副标题"))
                        .put("textBoxData", new JSONObject().put("title", "标题")
                                .put("desc", "副标题").put("pic", IMAGE));
                if ("cf".equals(type)) {
                    root.put("desc", "示例").put("prompt", "卡片外显");
                    root.getJSONObject("extra").put("uin", 10001L);
                    share.put("openId", "REPLACE_WITH_OPEN_ID")
                            .put("scene", "324")
                            .put("url", "https://qq.com")
                            .put("roleInfo", new JSONObject().put("avatar",
                                    "https://qq.com/sample-avatar.png")
                                    .put("partition","卡片签名").put("roleName","卡片签名"))
                            .put("textBoxData",new JSONObject().put("desc","卡片签名")
                                    .put("pic","https://qq.com/sample-image.png")
                                    .put("title","示例"))
                            .put("textGameData", new JSONObject().put("title", "")
                                    .put("data", new JSONArray()
                                            .put(new JSONObject().put("num", "").put("text", ""))
                                            .put(new JSONObject().put("num", "").put("text", ""))
                                            .put(new JSONObject().put("num", "卡").put("text", ""))
                                            .put(new JSONObject().put("num", "片").put("text", ""))
                                            .put(new JSONObject().put("num", "").put("text", ""))
                                            .put(new JSONObject().put("num", "").put("text", ""))
                                            .put(new JSONObject().put("num", "外").put("text", ""))
                                            .put(new JSONObject().put("num", "显").put("text", ""))));
                }
                if ("wzry".equals(type) && index == 1) {
                    share.put("textGameData", new JSONObject().put("title", "战绩标题")
                            .put("data", new JSONArray()
                                    .put(new JSONObject().put("num", "1").put("text", "数据一"))
                                    .put(new JSONObject().put("num", "2").put("text", "数据二"))));
                }
                if ("wzry".equals(type) && index == 2) {
                    root.put("view", "dataView").put("ver", "0.0.0.19");
                    share.put("type", "video").put("title", "标题")
                            .put("url", "https://qq.com/video.mp4");
                }
                root.put("meta", new JSONObject().put("shareData", share));
            }
            return root.toString(2);
        } catch (Throwable e) { return "{}"; }
    }

    private static JSONObject base(String app, int appId, String view, String token) throws Throwable {
        return new JSONObject().put("app", app).put("bizsrc", "")
                .put("config", new JSONObject().put("ctime", System.currentTimeMillis() / 1000L)
                        .put("forward", 1).put("token", token).put("type", "normal"))
                .put("extra", new JSONObject().put("app_type", 1).put("appid", appId).put("uin", 10001))
                .put("ver", "0.0.0.1").put("view", view);
    }
    private static String app(String type) {
        if ("cf".equals(type)) return "com.tencent.gamecenter.gameshare_cfm";
        if ("dnf".equals(type)) return "com.tencent.gamecenter.mdnf";
        if ("dzdp".equals(type)) return "com.dianping.dpscope";
        if ("kapu".equals(type)) return "com.tencent.release.kapu";
        return "com.tencent.gamecenter.gameshare_sgame";
    }
    private static String view(String type) {
        if ("dzdp".equals(type)) return "RestaurantList";
        if ("kapu".equals(type)) return "CMAvatar3D";
        return "commonView";
    }
    private static int appId(String type) {
        if ("cf".equals(type)) return 1104512706;
        if ("dnf".equals(type)) return 1104294055;
        if ("dzdp".equals(type)) return 200002;
        if ("kapu".equals(type)) return 101538890;
        return 1104466820;
    }
    private static int subAppId(String type) {
        return "kapu".equals(type) || "wzry".equals(type) ? 1105198412 : 200002;
    }
    private static String token(String type, int index) {
        // 公共仓库不包含业务签名令牌；发布版请使用自己的有效令牌替换。
        return "REPLACE_WITH_VALID_TOKEN";
    }

    static void send(final String type, final String json, final TuwenArk.Callback callback) {
        new Thread(new Runnable() { @Override public void run() {
            try {
                JSONObject card = new JSONObject(json);
                card.getJSONObject("config").put("tips", "Zero");
                if ("wzry".equals(type)) refreshWzryHashCode(card);
                int id = appId(type);
                long target = targetUin();
                JSONObject request = new JSONObject().put("1", 2935).put("2", 9);
                JSONObject body = new JSONObject().put("1", id).put("2", 1)
                        .put("3", 8).put("7", new JSONObject())
                        .put("10", Math.max(0, Hooks.currentChatType() - 1))
                        .put("11", target)
                        .put("5", new JSONObject().put("1", 1).put("2", "0.0.0")
                                .put("3", packageName(type)).put("4", packageSign(type)))
                        .put("12", new JSONObject().put("10", "Zero").put("11", "Ark 卡片")
                                .put("13", "https://qq.com").put("14", IMAGE))
                        .put("16", new JSONObject().put("1", subAppId(type)).put("2", "")
                                .put("3", "https://qq.com").put("5", "QQ").put("6", "Zero")
                                .put("10", card.toString()));
                request.put("4", body).put("6", "android 9.3.15");
                sendRaw("OidbSvc.0xb77_9", encodeObject(request));
                finish(callback, true, "卡片请求已提交");
            } catch (Throwable e) {
                Hooks.dbg("业务 Ark 发送失败: " + e);
                finish(callback, false, "发送失败：" + e.getClass().getSimpleName());
            }
        }}, "Zero-ArkBusiness").start();
    }
    private static void refreshWzryHashCode(JSONObject root) throws Throwable {
        JSONObject meta = root.optJSONObject("meta");
        JSONObject share = meta == null ? null : meta.optJSONObject("shareData");
        if (share == null || !share.has("hashcode")) return;
        share.put("hashcode", "");
        byte[] bytes = meta.toString().getBytes("UTF-8");
        long value = 0L;
        for (byte b : bytes) value += (b & 255) + 13131L;
        share.put("hashcode", Long.toString(value));
    }

    private static String packageName(String type) {
        if ("cf".equals(type)) return "com.tencent.tmgp.cf";
        if ("dnf".equals(type)) return "com.tencent.tmgp.dnf";
        if ("dzdp".equals(type)) return "com.dianping.v1";
        if ("kapu".equals(type)) return "com.tencent.kapu";
        return "com.tencent.tmgp.sgame";
    }
    private static String packageSign(String type) {
        if ("cf".equals(type)) return "aeabc9e282f62432d2be8e728da6210c";
        if ("dnf".equals(type)) return "5910abcadac0bdde46b709e32d80f6b4";
        if ("dzdp".equals(type)) return "200c63127fecf7bd4f786eb5a7fec551";
        if ("kapu".equals(type)) return "73ec196f8f36364cb1008b3307376f15";
        return "e9b518b0fa85c7b7d5c2c5bfba79217d";
    }
    private static long currentUin() throws Throwable {
        Object mobile = Hooks.hostClassLoader().loadClass("mqq.app.MobileQQ").getMethod("getMobileQQ").invoke(null);
        Object runtime = mobile.getClass().getMethod("peekAppRuntime").invoke(mobile);
        for (String name : new String[]{"getLongAccountUin", "getCurrentUin"}) try {
            return ((Number) runtime.getClass().getMethod(name).invoke(runtime)).longValue();
        } catch (Throwable ignored) { }
        return Long.parseLong(String.valueOf(runtime.getClass().getMethod("getAccount").invoke(runtime)));
    }
    private static long targetUin() throws Throwable {
        String peer = Hooks.currentPeerUid();
        if (peer == null || peer.length() == 0) throw new IllegalStateException("请先进入聊天页面");
        if (Hooks.currentChatType() == 2) return Long.parseLong(peer);
        ClassLoader cl = Hooks.hostClassLoader();
        Class<?> route = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
        Class<?> apiType = cl.loadClass("com.tencent.relation.common.api.IRelationNTUinAndUidApi");
        Object api = route.getMethod("api", Class.class).invoke(null, apiType);
        Object value = api.getClass().getMethod("getUinFromUid", String.class).invoke(api, peer);
        return Long.parseLong(String.valueOf(value));
    }
    private static void sendRaw(String command, byte[] data) throws Throwable {
        ClassLoader cl = Hooks.hostClassLoader();
        Object mobile = cl.loadClass("mqq.app.MobileQQ").getMethod("getMobileQQ").invoke(null);
        Object runtime = mobile.getClass().getMethod("peekAppRuntime").invoke(mobile);
        Class<?> type = cl.loadClass("com.tencent.qphone.base.remote.ToServiceMsg");
        Object message = type.getConstructor(String.class, String.class, String.class)
                .newInstance("mobileqq.service", String.valueOf(currentUin()), command);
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
    private static byte[] encodeObject(JSONObject object) throws Throwable {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        java.util.Iterator<String> keys = object.keys();
        while (keys.hasNext()) {
            String key = keys.next(); int field = Integer.parseInt(key); Object value = object.get(key);
            if (value instanceof JSONArray) {
                JSONArray array = (JSONArray) value;
                for (int i = 0; i < array.length(); i++) writeValue(out, field, array.get(i));
            } else writeValue(out, field, value);
        }
        return out.toByteArray();
    }
    private static void writeValue(ByteArrayOutputStream out, int field, Object value) throws Throwable {
        if (value instanceof Number || value instanceof Boolean) {
            write(out, ((long) field) << 3);
            write(out, value instanceof Boolean ? (((Boolean) value) ? 1 : 0) : ((Number) value).longValue());
        } else {
            byte[] bytes = value instanceof JSONObject ? encodeObject((JSONObject) value)
                    : String.valueOf(value).getBytes("UTF-8");
            write(out, (((long) field) << 3) | 2); write(out, bytes.length); out.write(bytes);
        }
    }
    private static void write(ByteArrayOutputStream out, long value) {
        while ((value & ~0x7fL) != 0) { out.write(((int) value & 0x7f) | 0x80); value >>>= 7; }
        out.write((int) value);
    }
    private static void finish(final TuwenArk.Callback cb, final boolean ok, final String message) {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { if (cb != null) cb.done(ok, message); }
        });
    }
    private ArkBusinessCards() { }
}
