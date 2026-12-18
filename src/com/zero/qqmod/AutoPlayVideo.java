package com.zero.qqmod;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 社区实现“发送自动播放视频卡片”的 QQ 9.3.15 实现。 */
public final class AutoPlayVideo {
    public interface Callback { void done(boolean ok, String message); }

    public static void send(final String input, final int width, final int height,
                            final Callback callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (!Hooks.hasCurrentChat()) throw new IllegalStateException("请先进入聊天页面");
                    String source = resolve(input == null ? "" : input.trim());
                    if (source.length() == 0) throw new IllegalArgumentException("未取得可播放的视频地址");
                    validatePlayableUrl(source);
                    sendCard(source, width, height);
                    finish(callback, true, "视频卡片已提交");
                } catch (Throwable t) {
                    String message = t.getMessage();
                    finish(callback, false, message == null ? "视频解析或发送失败" : message);
                }
            }
        }, "ZeroAutoPlayVideo").start();
    }

    private static void finish(final Callback callback, final boolean ok, final String message) {
        if (callback == null) return;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { callback.done(ok, message); }
        });
    }

    private static String resolve(String input) throws Throwable {
        if (input.length() == 0) throw new IllegalArgumentException("请输入视频链接");
        Matcher bv = Pattern.compile("BV[0-9A-Za-z]+", Pattern.CASE_INSENSITIVE).matcher(input);
        if (bv.find()) return resolveBili(bv.group());
        Matcher b23 = Pattern.compile("https?://b23\\.tv/[0-9A-Za-z]+", Pattern.CASE_INSENSITIVE)
                .matcher(input);
        if (b23.find()) {
            String redirected = redirect(b23.group());
            Matcher found = Pattern.compile("BV[0-9A-Za-z]+", Pattern.CASE_INSENSITIVE)
                    .matcher(redirected);
            if (!found.find()) throw new IllegalArgumentException("B 站短链中未找到 BV 号");
            return resolveBili(found.group());
        }
        if (input.contains("douyin.com") || input.contains("iesdouyin.com"))
            return resolveDouyin(input);
        if (!input.matches("(?i)^https?://.+"))
            throw new IllegalArgumentException("仅支持 BV 号、B站/抖音分享链接或公网视频直链");
        return input;
    }

    private static String resolveBili(String bvid) throws Throwable {
        JSONObject info = getJson("https://api.bilibili.com/x/web-interface/view?bvid=" + bvid, null);
        JSONObject data = info.optJSONObject("data");
        if (data == null) throw new IllegalArgumentException("B 站视频信息获取失败");
        long cid = data.optLong("cid", 0L);
        if (cid == 0L) throw new IllegalArgumentException("B 站视频 CID 获取失败");
        String url = "https://api.bilibili.com/x/player/playurl?bvid=" + bvid
                + "&cid=" + cid + "&qn=16&fnval=0&fourk=0&platform=html5";
        JSONObject play = getJson(url, "https://www.bilibili.com/video/" + bvid);
        JSONObject playData = play.optJSONObject("data");
        JSONArray durl = playData == null ? null : playData.optJSONArray("durl");
        String source = durl == null || durl.length() == 0 ? ""
                : durl.optJSONObject(0).optString("url", "");
        if (source.length() == 0) throw new IllegalArgumentException("B 站视频直链获取失败");
        return source;
    }

    private static String resolveDouyin(String input) throws Throwable {
        String finalUrl = redirect(firstUrl(input));
        Matcher id = Pattern.compile("[0-9]{10,}").matcher(finalUrl);
        if (!id.find()) throw new IllegalArgumentException("抖音作品 ID 获取失败");
        String html = getText("https://www.iesdouyin.com/share/video/" + id.group() + "/", null);
        String source = extractFirstUrlListItem(html);
        if (source == null)
            throw new IllegalArgumentException("抖音公开页已限制解析，请改用视频公网直链");
        return source;
    }

    private static String extractFirstUrlListItem(String html) {
        int play = html.indexOf("play_addr");
        if (play < 0) play = html.indexOf("playAddr");
        if (play < 0) return null;
        int key = html.indexOf("url_list", play);
        if (key < 0) key = html.indexOf("urlList", play);
        if (key < 0) return null;
        int array = html.indexOf('[', key);
        if (array < 0) return null;
        int quote = html.indexOf('"', array);
        if (quote < 0) return null;
        StringBuilder raw = new StringBuilder();
        boolean escaped = false;
        for (int i = quote + 1; i < html.length(); i++) {
            char c = html.charAt(i);
            if (c == '\\' && !escaped) { escaped = true; raw.append(c); continue; }
            if (c == '"' && !escaped) {
                try {
                    String result = new JSONArray("[\"" + raw + "\"]").getString(0);
                    return result.replace("playwm", "play");
                }
                catch (Throwable ignored) { return null; }
            }
            escaped = false; raw.append(c);
        }
        return null;
    }

    private static String firstUrl(String text) {
        Matcher m = Pattern.compile("https?://[^\\s]+").matcher(text);
        return m.find() ? m.group() : text;
    }

    private static String redirect(String url) throws Throwable {
        HttpURLConnection c = open(url, null);
        c.setInstanceFollowRedirects(true);
        c.getResponseCode();
        String result = c.getURL().toString();
        c.disconnect();
        return result;
    }

    private static JSONObject getJson(String url, String referer) throws Throwable {
        return new JSONObject(getText(url, referer));
    }

    private static String getText(String url, String referer) throws Throwable {
        HttpURLConnection c = open(url, referer);
        InputStream in = c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192]; int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
            if (out.size() > 4 * 1024 * 1024) break;
        }
        in.close(); c.disconnect();
        return new String(out.toByteArray(), "UTF-8");
    }

    private static HttpURLConnection open(String url, String referer) throws Throwable {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
        if (referer != null) c.setRequestProperty("Referer", referer);
        return c;
    }

    /** 卡片播放器不会携带登录 Cookie；发送前确认地址能匿名读取且确实返回视频。 */
    private static void validatePlayableUrl(String url) throws Throwable {
        HttpURLConnection c = open(url, null);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("Range", "bytes=0-1");
        int code;
        try { code = c.getResponseCode(); }
        catch (Throwable error) {
            c.disconnect();
            throw new IllegalArgumentException("视频直链当前无法匿名访问或 TLS 已失效");
        }
        String type = c.getContentType();
        c.disconnect();
        if (code != 200 && code != 206)
            throw new IllegalArgumentException("视频直链已失效（HTTP " + code + "）");
        if (type != null && type.length() > 0
                && !type.toLowerCase(java.util.Locale.ROOT).contains("video")
                && !type.toLowerCase(java.util.Locale.ROOT).contains("octet-stream"))
            throw new IllegalArgumentException("链接没有直接返回视频内容：" + type);
    }

    private static void sendCard(String source, int width, int height) throws Throwable {
        ClassLoader cl = Hooks.hostClassLoader();
        if (cl == null) throw new ClassNotFoundException("QQ 运行时 ClassLoader 尚未初始化");
        long target = targetUin(cl);
        int chat = Hooks.currentChatType();
        JSONObject ark = new JSONObject();
        ark.put("app", "com.tencent.gamecenter.egameshare");
        ark.put("bizsrc", "adelie.agent_list");
        ark.put("desc", "游戏分享"); ark.put("prompt", "视频");
        ark.put("ver", "0.0.0.1"); ark.put("view", "noDataView");
        JSONObject config = new JSONObject();
        config.put("ctime", System.currentTimeMillis() / 1000L);
        config.put("forward", 1); config.put("tips", "Zero"); config.put("type", "normal");
        if (width > 0 && height > 0) { config.put("width", width); config.put("height", height); }
        else config.put("autosize", 1);
        ark.put("config", config);
        JSONObject share = new JSONObject();
        share.put("appid", "1105198412"); share.put("content", "视频");
        share.put("gameName", "视频"); share.put("scene", "8");
        share.put("type", "video"); share.put("url", source);
        ark.put("meta", new JSONObject().put("shareData", share));

        byte[] detail = msg(
                str(10, "视频"), str(11, "Zero"), str(13, source), str(14, ""));
        byte[] appInfo = msg(num(1, 1), str(2, "0.0.0"),
                str(3, "com.tencent.qgame"), str(4, "d6b29ec6c7dbe184beca96e772c0cc96"));
        byte[] shareInfo = msg(num(1, 1105198412L), str(2, ""), str(3, source),
                str(5, "视频"), str(6, "Zero"), str(10, ark.toString()));
        byte[] body = msg(num(1, 1105198412L), num(2, 1), bytes(16, shareInfo), num(3, 8),
                bytes(5, appInfo), bytes(7, new byte[0]), num(10, chat - 1), num(11, target),
                bytes(12, detail));
        byte[] request = msg(num(1, 2935), num(2, 9), bytes(4, body), str(6, "android 9.3.15"));
        sendRaw(cl, "OidbSvc.0xb77_9", request);
    }

    private static long targetUin(ClassLoader cl) throws Throwable {
        String peer = Hooks.currentPeerUid();
        if (Hooks.currentChatType() == 2) return Long.parseLong(peer);
        Class<?> qRoute = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
        Class<?> apiClass = cl.loadClass("com.tencent.relation.common.api.IRelationNTUinAndUidApi");
        Object api = qRoute.getMethod("api", Class.class).invoke(null, apiClass);
        String uin = String.valueOf(api.getClass().getMethod("getUinFromUid", String.class)
                .invoke(api, peer));
        return Long.parseLong(uin);
    }

    private static void sendRaw(ClassLoader cl, String command, byte[] request) throws Throwable {
        Object mobile = cl.loadClass("mqq.app.MobileQQ").getMethod("getMobileQQ").invoke(null);
        Object runtime = mobile.getClass().getMethod("peekAppRuntime").invoke(mobile);
        String account = String.valueOf(runtime.getClass().getMethod("getCurrentUin").invoke(runtime));
        Class<?> type = cl.loadClass("com.tencent.qphone.base.remote.ToServiceMsg");
        Object message = type.getConstructor(String.class, String.class, String.class)
                .newInstance("mobileqq.service", account, command);
        type.getMethod("putWupBuffer", byte[].class).invoke(message, request);
        type.getMethod("addAttribute", String.class, Object.class)
                .invoke(message, "req_pb_protocol_flag", Boolean.TRUE);
        java.lang.reflect.Method send = null;
        for (Class<?> c = runtime.getClass(); c != null && send == null; c = c.getSuperclass())
            for (java.lang.reflect.Method m : c.getDeclaredMethods())
                if ("sendToService".equals(m.getName()) && m.getParameterTypes().length == 1) { send = m; break; }
        if (send == null) throw new NoSuchMethodException("sendToService");
        send.setAccessible(true); send.invoke(runtime, message);
    }

    private static byte[] msg(byte[]... parts) throws Throwable {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : parts) out.write(p); return out.toByteArray();
    }
    private static byte[] num(int field, long value) throws Throwable {
        ByteArrayOutputStream out = new ByteArrayOutputStream(); write(out, ((long) field) << 3); write(out, value); return out.toByteArray();
    }
    private static byte[] str(int field, String value) throws Throwable { return bytes(field, value.getBytes("UTF-8")); }
    private static byte[] bytes(int field, byte[] value) throws Throwable {
        ByteArrayOutputStream out = new ByteArrayOutputStream(); write(out, (((long) field) << 3) | 2); write(out, value.length); out.write(value); return out.toByteArray();
    }
    private static void write(ByteArrayOutputStream out, long value) {
        while ((value & ~0x7fL) != 0) { out.write(((int) value & 0x7f) | 0x80); value >>>= 7; } out.write((int) value);
    }

    private AutoPlayVideo() { }
}
