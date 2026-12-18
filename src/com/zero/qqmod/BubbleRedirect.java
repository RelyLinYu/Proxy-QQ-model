package com.zero.qqmod;

import android.content.Context;
import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.webkit.JavascriptInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** QQ 9.3.15 气泡商城 Item ID 捕获与本地气泡配置重定向。 */
public final class BubbleRedirect {
    private static final Pattern ITEM_ID = Pattern.compile("[?&]itemid=(\\d+)");
    private static final String DETAIL = "https://zb.vip.qq.com/mall/item-detail?appid=2&";
    private static final String CACHE_NAME = "zero_bubble_cache.json";
    private static final String DETAIL_BUTTON_TAG = "zero_bubble_detail_apply";
    private static volatile String pageItemId = "";
    private static volatile String activeItemId = "";
    private static volatile int lastSelectedId = -1;
    private static volatile int activeRenderId = -1;
    private static final Random RANDOM = new Random();
    private static final WeakHashMap<Object, Integer> MESSAGE_IDS = new WeakHashMap<Object, Integer>();

    public static void install(final ClassLoader cl) {
        activeItemId = normalizeList(Cfg.value("bubble_redirect", ""));
        prepareCache();
        hookBubbleManager(cl);
        hookOwnBubble(cl);
    }

    /**
     * ONO 的跨 Android 方案：保留 QQ 写入的主气泡 ID，只把目标 Item ID 写为
     * 子气泡。vipSubBubbleId 与 bubble_sub_id 会随消息发送，Android QQ 会按
     * 子气泡资源渲染；iOS 不支持这套字段。
     */
    private static void hookOwnBubble(ClassLoader cl) {
        try {
            Class<?> handler = cl.loadClass("com.tencent.mobileqq.app.SVIPHandler");
            int count = 0;
            for (Method method : handler.getDeclaredMethods()) {
                if ("addSendingBubbleId".equals(method.getName())
                        && method.getParameterTypes().length == 1) {
                    method.setAccessible(true);
                    XposedBridge.hookMethod(method, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            applySendingBubble(p, "before");
                        }

                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            applySendingBubble(p, "after");
                        }
                    });
                    count++;
                }
            }
            Hooks.dbg("跨 Android 气泡重定向已安装: " + count + " 个方法");
        } catch (Throwable t) {
            Hooks.dbg("自己的气泡重定向安装失败: " + t);
        }
    }

    private static void applySendingBubble(XC_MethodHook.MethodHookParam p, String phase) {
        if (!Cfg.on("bubble_redirect") || p.args == null
                || p.args.length == 0 || p.args[0] == null) return;
        try {
            Object record = p.args[0];
            int target;
            synchronized (MESSAGE_IDS) {
                Integer saved = MESSAGE_IDS.get(record);
                if (saved == null) {
                    saved = Integer.valueOf(selectBubbleId());
                    if (saved.intValue() > 0) MESSAGE_IDS.put(record, saved);
                }
                target = saved.intValue();
            }
            if (target <= 0) return;
            java.lang.reflect.Field field;
            try { field = record.getClass().getField("vipSubBubbleId"); }
            catch (NoSuchFieldException e) {
                field = record.getClass().getDeclaredField("vipSubBubbleId");
                field.setAccessible(true);
            }
            field.setInt(record, target);
            record.getClass().getMethod("saveExtInfoToExtStr",
                    String.class, String.class).invoke(record,
                    "bubble_sub_id", String.valueOf(target));
            if ("before".equals(phase))
                Hooks.dbg("首发前已写入发送消息子气泡: " + target);
        } catch (Throwable t) {
            Hooks.dbg("发送气泡" + phase + "写入失败: " + t);
        }
    }

    /** 社区实现 BubbleRedirectFeature 的 NT 路径：sendMsg 前直接修改 0 号消息属性。 */
    public static void applyNtAttributes(java.util.Map attrs) throws Throwable {
        if (!Cfg.on("bubble_redirect") || attrs == null || attrs.isEmpty()) return;
        int target;
        synchronized (MESSAGE_IDS) {
            Integer saved = MESSAGE_IDS.get(attrs);
            if (saved == null) {
                saved = Integer.valueOf(selectBubbleId());
                if (saved.intValue() > 0) MESSAGE_IDS.put(attrs, saved);
            }
            target = saved.intValue();
        }
        if (target <= 0) return;
        Object attribute = attrs.get(Integer.valueOf(0));
        if (attribute == null) attribute = attrs.get(0);
        if (attribute == null) return;
        Object vas = readMember(attribute, "vasMsgInfo", "getVasMsgInfo");
        if (vas == null) return;
        Object bubble = readMember(vas, "bubbleInfo", "getBubbleInfo");
        if (bubble == null) return;
        setMember(bubble, "bubbleId", Integer.valueOf(149));
        setMember(bubble, "subBubbleId", Integer.valueOf(target));
    }

    private static Object readMember(Object target, String fieldName, String getter) {
        if (target == null) return null;
        try {
            Field field;
            try { field = target.getClass().getField(fieldName); }
            catch (NoSuchFieldException e) {
                field = target.getClass().getDeclaredField(fieldName);
                field.setAccessible(true);
            }
            return field.get(target);
        } catch (Throwable ignored) {
            try {
                Method method = target.getClass().getMethod(getter);
                method.setAccessible(true);
                return method.invoke(target);
            } catch (Throwable ignoredAgain) { return null; }
        }
    }

    private static void setMember(Object target, String name, Object value) throws Throwable {
        Field field;
        try { field = target.getClass().getField(name); }
        catch (NoSuchFieldException e) {
            field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
        }
        Class<?> type = field.getType();
        if (type == int.class && value instanceof Number) field.setInt(target, ((Number) value).intValue());
        else field.set(target, value);
    }

    public static void apply(String itemId) {
        String id = normalizeList(itemId);
        if (id.length() == 0) throw new IllegalArgumentException("请填写气泡 ID，多个 ID 用空格分隔");
        activeItemId = id;
        Cfg.setValue("bubble_redirect", id);
        if (isHost() && !writeCache(firstId(id))) throw new IllegalStateException("无法写入气泡配置");
    }

    public static void restore() {
        activeItemId = "";
        lastSelectedId = -1;
        activeRenderId = -1;
        Cfg.setOn("bubble_redirect", false);
        Cfg.setValue("bubble_redirect", "");
        if (isHost()) deleteCache();
    }

    public static String currentId() {
        String cached = activeItemId;
        if (cached.length() > 0) return cached;
        cached = normalizeList(Cfg.value("bubble_redirect", ""));
        activeItemId = cached;
        return cached;
    }

    /** 独立模块设置页通过 Cfg 广播变更后，由 QQ 进程落盘到自己的私有目录。 */
    public static void onConfigChanged(String id) {
        if (!isHost() || !"bubble_redirect".equals(id)) return;
        activeItemId = normalizeList(Cfg.value("bubble_redirect", ""));
        if (Cfg.on("bubble_redirect") && currentId().length() > 0) writeCache(firstId(currentId()));
        else deleteCache();
    }

    private static void prepareCache() {
        if (Cfg.on("bubble_redirect") && currentId().length() > 0) writeCache(firstId(currentId()));
    }

    private static void hookBubbleManager(ClassLoader cl) {
        try {
            Class<?> manager = cl.loadClass("com.tencent.mobileqq.bubble.BubbleManager");
            int count = 0;
            for (Method method : manager.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (types.length != 1 || types[0] != String.class) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("bubble_redirect") || currentId().length() == 0) return;
                        String original = p.args == null || p.args.length == 0 || p.args[0] == null
                                ? "" : String.valueOf(p.args[0]);
                        // 只替换配置文件路径，不碰 BubbleManager 中其他 String 参数。
                        if (!(original.contains("/") || original.endsWith(".json"))) return;
                        File file = cacheFile();
                        if (file != null && (file.exists() || writeCache(renderId())))
                            p.args[0] = file.getAbsolutePath();
                    }
                });
                count++;
            }
            Hooks.dbg("气泡重定向 Hook 已安装: BubbleManager=" + count);
        } catch (Throwable t) {
            Hooks.dbg("气泡重定向 BubbleManager 安装失败: " + t);
        }
    }

    /** 新版 QQ 气泡渲染器直接接收 bubbleId，不再经过旧配置路径。 */
    private static void hookModernBubbleRenderer(ClassLoader cl) {
        try {
            Class<?> renderer = cl.loadClass(
                    "com.tencent.mobileqq.vas.bubble.impl.BubbleManagerImpl");
            int count = 0;
            for (Method method : renderer.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (types.length == 0 || types[0] != String.class) continue;
                String name = method.getName();
                if (!("getBackground".equals(name) || "getAnimDrawable".equals(name)
                        || "getBubbleTextInfo".equals(name))) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (Cfg.on("bubble_redirect") && currentId().length() > 0)
                            p.args[0] = renderId();
                    }
                });
                count++;
            }
            // 下载/存在性检查接收 int，也改成选中的 ID，确保渲染器会取目标资源。
            for (Method method : renderer.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (types.length == 0 || types[0] != int.class) continue;
                if (!("checkBubbleFile".equals(method.getName())
                        || "startDownload".equals(method.getName())
                        || "isShootBubble".equals(method.getName()))) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("bubble_redirect")) return;
                        try { p.args[0] = Integer.parseInt(renderId()); }
                        catch (Throwable ignored) { }
                    }
                });
                count++;
            }
            Hooks.dbg("新版气泡渲染重定向已安装: " + count + " 个方法");
        } catch (Throwable t) {
            Hooks.dbg("新版气泡渲染重定向安装失败: " + t);
        }
    }

    /** QQ 9.3.15 的商城详情已改为 Kuikly 原生页，直接从页面 Bundle 取 item_id。 */
    private static void hookKuiklyDetail(ClassLoader cl) {
        try {
            Class<?> fragment = cl.loadClass(
                    "com.tencent.mobileqq.ntcompose.container.QQKuiklyFragment");
            XposedBridge.hookAllMethods(fragment, "onResume", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try { showKuiklyApplyButton(p.thisObject); }
                    catch (Throwable t) { Hooks.dbg("气泡详情按钮显示失败: " + t); }
                }
            });
            Hooks.dbg("Kuikly 气泡详情按钮 Hook 已安装");
        } catch (Throwable t) {
            Hooks.dbg("Kuikly 气泡详情按钮 Hook 安装失败: " + t);
        }
    }

    private static void showKuiklyApplyButton(Object fragment) throws Throwable {
        Object arguments = fragment.getClass().getMethod("getArguments").invoke(fragment);
        if (!(arguments instanceof android.os.Bundle)) return;
        android.os.Bundle launch = ((android.os.Bundle) arguments)
                .getBundle("launchKuiklyParams");
        if (launch == null || launch.getInt("app_id", -1) != 2) return;
        final String id = normalize(String.valueOf(launch.get("item_id")));
        if (id.length() == 0) return;
        Object activityObject = fragment.getClass().getMethod("getActivity").invoke(fragment);
        if (!(activityObject instanceof Activity)) return;
        final Activity activity = (Activity) activityObject;
        if (activity.getWindow() == null) return;
        final ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        View old = decor.findViewWithTag(DETAIL_BUTTON_TAG);
        if (old != null) ((ViewGroup) old.getParent()).removeView(old);
        TextView button = Ui.text(activity, "应用到 Zero  ·  " + id,
                13, Ui.ACCENT_INK, true);
        button.setTag(DETAIL_BUTTON_TAG);
        button.setGravity(Gravity.CENTER);
        button.setElevation(Ui.dp(activity, 80));
        button.setBackground(Ui.round(Ui.ACCENT, 18, Ui.LINE, 1f, activity));
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    BubbleRedirect.apply(id);
                    Cfg.setOn("bubble_redirect", true);
                    toast("已保存气泡 " + id + "，重启 QQ 生效");
                    v.setVisibility(View.GONE);
                } catch (Throwable t) { toast("气泡保存失败"); }
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Ui.dp(activity, 220), Ui.dp(activity, 46));
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = Ui.dp(activity, 104);
        decor.addView(button, lp);
        Hooks.dbg("已显示气泡详情应用按钮: itemId=" + id);
    }

    private static void hookBubbleStore(final ClassLoader cl) {
        try {
            final Class<?> web = cl.loadClass("com.tencent.qimei.webview.QmX5Webview");
            Method load = web.getMethod("loadUrl", String.class);
            XposedBridge.hookMethod(load, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    String url = p.args == null || p.args.length == 0 ? ""
                            : String.valueOf(p.args[0]);
                    String id = itemIdFromUrl(url);
                    if (id.length() == 0) return;
                    pageItemId = id;
                    try {
                        p.thisObject.getClass().getMethod("addJavascriptInterface",
                                Object.class, String.class).invoke(p.thisObject,
                                new StoreBridge(), "ZeroBubble");
                    } catch (Throwable t) {
                        Hooks.dbg("气泡商城桥接注入失败: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            Hooks.dbg("气泡商城 loadUrl Hook 安装失败: " + t);
        }
        try {
            Class<?> client = cl.loadClass("com.tencent.smtt.sdk.WebViewClient");
            final Class<?> webView = cl.loadClass("com.tencent.smtt.sdk.WebView");
            Method finished = client.getMethod("onPageFinished", webView, String.class);
            XposedBridge.hookMethod(finished, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    String url = p.args != null && p.args.length > 1
                            ? String.valueOf(p.args[1]) : "";
                    final String id = itemIdFromUrl(url);
                    if (id.length() == 0 || p.args == null || p.args.length == 0) return;
                    pageItemId = id;
                    injectApplyButton(p.args[0], id);
                }
            });
            Hooks.dbg("气泡商城自动抓取 Hook 已安装");
        } catch (Throwable t) {
            Hooks.dbg("气泡商城完成页 Hook 安装失败: " + t);
        }
    }

    private static void injectApplyButton(Object webView, String id) {
        try {
            webView.getClass().getMethod("addJavascriptInterface", Object.class, String.class)
                    .invoke(webView, new StoreBridge(), "ZeroBubble");
            String js = "(function(){"
                    + "if(document.querySelector('[data-zero-bubble]'))return;"
                    + "var bs=document.querySelectorAll('button[vt-itemid][vt-itemtype][vt-actionid]');"
                    + "for(var i=0;i<bs.length;i++){if(bs[i].innerText.indexOf('分享')>=0){"
                    + "var b=document.createElement('button');b.innerText='应用到 Zero';"
                    + "b.setAttribute('data-zero-bubble','1');b.style.marginLeft='10px';"
                    + "b.style.whiteSpace='nowrap';b.onclick=function(){ZeroBubble.apply('" + id + "');};"
                    + "bs[i].parentNode.insertBefore(b,bs[i].nextSibling);break;}}})();";
            Method evaluate = null;
            for (Method m : webView.getClass().getMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if ("evaluateJavascript".equals(m.getName()) && t.length == 2
                        && t[0] == String.class) { evaluate = m; break; }
            }
            if (evaluate != null) evaluate.invoke(webView, js, null);
        } catch (Throwable t) {
            Hooks.dbg("气泡商城应用按钮注入失败: " + t);
        }
    }

    public static final class StoreBridge {
        @JavascriptInterface public void apply(String itemId) {
            try {
                String id = normalize(itemId);
                if (id.length() == 0) id = pageItemId;
                BubbleRedirect.apply(id);
                Cfg.setOn("bubble_redirect", true);
                toast("已保存气泡 " + id + "，重启 QQ 生效");
            } catch (Throwable t) { toast("气泡保存失败"); }
        }
    }

    private static String itemIdFromUrl(String url) {
        if (url == null || !url.startsWith(DETAIL)) return "";
        Matcher matcher = ITEM_ID.matcher(url);
        return matcher.find() ? normalize(matcher.group(1)) : "";
    }

    private static String normalize(String id) {
        if (id == null) return "";
        id = id.trim();
        return id.matches("\\d+") ? id : "";
    }

    private static String normalizeList(String value) {
        if (value == null) return "";
        LinkedHashSet<String> result = new LinkedHashSet<String>();
        for (String part : value.trim().split("\\s+")) {
            String id = normalize(part);
            if (id.length() > 0) result.add(id);
        }
        StringBuilder joined = new StringBuilder();
        for (String id : result) {
            if (joined.length() > 0) joined.append(' ');
            joined.append(id);
        }
        return joined.toString();
    }

    private static String firstId(String ids) {
        String list = normalizeList(ids);
        int split = list.indexOf(' ');
        return split < 0 ? list : list.substring(0, split);
    }

    private static synchronized int selectBubbleId() {
        String value = activeItemId.length() > 0 ? activeItemId : currentId();
        if (value.length() == 0) return -1;
        String[] parts = value.split(" ");
        int index = parts.length == 1 ? 0 : RANDOM.nextInt(parts.length);
        if (parts.length > 1 && Integer.parseInt(parts[index]) == lastSelectedId)
            index = (index + 1 + RANDOM.nextInt(parts.length - 1)) % parts.length;
        int selected = Integer.parseInt(parts[index]);
        lastSelectedId = selected;
        activeRenderId = selected;
        if (isHost()) writeCache(String.valueOf(selected));
        return selected;
    }

    private static String renderId() {
        if (activeRenderId > 0) return String.valueOf(activeRenderId);
        return firstId(currentId());
    }

    private static File cacheFile() {
        Context context = Cfg.ctx();
        if (context == null) return null;
        File dir = new File(context.getFilesDir(), "files");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, CACHE_NAME);
    }

    private static boolean isHost() {
        Context context = Cfg.ctx();
        return context != null && "com.tencent.mobileqq".equals(context.getPackageName());
    }

    private static void deleteCache() {
        File file = cacheFile();
        if (file != null && file.exists()) file.delete();
    }

    private static boolean writeCache(String id) {
        File file = cacheFile();
        if (file == null || normalize(id).length() == 0) return false;
        String json = "{\"animations\":{\"stc1\":{\"align\":\"BL\","
                + "\"alpha\":\"false\",\"count\":\"12\",\"cycle_count\":\"3\","
                + "\"rect\":[\"0\",\"-80\",\"56\",\"80\"],\"time\":\"100\","
                + "\"type\":\"static\",\"zip_name\":\"voice\"}},"
                + "\"color\":\"0xFFffffff\",\"id\":2727,\"key_animations\":[],"
                + "\"link_color\":\"0xFF04018d\",\"loopList\":[" + id + "],"
                + "\"name\":\"Zero Bubble Redirect\",\"version\":1516189158,"
                + "\"zoom_point\":[\"65\",\"56\"]}";
        try {
            FileOutputStream out = new FileOutputStream(file, false);
            out.write(json.getBytes("UTF-8"));
            out.close();
            return true;
        } catch (Throwable t) {
            Hooks.dbg("气泡配置写入失败: " + t);
            return false;
        }
    }

    private static void addHistory(String id) {
        String old = Cfg.value("bubble_redirect_history", "");
        java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<String>();
        ids.add(id);
        if (old != null) for (String part : old.split(","))
            if (normalize(part).length() > 0) ids.add(normalize(part));
        StringBuilder result = new StringBuilder();
        int count = 0;
        for (String value : ids) {
            if (count++ >= 8) break;
            if (result.length() > 0) result.append(',');
            result.append(value);
        }
        Cfg.setValue("bubble_redirect_history", result.toString());
    }

    private static void toast(final String text) {
        final Context context = Cfg.ctx();
        if (context == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private BubbleRedirect() { }
}
