package com.zero.qqmod;

import android.os.Handler;
import android.os.Looper;

/** 自动续火：群缓存、活跃排序、每日调度与文本发送。 */
public final class AutoFire {
    public static final class Group {
        public final String uin;
        public final String name;
        public final long activeAt;
        Group(String uin, String name, long activeAt) {
            this.uin = uin;
            this.name = name == null || name.length() == 0 ? uin : name;
            this.activeAt = activeAt;
        }
    }

    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static final java.util.Map<String, Long> activity =
            new java.util.concurrent.ConcurrentHashMap<String, Long>();
    private static ClassLoader loader;
    private static Runnable scheduled;
    private static long nextAt;
    private static final java.util.Random random = new java.util.Random();
    private static final java.util.concurrent.atomic.AtomicBoolean sending =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    private static final long MIN_GAP_MS = 5000L;
    private static final long MAX_GAP_MS = 30000L;

    public static void init(ClassLoader cl) {
        loader = cl;
        reschedule();
    }

    public static void observe(Object record) {
        if (record == null) return;
        try {
            if (record.getClass().getField("chatType").getInt(record) != 2) return;
            long uin = record.getClass().getField("peerUin").getLong(record);
            long time = record.getClass().getField("msgTime").getLong(record);
            if (uin > 0) activity.put(String.valueOf(uin), time);
        } catch (Throwable ignored) { }
    }

    public static java.util.List<Group> groups() {
        java.util.ArrayList<Group> out = new java.util.ArrayList<Group>();
        if (loader == null) return out;
        try {
            Class<?> qRoute = loader.loadClass("com.tencent.mobileqq.qroute.QRoute");
            Class<?> api = loader.loadClass("com.tencent.qqnt.troop.ITroopListRepoApi");
            Object repo = qRoute.getMethod("api", Class.class).invoke(null, api);
            Object list = repo.getClass().getMethod("getSortedJoinedTroopInfoFromCache").invoke(repo);
            if (list instanceof java.lang.Iterable) {
                for (Object info : (java.lang.Iterable) list) {
                    if (info == null) continue;
                    String uin = String.valueOf(info.getClass().getField("troopuin").get(info));
                    String official = firstString(info, "troopNameFromNT", "troopname", "troopName");
                    String remark = firstString(info, "troopRemarkFromNT", "troopRemark", "remarkName", "remark");
                    String displayName = official.length() == 0 ? uin : official;
                    if (remark.length() > 0 && !remark.equals(official))
                        displayName += "（" + remark + "）";
                    Long recent = activity.get(uin);
                    out.add(new Group(uin, displayName.length() == 0 ? uin : displayName,
                            recent == null ? 0L : recent.longValue()));
                }
            }
        } catch (Throwable t) {
            android.util.Log.e("Zero", "读取群列表失败", t);
        }
        java.util.Collections.sort(out, new java.util.Comparator<Group>() {
            @Override public int compare(Group a, Group b) {
                if (a.activeAt != b.activeAt) return a.activeAt < b.activeAt ? 1 : -1;
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        return out;
    }

    private static String firstString(Object object, String... names) {
        if (object == null) return "";
        for (String name : names) try {
            java.lang.reflect.Field field;
            try { field = object.getClass().getField(name); }
            catch (Throwable ignored) { field = object.getClass().getDeclaredField(name); field.setAccessible(true); }
            Object value = field.get(object);
            if (value != null && value != org.json.JSONObject.NULL) {
                String text = String.valueOf(value).trim();
                if (text.length() > 0 && !"null".equalsIgnoreCase(text)) return text;
            }
        } catch (Throwable ignored) { }
        return "";
    }

    public static java.util.LinkedHashSet<String> selected() {
        java.util.LinkedHashSet<String> result = new java.util.LinkedHashSet<String>();
        String raw = Cfg.value("auto_fire_groups", "");
        if (raw != null && raw.length() > 0) {
            for (String value : raw.split(",")) if (value.trim().length() > 0) result.add(value.trim());
        }
        return result;
    }

    public static void setSelected(java.util.Set<String> values) {
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (out.length() > 0) out.append(',');
            out.append(value);
        }
        Cfg.setValue("auto_fire_groups", out.toString());
    }

    public static String time() {
        String value = Cfg.value("auto_fire_time", Cfg.value("auto_fire", "23") + ":00");
        return validTime(value) ? value : "23:00";
    }

    public static void setTime(int hour, int minute) {
        hour = Math.max(0, Math.min(23, hour));
        minute = Math.max(0, Math.min(59, minute));
        Cfg.setValue("auto_fire_time", String.format(java.util.Locale.US, "%02d:%02d", hour, minute));
    }

    public static long nextAt() { return nextAt; }

    public static void reschedule() {
        if (scheduled != null) handler.removeCallbacks(scheduled);
        scheduled = null;
        nextAt = 0L;
        if (loader == null || !Cfg.on("auto_fire") || selected().isEmpty()) return;
        String[] part = time().split(":");
        java.util.Calendar cal = java.util.Calendar.getInstance();
        long now = System.currentTimeMillis();
        cal.setTimeInMillis(now);
        cal.set(java.util.Calendar.HOUR_OF_DAY, Integer.parseInt(part[0]));
        cal.set(java.util.Calendar.MINUTE, Integer.parseInt(part[1]));
        cal.set(java.util.Calendar.SECOND, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        boolean ranToday = today().equals(Cfg.value("auto_fire_last_date", ""));
        if (cal.getTimeInMillis() <= now || ranToday) cal.add(java.util.Calendar.DAY_OF_YEAR, 1);
        nextAt = cal.getTimeInMillis();
        scheduled = new Runnable() {
            @Override public void run() {
                new Thread(new Runnable() {
                    @Override public void run() { sendAll(); }
                }, "Zero-AutoFire").start();
                handler.post(new Runnable() { @Override public void run() { reschedule(); } });
            }
        };
        handler.postDelayed(scheduled, Math.max(1L, nextAt - now));
        android.util.Log.i("Zero", "自动续火已调度: " + new java.util.Date(nextAt));
    }

    private static void sendAll() {
        if (!sending.compareAndSet(false, true)) return;
        try {
            String day = today();
            if (day.equals(Cfg.value("auto_fire_last_date", ""))) return;
            // 社区实现 参考脚本在开始任务时即记录当天日期，避免重启后重复补发。
            Cfg.setValue("auto_fire_last_date", day);
            java.util.ArrayList<String> groups = new java.util.ArrayList<String>(selected());
            for (int i = 0; i < groups.size(); i++) {
                if (!Cfg.on("auto_fire")) break;
                String group = groups.get(i);
                try { sendText(group, Cfg.value("auto_fire_message", "续火")); }
                catch (Throwable t) { android.util.Log.e("Zero", "自动续火发送失败: " + group, t); }
                if (i + 1 < groups.size()) {
                    long gap = MIN_GAP_MS + random.nextInt((int) (MAX_GAP_MS - MIN_GAP_MS + 1L));
                    android.util.Log.i("Zero", "自动续火随机等待 " + gap + "ms");
                    try { Thread.sleep(gap); }
                    catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        } finally {
            sending.set(false);
        }
    }

    private static String today() {
        return new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                .format(new java.util.Date());
    }

    private static void sendText(String groupUin, String content) throws Throwable {
        Object mobileQQ = loader.loadClass("mqq.app.MobileQQ").getMethod("getMobileQQ").invoke(null);
        Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
        Class<?> kernelApi = loader.loadClass("com.tencent.qqnt.kernel.api.IKernelService");
        Object kernel = runtime.getClass().getMethod("getRuntimeService", Class.class, String.class)
                .invoke(runtime, kernelApi, "");
        Object wrapper = kernel.getClass().getMethod("getMsgService").invoke(kernel);
        Object service = wrapper.getClass().getMethod("getService").invoke(wrapper);
        Class<?> contactClass = loader.loadClass("com.tencent.qqnt.kernelpublic.nativeinterface.Contact");
        Object contact = contactClass.getConstructor(int.class, String.class, String.class)
                .newInstance(2, groupUin, "");
        Class<?> qRoute = loader.loadClass("com.tencent.mobileqq.qroute.QRoute");
        Class<?> utilApi = loader.loadClass("com.tencent.qqnt.msg.api.IMsgUtilApi");
        Object util = qRoute.getMethod("api", Class.class).invoke(null, utilApi);
        Object element = util.getClass().getMethod("createTextElement", String.class).invoke(util, content);
        java.util.ArrayList<Object> elements = new java.util.ArrayList<Object>();
        elements.add(element);
        Object unique = call(service, "generateMsgUniqueId", 2, System.currentTimeMillis());
        call(service, "sendMsg", unique, contact, elements, new java.util.HashMap<Object, Object>(), null);
        android.util.Log.i("Zero", "自动续火已发送: " + groupUin);
    }

    private static Object call(Object target, String name, Object... args) throws Throwable {
        for (java.lang.reflect.Method method : target.getClass().getMethods()) {
            if (!name.equals(method.getName()) || method.getParameterTypes().length != args.length) continue;
            try { method.setAccessible(true); return method.invoke(target, args); }
            catch (IllegalArgumentException ignored) { }
        }
        for (java.lang.reflect.Method method : target.getClass().getDeclaredMethods()) {
            if (!name.equals(method.getName()) || method.getParameterTypes().length != args.length) continue;
            try { method.setAccessible(true); return method.invoke(target, args); }
            catch (IllegalArgumentException ignored) { }
        }
        throw new NoSuchMethodException(name);
    }

    private static boolean validTime(String value) {
        if (value == null || !value.matches("\\d{2}:\\d{2}")) return false;
        try {
            String[] p = value.split(":");
            return Integer.parseInt(p[0]) < 24 && Integer.parseInt(p[1]) < 60;
        } catch (Throwable ignored) { return false; }
    }

    private AutoFire() { }
}
