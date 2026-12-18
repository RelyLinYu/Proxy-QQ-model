package com.zero.qqmod;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

/**
 * 各功能的具体 hook。
 *
 * 现状：骨架版本。大部分功能只保留"读配置 + 尝试挂载"的框架，
 * 具体锚点（QQ 内部类名/方法名）要逐个确认后再填。
 */
public final class Hooks {
    private static final ThreadLocal<Boolean> fakeOwnerResending=new ThreadLocal<Boolean>();
    private static final String TAG_ENTRY = "zero_setting_entry";
    private static final java.util.Set<Object> nativeAdaptersInjected =
            java.util.Collections.newSetFromMap(
                    new java.util.WeakHashMap<Object, Boolean>());
    static final String SETTING_FRAGMENT = "com.tencent.mobileqq.setting.main.MainSettingFragment";

    /** 最近一次 resume 的宿主 Activity，View 的 Context 扒不到 Activity 时用它兜底。 */
    private static java.lang.ref.WeakReference<Activity> lastActivity =
            new java.lang.ref.WeakReference<Activity>(null);
    private static volatile String currentGroupUin = "";
    private static volatile int currentChatType;
    private static volatile String currentPeerUid = "";
    private static volatile String currentGuildId = "";
    private static volatile String currentGroupName = "";
    private static volatile ClassLoader hostClassLoader;
    private static final java.util.Map<View, Boolean> jsonSendButtons =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, Boolean>());

    static void setLastActivity(Activity a) {
        lastActivity = new java.lang.ref.WeakReference<Activity>(a);
    }

    static Activity lastActivity() {
        return lastActivity == null ? null : lastActivity.get();
    }

    static String currentGroupUin() {
        return currentGroupUin == null ? "" : currentGroupUin;
    }

    static boolean hasCurrentChat() {
        return currentChatType != 0 && currentPeerUid != null && currentPeerUid.length() > 0;
    }

    static int currentChatType() { return currentChatType; }
    static String currentPeerUid() { return currentPeerUid == null ? "" : currentPeerUid; }
    static String currentGuildId() { return currentGuildId == null ? "" : currentGuildId; }

    static String currentGroupName() {
        return currentGroupName == null ? "" : currentGroupName;
    }

    static ClassLoader hostClassLoader() { return hostClassLoader; }

    /** 把数字字段名 JSON 编码成单个消息 element，并发送到当前会话。 */
    static void sendPbElementCurrent(String json) throws Throwable {
        if (!hasCurrentChat() || hostClassLoader == null)
            throw new IllegalStateException("请先进入聊天页面");
        org.json.JSONObject object=new org.json.JSONObject(json);
        byte[] element=encodePbObject(object);
        if(element.length==0)throw new IllegalArgumentException("PB 内容为空");
        String peer=currentPeerUid();int chat=currentChatType();
        byte[] peerBody=chat==1?pbBytes(2,peer.getBytes("UTF-8")):pbVarint(1,Long.parseLong(peer));
        byte[] route=pbBytes(1,pbBytes(chat,peerBody));
        byte[] rich=pbBytes(3,pbBytes(1,pbBytes(2,element)));
        java.util.Random random=new java.util.Random();
        byte[] request=pbMessage(route,rich,pbVarint(4,random.nextInt(Integer.MAX_VALUE)),pbVarint(5,random.nextInt(Integer.MAX_VALUE)));
        sendRawService(hostClassLoader,"MessageSvc.PbSendMsg",request);
    }

    private static byte[] encodePbObject(org.json.JSONObject object)throws Throwable{
        java.util.ArrayList<byte[]> fields=new java.util.ArrayList<byte[]>();
        java.util.ArrayList<String> names=new java.util.ArrayList<String>();
        java.util.Iterator<String> iterator=object.keys();while(iterator.hasNext())names.add(iterator.next());
        java.util.Collections.sort(names,new java.util.Comparator<String>(){@Override public int compare(String a,String b){return Integer.valueOf(a).compareTo(Integer.valueOf(b));}});
        for(String name:names){int field=Integer.parseInt(name);if(field<=0)throw new IllegalArgumentException("PB 字段必须是正整数: "+name);Object value=object.get(name);if(value instanceof org.json.JSONArray){org.json.JSONArray array=(org.json.JSONArray)value;for(int i=0;i<array.length();i++)fields.add(encodePbValue(field,array.get(i)));}else fields.add(encodePbValue(field,value));}
        return pbMessage(fields.toArray(new byte[fields.size()][]));
    }

    private static byte[] encodePbValue(int field,Object value)throws Throwable{
        if(value==null||value==org.json.JSONObject.NULL)return pbBytes(field,new byte[0]);
        if(value instanceof org.json.JSONObject)return pbBytes(field,encodePbObject((org.json.JSONObject)value));
        if(value instanceof Boolean)return pbVarint(field,((Boolean)value).booleanValue()?1:0);
        if(value instanceof Number)return pbVarint(field,((Number)value).longValue());
        String text=String.valueOf(value);
        if(text.startsWith("base64:"))return pbBytes(field,android.util.Base64.decode(text.substring(7),android.util.Base64.DEFAULT));
        return pbBytes(field,text.getBytes("UTF-8"));
    }

    /** 从 NT 消息元素中提取可再次编辑的数字字段 PB JSON。只接受含字段 53 的元素。 */
    static String extractPbCard(Object record){
        if(record==null)return null;
        try{String gift=extractTextGiftPb(record);if(gift!=null)return gift;return findPbCard(record,0,new java.util.IdentityHashMap<Object,Boolean>());}catch(Throwable ignored){return null;}
    }

    /** QQ 9.3.15 收到礼物后不保留原始 PB，而是解码成 TextGiftElement。 */
    private static String extractTextGiftPb(Object record)throws Throwable{
        java.lang.reflect.Field elementsField=record.getClass().getField("elements");Object raw=elementsField.get(record);if(!(raw instanceof java.util.List))return null;
        for(Object element:(java.util.List)raw){if(element==null)continue;java.lang.reflect.Field giftField;try{giftField=element.getClass().getField("textGiftElement");}catch(Throwable e){continue;}Object gift=giftField.get(element);if(gift==null)continue;
            org.json.JSONObject body=new org.json.JSONObject();body.put("1",0);
            putGiftField(body,"2",gift,"giftName",false);putGiftField(body,"3",gift,"receiverUin",true);putGiftField(body,"4",gift,"receiverNick",false);putGiftField(body,"5",gift,"senderUin",true);putGiftField(body,"6",gift,"senderNick",false);putGiftField(body,"7",gift,"giftId",true);body.put("8",new org.json.JSONObject());putGiftField(body,"10",gift,"price",true);putGiftField(body,"11",gift,"level",true);putGiftField(body,"12",gift,"charmValue",false);
            org.json.JSONObject root=new org.json.JSONObject(),field53=new org.json.JSONObject();field53.put("1",41);field53.put("2",body);root.put("53",field53);Compatibility.record("PB 提取","已从 TextGiftElement 重建礼物 PB");return root.toString();
        }return null;
    }
    private static void putGiftField(org.json.JSONObject out,String pb,Object source,String field,boolean number)throws Throwable{java.lang.reflect.Field f=source.getClass().getField(field);Object value=f.get(source);if(value==null)return;if(number&&value instanceof Number)out.put(pb,((Number)value).longValue());else out.put(pb,String.valueOf(value));}

    private static String findPbCard(Object value,int depth,java.util.IdentityHashMap<Object,Boolean> seen)throws Throwable{
        if(value==null||depth>8||seen.containsKey(value))return null;seen.put(value,Boolean.TRUE);
        byte[] raw=pbRawBytes(value);
        if(raw!=null){String hit=decodePbCardBytes(raw);if(hit!=null)return hit;}
        if(value instanceof java.util.List){for(Object item:(java.util.List)value){String hit=findPbCard(item,depth+1,seen);if(hit!=null)return hit;}return null;}
        if(value instanceof java.util.Map){for(Object item:((java.util.Map)value).values()){String hit=findPbCard(item,depth+1,seen);if(hit!=null)return hit;}return null;}
        if(value.getClass().isArray()&&!value.getClass().getComponentType().isPrimitive()){int n=java.lang.reflect.Array.getLength(value);for(int i=0;i<n;i++){String hit=findPbCard(java.lang.reflect.Array.get(value,i),depth+1,seen);if(hit!=null)return hit;}return null;}
        String name=value.getClass().getName();if(name.startsWith("java.")||name.startsWith("android.")||name.startsWith("kotlin."))return null;
        for(Class<?> c=value.getClass();c!=null;c=c.getSuperclass())for(java.lang.reflect.Field field:c.getDeclaredFields()){if(java.lang.reflect.Modifier.isStatic(field.getModifiers()))continue;try{field.setAccessible(true);String hit=findPbCard(field.get(value),depth+1,seen);if(hit!=null)return hit;}catch(Throwable ignored){}}
        return null;
    }

    private static byte[] pbRawBytes(Object value){
        try{
            if(value instanceof byte[])return (byte[])value;
            if(value instanceof java.nio.ByteBuffer){java.nio.ByteBuffer b=((java.nio.ByteBuffer)value).duplicate();byte[] out=new byte[b.remaining()];b.get(out);return out;}
            try{java.lang.reflect.Method m=value.getClass().getMethod("toByteArray");if(m.getParameterTypes().length==0&&m.getReturnType()==byte[].class){Object out=m.invoke(value);if(out instanceof byte[])return(byte[])out;}}catch(Throwable ignored){}
        }catch(Throwable ignored){}
        return null;
    }

    private static String decodePbCardBytes(byte[] data){
        if(data==null||data.length<3||data.length>1048576)return null;
        org.json.JSONObject parsed=decodePbObject(data,0);
        org.json.JSONObject card=findPb53Object(parsed,0);
        if(card!=null)return card.toString();
        // 礼物卡常把单个消息 element 包在更大的业务 PB 中。外层含有旧版
        // 解码器不认识的字段时，整棵解析会失败；直接扫描 field 53 的 tag，
        // 只解码它自己的 length-delimited payload。
        for(int i=0;i<data.length-2;i++)try{
            int[] p={i};long tag=Proto.varint(data,p);
            if((tag>>>3)!=53||(tag&7)!=2)continue;
            int len=(int)Proto.varint(data,p);
            if(len<=0||p[0]+len>data.length)continue;
            byte[] payload=java.util.Arrays.copyOfRange(data,p[0],p[0]+len);
            Object value=decodePbObject(payload,0);if(value==null)value=decodePbScalar(payload);
            org.json.JSONObject root=new org.json.JSONObject();root.put("53",value);return root.toString();
        }catch(Throwable ignored){}
        return null;
    }

    private static org.json.JSONObject findPb53Object(Object value,int depth){
        if(value==null||depth>10)return null;
        if(value instanceof org.json.JSONObject){
            org.json.JSONObject object=(org.json.JSONObject)value;
            if(object.has("53"))return object;
            java.util.Iterator<String> keys=object.keys();
            while(keys.hasNext()){org.json.JSONObject hit=findPb53Object(object.opt(keys.next()),depth+1);if(hit!=null)return hit;}
        }else if(value instanceof org.json.JSONArray){
            org.json.JSONArray array=(org.json.JSONArray)value;
            for(int i=0;i<array.length();i++){org.json.JSONObject hit=findPb53Object(array.opt(i),depth+1);if(hit!=null)return hit;}
        }
        return null;
    }

    private static org.json.JSONObject decodePbObject(byte[] data,int depth){
        if(depth>8||data==null||data.length==0)return null;try{org.json.JSONObject out=new org.json.JSONObject();int[] pos={0};int count=0;while(pos[0]<data.length&&count++<256){long tag=Proto.varint(data,pos);int field=(int)(tag>>>3),wire=(int)(tag&7);if(field<=0)return null;Object decoded;if(wire==0)decoded=Long.valueOf(Proto.varint(data,pos));else if(wire==1){if(pos[0]+8>data.length)return null;decoded="fixed64:"+hexPb(data,pos[0],8);pos[0]+=8;}else if(wire==2){int len=(int)Proto.varint(data,pos);if(len<0||pos[0]+len>data.length)return null;byte[] payload=java.util.Arrays.copyOfRange(data,pos[0],pos[0]+len);pos[0]+=len;org.json.JSONObject nested=decodePbObject(payload,depth+1);decoded=nested!=null?nested:decodePbScalar(payload);}else if(wire==5){if(pos[0]+4>data.length)return null;decoded="fixed32:"+hexPb(data,pos[0],4);pos[0]+=4;}else return null;putPbValue(out,String.valueOf(field),decoded);}return pos[0]==data.length&&out.length()>0?out:null;}catch(Throwable ignored){return null;}
    }
    private static String hexPb(byte[] data,int start,int length){StringBuilder out=new StringBuilder(length*2);for(int i=0;i<length;i++){int v=data[start+i]&255;if(v<16)out.append('0');out.append(Integer.toHexString(v));}return out.toString();}

    private static Object decodePbScalar(byte[] payload){try{String text=new String(payload,"UTF-8");if(text.length()>0&&java.util.Arrays.equals(text.getBytes("UTF-8"),payload)){boolean readable=true;for(int i=0;i<text.length();i++){char c=text.charAt(i);if(c<0x20&&c!='\n'&&c!='\r'&&c!='\t'){readable=false;break;}}if(readable)return text;}}catch(Throwable ignored){}return "base64:"+android.util.Base64.encodeToString(payload,android.util.Base64.NO_WRAP);}
    private static void putPbValue(org.json.JSONObject out,String key,Object value)throws Throwable{if(!out.has(key)){out.put(key,value);return;}Object old=out.get(key);org.json.JSONArray array;if(old instanceof org.json.JSONArray)array=(org.json.JSONArray)old;else{array=new org.json.JSONArray();array.put(old);}array.put(value);out.put(key,array);}

    /** 给当前聊天页的发送按钮安装 JSON 长按发送。开关位于“构造 Ark 卡片”页。 */
    static void bindJsonSendButton(Activity activity) {
        if (activity == null || activity.getWindow() == null || !hasCurrentChat()) return;
        bindJsonSendButtonIn(activity, activity.getWindow().getDecorView());
    }

    private static void bindJsonSendButtonIn(final Activity activity, View view) {
        if (view == null) return;
        if (view instanceof TextView) {
            CharSequence value = ((TextView) view).getText();
            if (value != null && "发送".contentEquals(value) && view.isShown()
                    && !jsonSendButtons.containsKey(view)) {
                jsonSendButtons.put(view, Boolean.TRUE);
                view.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View button) {
                        if (!"1".equals(Cfg.value("json_sender_enabled", "0"))) return false;
                        EditText input = findVisibleInput(activity.getWindow().getDecorView());
                        String raw = input == null ? "" : input.getText().toString().trim();
                        try {
                            org.json.JSONObject object = new org.json.JSONObject(raw);
                            if (!object.has("app") || !object.has("view") || !object.has("meta"))
                                throw new org.json.JSONException("缺少 app、view 或 meta");
                            ArkBuilder.sendCurrent(activity, object.toString());
                            if (input != null) input.setText("");
                            showHostToast("Ark 卡片已发送");
                        } catch (Throwable error) {
                            dbg("JSON 发送器失败: " + error);
                            showHostToast("JSON 代码错误");
                        }
                        return true;
                    }
                });
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                bindJsonSendButtonIn(activity, group.getChildAt(i));
        }
    }

    private static EditText findVisibleInput(View view) {
        if (view instanceof EditText && view.isShown()) {
            EditText input = (EditText) view;
            if (input.hasFocus()) return input;
        }
        EditText fallback = null;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                EditText result = findVisibleInput(group.getChildAt(i));
                if (result != null) {
                    if (result.hasFocus()) return result;
                    fallback = result;
                }
            }
        }
        return fallback;
    }

    /** 标注需重启的功能只在 QQ 启动时装 Hook；其余开关立即重绑当前可见页面。 */
    static void onFeatureToggle(String id) {
        if (id == null || "hide_qqshow".equals(id) || "hide_sys_time".equals(id)
                || "unblock_risk_url".equals(id) || "skip_scan".equals(id)) return;
        Activity activity = lastActivity();
        if ("anonymize".equals(id)) refreshAnonymize(activity);
        if ("repeat".equals(id)) refreshRepeatComponents();
        if ("block_revoke".equals(id)) refreshAntiRevokeRows();
        if ("show_msg_time".equals(id) || "show_sender_version".equals(id)) refreshMessageTimeRows();
        refreshVisibleContent(activity);
        if ("auto_fire".equals(id)) AutoFire.reschedule();
    }

    private static void refreshVisibleContent(Activity activity) {
        if (activity == null || activity.getWindow() == null) return;
        final View root = activity.getWindow().getDecorView();
        if (root == null) return;
        notifyAdapters(root, java.util.Collections.newSetFromMap(
                new java.util.IdentityHashMap<Object, Boolean>()));
        root.requestLayout();
        root.invalidate();
        // Compose/RecyclerView 有时会在菜单 Overlay 移除后才完成一次布局，再补一次同帧队列刷新。
        root.post(new Runnable() {
            @Override public void run() {
                notifyAdapters(root, java.util.Collections.newSetFromMap(
                        new java.util.IdentityHashMap<Object, Boolean>()));
                root.requestLayout();
                root.invalidate();
            }
        });
    }

    private static void notifyAdapters(View view, java.util.Set<Object> notified) {
        Object adapter = null;
        if (view instanceof android.widget.AdapterView) {
            adapter = ((android.widget.AdapterView) view).getAdapter();
        } else if ("androidx.recyclerview.widget.RecyclerView"
                .equals(view.getClass().getName())) {
            try { adapter = view.getClass().getMethod("getAdapter").invoke(view); }
            catch (Throwable ignored) { }
        }
        if (adapter != null && notified.add(adapter)) {
            try { adapter.getClass().getMethod("notifyDataSetChanged").invoke(adapter); }
            catch (Throwable t) {
                try { de.robv.android.xposed.XposedHelpers.callMethod(adapter, "notifyDataSetChanged"); }
                catch (Throwable ignored) { }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                notifyAdapters(group.getChildAt(i), notified);
        }
    }

    /** 诊断用：设置页 hook 命中的方法数 / 是否插入成功 */
    static int hookCount = -1;
    static boolean entryInserted = false;
    static String targetClass = "-";
    private static boolean diagShown = false;

    public static void install(LoadPackageParam lp, ClassLoader runtimeClassLoader) {
        final ClassLoader cl = runtimeClassLoader != null ? runtimeClassLoader : lp.classLoader;
        hostClassLoader = cl;
        XposedBridge.log("[Zero] 开始安装功能钩子，可用开关数=" + Cfg.enabledCount());
        dbg("功能 Hook 使用 ClassLoader=" + cl);

        // 用户明确要求不要浮层：设置页顶部那条白卡片已彻底移除
        // hookSettingEntry(cl);
        // 设置入口只由 Activity 首帧前的 QUIListItemAdapter 精确路径插入。
        // 旧的 Provider 路径会抢先生成无图标条目，并把它放到搜索框下方。

        hookPlusMenu(cl);
        hookBubbleButton();
        hookCurrentAioContact(cl);
        hookOwnerBadgeFeature(cl);
        hookVConsole(cl);
        hookActivityBackDispatch(cl);
        hookVoiceToText(cl);
        hookFlashPhoto(cl);
        hookEmotionAsPicture(cl);
        hookExactMessageCount(cl);
        hookRemoveForwardLimit(cl);
        hookAutoRenameApk(cl);
        MediaFeatures.install(cl);
        hookOutgoingMessageDecorators(cl);
        hookTranslator(cl);
        hookTranslateEnhance(cl);
        hookCustomDice(cl);
        BubbleRedirect.install(cl);
        hookFlashPhotoLabel(cl);
        showAtTargetClassLoader = cl;
        dbg("显示艾特对象 Hook 已安装: AIO 消息行更新");
        hookNativeRepeatComponent(cl);
        hookRepeatMenu(cl);
        hookAnonymize(cl);
        hookHeaderAnonymize();
        hookNativeBatchRecall(cl);
        hookLocalTextEdit(cl);
        hookImageDeobfuscate(cl);
        hookQuoteRecord(cl);
        hookCardParser(cl);
        hookVoiceForward(cl, lp.appInfo);
        hookAntiRevoke(cl);
        hookFileDownloadCount(cl);
        groupTitleClassLoader = cl;
        AutoFire.init(cl);
        Compatibility.finishScan();

        // 隐藏聊天里居中显示的系统时间：两条路一起上
        //   A. 从组件表 SparseArray 里把 AIOTimestampComponent 摘掉
        //   B. 组件绑定消息时，把它内部那个时间 TextView 直接 GONE
        tryInstall("隐藏系统时间", "hide_sys_time", new Runnable() {
            @Override
            public void run() {
                // A
                try {
                    Class<?> cls = de.robv.android.xposed.XposedHelpers.findClass(
                            "com.tencent.mobileqq.aio.msglist.holder.AIOItemComponentProvider$mComponentList$2",
                            cl);
                    de.robv.android.xposed.XposedBridge.hookAllMethods(cls, "invoke", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                Object r = p.getResult();
                                if (!(r instanceof android.util.SparseArray)) return;
                                android.util.SparseArray sa = (android.util.SparseArray) r;
                                for (int i = sa.size() - 1; i >= 0; i--) {
                                    Object v = sa.valueAt(i);
                                    if (v != null && "com.tencent.mobileqq.aio.msglist.holder.component.timestamp.AIOTimestampComponent"
                                            .equals(v.getClass().getName())) {
                                        sa.remove(sa.keyAt(i));
                                        logOnce("hide_time_A", "A 命中并移除时间组件");
                                    }
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                } catch (Throwable t) {
                    XposedBridge.log("[Zero] A 路失败: " + t);
                }

                // B
                try {
                    Class<?> ts = de.robv.android.xposed.XposedHelpers.findClass(
                            "com.tencent.mobileqq.aio.msglist.holder.component.timestamp.AIOTimestampComponent",
                            cl);
                    XC_MethodHook hideTimeViews = new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            hideTimestampComponentViews(p.thisObject);
                        }
                    };
                    int hooked = 0;
                    for (java.lang.reflect.Method method : ts.getDeclaredMethods()) {
                        // 绑定/刷新方法在不同热更新版本中名称会变化，统一在实例方法返回后
                        // 扫描组件持有的 View；排除纯 getter，避免无意义的高频调用。
                        if (java.lang.reflect.Modifier.isStatic(method.getModifiers())
                                || method.getParameterTypes().length > 4) continue;
                        XposedBridge.hookMethod(method, hideTimeViews);
                        hooked++;
                    }
                    dbg("隐藏系统时间组件兜底已安装: " + hooked + " 个方法");
                } catch (Throwable t) {
                    XposedBridge.log("[Zero] B 路失败: " + t);
                }
            }
        });

        // 屏蔽 QQ 秀头像：AIAvatarSwitchApiImpl.hasAvatarUrlOrInfo(long) 恒返回 false
        tryInstall("屏蔽 QQ 秀", "hide_qqshow", new Runnable() {
            @Override
            public void run() {
                int installed = 0;
                // QQ 新版会在 WebView 创建前把链接包装成安全页，先在 Activity 跳转层解包。
                XC_MethodHook intentHook = new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("unblock_risk_url")) return;
                        for (int i = 0; i < p.args.length; i++) if (p.args[i] instanceof android.content.Intent) {
                            android.content.Intent intent = (android.content.Intent) p.args[i];
                            String wrapped = intent.getDataString();
                            String target = extractRiskTarget(wrapped);
                            String[] keys = {"url","target","target_url","jumpurl","jump_url","redirect_url"};
                            if (target == null) for (String key : keys) {
                                String value = intent.getStringExtra(key);
                                String decoded = extractRiskTarget(value);
                                if (decoded != null) { intent.putExtra(key, decoded); target = decoded; break; }
                            }
                            if (target != null && wrapped != null && isRiskBlockUrl(wrapped))
                                intent.setData(android.net.Uri.parse(target));
                        }
                    }
                };
                installed += XposedBridge.hookAllMethods(Activity.class, "startActivity", intentHook).size();
                installed += XposedBridge.hookAllMethods(Activity.class, "startActivityForResult", intentHook).size();
                try {
                    Class<?> cls = de.robv.android.xposed.XposedHelpers.findClass(
                            "com.tencent.mobileqq.ai.avatar.api.impl.AIAvatarSwitchApiImpl", cl);
                    java.util.Set<XC_MethodHook.Unhook> hooks = XposedBridge.hookAllMethods(
                            cls, "hasAvatarUrlOrInfo", new XC_MethodHook() {
                                @Override protected void afterHookedMethod(MethodHookParam p) {
                                    p.setResult(Boolean.FALSE);
                                }
                            });
                    if (hooks != null) installed += hooks.size();
                } catch (Throwable t) { dbg("屏蔽 QQ 秀头像路径失败: " + t); }

                // 不拦截 FriendProfileCardActivity.handleSwitchVasCard。该方法负责
                // 个性名片渲染，阻断后资料页会退化成灰黑色兜底页面。
                dbg("屏蔽 QQ 秀头像 Hook 已安装: " + installed + " 个方法");
            }
        });

        // 解除风险网页拦截：按 WebView 实例记住真实链接，避免不同网页之间串地址。
        tryInstall("解除风险拦截", "unblock_risk_url", new Runnable() {
            @Override
            public void run() {
                int installed = 0;
                String[] webViews = {"com.tencent.biz.pubaccount.CustomWebView",
                        "com.tencent.smtt.sdk.WebView"};
                java.util.Set<java.lang.reflect.Method> seen =
                        new java.util.HashSet<java.lang.reflect.Method>();
                for (String webViewName : webViews) try {
                Class<?> cls = de.robv.android.xposed.XposedHelpers.findClass(webViewName, cl);
                for (java.lang.reflect.Method method : cls.getDeclaredMethods()) {
                    Class<?>[] types = method.getParameterTypes();
                    if (!"loadUrl".equals(method.getName()) || types.length == 0
                            || types[0] != String.class || !seen.add(method)) continue;
                    method.setAccessible(true);
                    XposedBridge.hookMethod(method, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            try {
                                String url = (String) p.args[0];
                                if (url == null || url.length() == 0) return;
                                if (isRiskBlockUrl(url)) {
                                    String target;
                                    synchronized (riskTargetUrls) {
                                        target = riskTargetUrls.get(p.thisObject);
                                    }
                                    if (target == null || target.length() == 0)
                                        target = latestRiskTarget;
                                    if (target == null || target.length() == 0)
                                        target = extractRiskTarget(url);
                                    if (target != null && target.length() > 0
                                            && !isRiskBlockUrl(target)) {
                                        p.args[0] = target;
                                        logOnce("risk_url_bypassed",
                                                "已把风险拦截页替换为原始链接");
                                    }
                                } else {
                                    latestRiskTarget = url;
                                    synchronized (riskTargetUrls) {
                                        riskTargetUrls.put(p.thisObject, url);
                                    }
                                }
                            } catch (Throwable t) {
                                logOnce("risk_url_error", "风险链接处理失败: " + t);
                            }
                        }
                    });
                    installed++;
                }
                } catch (Throwable pathError) {
                    dbg("解除风险拦截路径失败: " + webViewName + " / " + pathError);
                }
                dbg("解除风险拦截 Hook 已安装: " + installed + " 个 loadUrl 重载，process="
                        + android.app.Application.getProcessName());
            }
        });

        // 解除扫码限制：同时处理登录确认倒计时，以及长按识别/相册扫码的风险检查。
        tryInstall("解除扫码限制", "skip_scan", new Runnable() {
            @Override
            public void run() {
                int installed = 0;
                try {
                    Class<?> cls = de.robv.android.xposed.XposedHelpers.findClass(
                            "com.tencent.biz.qrcode.activity.QRLoginAuthActivity", cl);
                    de.robv.android.xposed.XposedHelpers.findAndHookMethod(cls, "doOnCreate",
                            android.os.Bundle.class, new XC_MethodHook() {
                                @Override
                                protected void afterHookedMethod(MethodHookParam p) {
                                    try {
                                        Object self = p.thisObject;
                                        for (java.lang.reflect.Field f : self.getClass().getDeclaredFields()) {
                                            if (!"com.tencent.biz.qui.quibutton.QUIButton"
                                                    .equals(f.getType().getName())) continue;
                                            f.setAccessible(true);
                                            final Object btn = f.get(self);
                                            if (btn == null) continue;
                                            new android.os.Handler(android.os.Looper.getMainLooper())
                                                    .postDelayed(new Runnable() {
                                                        @Override public void run() {
                                                            try {
                                                                btn.getClass().getMethod("setEnabled", boolean.class)
                                                                        .invoke(btn, true);
                                                            } catch (Throwable ignored) { }
                                                            try {
                                                                btn.getClass().getMethod("setType", int.class)
                                                                        .invoke(btn, 0);
                                                            } catch (Throwable ignored) { }
                                                        }
                                                    }, 120);
                                            break;
                                        }
                                    } catch (Throwable t) {
                                        logOnce("scan_wait_error", "扫码确认按钮刷新失败: " + t);
                                    }
                                }
                            });
                    installed++;
                } catch (Throwable t) {
                    dbg("扫码确认等待路径失败: " + t);
                }

                // 社区实现 的实际方案：QrAgentLoginManager 的风险检查参数中，
                // boolean=true 表示执行限制检查；长按识别与相册扫码都从这里进入。
                try {
                    Class<?> manager = de.robv.android.xposed.XposedHelpers.findClass(
                            "com.tencent.open.agent.QrAgentLoginManager", cl);
                    for (java.lang.reflect.Method method : manager.getDeclaredMethods()) {
                        Class<?>[] types = method.getParameterTypes();
                        if (method.getReturnType() != void.class) continue;
                        int boolIndex = -1;
                        boolean hasString = false;
                        boolean hasBundle = false;
                        for (int i = 0; i < types.length; i++) {
                            if (types[i] == boolean.class && boolIndex < 0) boolIndex = i;
                            else if (types[i] == String.class) hasString = true;
                            else if (types[i] == android.os.Bundle.class) hasBundle = true;
                        }
                        // 已知签名：(boolean, String, Bundle)，以及旧版静态桥接
                        // (QrAgentLoginManager, boolean, String, Bundle)。
                        if (boolIndex < 0 || !hasString || !hasBundle
                                || (types.length != 3 && types.length != 4)) continue;
                        method.setAccessible(true);
                        final int index = boolIndex;
                        XposedBridge.hookMethod(method, new XC_MethodHook() {
                            @Override protected void beforeHookedMethod(MethodHookParam p) {
                                p.args[index] = Boolean.FALSE;
                            }
                        });
                        installed++;
                    }
                } catch (Throwable t) {
                    dbg("扫码风险检查路径失败: " + t);
                }
                dbg("解除扫码限制 Hook 已安装: " + installed + " 个方法");
            }
        });
    }

    /** 社区实现 的三个发送属性功能，共用一次 QQ 9.3.15 sendMsg 前置处理。 */
    private static void hookOutgoingMessageDecorators(final ClassLoader cl) {
        try {
            Class<?> proxy = cl.loadClass(
                    "com.tencent.qqnt.kernel.nativeinterface.IKernelMsgService$CppProxy");
            int hooked = 0;
            for (java.lang.reflect.Method method : proxy.getDeclaredMethods()) {
                if (!"sendMsg".equals(method.getName())
                        || method.getParameterTypes().length < 4) continue;
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (p.args == null || p.args.length < 4
                                || !(p.args[2] instanceof java.util.List)
                                || !(p.args[3] instanceof java.util.Map)) return;
                        java.util.List elements = (java.util.List) p.args[2];
                        java.util.Map attrs = (java.util.Map) p.args[3];
                        try { MediaFeatures.convertVideoToBubble(cl, elements); }
                        catch (Throwable t) { dbg("视频转泡泡处理失败: " + t); }
                        try {
                            if (ImageController.beforeSend(elements)) {
                                p.setResult(null);
                                return;
                            }
                        } catch (Throwable t) { dbg("图片控制器处理失败: " + t); }
                        try { BubbleRedirect.applyNtAttributes(attrs); }
                        catch (Throwable t) { dbg("NT 气泡重定向处理失败: " + t); }
                        try { if (Cfg.on("image_ai_tag")) applyImageAiTag(elements); }
                        catch (Throwable t) { dbg("图片 AI Tag 处理失败: " + t); }
                        try {
                            if (Cfg.on("dragon_tag")) applyDragonTag(cl, elements, attrs);
                            else clearZeroDragonTag(attrs);
                        }
                        catch (Throwable t) { dbg("消息接龙 Tag 处理失败: " + t); }
                    }
                });
                hooked++;
            }
            dbg("社区实现 发送属性 Hook 已安装: sendMsg=" + hooked);
        } catch (Throwable t) { dbg("社区实现 发送属性 Hook 安装失败: " + t); }
    }

    private static void applyImageAiTag(java.util.List elements) throws Throwable {
        if (elements.size() != 1 || elements.get(0) == null) return;
        Object pic = readOrCall(elements.get(0), "picElement", "getPicElement");
        if (pic == null) return;
        setNumberField(pic, "picSubType", 14L);
        setNumberField(pic, "templateID", 11L);
    }

    private static void applyDragonTag(ClassLoader cl, java.util.List elements,
                                       java.util.Map attrs) throws Throwable {
        // 社区实现 会跳过单独发送的 faceType=3 大表情。
        if (elements.size() == 1 && elements.get(0) != null) {
            Object face = readOrCall(elements.get(0), "faceElement", "getFaceElement");
            if (face != null) {
                Object type = readOrCall(face, "faceType", "getFaceType");
                if (type instanceof Number && ((Number) type).intValue() == 3) return;
            }
        }
        Class<?> infoClass = cl.loadClass(
                "com.tencent.qqnt.kernel.nativeinterface.MsgAttributeInfo");
        Object info = null;
        for (java.lang.reflect.Constructor<?> constructor : infoClass.getDeclaredConstructors()) {
            Class<?>[] types = constructor.getParameterTypes();
            if (types.length != 19) continue;
            Object[] args = new Object[types.length];
            for (int i = 0; i < types.length; i++) args[i] = defaultValue(types[i]);
            args[0] = Integer.valueOf(21);
            args[1] = Long.valueOf(0L);
            constructor.setAccessible(true);
            info = constructor.newInstance(args);
            break;
        }
        if (info == null) throw new NoSuchMethodException("MsgAttributeInfo(19)");
        Class<?> dragonClass = cl.loadClass(
                "com.tencent.qqnt.kernel.nativeinterface.GroupDragonLadderAttr");
        java.lang.reflect.Constructor<?> dragonCtor = dragonClass.getDeclaredConstructor();
        dragonCtor.setAccessible(true);
        Object dragon = dragonCtor.newInstance();
        setNumberField(dragon, "dragonLadderId", 114514L);
        setObjectField(info, "groupDragonLadder", dragon);
        attrs.put(Integer.valueOf(21), info);
    }

    /** QQ 会复用上一条发送的属性 Map；关闭时只移除 Zero 写入的接龙标记。 */
    private static void clearZeroDragonTag(java.util.Map attrs) throws Throwable {
        Object info = attrs.get(Integer.valueOf(21));
        if (info == null) return;
        Object dragon = readOrCall(info, "groupDragonLadder", "getGroupDragonLadder");
        if (dragon == null) return;
        Object id = readOrCall(dragon, "dragonLadderId", "getDragonLadderId");
        if (id instanceof Number && ((Number) id).longValue() == 114514L)
            attrs.remove(Integer.valueOf(21));
    }

    private static Object readOrCall(Object target, String field, String getter) throws Throwable {
        if (target == null) return null;
        try {
            java.lang.reflect.Field f = findField(target.getClass(), field);
            f.setAccessible(true);
            return f.get(target);
        } catch (Throwable ignored) {
            java.lang.reflect.Method m = target.getClass().getMethod(getter);
            m.setAccessible(true);
            return m.invoke(target);
        }
    }

    private static void setObjectField(Object target, String name, Object value) throws Throwable {
        java.lang.reflect.Field field = findField(target.getClass(), name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void setNumberField(Object target, String name, long value) throws Throwable {
        java.lang.reflect.Field field = findField(target.getClass(), name);
        field.setAccessible(true);
        Class<?> type = field.getType();
        if (type == int.class || type == Integer.class) field.set(target, Integer.valueOf((int) value));
        else if (type == long.class || type == Long.class) field.set(target, Long.valueOf(value));
        else if (type == short.class || type == Short.class) field.set(target, Short.valueOf((short) value));
        else field.set(target, Long.valueOf(value));
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return Boolean.FALSE;
        if (type == char.class) return Character.valueOf((char) 0);
        if (type == byte.class) return Byte.valueOf((byte) 0);
        if (type == short.class) return Short.valueOf((short) 0);
        if (type == int.class) return Integer.valueOf(0);
        if (type == long.class) return Long.valueOf(0L);
        if (type == float.class) return Float.valueOf(0f);
        if (type == double.class) return Double.valueOf(0d);
        return null;
    }

    /** 跟 社区实现 的脚本菜单使用同一份 AIOContact，上下文入口可直接取得当前群号。 */
    private static void hookCurrentAioContact(final ClassLoader cl) {
        try {
            Class<?> delegate = cl.loadClass("com.tencent.qqnt.aio.activity.AIODelegate");
            XposedBridge.hookAllMethods(delegate, "show", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object contact = p.thisObject.getClass().getMethod("getAIOContact")
                                .invoke(p.thisObject);
                        String text = String.valueOf(contact);
                        int type = parseContactInt(text, "chatType");
                        String peer = parseContactText(text, "peerUid");
                        String guild = parseContactText(text, "guildId");
                        currentChatType = type;
                        currentPeerUid = peer;
                        currentGuildId = guild;
                        currentGroupUin = type == 2 ? peer : "";
                        if (type != 2) currentGroupName = "";
                    } catch (Throwable t) {
                        currentGroupUin = "";
                        currentChatType = 0;
                        currentPeerUid = "";
                        currentGuildId = "";
                        currentGroupName = "";
                    }
                }
            });
            XposedBridge.hookAllMethods(delegate, "hide", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    currentGroupUin = "";
                    currentChatType = 0;
                    currentPeerUid = "";
                    currentGuildId = "";
                    currentGroupName = "";
                }
            });
            dbg("当前群会话 Hook 已安装");
        } catch (Throwable t) {
            dbg("当前群会话 Hook 安装失败: " + t);
        }
    }

    private static int parseContactInt(String source, String key) {
        try { return Integer.parseInt(parseContactText(source, key)); }
        catch (Throwable ignored) { return 0; }
    }

    private static String parseContactText(String source, String key) {
        if (source == null) return "";
        String mark = key + "=";
        int start = source.indexOf(mark);
        if (start < 0) return "";
        start += mark.length();
        int end = source.indexOf(',', start);
        if (end < 0) end = source.indexOf(')', start);
        if (end < 0) end = source.length();
        String value = source.substring(start, end).trim();
        if (value.length() >= 2 && value.charAt(0) == '\''
                && value.charAt(value.length() - 1) == '\'')
            value = value.substring(1, value.length() - 1);
        return value;
    }

    /** 主页消息列表角标显示真实未读数，避免 QQ 在 99 之后折叠成 99+。 */
    private static void hookExactMessageCount(final ClassLoader cl) {
        try {
            final Class<?> badge = cl.loadClass("com.tencent.mobileqq.quibadge.QUIBadge");
            final java.lang.reflect.Field text = badge.getDeclaredField("mText");
            text.setAccessible(true);
            de.robv.android.xposed.XposedHelpers.findAndHookMethod(
                    badge, "updateNum", int.class, new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) throws Throwable {
                            if (!Cfg.on("exact_msg_count")) return;
                            text.set(p.thisObject, String.valueOf(((Integer) p.args[0]).intValue()));
                            if (p.thisObject instanceof View) {
                                ((View) p.thisObject).invalidate();
                            }
                        }
                    });
            dbg("具体消息数量 Hook 已安装");
        } catch (Throwable t) {
            dbg("具体消息数量 Hook 失败: " + t);
        }
    }

    /** 解除转发联系人时最多选择 9 人的本地选择器限制。 */
    private static void hookRemoveForwardLimit(final ClassLoader cl) {
        try {
            // QQ 9.3.15：toString 中标识为 ChatSelectorConfig，第三个构造参数是 maxSelectNumber。
            Class<?> config = cl.loadClass("d81.b");
            int hooked = 0;
            for (java.lang.reflect.Constructor<?> constructor : config.getDeclaredConstructors()) {
                Class<?>[] types = constructor.getParameterTypes();
                if (types.length < 3 || types[2] != int.class) continue;
                XposedBridge.hookMethod(constructor, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("remove_forward_limit")) return;
                        // 只改 QQ 原生“最多转发 9 人”的配置。截图转发等选择器也复用
                        // 此类，但有自己的上限；统一改成 MAX 会让其只剩保存本地。
                        if (p.args[2] instanceof Integer && ((Integer) p.args[2]) == 9)
                            p.args[2] = 100;
                    }
                });
                hooked++;
            }
            dbg("移除转发数量限制 Hook 已安装，构造方法=" + hooked);
        } catch (Throwable t) {
            dbg("移除转发数量限制 Hook 失败: " + t);
        }
    }

    /** 上传 APK 前只修改发送元素中的展示文件名，不移动或改写原文件。 */
    private static void hookAutoRenameApk(final ClassLoader cl) {
        try {
            Class<?> proxy = cl.loadClass(
                    "com.tencent.qqnt.kernel.nativeinterface.IKernelMsgService$CppProxy");
            int hooked = 0;
            for (java.lang.reflect.Method method : proxy.getDeclaredMethods()) {
                if (!"sendMsg".equals(method.getName())
                        || method.getParameterTypes().length < 3) continue;
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("auto_rename_apk") || p.args == null
                                || p.args.length < 3) return;
                        renameApkElements(p.args[2]);
                    }
                });
                hooked++;
            }
            dbg("上传 APK 重命名 Hook 已安装，sendMsg=" + hooked);
        } catch (Throwable t) {
            dbg("上传 APK 重命名 Hook 失败: " + t);
        }
    }

    private static final ThreadLocal<Boolean> translatorBypass = new ThreadLocal<Boolean>();

    /** 发送前识别自定义标记；网络翻译放到后台线程，成功后再调用原 sendMsg。 */
    private static void hookTranslator(final ClassLoader cl) {
        try {
            Class<?> proxy = cl.loadClass(
                    "com.tencent.qqnt.kernel.nativeinterface.IKernelMsgService$CppProxy");
            int hooked = 0;
            for (final java.lang.reflect.Method method : proxy.getDeclaredMethods()) {
                if (!"sendMsg".equals(method.getName())
                        || method.getParameterTypes().length < 3) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(final MethodHookParam p) {
                        if (Boolean.TRUE.equals(translatorBypass.get()) || !Cfg.on("translator")
                                || p.args == null || p.args.length < 3) return;
                        final String marker = Cfg.value("translator_marker", "fy");
                        if (marker == null || marker.length() == 0) return;
                        final TranslationInput input = findTranslationInput(p.args[2], marker);
                        if (input == null) return;
                        final Object target = p.thisObject;
                        final Object[] args = p.args.clone();
                        final String language = Cfg.value("translator_language", "en");
                        p.setResult(null);
                        new Thread(new Runnable() {
                            @Override public void run() {
                                try {
                                    String translated = translateWithFallback(input.source, language);
                                    if (translated == null || translated.trim().length() == 0)
                                        throw new java.io.IOException("empty translation");
                                    translated = cleanTranslation(input.source, translated);
                                    input.textElement.getClass().getField("content")
                                            // 普通空格会在 @ span 边界被 QQ 归一化；NBSP 会稳定显示为一个空格。
                                            .set(input.textElement, input.hasLeadingAt
                                                    ? "\u00a0" + translated : translated);
                                    translatorBypass.set(Boolean.TRUE);
                                    try { method.invoke(target, args); }
                                    finally { translatorBypass.remove(); }
                                } catch (Throwable t) {
                                    dbg("翻译机全部接口失败: " + t);
                                    showHostToast("暂无可用翻译接口");
                                }
                            }
                        }, "ZeroTranslator").start();
                    }
                });
                hooked++;
            }
            dbg("翻译机 Hook 已安装: sendMsg=" + hooked);
        } catch (Throwable t) { dbg("翻译机 Hook 安装失败: " + t); }
    }

    private static final class TranslationInput {
        final Object textElement;
        final Object lastAtElement;
        final String source;
        final boolean hasLeadingAt;
        TranslationInput(Object textElement, Object lastAtElement, String source, boolean hasLeadingAt) {
            this.textElement = textElement;
            this.lastAtElement = lastAtElement;
            this.source = source;
            this.hasLeadingAt = hasLeadingAt;
        }
    }

    /** 允许引用元素在最前面，再识别任意数量的 @ 和其后的第一段普通文本。 */
    private static TranslationInput findTranslationInput(Object elements, String marker) {
        if (!(elements instanceof java.util.List)) return null;
        boolean sawPlain = false;
        boolean sawAt = false;
        Object lastAt = null;
        for (Object element : (java.util.List) elements) {
            if (element == null) continue;
            try {
                Object text = element.getClass().getField("textElement").get(element);
                if (text == null) {
                    if (!sawPlain && isReplyElement(element)) continue;
                    return null;
                }
                int atType = text.getClass().getField("atType").getInt(text);
                if (atType != 0) {
                    if (sawPlain) return null;
                    sawAt = true;
                    lastAt = text;
                    continue;
                }
                if (sawPlain) return null;
                sawPlain = true;
                String raw = String.valueOf(text.getClass().getField("content").get(text));
                int start = 0;
                while (start < raw.length() && Character.isWhitespace(raw.charAt(start))) start++;
                if (!raw.startsWith(marker, start)) return null;
                String source = raw.substring(start + marker.length()).trim();
                if (source.length() == 0) return null;
                return new TranslationInput(text, lastAt, source, sawAt);
            } catch (Throwable ignored) { return null; }
        }
        return null;
    }

    private static boolean isReplyElement(Object element) {
        if (element == null) return false;
        try {
            Object reply = element.getClass().getField("replyElement").get(element);
            if (reply != null) return true;
        } catch (Throwable ignored) { }
        try {
            Object reply = element.getClass().getMethod("getReplyElement").invoke(element);
            return reply != null;
        } catch (Throwable ignored) { return false; }
    }

    private static String translateWithFallback(String text, String language) throws Throwable {
        String colloquial = colloquialTranslation(text, language);
        if (colloquial != null) return colloquial;
        // 固定优先级，避免低质量匿名接口抢先返回并覆盖百度结果。
        String[] providers = new String[]{"baidu", "tencent", "fallback"};
        for (String provider : providers) {
            try {
                String result = translateOne(provider, text, language);
                if (isCredibleTranslation(text, result, language)) return result.trim();
            } catch (Throwable ignored) { }
        }
        throw new java.io.IOException("no provider");
    }

    private static String colloquialTranslation(String text, String language) {
        String value = text == null ? "" : text.trim();
        if (!"en".equals(language)) return null;
        if ("笑死我了".equals(value) || "笑死".equals(value)) return "That's hilarious";
        if ("妈妈".equals(value)) return "Mom";
        if ("你好".equals(value)) return "Hello";
        if ("早上好".equals(value) || "早安".equals(value)) return "Good morning";
        return null;
    }

    private static boolean isCredibleTranslation(String source, String result, String language) {
        if (result == null) return false;
        String value = result.trim();
        if (value.length() == 0 || value.equals(source)) return false;
        if ("ru".equals(language)) return value.matches(".*[\u0400-\u04ff].*");
        if ("en".equals(language)) return value.matches(".*[A-Za-z].*");
        return true;
    }

    private static String cleanTranslation(String source, String result) {
        String value = result == null ? "" : result.trim();
        // 部分匿名接口会在结果前混入 EQHO/EQHO Translation 之类的服务标记。
        value = value.replaceFirst("(?i)^EQHO(?:\\s+Translation)?\\s*[:：-]?\\s*", "");
        // 源文没有句末标点时，不接受接口擅自添加的感叹号或句号。
        String src = source == null ? "" : source.trim();
        if (!src.matches(".*[。！？.!?]$"))
            value = value.replaceFirst("[.!！。]+$", "");
        return value.trim();
    }

    private static String translateOne(String provider, String text, String language) throws Throwable {
        String target = "ja".equals(language) ? "ja" : "ru".equals(language) ? "ru" : "en";
        if ("tencent".equals(provider)) {
            org.json.JSONObject body = new org.json.JSONObject();
            body.put("header", new org.json.JSONObject().put("fn", "auto_translation"));
            body.put("type", "plain").put("model_category", "normal");
            body.put("source", new org.json.JSONObject().put("lang", "auto")
                    .put("text_list", new org.json.JSONArray().put(text)));
            body.put("target", new org.json.JSONObject().put("lang", target));
            org.json.JSONObject json = new org.json.JSONObject(http(
                    "https://transmart.qq.com/api/imt", "POST", body.toString(), "application/json"));
            org.json.JSONArray records = json.optJSONArray("records");
            if (records != null && records.length() > 0) {
                org.json.JSONObject first = records.optJSONObject(0);
                if (first != null) return first.optString("target_text", "");
            }
            org.json.JSONObject translated = json.optJSONObject("target");
            org.json.JSONArray texts = translated == null ? null : translated.optJSONArray("text_list");
            if (texts != null && texts.length() > 0) return texts.optString(0, "");
        } else if ("baidu".equals(provider)) {
            String baiduTarget = "ja".equals(target) ? "jp" : target;
            String url = "https://fanyi.baidu.com/transapi?from=auto&to=" + baiduTarget
                    + "&query=" + java.net.URLEncoder.encode(text, "UTF-8");
            org.json.JSONObject json = new org.json.JSONObject(http(url, "GET", null, null));
            org.json.JSONArray data = json.optJSONArray("data");
            if (data != null && data.length() > 0) return data.getJSONObject(0).optString("dst", "");
        } else {
            String url = "https://api.mymemory.translated.net/get?q="
                    + java.net.URLEncoder.encode(text, "UTF-8") + "&langpair=zh-CN%7C" + target;
            org.json.JSONObject json = new org.json.JSONObject(http(url, "GET", null, null));
            org.json.JSONObject data = json.optJSONObject("responseData");
            if (data != null) return data.optString("translatedText", "");
        }
        throw new java.io.IOException(provider + " unavailable");
    }

    private static String http(String url, String method, String body, String contentType) throws Throwable {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection)
                new java.net.URL(url).openConnection();
        c.setConnectTimeout(3500); c.setReadTimeout(5000); c.setUseCaches(false);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Zero/1.14");
        c.setRequestProperty("Accept", "application/json,text/plain,*/*");
        if ("POST".equals(method)) {
            c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setRequestProperty("Content-Type", contentType);
            byte[] bytes = body.getBytes("UTF-8");
            java.io.OutputStream out = c.getOutputStream(); out.write(bytes); out.close();
        }
        java.io.InputStream in = c.getResponseCode() >= 200 && c.getResponseCode() < 300
                ? c.getInputStream() : c.getErrorStream();
        if (in == null) throw new java.io.IOException("HTTP " + c.getResponseCode());
        java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n;
        while ((n = in.read(buf)) >= 0) data.write(buf, 0, n);
        in.close(); c.disconnect();
        return new String(data.toByteArray(), "UTF-8");
    }

    private static void showHostToast(final String message) {
        final android.content.Context context = Cfg.ctx();
        if (context == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { android.widget.Toast.makeText(context, message,
                    android.widget.Toast.LENGTH_SHORT).show(); }
        });
    }

    /** 社区实现 RandomFaceFeature 的 QQ 9.3.15 路径：拦截三种原生随机表情。 */
    private static void hookCustomDice(final ClassLoader cl) {
        try {
            final Class<?> service = cl.loadClass("com.tencent.qqnt.kernel.api.impl.MsgService");
            int hooked = 0;
            for (final java.lang.reflect.Method method : service.getDeclaredMethods()) {
                if (!"sendMsg".equals(method.getName())
                        || method.getParameterTypes().length != 5) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(final MethodHookParam p) {
                        if (!Cfg.on("custom_dice") || p.args == null || p.args.length < 3
                                || !(p.args[2] instanceof java.util.List)) return;
                        java.util.List list = (java.util.List) p.args[2];
                        if (list.isEmpty()) return;
                        final String faceText = randomFaceText(list.get(0));
                        final String title;
                        final String[] choices;
                        if ("/骰子".equals(faceText)) {
                            title = "自定义骰子";
                            choices = new String[]{"随机", "一直转", "1点", "2点",
                                    "3点", "4点", "5点", "6点"};
                        } else if ("/包剪锤".equals(faceText)) {
                            title = "自定义猜拳";
                            choices = new String[]{"随机", "无结果", "布", "剪刀", "石头"};
                        } else if ("/篮球".equals(faceText)) {
                            title = "自定义投篮";
                            choices = new String[]{"随机", "原地拍", "空心球", "转圈进",
                                    "卡篮筐", "转圈出", "三不沾"};
                        } else return;
                        final Object receiver = p.thisObject;
                        final Object[] args = p.args.clone();
                        final Object contact = p.args[1];
                        Activity activity = lastActivity();
                        if (activity == null || activity.isFinishing()) return;
                        p.setResult(null);
                        dbg("自定义随机表情已拦截: " + faceText);
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(
                                new Runnable() {
                            @Override public void run() {
                                Activity current = lastActivity();
                                if (current == null || current.isFinishing()
                                        || current.getWindow() == null) {
                                    try {
                                        XposedBridge.invokeOriginalMethod(method, receiver, args);
                                    } catch (Throwable t) {
                                        dbg("随机表情原发送兜底失败: " + t);
                                    }
                                    return;
                                }
                                try {
                                    Panel.showRandomFaceSelector(current, title, choices,
                                            new Panel.RandomFaceChoice() {
                                        @Override public void choose(int index) {
                                            try {
                                                if (index == 0) {
                                                    XposedBridge.invokeOriginalMethod(
                                                            method, receiver, args);
                                                } else {
                                                    int chatType = contact.getClass()
                                                            .getField("chatType")
                                                            .getInt(contact);
                                                    String peerUid = String.valueOf(
                                                            contact.getClass()
                                                            .getField("peerUid")
                                                            .get(contact));
                                                    sendFixedRandomFace(cl, faceText,
                                                            index - 1, peerUid, chatType);
                                                }
                                                showHostToast("已发送：" + choices[index]);
                                            } catch (Throwable t) {
                                                dbg("自定义随机表情发送失败: " + t);
                                                showHostToast("发送失败");
                                            }
                                        }
                                    });
                                    dbg("自定义随机表情选择框已显示: " + faceText);
                                } catch (Throwable t) {
                                    dbg("自定义随机表情选择框显示失败: " + t);
                                    try {
                                        XposedBridge.invokeOriginalMethod(
                                                method, receiver, args);
                                    } catch (Throwable fallback) {
                                        dbg("随机表情原发送兜底失败: " + fallback);
                                    }
                                }
                            }
                        });
                    }
                });
                hooked++;
            }
            dbg("自定义骰子/猜拳/投篮 Hook 已安装: sendMsg=" + hooked);
        } catch (Throwable t) { dbg("自定义随机表情 Hook 安装失败: " + t); }
    }

    private static String randomFaceText(Object element) {
        if (element == null) return "";
        try {
            if (element.getClass().getField("elementType").getInt(element) != 6) return "";
            Object face = element.getClass().getField("faceElement").get(element);
            return face == null ? "" : String.valueOf(face.getClass()
                    .getField("faceText").get(face));
        } catch (Throwable ignored) { return ""; }
    }

    /** 按 社区实现 makeBytes 的字段结构构造 MessageSvc.PbSendMsg。 */
    private static void sendFixedRandomFace(ClassLoader cl, String faceText, int result,
                                            String peerUid, int chatType) throws Throwable {
        String faceId; int faceIndex;
        if ("/骰子".equals(faceText)) { faceId = "33"; faceIndex = 358; }
        else if ("/包剪锤".equals(faceText)) { faceId = "34"; faceIndex = 359; }
        else if ("/篮球".equals(faceText)) { faceId = "114"; faceIndex = 114; }
        else throw new IllegalArgumentException("unsupported face");

        byte[] peerBody = chatType == 1
                ? pbBytes(2, peerUid.getBytes("UTF-8"))
                : pbVarint(1, Long.parseLong(peerUid));
        byte[] route = pbBytes(1, pbBytes(chatType, peerBody));
        java.util.ArrayList<byte[]> faceParts = new java.util.ArrayList<byte[]>();
        faceParts.add(pbBytes(1, "1".getBytes("UTF-8")));
        faceParts.add(pbBytes(2, faceId.getBytes("UTF-8")));
        faceParts.add(pbVarint(3, faceIndex));
        faceParts.add(pbVarint(4, 1));
        faceParts.add(pbVarint(5, 2));
        if (result == 0) faceParts.add(pbBytes(6, new byte[0]));
        else faceParts.add(pbVarint(6, result));
        faceParts.add(pbBytes(7, faceText.getBytes("UTF-8")));
        faceParts.add(pbVarint(9, 1));
        byte[] face = pbMessage(faceParts.toArray(new byte[faceParts.size()][]));
        byte[] rich = pbBytes(3, pbBytes(1, pbBytes(2, pbBytes(53, pbMessage(
                pbVarint(1, 37), pbBytes(2, face), pbVarint(3, 20))))));
        java.util.Random random = new java.util.Random();
        byte[] request = pbMessage(route, rich,
                pbVarint(4, random.nextInt(Integer.MAX_VALUE)),
                pbVarint(5, random.nextInt(Integer.MAX_VALUE)));
        sendRawService(cl, "MessageSvc.PbSendMsg", request);
    }

    private static void sendRawService(ClassLoader cl, String command, byte[] request)
            throws Throwable {
        Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                .getMethod("getMobileQQ").invoke(null);
        Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
        String account = String.valueOf(runtime.getClass().getMethod("getCurrentUin")
                .invoke(runtime));
        Class<?> messageClass = cl.loadClass("com.tencent.qphone.base.remote.ToServiceMsg");
        Object message = messageClass.getConstructor(String.class, String.class, String.class)
                .newInstance("mobileqq.service", account, command);
        messageClass.getMethod("putWupBuffer", byte[].class).invoke(message, request);
        messageClass.getMethod("addAttribute", String.class, Object.class)
                .invoke(message, "req_pb_protocol_flag", Boolean.TRUE);
        java.lang.reflect.Method send = null;
        for (Class<?> c = runtime.getClass(); c != null && send == null; c = c.getSuperclass())
            for (java.lang.reflect.Method m : c.getDeclaredMethods())
                if ("sendToService".equals(m.getName()) && m.getParameterTypes().length == 1) {
                    send = m; break;
                }
        if (send == null) throw new NoSuchMethodException("sendToService");
        send.setAccessible(true);
        send.invoke(runtime, message);
    }

    /** 社区实现 假群主：在群消息 PbSendMsg 的 rich 节点追加 37→19→4=300。 */
    private static void hookOwnerBadgeFeature(final ClassLoader cl) {
        try {
            Class<?> servlet=cl.loadClass("com.tencent.qqnt.kernel.msf.KernelServlet");
            XposedBridge.hookAllMethods(servlet,"sendToMSF",new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam p){
                    if(!Cfg.on("fake_group_owner")||Boolean.TRUE.equals(fakeOwnerResending.get())||p.args==null||p.args.length<2||p.args[1]==null)return;
                    try{
                        Object msg=p.args[1];
                        String cmd=String.valueOf(msg.getClass().getMethod("getServiceCmd").invoke(msg));
                        if(!"MessageSvc.PbSendMsg".equals(cmd))return;
                        byte[] raw=(byte[])msg.getClass().getMethod("getWupBuffer").invoke(msg);
                        if(raw==null||raw.length<5)return;
                        int prefix=(raw[0]&255)==0?4:0;
                        byte[] body=prefix==0?raw:java.util.Arrays.copyOfRange(raw,prefix,raw.length);
                        byte[] route1=Proto.fieldBytes(body,1);
                        byte[] route2=route1==null?null:Proto.fieldBytes(route1,2);
                        // 群聊路由必须存在 root.1.2.1；私聊不修改。
                        if(route2==null||Proto.fieldVarint(route2,1,0)<=0)return;
                        byte[] changed=updateFakeOwnerElements(body,new int[]{3,1},0);
                        if(changed==body)return;
                        // 与 社区实现 一致：取消原始 KernelServlet 请求，用完整 PB 重新发送。
                        // 避免宿主缓存的包长、校验信息仍指向修改前内容。
                        p.setResult(null);
                        fakeOwnerResending.set(Boolean.TRUE);
                        try{sendRawService(cl,"MessageSvc.PbSendMsg",changed);}
                        finally{fakeOwnerResending.remove();}
                        logOnce("fake_owner_sent","假群主字段已附加到群消息");
                    }catch(Throwable t){logOnce("fake_owner_error","假群主字段附加失败: "+t);}
                }});
            dbg("假群主 Hook 已安装");
        }catch(Throwable t){dbg("假群主 Hook 安装失败: "+t);}
    }

    /** 在 protobuf 指定 length-delimited 路径内追加完整编码字段，保留其余字节。 */
    private static byte[] appendInsidePath(byte[] data,int[] path,int depth,byte[] addition)throws Throwable{
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();int[] pos={0};boolean changed=false;
        while(pos[0]<data.length){int start=pos[0];long tag=Proto.varint(data,pos);int field=(int)(tag>>>3),wire=(int)(tag&7);
            if(!changed&&field==path[depth]&&wire==2){int len=(int)Proto.varint(data,pos);int payloadStart=pos[0];if(len<0||payloadStart+len>data.length)throw new java.io.EOFException();byte[] payload=java.util.Arrays.copyOfRange(data,payloadStart,payloadStart+len);byte[] next=depth+1==path.length?pbMessage(payload,addition):appendInsidePath(payload,path,depth+1,addition);out.write(pbBytes(field,next));pos[0]=payloadStart+len;changed=next!=payload;}else{Proto.skip(data,pos,wire);out.write(data,start,pos[0]-start);}
        }
        return changed?out.toByteArray():data;
    }

    /** 与 社区实现 OwnerBadgeFeature 对齐：遍历 rich.elements(字段 2)，有 37 就原位更新，
     * 没有 37 才追加一个新元素。 */
    private static byte[] updateFakeOwnerElements(byte[] data,int[] path,int depth)throws Throwable{
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();int[] pos={0};boolean pathChanged=false;
        while(pos[0]<data.length){int start=pos[0];long tag=Proto.varint(data,pos);int field=(int)(tag>>>3),wire=(int)(tag&7);
            if(!pathChanged&&field==path[depth]&&wire==2){int len=(int)Proto.varint(data,pos);int payloadStart=pos[0];if(len<0||payloadStart+len>data.length)throw new java.io.EOFException();byte[] payload=java.util.Arrays.copyOfRange(data,payloadStart,payloadStart+len);byte[] next=depth+1==path.length?updateFakeOwnerElementList(payload):updateFakeOwnerElements(payload,path,depth+1);out.write(pbBytes(field,next));pos[0]=payloadStart+len;pathChanged=next!=payload;}else{Proto.skip(data,pos,wire);out.write(data,start,pos[0]-start);}
        }
        return pathChanged?out.toByteArray():data;
    }

    private static byte[] updateFakeOwnerElementList(byte[] data)throws Throwable{
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();int[] pos={0};boolean found=false,changed=false;
        while(pos[0]<data.length){int start=pos[0];long tag=Proto.varint(data,pos);int field=(int)(tag>>>3),wire=(int)(tag&7);
            if(field==2&&wire==2){int len=(int)Proto.varint(data,pos);int payloadStart=pos[0];if(len<0||payloadStart+len>data.length)throw new java.io.EOFException();byte[] element=java.util.Arrays.copyOfRange(data,payloadStart,payloadStart+len);byte[] node=Proto.fieldBytes(element,37);if(node!=null){found=true;byte[] updated=upsertNestedVarint(element,new int[]{37,19},0,4,300);out.write(pbBytes(2,updated));changed|=updated!=element;}else out.write(data,start,payloadStart+len-start);pos[0]=payloadStart+len;}else{Proto.skip(data,pos,wire);out.write(data,start,pos[0]-start);}
        }
        if(!found){out.write(pbBytes(2,pbBytes(37,pbBytes(19,pbVarint(4,300)))));changed=true;}
        return changed?out.toByteArray():data;
    }

    private static byte[] upsertNestedVarint(byte[] data,int[] path,int depth,int valueField,long value)throws Throwable{
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();int[] pos={0};boolean found=false,changed=false;
        while(pos[0]<data.length){int start=pos[0];long tag=Proto.varint(data,pos);int field=(int)(tag>>>3),wire=(int)(tag&7);
            if(field==path[depth]&&wire==2){int len=(int)Proto.varint(data,pos);int payloadStart=pos[0];if(len<0||payloadStart+len>data.length)throw new java.io.EOFException();byte[] payload=java.util.Arrays.copyOfRange(data,payloadStart,payloadStart+len);byte[] next=depth+1==path.length?upsertVarint(payload,valueField,value):upsertNestedVarint(payload,path,depth+1,valueField,value);out.write(pbBytes(field,next));pos[0]=payloadStart+len;found=true;changed|=next!=payload;}else{Proto.skip(data,pos,wire);out.write(data,start,pos[0]-start);}
        }
        if(!found){byte[] nested=pbVarint(valueField,value);for(int i=path.length-1;i>=depth;i--)nested=pbBytes(path[i],nested);out.write(nested);changed=true;}
        return changed?out.toByteArray():data;
    }

    private static byte[] upsertVarint(byte[] data,int wanted,long value)throws Throwable{
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();int[] pos={0};boolean found=false,changed=false;
        while(pos[0]<data.length){int start=pos[0];long tag=Proto.varint(data,pos);int field=(int)(tag>>>3),wire=(int)(tag&7);if(field==wanted&&wire==0){long old=Proto.varint(data,pos);out.write(pbVarint(wanted,value));found=true;changed|=old!=value;}else{Proto.skip(data,pos,wire);out.write(data,start,pos[0]-start);}}
        if(!found){out.write(pbVarint(wanted,value));changed=true;}return changed?out.toByteArray():data;
    }

    /** 社区实现 VConsoleFeature：网页完成后注入本地浮动调试面板。 */
    private static void hookVConsole(final ClassLoader cl){
        try{
            Class<?> client=cl.loadClass("com.tencent.smtt.sdk.WebViewClient");
            XposedBridge.hookAllMethods(client,"onPageFinished",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam p){
                    if(!Cfg.on("inject_vconsole")||p.args==null||p.args.length<1||p.args[0]==null)return;
                    try{
                        Object web=p.args[0];Class<?> callback=cl.loadClass("com.tencent.smtt.sdk.ValueCallback");
                        String js="(function(){if(window.VConsole)return;var s=document.createElement('script');s.src='https://unpkg.com/vconsole@latest/dist/vconsole.min.js';s.onload=function(){window.__zeroVConsole=new VConsole();};document.head.appendChild(s);})();";
                        web.getClass().getMethod("evaluateJavascript",String.class,callback).invoke(web,js,null);
                    }catch(Throwable t){logOnce("vconsole_inject_error","VConsole 注入失败: "+t);}
                }});
            dbg("网页 VConsole Hook 已安装");
        }catch(Throwable t){dbg("网页 VConsole Hook 安装失败: "+t);}
    }

    private static void renameApkElements(Object elements) {
        if (!(elements instanceof Iterable)) return;
        for (Object element : (Iterable) elements) {
            if (element == null) continue;
            try {
                java.lang.reflect.Field fileElementField = element.getClass()
                        .getField("fileElement");
                Object fileElement = fileElementField.get(element);
                if (fileElement == null) continue;
                java.lang.reflect.Field nameField = fileElement.getClass().getField("fileName");
                java.lang.reflect.Field pathField = fileElement.getClass().getField("filePath");
                String oldName = (String) nameField.get(fileElement);
                if (oldName == null || !oldName.toLowerCase(java.util.Locale.ROOT)
                        .endsWith(".apk")) continue;
                String path = (String) pathField.get(fileElement);
                String renamed = buildApkUploadName(path, oldName);
                nameField.set(fileElement, renamed);
                logOnce("apk_rename_hit", "上传 APK 已重命名: " + renamed);
            } catch (Throwable t) {
                logOnce("apk_rename_element_error", "上传 APK 重命名失败: " + t);
            }
        }
    }

    private static String buildApkUploadName(String path, String oldName) {
        try {
            android.content.Context context = lastActivity();
            if (context == null) {
                context = (android.content.Context) Class.forName("android.app.ActivityThread")
                        .getMethod("currentApplication").invoke(null);
            }
            if (context != null && path != null && path.length() > 0
                    && new java.io.File(path).isFile()) {
                android.content.pm.PackageManager pm = context.getPackageManager();
                android.content.pm.PackageInfo info = pm.getPackageArchiveInfo(path, 128);
                if (info != null && info.applicationInfo != null) {
                    info.applicationInfo.sourceDir = path;
                    info.applicationInfo.publicSourceDir = path;
                    String label = String.valueOf(info.applicationInfo.loadLabel(pm))
                            .replaceAll("[\\/:*?\"<>|]", "").trim();
                    String version = info.versionName == null || info.versionName.trim().length() == 0
                            ? "未知版本" : info.versionName.trim();
                    if (label.length() > 0) return label + "_" + version + ".APK";
                }
            }
        } catch (Throwable t) {
            logOnce("apk_parse_error", "APK 信息解析失败: " + t);
        }
        if (oldName == null || oldName.length() == 0)
            return "未知应用_未知版本.APK";
        return oldName.replaceFirst("(?i)\\.apk$", ".APK");
    }

    /** 每个 WebView 各自保存最近的真实 URL。 */
    private static final java.util.Map<Object, String> riskTargetUrls =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Object, String>());
    private static volatile String latestRiskTarget = "";

    private static boolean isRiskBlockUrl(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("c.pc.qq.com") || lower.contains("urlsec.qq.com")
                || lower.contains("security.tencent.com") || lower.contains("safeurl")
                || lower.contains("urlcheck");
    }

    private static String extractRiskTarget(String url) {
        try {
            android.net.Uri uri = android.net.Uri.parse(url);
            String[] names = {"url", "target", "target_url", "jumpurl", "jump_url",
                    "pfurl", "dest", "destination", "redirect", "redirect_url", "original_url"};
            for (String name : names) {
                String value = uri.getQueryParameter(name);
                if (value == null || value.length() == 0) continue;
                for (int i = 0; i < 4; i++) {
                    String decoded = java.net.URLDecoder.decode(value, "UTF-8");
                    if (decoded.equals(value)) break;
                    value = decoded;
                }
                if (value.startsWith("http://") || value.startsWith("https://")) return value;
            }
        } catch (Throwable ignored) { }
        return null;
    }

    /**
     * 闪照破解。社区实现 的 MessageRecordHook 在 AIOMsgItem.getMsgRecord() 返回后处理：
     * subMsgType == 8194 时清除 8192 闪照位，QQ 随后会按普通图片渲染。
     */
    private static void hookFlashPhoto(final ClassLoader cl) {
        try {
            Class<?> itemClass = cl.loadClass(
                    "com.tencent.mobileqq.aio.msg.AIOMsgItem");
            java.lang.reflect.Method getRecord = itemClass.getDeclaredMethod("getMsgRecord");
            XposedBridge.hookMethod(getRecord, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("flash_photo")) return;
                    Object record = p.getResult();
                    if (record == null) return;
                    try {
                        java.lang.reflect.Field sub = record.getClass().getField("subMsgType");
                        int value = sub.getInt(record);
                        if (value != 8194) return;
                        sub.setInt(record, value & -8193);
                        try {
                            java.lang.reflect.Field guild = record.getClass().getField("guildName");
                            guild.set(record, "我是闪照");
                        } catch (Throwable ignored) { }
                        logOnce("flash_photo_hit",
                                "闪照破解已命中 AIOMsgItem.getMsgRecord，subMsgType=" + value);
                    } catch (Throwable t) {
                        logOnce("flash_photo_error", "闪照记录处理失败: " + t);
                    }
                }
            });
            dbg("闪照破解 Hook 已安装: AIOMsgItem.getMsgRecord，process="
                    + android.app.Application.getProcessName());
        } catch (Throwable t) {
            dbg("闪照破解 Hook 安装失败: " + t + "，process="
                    + android.app.Application.getProcessName());
        }
    }

    private static final String FLASH_MARKER = "我是闪照";
    private static final String FLASH_LABEL_TAG = "zero_flash_photo_label";
    private static final String FLASH_FRAME_TAG = "zero_flash_photo_frame";
    private static final String REPEAT_BUTTON_TAG = "zero_repeat_corner_button";
    private static final java.util.Set<android.widget.ImageView> repeatIconViews =
            java.util.Collections.newSetFromMap(
                    new java.util.WeakHashMap<android.widget.ImageView, Boolean>());
    private static final java.util.Map<android.widget.ImageView, Object[]> repeatComponentBindings =
            java.util.Collections.synchronizedMap(
                    new java.util.WeakHashMap<android.widget.ImageView, Object[]>());
    private static final java.util.WeakHashMap<View, Long> repeatTapTimes =
            new java.util.WeakHashMap<View, Long>();
    private static final String REVOKE_LABEL_TAG = "zero_revoke_message_label";
    private static final java.util.Set<String> revokedMessages =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    private static final java.util.Map<String, java.lang.ref.WeakReference<View>> boundMessageRows =
            java.util.Collections.synchronizedMap(
                    new java.util.HashMap<String, java.lang.ref.WeakReference<View>>());
    private static final java.util.Map<View, String> boundRowKeys =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, String>());
    private static final java.util.Map<View, TextView> revokeRowBadges =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, TextView>());
    private static final java.util.Map<View, android.graphics.drawable.Drawable> revokeOriginalBackgrounds =
            java.util.Collections.synchronizedMap(
                    new java.util.WeakHashMap<View, android.graphics.drawable.Drawable>());
    private static final java.util.Map<View, int[]> revokeOriginalPaddings =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, int[]>());
    private static final java.util.Set<TextView> anonymizedHeaderTexts =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<TextView, Boolean>());
    private static final java.util.Set<TextView> anonymizedTitleTexts =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<TextView, Boolean>());
    private static final java.util.Map<Object, java.lang.reflect.Method> anonymizeComponents =
            java.util.Collections.synchronizedMap(
                    new java.util.WeakHashMap<Object, java.lang.reflect.Method>());
    private static final java.util.Map<View, int[]> revokeStyledBounds =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, int[]>());
    private static final java.util.Map<View, TextView> messageTimeBadges =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, TextView>());
    private static final java.util.Map<View, TextView> senderVersionBadges =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, TextView>());
    private static final java.util.Map<String, Long> senderSubIds =
            java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<String, Long>());
    private static volatile long senderVersionCacheModified;
    private static final java.util.Map<View, Object[]> messageTimeRecords =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, Object[]>());
    private static final java.util.Map<View, int[]> messageTimeOriginalPaddings =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, int[]>());
    private static final java.util.Map<View, android.view.ViewTreeObserver.OnGlobalLayoutListener>
            messageTimeLayoutWatchers = java.util.Collections.synchronizedMap(
            new java.util.WeakHashMap<View, android.view.ViewTreeObserver.OnGlobalLayoutListener>());
    private static final java.util.Set<Class<?>> fileAdaptersHooked =
            java.util.Collections.synchronizedSet(new java.util.HashSet<Class<?>>());
    private static final java.util.Set<TextView> fileCountWatchers =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<TextView, Boolean>());
    private static final java.util.Map<String, Integer> fileDownloadCounts =
            java.util.Collections.synchronizedMap(new java.util.HashMap<String, Integer>());
    private static final java.util.Map<String, Integer> fileDownloadCountsByName =
            java.util.Collections.synchronizedMap(new java.util.HashMap<String, Integer>());
    private static final java.util.Map<View, Integer> hiddenNativeRepeatViews =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, Integer>());
    private static final java.util.Map<View, android.view.ViewTreeObserver.OnPreDrawListener> nativeRepeatGuards =
            java.util.Collections.synchronizedMap(
                    new java.util.WeakHashMap<View, android.view.ViewTreeObserver.OnPreDrawListener>());
    private static final java.util.Map<View, android.widget.ImageView> repeatButtonsByRows =
            java.util.Collections.synchronizedMap(
                    new java.util.WeakHashMap<View, android.widget.ImageView>());
    private static final java.util.Map<android.widget.ImageView, android.view.ViewTreeObserver.OnPreDrawListener> repeatCenterGuards =
            java.util.Collections.synchronizedMap(
                    new java.util.WeakHashMap<android.widget.ImageView, android.view.ViewTreeObserver.OnPreDrawListener>());
    private static final ThreadLocal<Integer> renderingFileDownloadCount = new ThreadLocal<Integer>();
    private static final ThreadLocal<FileCountTail> renderingFileCountTail =
            new ThreadLocal<FileCountTail>();
    private static final java.util.regex.Pattern DOWNLOAD_TIMES =
            java.util.regex.Pattern.compile("uint32_download_times=(\\d+)");

    /** 在闪照图片顶部中央显示半内半外的圆角标签。 */
    private static void hookFlashPhotoLabel(final ClassLoader cl) {
        try {
            final Class<?> vbClass = cl.loadClass(
                    "com.tencent.mobileqq.aio.msglist.holder.AIOBubbleMsgItemVB");
            Class<?> stateClass = cl.loadClass("com.tencent.mvi.base.mvi.MviUIState");
            java.lang.reflect.Method update = vbClass.getDeclaredMethod(
                    "handleUIState", stateClass);
            final java.lang.reflect.Method getItem = vbClass.getDeclaredMethod("U1");
            final java.lang.reflect.Method getRoot = vbClass.getDeclaredMethod("V1");
            getItem.setAccessible(true);
            getRoot.setAccessible(true);
            XposedBridge.hookMethod(update, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object item = getItem.invoke(p.thisObject);
                        View root = (View) getRoot.invoke(p.thisObject);
                        if (item == null || root == null) return;
                        Object record = item.getClass().getMethod("getMsgRecord").invoke(item);
                        boolean flash = Cfg.on("flash_photo") && record != null
                                && FLASH_MARKER.equals(String.valueOf(
                                record.getClass().getField("guildName").get(record)));
                        updateFlashLabel(root, flash);
                        updateAntiRevokeRow(root, record);
                        updateMessageTime(root, item, record);
                        if (Cfg.on("anonymize")) applyVisibleChatAnonymize(root, true);
                        updateShowAtTarget(root, record);
                        // 没有 QQ 原生 +1 组件的消息（语音、卡片、
                        // 聊天记录、群接龙等）仍需要 Zero 备用按钮。
                        updateRepeatButton(root, item, record, cl);
                        handleGroupTitleCommand(record);
                        AutoFire.observe(record);
                    } catch (Throwable t) {
                        logOnce("flash_label_error", "闪照标签更新失败: " + t);
                    }
                }
            });
            dbg("闪照标签 Hook 已安装: AIOBubbleMsgItemVB.handleUIState");
        } catch (Throwable t) {
            dbg("闪照标签 Hook 安装失败: " + t);
        }
    }

    private static void refreshMessageTimeRows() {
        java.util.ArrayList<java.util.Map.Entry<View, Object[]>> snapshot;
        synchronized (messageTimeRecords) {
            snapshot = new java.util.ArrayList<java.util.Map.Entry<View, Object[]>>(
                    messageTimeRecords.entrySet());
        }
        for (java.util.Map.Entry<View, Object[]> entry : snapshot) {
            Object[] value = entry.getValue();
            if (entry.getKey() != null && value != null && value.length >= 2)
                updateMessageTime(entry.getKey(), value[0], value[1]);
        }
    }

    /** 消息行左下角的完整发送时间；Overlay 不改变 QQ 原消息布局。 */
    private static void updateMessageTime(final View root, Object item, Object record) {
        if (!(root instanceof ViewGroup)) return;
        messageTimeRecords.put(root, new Object[]{item, record});
        TextView old = messageTimeBadges.get(root);
        TextView oldVersion = senderVersionBadges.get(root);
        final boolean showTime = Cfg.on("show_msg_time");
        final String senderVersion = Cfg.on("show_sender_version")
                ? senderVersionFor(record) : "";
        boolean enabled = (showTime || senderVersion.length() > 0) && record != null
                && !isSystemGrayMessage(root, item, record)
                && findViewGroupByClassName((ViewGroup) root,
                "com.tencent.qqnt.aio.holder.template.BubbleLayoutCompatPress") != null;
        if (!enabled) {
            if (old != null) {
                try { ((ViewGroup) root).getOverlay().remove(old); } catch (Throwable ignored) { }
                messageTimeBadges.remove(root);
            }
            if (oldVersion != null) {
                try { ((ViewGroup) root).getOverlay().remove(oldVersion); } catch (Throwable ignored) { }
                senderVersionBadges.remove(root);
            }
            android.view.ViewTreeObserver.OnGlobalLayoutListener watcher =
                    messageTimeLayoutWatchers.remove(root);
            if (watcher != null) {
                try {
                    if (root.getViewTreeObserver().isAlive())
                        root.getViewTreeObserver().removeOnGlobalLayoutListener(watcher);
                } catch (Throwable ignored) { }
            }
            int[] padding = messageTimeOriginalPaddings.remove(root);
            if (padding != null) {
                root.setPadding(padding[0], padding[1], padding[2], padding[3]);
                root.requestLayout();
            }
            return;
        }
        long seconds;
        try { seconds = record.getClass().getField("msgTime").getLong(record); }
        catch (Throwable t) { return; }
        if (seconds <= 0L) return;
        if (!messageTimeOriginalPaddings.containsKey(root)) {
            int[] padding = new int[]{root.getPaddingLeft(), root.getPaddingTop(),
                    root.getPaddingRight(), root.getPaddingBottom()};
            messageTimeOriginalPaddings.put(root, padding);
            root.setPadding(padding[0], padding[1], padding[2],
                    padding[3] + Ui.dp(root.getContext(), 26));
            root.requestLayout();
        }
        TextView badge = old;
        if (showTime && badge == null) {
            badge = senderInfoBadge(root);
            ((ViewGroup) root).getOverlay().add(badge);
            messageTimeBadges.put(root, badge);
        }
        if (!showTime && badge != null) {
            try { ((ViewGroup) root).getOverlay().remove(badge); } catch (Throwable ignored) { }
            messageTimeBadges.remove(root); badge = null;
        }
        if (badge != null) badge.setText(new java.text.SimpleDateFormat("yyyy MM.dd HH:mm:ss",
                java.util.Locale.getDefault()).format(new java.util.Date(seconds * 1000L)));
        TextView versionBadge = oldVersion;
        if (senderVersion.length() > 0 && versionBadge == null) {
            versionBadge = senderInfoBadge(root);
            ((ViewGroup) root).getOverlay().add(versionBadge);
            senderVersionBadges.put(root, versionBadge);
        }
        if (senderVersion.length() == 0 && versionBadge != null) {
            try { ((ViewGroup) root).getOverlay().remove(versionBadge); } catch (Throwable ignored) { }
            senderVersionBadges.remove(root); versionBadge = null;
        }
        if (versionBadge != null) versionBadge.setText(senderVersion);
        final TextView target = badge;
        final TextView versionTarget = versionBadge;
        Runnable layout = new Runnable() {
            @Override public void run() {
                if ((!Cfg.on("show_msg_time") && !Cfg.on("show_sender_version"))
                        || root.getWidth() <= 0 || root.getHeight() <= 0) return;
                android.graphics.Rect body = findMessageBodyBounds(root);
                int widthSpec = View.MeasureSpec.makeMeasureSpec(root.getWidth(), View.MeasureSpec.AT_MOST);
                int heightSpec = View.MeasureSpec.makeMeasureSpec(Ui.dp(root.getContext(), 22),
                        View.MeasureSpec.EXACTLY);
                if (target != null) target.measure(widthSpec, heightSpec);
                if (versionTarget != null) versionTarget.measure(widthSpec, heightSpec);
                int gap = Ui.dp(root.getContext(), 6);
                int left = body.left;
                int top = Math.max(0, body.bottom + Ui.dp(root.getContext(), 2));
                View measureAnchor = target != null ? target : versionTarget;
                android.graphics.Rect footer = findMessageFooterBounds(root, body, measureAnchor);
                boolean wrapped = footer != null;
                if (footer != null) {
                    // 用户要求已有群文件、AI、回应表情等标签时，两张信息卡整体换行。
                    left = body.left;
                    top = Math.max(top, footer.bottom + Ui.dp(root.getContext(), 2));
                }
                ensureMessageTimeBottomSpace(root, wrapped ? 50 : 26);
                int totalWidth = (target == null ? 0 : target.getMeasuredWidth())
                        + (versionTarget == null ? 0 : versionTarget.getMeasuredWidth())
                        + (target != null && versionTarget != null ? gap : 0);
                // 时间和版本必须同一行；右侧空间不足时整组向左移动。
                left = Math.max(0, Math.min(left, root.getWidth() - totalWidth));
                if (target != null) {
                    target.layout(left, top, left + target.getMeasuredWidth(), top + target.getMeasuredHeight());
                    left += target.getMeasuredWidth() + gap;
                }
                if (versionTarget != null) {
                    versionTarget.layout(left, top, left + versionTarget.getMeasuredWidth(),
                            top + versionTarget.getMeasuredHeight());
                }
            }
        };
        installMessageTimeLayoutWatcher(root, layout);
        root.post(layout);
        root.postDelayed(layout, 60L);
    }

    private static TextView senderInfoBadge(View root) {
        TextView badge = new TextView(root.getContext());
        badge.setTextSize(10f); badge.setTextColor(android.graphics.Color.rgb(174, 41, 51));
        badge.setGravity(android.view.Gravity.CENTER);
        badge.setPadding(Ui.dp(root.getContext(), 7), Ui.dp(root.getContext(), 2),
                Ui.dp(root.getContext(), 7), Ui.dp(root.getContext(), 2));
        badge.setBackground(Ui.round(android.graphics.Color.rgb(255, 235, 237),
                8, android.graphics.Color.rgb(245, 174, 181), 1f, root.getContext()));
        return badge;
    }

    /** 保存 MsgPush 中用于关联消息行的 sender/seq/random 与客户端 SubID。 */
    private static void captureSenderSubId(byte[] raw) throws Throwable {
        if (raw == null || raw.length == 0) return;
        // 社区实现 CommunityProto.readPacket：首字节为 0 时跳过 4 字节 WUP 包头。
        byte[] push = raw;
        if (raw.length >= 4 && (raw[0] & 0xff) == 0)
            push = java.util.Arrays.copyOfRange(raw, 4, raw.length);
        // 完全按 社区实现 SaveMessagePush 的层级：root.1=QQMessage，
        // QQMessage.1=MessageHead，QQMessage.2=MessageContentInfo。
        byte[] message;
        try { message = Proto.fieldBytes(push, 1); }
        catch (Throwable t) { throw new java.io.IOException("root: " + t, t); }
        if (message == null) return;
        byte[] head;
        byte[] meta;
        try { head = Proto.fieldBytes(message, 1); }
        catch (Throwable t) { throw new java.io.IOException("message.head: " + t, t); }
        try { meta = Proto.fieldBytes(message, 2); }
        catch (Throwable t) { throw new java.io.IOException("message.meta: " + t, t); }
        if (head == null || meta == null) return;
        long sender;
        long subId;
        long kind;
        // 社区实现 SaveMessagePush 先判断 msgType，仅处理 82/166。撤回等 528/732 推送的
        // MessageHead 没有 SubID，不能在类型过滤前扫描字段 4。
        try { kind = Proto.fieldVarint(meta, 1, 0); }
        catch (Throwable t) { throw new java.io.IOException("meta.kind: " + t, t); }
        if (kind != 82 && kind != 166) return;
        try { sender = Proto.fieldVarint(head, 1, 0); }
        catch (Throwable t) { throw new java.io.IOException("head.sender: " + t, t); }
        try { subId = Proto.fieldVarint(head, 4, 0); }
        catch (Throwable t) { throw new java.io.IOException("head.subId: " + t, t); }
        long seq;
        long random;
        try { seq = Proto.fieldVarint(meta, kind == 82 ? 5 : 11, 0); }
        catch (Throwable t) { throw new java.io.IOException("meta.seq: " + t, t); }
        try { random = Proto.fieldVarint(meta, 4, 0); }
        catch (Throwable t) { throw new java.io.IOException("meta.random: " + t, t); }
        if (sender <= 0 || subId <= 0 || seq <= 0) return;
        long normalizedRandom = random & 0xffffffffL;
        senderSubIds.put(sender + ":" + seq + ":" + normalizedRandom, subId);
        senderSubIds.put("sender-seq:" + sender + ":" + seq, subId);
        senderSubIds.put("seq-random:" + seq + ":" + normalizedRandom, subId);
        senderSubIds.put("seq:" + seq, subId);
        senderSubIds.put("sender:" + sender, subId);
        // onMsfPush 通常运行在 :MSF 进程，而消息行运行在 QQ 主进程。
        // Java Map 无法跨进程共享，因此像 社区实现 ConfigManager 一样持久化关联键。
        persistSenderSubId(sender, seq, normalizedRandom, subId);
        // 控制内存：只保存最近 1500 条推送。
        while (senderSubIds.size() > 1500) {
            java.util.Iterator<String> it = senderSubIds.keySet().iterator();
            if (!it.hasNext()) break; it.next(); it.remove();
        }
    }

    private static String senderVersionFor(Object record) {
        if (record == null) return "";
        try {
            long sender = recordNumber(record, "senderUin");
            long mine = currentAccountUin();
            if (mine > 0 && sender == mine) return currentHostVersion();
            long seq = recordNumber(record, "msgSeq");
            long random = recordNumber(record, "msgRandom") & 0xffffffffL;
            Long sub = senderSubIds.get(sender + ":" + seq + ":" + random);
            if (sub == null) sub = senderSubIds.get("sender-seq:" + sender + ":" + seq);
            if (sub == null) sub = senderSubIds.get("seq-random:" + seq + ":" + random);
            if (sub == null) sub = senderSubIds.get("seq:" + seq);
            if (sub == null) sub = senderSubIds.get("sender:" + sender);
            if (sub == null) sub = loadPersistedSenderSubId(sender, seq, random);
            return sub == null ? "" : describeSubId(sub.longValue());
        } catch (Throwable ignored) { return ""; }
    }

    private static java.io.File senderVersionCacheFile() {
        android.content.Context context = Cfg.ctx();
        return context == null ? null : new java.io.File(context.getFilesDir(),
                "zero_sender_versions.tsv");
    }

    /** :MSF 写入，主进程读取；一条消息保存精确键和 sender+seq 回退键。 */
    private static void persistSenderSubId(long sender, long seq, long random, long subId) {
        java.io.File file = senderVersionCacheFile();
        if (file == null) return;
        java.io.RandomAccessFile raf = null;
        java.nio.channels.FileLock lock = null;
        try {
            raf = new java.io.RandomAccessFile(file, "rw");
            lock = raf.getChannel().lock();
            // 控制缓存体积。达到上限时清空；新消息仍会立刻重新建立关联。
            if (raf.length() > 512 * 1024) raf.setLength(0);
            raf.seek(raf.length());
            String line = sender + ":" + seq + ":" + random + "\t" + subId + "\n"
                    + "sender-seq:" + sender + ":" + seq + "\t" + subId + "\n"
                    + "sender:" + sender + "\t" + subId + "\n";
            raf.write(line.getBytes("UTF-8"));
        } catch (Throwable t) {
            logOnce("sender_version_cache_write", "发送端版本跨进程缓存写入失败: " + t);
        } finally {
            try { if (lock != null) lock.release(); } catch (Throwable ignored) { }
            try { if (raf != null) raf.close(); } catch (Throwable ignored) { }
        }
    }

    private static Long loadPersistedSenderSubId(long sender, long seq, long random) {
        java.io.File file = senderVersionCacheFile();
        if (file == null || !file.isFile()) return null;
        String exact = sender + ":" + seq + ":" + random;
        String fallback = "sender-seq:" + sender + ":" + seq;
        String senderFallback = "sender:" + sender;
        long modified = file.lastModified();
        if (modified == senderVersionCacheModified) {
            Long cached = senderSubIds.get(exact);
            if (cached == null) cached = senderSubIds.get(fallback);
            if (cached == null) cached = senderSubIds.get(senderFallback);
            return cached;
        }
        java.io.RandomAccessFile raf = null;
        java.nio.channels.FileLock lock = null;
        try {
            raf = new java.io.RandomAccessFile(file, "r");
            lock = raf.getChannel().lock(0L, Long.MAX_VALUE, true);
            String line;
            while ((line = raf.readLine()) != null) {
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                String key = line.substring(0, tab);
                try { senderSubIds.put(key, Long.valueOf(line.substring(tab + 1).trim())); }
                catch (Throwable ignored) { }
            }
            senderVersionCacheModified = modified;
            Long found = senderSubIds.get(exact);
            if (found == null) found = senderSubIds.get(fallback);
            if (found == null) found = senderSubIds.get(senderFallback);
            return found;
        } catch (Throwable t) {
            logOnce("sender_version_cache_read", "发送端版本跨进程缓存读取失败: " + t);
            return null;
        } finally {
            try { if (lock != null) lock.release(); } catch (Throwable ignored) { }
            try { if (raf != null) raf.close(); } catch (Throwable ignored) { }
        }
    }

    private static long currentAccountUin() {
        try {
            ClassLoader cl = hostClassLoader;
            if (cl == null) return 0L;
            Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                    .getMethod("getMobileQQ").invoke(null);
            Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
            if (runtime == null) return 0L;
            try {
                Object value = runtime.getClass().getMethod("getLongAccountUin").invoke(runtime);
                return value instanceof Number ? ((Number) value).longValue() : Long.parseLong(String.valueOf(value));
            } catch (Throwable ignored) {
                Object value = runtime.getClass().getMethod("getAccount").invoke(runtime);
                return Long.parseLong(String.valueOf(value));
            }
        } catch (Throwable ignored) { return 0L; }
    }

    private static String currentHostVersion() {
        try {
            android.content.Context ctx = Cfg.ctx();
            if (ctx == null) return "手机QQ";
            android.content.pm.PackageInfo info = ctx.getPackageManager()
                    .getPackageInfo("com.tencent.mobileqq", 0);
            return "手机QQ " + info.versionName;
        } catch (Throwable ignored) { return "手机QQ"; }
    }

    private static long recordNumber(Object record, String name) throws Throwable {
        java.lang.reflect.Field field;
        try { field = record.getClass().getField(name); }
        catch (NoSuchFieldException e) { field = record.getClass().getDeclaredField(name); field.setAccessible(true); }
        Object value = field.get(record);
        return value instanceof Number ? ((Number) value).longValue() : Long.parseLong(String.valueOf(value));
    }

    /** 社区实现 本地 SubID 表的常用部分；移动端按中间四位兼容渠道尾号。 */
    private static String describeSubId(long id) {
        long[] mobile = {537378240L,537375290L,537372138L,537369800L,537367462L,537365124L,
                537360256L,537357472L,537353947L,537351303L,537348294L,537344684L,537341686L,
                537339354L,537339042L,537335432L,537333094L,537330096L,537327452L,537324432L,
                537323304L,537315787L,537312177L,537309839L,537306613L,537303053L};
        String[] mv = {"9.3.30","9.3.25","9.3.20","9.3.15","9.3.10","9.3.5",
                "9.3.0","9.2.95","9.2.90","9.2.85","9.2.80","9.2.75","9.2.70",
                "9.2.66","9.2.65","9.2.60","9.2.55","9.2.50","9.2.35","9.2.30",
                "9.2.27","9.2.20","9.2.15","9.2.10","9.2.5","9.2.0"};
        String value = String.valueOf(id);
        for (int i = 0; i < mobile.length; i++) {
            String known = String.valueOf(mobile[i]);
            if (value.length() >= 6 && known.length() >= 6
                    && value.substring(2, 6).equals(known.substring(2, 6))) return "手机QQ " + mv[i];
        }
        if (id == 537298352L || id == 537298410L) return "TIM 4.1.0";
        if (id == 537063883L) return "TIM 2.5.4";
        if (id == 537065138L || id == 537258298L) return "Watch QQ";
        // PC 三端的 SubID 尾号持续更新，明确识别常见范围，版本未知时仍显示设备。
        if (id == 537291048L || id == 537376308L) return "Windows QQ";
        if (id == 537128930L || id == 537346896L) return "macOS QQ";
        if (id == 537345891L || id == 537376344L) return "Linux QQ";
        return "未知QQ客户端 · SubID " + id;
    }

    /** 回应组件会在消息首次布局以后异步增加或扩宽，监听整棵消息行的布局实时让位。 */
    private static void installMessageTimeLayoutWatcher(
            final View root, final Runnable layout) {
        if (messageTimeLayoutWatchers.containsKey(root)) return;
        android.view.ViewTreeObserver.OnGlobalLayoutListener watcher =
                new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                    private boolean queued;
                    @Override public void onGlobalLayout() {
                        if (queued || !Cfg.on("show_msg_time")) return;
                        queued = true;
                        root.post(new Runnable() {
                            @Override public void run() {
                                queued = false;
                                layout.run();
                            }
                        });
                    }
                };
        messageTimeLayoutWatchers.put(root, watcher);
        root.getViewTreeObserver().addOnGlobalLayoutListener(watcher);
    }

    private static void ensureMessageTimeBottomSpace(View root, int extraDp) {
        int[] original = messageTimeOriginalPaddings.get(root);
        if (original == null) return;
        int wanted = original[3] + Ui.dp(root.getContext(), extraDp);
        if (root.getPaddingBottom() == wanted) return;
        root.setPadding(original[0], original[1], original[2], wanted);
        root.requestLayout();
    }

    /** 找出气泡左下方 QQ 已有的小灰字附属标签，并返回它们合并后的实际占位。 */
    private static android.graphics.Rect findMessageFooterBounds(
            View root, android.graphics.Rect body, View timeBadge) {
        if (!(root instanceof ViewGroup)) return null;
        android.graphics.Rect result = new android.graphics.Rect();
        View bubble = findViewGroupByClassName((ViewGroup) root,
                "com.tencent.qqnt.aio.holder.template.BubbleLayoutCompatPress");
        findMessageFooterBounds((ViewGroup) root, (ViewGroup) root, body, bubble,
                timeBadge, result);
        if (result.isEmpty()) {
            // 纯回应消息没有“群文件”等文字锚点：直接从气泡底边附近寻找
            // 位于气泡外的小型连续控件（表情、计数、添加回应按钮）。
            findPureReactionFooter((ViewGroup) root, (ViewGroup) root, body, bubble,
                    timeBadge, result);
        }
        // 文字只负责定位回应栏；再把同一水平带上的爱心、点赞、回应入口等
        // ImageView / 组合控件一并纳入占位，避免时间插进按钮之间。
        if (!result.isEmpty()) {
            android.graphics.Rect band = new android.graphics.Rect(result);
            expandMessageFooterBand((ViewGroup) root, (ViewGroup) root, body, bubble,
                    timeBadge, band, result);
        }
        return result.isEmpty() ? null : result;
    }

    private static void findPureReactionFooter(ViewGroup root, ViewGroup group,
                                               android.graphics.Rect body, View bubble,
                                               View timeBadge, android.graphics.Rect result) {
        int above = Ui.dp(root.getContext(), 4);
        int below = Ui.dp(root.getContext(), 38);
        int maxHeight = Ui.dp(root.getContext(), 46);
        int joinGap = Ui.dp(root.getContext(), 14);
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child == timeBadge || child == bubble || child.getVisibility() != View.VISIBLE
                    || child.getAlpha() <= 0f || child.getWidth() <= 0
                    || child.getHeight() <= 0 || isDescendantOf(child, bubble)) continue;
            android.graphics.Rect rect = new android.graphics.Rect(
                    0, 0, child.getWidth(), child.getHeight());
            try { root.offsetDescendantRectToMyCoords(child, rect); }
            catch (Throwable ignored) { rect.setEmpty(); }
            boolean footerBand = !rect.isEmpty() && rect.height() <= maxHeight
                    && rect.bottom >= body.bottom - above
                    && rect.top <= body.bottom + below
                    && rect.right >= body.left - joinGap;
            // 过滤细分隔线和整行透明占位，只保留真正可见的小控件/控件组。
            boolean usefulSize = rect.width() >= Ui.dp(root.getContext(), 18)
                    && rect.width() <= root.getWidth() - Ui.dp(root.getContext(), 8)
                    && rect.height() >= Ui.dp(root.getContext(), 16);
            if (footerBand && usefulSize) {
                if (result.isEmpty()) result.set(rect);
                else if (rect.left <= result.right + joinGap
                        && rect.right >= result.left - joinGap) result.union(rect);
            }
            if (child instanceof ViewGroup)
                findPureReactionFooter(root, (ViewGroup) child, body, bubble,
                        timeBadge, result);
        }
    }

    private static void findMessageFooterBounds(ViewGroup root, ViewGroup group,
                                                android.graphics.Rect body, View bubble,
                                                View timeBadge,
                                                android.graphics.Rect result) {
        int tolerance = Ui.dp(root.getContext(), 5);
        int maxBelow = Ui.dp(root.getContext(), 34);
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child == timeBadge || child.getVisibility() != View.VISIBLE
                    || child.getAlpha() <= 0f || child.getWidth() <= 0
                    || child.getHeight() <= 0) continue;
            if (child instanceof TextView) {
                TextView textView = (TextView) child;
                CharSequence chars = textView.getText();
                String text = chars == null ? "" : chars.toString().trim();
                android.graphics.Rect rect = new android.graphics.Rect(
                        0, 0, child.getWidth(), child.getHeight());
                try { root.offsetDescendantRectToMyCoords(child, rect); }
                catch (Throwable ignored) { rect.setEmpty(); }
                boolean namedFooter = text.contains("群文件")
                        || text.contains("回应消息") || text.contains("群接龙");
                boolean nearBubbleBottom = !rect.isEmpty()
                        && rect.bottom >= body.bottom - tolerance
                        && rect.top <= body.bottom + maxBelow
                        && rect.right >= body.left - tolerance;
                float scaledSize = textView.getTextSize()
                        / Math.max(1f, textView.getResources().getDisplayMetrics().scaledDensity);
                int color = textView.getCurrentTextColor();
                int red = android.graphics.Color.red(color);
                int green = android.graphics.Color.green(color);
                int blue = android.graphics.Color.blue(color);
                boolean graySmallText = scaledSize <= 14f
                        && Math.max(red, Math.max(green, blue))
                        - Math.min(red, Math.min(green, blue)) <= 28;
                boolean outsideBubble = bubble == null || !isDescendantOf(child, bubble);
                if (text.length() > 0 && nearBubbleBottom
                        && (namedFooter || (graySmallText && outsideBubble))) {
                    if (result.isEmpty()) result.set(rect);
                    else result.union(rect);
                }
            }
            if (child instanceof ViewGroup)
                findMessageFooterBounds(root, (ViewGroup) child, body, bubble,
                        timeBadge, result);
        }
    }

    private static void expandMessageFooterBand(ViewGroup root, ViewGroup group,
                                                android.graphics.Rect body, View bubble,
                                                View timeBadge, android.graphics.Rect band,
                                                android.graphics.Rect result) {
        int verticalGap = Ui.dp(root.getContext(), 5);
        int horizontalGap = Ui.dp(root.getContext(), 12);
        int maxHeight = Ui.dp(root.getContext(), 48);
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child == timeBadge || child == bubble || child.getVisibility() != View.VISIBLE
                    || child.getAlpha() <= 0f || child.getWidth() <= 0
                    || child.getHeight() <= 0) continue;
            android.graphics.Rect rect = new android.graphics.Rect(
                    0, 0, child.getWidth(), child.getHeight());
            try { root.offsetDescendantRectToMyCoords(child, rect); }
            catch (Throwable ignored) { rect.setEmpty(); }
            boolean sameBand = !rect.isEmpty() && rect.height() <= maxHeight
                    && rect.bottom >= band.top - verticalGap
                    && rect.top <= band.bottom + verticalGap
                    && rect.right >= body.left - horizontalGap
                    && rect.left <= root.getWidth();
            boolean nearCurrent = sameBand
                    && rect.left <= result.right + horizontalGap
                    && rect.right >= result.left - horizontalGap;
            boolean outsideBubble = bubble == null || !isDescendantOf(child, bubble);
            if (nearCurrent && outsideBubble) result.union(rect);
            if (child instanceof ViewGroup)
                expandMessageFooterBand(root, (ViewGroup) child, body, bubble,
                        timeBadge, band, result);
        }
    }

    private static boolean isDescendantOf(View child, View ancestor) {
        if (child == null || ancestor == null) return false;
        View current = child;
        while (current != null) {
            if (current == ancestor) return true;
            android.view.ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    private static boolean isSystemGrayMessage(View root, Object item, Object record) {
        String itemName = item == null ? "" : item.getClass().getName();
        if (itemName.contains("GrayTip") || itemName.contains("GrayTips")
                || itemName.contains("SystemTip")) return true;
        String value = String.valueOf(record);
        String text = "";
        try { text = plainText(record); } catch (Throwable ignored) { }
        String all = value + " " + text;
        return all.contains("撤回了一条消息") || all.contains("撤回一条消息")
                || all.contains("被禁言") || all.contains("已被禁言")
                || all.contains("解除禁言") || all.contains("加入了群聊")
                || all.contains("退出了群聊") || all.contains("成为管理员")
                || all.contains("取消管理员");
    }

    private static volatile ClassLoader showAtTargetClassLoader;

    /** 群聊文本里的 @昵称 改为可点击对象，点击后打开 QQ 原生资料页。 */
    private static void updateShowAtTarget(View root, Object record) {
        if (!Cfg.on("show_at_target") || !(root instanceof ViewGroup) || record == null) return;
        try {
            if (record.getClass().getField("chatType").getInt(record) != 2) return;
            int msgType = record.getClass().getField("msgType").getInt(record);
            if (msgType != 2 && msgType != 9) return;
            Object elements = record.getClass().getField("elements").get(record);
            if (!(elements instanceof Iterable)) return;
            java.util.ArrayList<TextView> textViews = new java.util.ArrayList<TextView>();
            collectTextViews(root, textViews);
            if (textViews.isEmpty()) return;
            for (Object element : (Iterable) elements) {
                if (element == null) continue;
                Object textElement;
                try { textElement = element.getClass().getField("textElement").get(element); }
                catch (Throwable ignored) { continue; }
                if (textElement == null
                        || textElement.getClass().getField("atType").getInt(textElement) != 2) continue;
                String display = String.valueOf(
                        textElement.getClass().getField("content").get(textElement));
                if (display.length() == 0) continue;
                long atUin = textElement.getClass().getField("atUid").getLong(textElement);
                String atNtUid = String.valueOf(
                        textElement.getClass().getField("atNtUid").get(textElement));
                installAtTargetSpans(textViews, display, atUin, atNtUid, record);
            }
        } catch (Throwable t) {
            logOnce("show_at_target_error", "显示艾特对象更新失败: " + t);
        }
    }

    private static void collectTextViews(View view, java.util.List<TextView> out) {
        if (view instanceof TextView) out.add((TextView) view);
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++)
            collectTextViews(group.getChildAt(i), out);
    }

    private static void installAtTargetSpans(java.util.List<TextView> textViews,
                                             String display, final long atUin,
                                             final String atNtUid, final Object sourceRecord) {
        for (TextView textView : textViews) {
            CharSequence value = textView.getText();
            if (!(value instanceof android.text.Spannable)) continue;
            int from = 0;
            while (from < value.length()) {
                int start = value.toString().indexOf(display, from);
                if (start < 0) break;
                int end = start + display.length();
                android.text.Spannable spannable = (android.text.Spannable) value;
                android.text.style.ClickableSpan[] old = ((android.text.Spanned) value)
                        .getSpans(start, end, android.text.style.ClickableSpan.class);
                for (android.text.style.ClickableSpan span : old) spannable.removeSpan(span);
                spannable.setSpan(new android.text.style.ClickableSpan() {
                    @Override public void onClick(View widget) {
                        openAtTargetProfile(sourceRecord, atUin, atNtUid);
                    }
                    @Override public void updateDrawState(android.text.TextPaint ds) {
                        // 保留 QQ 原本的 @ 文本颜色与样式，不额外加下划线。
                        ds.setUnderlineText(false);
                    }
                }, start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (!(textView.getMovementMethod()
                        instanceof android.text.method.LinkMovementMethod))
                    textView.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
                from = end;
            }
        }
    }

    private static void openAtTargetProfile(Object sourceRecord, long atUin, String atNtUid) {
        try {
            ClassLoader cl = showAtTargetClassLoader;
            Activity activity = lastActivity();
            if (cl == null || activity == null) return;
            long targetUin = atUin;
            if (targetUin <= 0L && atNtUid != null && atNtUid.length() > 0
                    && !"null".equals(atNtUid)) {
                Class<?> relationApi = cl.loadClass(
                        "com.tencent.relation.common.api.IRelationNTUinAndUidApi");
                Class<?> qRoute = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
                Object relation = qRoute.getMethod("api", Class.class)
                        .invoke(null, relationApi);
                Object converted = relationApi.getMethod("getUinFromUid", String.class)
                        .invoke(relation, atNtUid);
                if (converted != null && String.valueOf(converted).length() > 0)
                    targetUin = Long.parseLong(String.valueOf(converted));
            }
            if (targetUin <= 0L) return;
            Class<?> recordClass = cl.loadClass(
                    "com.tencent.qqnt.kernel.nativeinterface.MsgRecord");
            Object profileRecord = recordClass.getConstructor().newInstance();
            recordClass.getField("senderUin").setLong(profileRecord, targetUin);
            recordClass.getField("peerUin").setLong(profileRecord,
                    sourceRecord.getClass().getField("peerUin").getLong(sourceRecord));
            recordClass.getField("chatType").setInt(profileRecord, 2);
            try { recordClass.getField("senderUid").set(profileRecord, atNtUid); }
            catch (Throwable ignored) { }
            Class<?> itemClass = cl.loadClass("com.tencent.mobileqq.aio.msg.AIOMsgItem");
            Object item = itemClass.getConstructor(recordClass).newInstance(profileRecord);
            Class<?> contactApi = cl.loadClass(
                    "com.tencent.qqnt.aio.adapter.api.IContactApi");
            Class<?> qRoute = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
            Object api = qRoute.getMethod("api", Class.class).invoke(null, contactApi);
            for (java.lang.reflect.Method method : contactApi.getMethods()) {
                if (!"openProfileCard".equals(method.getName())
                        || method.getParameterTypes().length != 2) continue;
                method.invoke(api, activity, item);
                return;
            }
        } catch (Throwable t) {
            logOnce("show_at_target_open_error", "打开艾特对象资料页失败: " + t);
        }
    }

    /** 社区实现 同路径：收藏表情不进专用表情预览，继续按普通图片浏览。 */
    private static void hookEmotionAsPicture(final ClassLoader cl) {
        try {
            Class<?> api = cl.loadClass(
                    "com.tencent.qqnt.aio.adapter.api.impl.RichMediaBrowserApiImpl");
            java.util.Set<XC_MethodHook.Unhook> hooks = XposedBridge.hookAllMethods(
                    api, "checkIsFavPicAndShowPreview", new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            if (Cfg.on("emotion_as_picture")) p.setResult(Boolean.FALSE);
                        }
                    });
            dbg("表情以图片打开 Hook 已安装: " + (hooks == null ? 0 : hooks.size()) + " 个方法");
        } catch (Throwable t) {
            dbg("表情以图片打开 Hook 失败: " + t);
        }
    }

    /**
     * 直接接管 QQ 原生 +1 组件。组件自身参与消息行约束布局，因此普通聊天页、
     * 聊天记录页和不同宽度的消息行都会落在 QQ 预留的同一个槽位。
     */
    private static void hookNativeRepeatComponent(final ClassLoader cl) {
        try {
            final Class<?> component = cl.loadClass(
                    "com.tencent.mobileqq.aio.msglist.holder.component.msgfollow.AIOMsgFollowComponent");
            int hooked = 0;
            for (java.lang.reflect.Method method : component.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (types.length != 3 || types[0] != int.class
                        || !java.util.List.class.isAssignableFrom(types[2])) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        try {
                            Object item = p.args[1];
                            if (item == null) return;
                            final Object record = item.getClass()
                                    .getMethod("getMsgRecord").invoke(item);
                            final View nativeView = findComponentView(p.thisObject);
                            if (!(nativeView instanceof android.widget.ImageView)) return;
                            final android.widget.ImageView icon =
                                    (android.widget.ImageView) nativeView;
                            repeatComponentBindings.put(icon, new Object[]{item, record, cl});
                            applyRepeatComponent(icon, item, record, cl);
                            logOnce("native_repeat_replaced",
                                    "Zero Logo 已接管 QQ 原生 +1 组件槽位");
                        } catch (Throwable t) {
                            logOnce("native_repeat_replace_error",
                                    "接管原生 +1 组件失败: " + t);
                        }
                    }
                });
                hooked++;
            }
            dbg("原生 +1 组件 Hook 已安装: " + hooked + " 个绑定方法");
        } catch (Throwable t) {
            dbg("原生 +1 组件 Hook 安装失败: " + t);
        }
    }

    static void refreshRepeatComponents() {
        java.util.ArrayList<java.util.Map.Entry<android.widget.ImageView, Object[]>> snapshot;
        synchronized (repeatComponentBindings) {
            snapshot = new java.util.ArrayList<java.util.Map.Entry<android.widget.ImageView, Object[]>>(
                    repeatComponentBindings.entrySet());
        }
        for (java.util.Map.Entry<android.widget.ImageView, Object[]> entry : snapshot) {
            Object[] value = entry.getValue();
            if (entry.getKey() == null || value == null || value.length < 3) continue;
            applyRepeatComponent(entry.getKey(), value[0], value[1], (ClassLoader) value[2]);
        }
    }

    private static void applyRepeatComponent(final android.widget.ImageView icon, Object item,
                                             final Object record, final ClassLoader cl) {
        boolean show = repeatUsesButton() && Cfg.on("repeat") && isRepeatable(item, record);
        icon.setVisibility(show ? View.VISIBLE : View.GONE);
        // 原生 +1 槽位已存在时，隐藏同一消息行上的 Zero 备用按钮，
        // 避免普通消息短暂出现两个图标。
        ViewGroup boundRow = findMessageRow(icon);
        if (boundRow != null) {
            android.widget.ImageView fallback = repeatButtonsByRows.get(boundRow);
            if (fallback != null && fallback != icon) fallback.setVisibility(View.GONE);
        }
        if (!show) {
            icon.setOnTouchListener(null);
            synchronized (repeatTapTimes) { repeatTapTimes.remove(icon); }
            return;
        }
        icon.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        applyRepeatIcon(icon);
        fitRepeatIconInNativeSlot(icon);
        centerRepeatIconOnMessage(icon);
        installRepeatCenterGuard(icon);
        synchronized (repeatIconViews) { repeatIconViews.add(icon); }
        icon.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                int action = e.getActionMasked();
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    v.setPressed(true);
                    return true;
                }
                if (action == android.view.MotionEvent.ACTION_CANCEL) {
                    v.setPressed(false);
                    return true;
                }
                if (action != android.view.MotionEvent.ACTION_UP) return true;
                v.setPressed(false);
                long now = android.os.SystemClock.uptimeMillis();
                Long before;
                synchronized (repeatTapTimes) { before = repeatTapTimes.put(v, Long.valueOf(now)); }
                if (before != null && now - before.longValue() <= 500L) {
                    synchronized (repeatTapTimes) { repeatTapTimes.remove(v); }
                    performRepeatFromButton(v, record, cl);
                }
                return true;
            }
        });
    }

    private static void refreshAntiRevokeRows() {
        java.util.ArrayList<java.util.Map.Entry<View, String>> snapshot;
        synchronized (boundRowKeys) {
            snapshot = new java.util.ArrayList<java.util.Map.Entry<View, String>>(boundRowKeys.entrySet());
        }
        for (java.util.Map.Entry<View, String> entry : snapshot) {
            View row = entry.getKey();
            String key = entry.getValue();
            if (row != null && key != null)
                applyAntiRevokeStyle(row, Cfg.on("block_revoke") && revokedMessages.contains(key));
        }
    }

    private static View findComponentView(Object component) {
        if (component == null) return null;
        for (java.lang.reflect.Method method : component.getClass().getDeclaredMethods()) {
            if (method.getParameterTypes().length != 0
                    || !View.class.isAssignableFrom(method.getReturnType())) continue;
            try {
                method.setAccessible(true);
                Object value = method.invoke(component);
                if (value instanceof View) return (View) value;
            } catch (Throwable ignored) { }
        }
        return null;
    }

    /** 原生槽位在不同页面可能是 26dp 或 50dp，按实测尺寸保留 24dp Logo。 */
    private static void fitRepeatIconInNativeSlot(final android.widget.ImageView icon) {
        icon.post(new Runnable() {
            @Override public void run() {
                int side = Math.min(icon.getWidth(), icon.getHeight());
                int wanted = Ui.dp(icon.getContext(), 24);
                int inset = Math.max(0, (side - wanted) / 2);
                icon.setPadding(inset, inset, inset, inset);
                icon.invalidate();
            }
        });
    }

    /**
     * 原生组件只负责给出水平方向的槽位。纵向统一按实际消息气泡居中，
     * 图片、引用、卡片和普通文字使用同一规则。
     */
    private static void centerRepeatIconOnMessage(final android.widget.ImageView icon) {
        icon.post(new Runnable() {
            @Override public void run() {
                applyRepeatCenter(icon);
            }
        });
    }

    private static void applyRepeatCenter(android.widget.ImageView icon) {
        try {
            ViewGroup row = findMessageRow(icon);
            if (row == null) return;
            android.graphics.Rect content = findRepeatContentRect(row, icon);
            if (content == null || content.height() <= 0 || icon.getHeight() <= 0) return;
            int[] iconAt = new int[2];
            icon.getLocationOnScreen(iconAt);
            float wantedCenter = content.exactCenterY();
            float currentCenter = iconAt[1] + icon.getHeight() / 2f;
            float delta = wantedCenter - currentCenter;
            if (Math.abs(delta) > 0.5f)
                icon.setTranslationY(icon.getTranslationY() + delta);
            icon.bringToFront();
        } catch (Throwable t) {
            logOnce("repeat_center_error", "复读按钮垂直居中失败: " + t);
        }
    }

    /**
     * 找到用户真正看到的消息主体，而不是把昵称、回应、时间和 +1 槽位一起包住的
     * BubbleLayoutCompatPress。QQ 的图片、引用卡片和机器人消息模板内部结构不同，
     * 共同点是主体紧邻复读按钮且占有一块足够大的可见矩形。
     */
    private static android.graphics.Rect findRepeatContentRect(ViewGroup row, View icon) {
        int[] iconAt = new int[2];
        icon.getLocationOnScreen(iconAt);
        final float iconCenterX = iconAt[0] + icon.getWidth() / 2f;
        int[] rowAt = new int[2];
        row.getLocationOnScreen(rowAt);
        final boolean contentOnLeft = iconCenterX >= rowAt[0] + row.getWidth() / 2f;
        final int minSide = Ui.dp(row.getContext(), 22);
        final int maxGap = Ui.dp(row.getContext(), 72);
        java.util.ArrayList<Object[]> candidates = new java.util.ArrayList<Object[]>();
        collectRepeatContentCandidates(row, row, icon, contentOnLeft, iconCenterX,
                minSide, maxGap, 0, candidates);
        if (candidates.isEmpty()) {
            ViewGroup bubble = findViewGroupByClassName(row,
                    "com.tencent.qqnt.aio.holder.template.BubbleLayoutCompatPress");
            if (bubble == null || !bubble.getGlobalVisibleRect(new android.graphics.Rect())) return null;
            android.graphics.Rect rect = new android.graphics.Rect();
            return bubble.getGlobalVisibleRect(rect) ? rect : null;
        }

        float nearest = Float.MAX_VALUE;
        for (Object[] c : candidates) nearest = Math.min(nearest, ((Float) c[1]).floatValue());
        float edgeBand = nearest + Ui.dp(row.getContext(), 5);
        int largestArea = 0;
        int widest = 0;
        for (Object[] c : candidates) {
            android.graphics.Rect r = (android.graphics.Rect) c[0];
            if (((Float) c[1]).floatValue() <= edgeBand) {
                largestArea = Math.max(largestArea, r.width() * r.height());
                widest = Math.max(widest, r.width());
            }
        }
        Object[] best = null;
        int bestDepth = -1;
        int bestArea = -1;
        for (Object[] c : candidates) {
            android.graphics.Rect r = (android.graphics.Rect) c[0];
            int area = r.width() * r.height();
            int depth = ((Integer) c[2]).intValue();
            if (((Float) c[1]).floatValue() > edgeBand
                    || r.width() < widest * 0.65f || area < largestArea * 0.42f) continue;
            // 在同一外边缘的一组容器里，优先实际内容层；面积门槛避免钻进卡片文字。
            if (depth > bestDepth || (depth == bestDepth && area > bestArea)) {
                best = c;
                bestDepth = depth;
                bestArea = area;
            }
        }
        return best == null ? (android.graphics.Rect) candidates.get(0)[0]
                : new android.graphics.Rect((android.graphics.Rect) best[0]);
    }

    private static void collectRepeatContentCandidates(View view, ViewGroup row, View icon,
            boolean contentOnLeft, float iconCenterX, int minSide, int maxGap, int depth,
            java.util.ArrayList<Object[]> out) {
        if (view == null || view == icon || view == row || view.getVisibility() != View.VISIBLE
                || view.getAlpha() <= 0.05f || REPEAT_BUTTON_TAG.equals(view.getTag())
                || isNativeRepeatButton(view)) return;
        android.graphics.Rect rect = new android.graphics.Rect();
        if (view.getGlobalVisibleRect(rect) && rect.width() >= minSide && rect.height() >= minSide) {
            float gap = contentOnLeft ? iconCenterX - rect.right : rect.left - iconCenterX;
            int squareLimit = Ui.dp(row.getContext(), 68);
            boolean avatarLike = rect.width() <= squareLimit && rect.height() <= squareLimit
                    && Math.abs(rect.width() - rect.height()) <= Ui.dp(row.getContext(), 10);
            boolean wholeRow = rect.width() >= row.getWidth() * 0.92f;
            boolean accessoryText = false;
            if (view instanceof TextView) {
                CharSequence cs = ((TextView) view).getText();
                String s = cs == null ? "" : cs.toString().trim();
                accessoryText = s.matches(".*\\d{4}\\s+\\d{1,2}\\.\\d{1,2}.*")
                        || s.matches(".*\\d{1,2}:\\d{2}(:\\d{2})?.*")
                        || "接收".equals(s) || s.contains("条新消息");
            }
            if (gap >= -Ui.dp(row.getContext(), 8) && gap <= maxGap && !avatarLike
                    && !wholeRow && !accessoryText)
                out.add(new Object[]{new android.graphics.Rect(rect), Float.valueOf(Math.abs(gap)),
                        Integer.valueOf(depth)});
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                collectRepeatContentCandidates(group.getChildAt(i), row, icon, contentOnLeft,
                        iconCenterX, minSide, maxGap, depth + 1, out);
        }
    }

    private static void installRepeatCenterGuard(final android.widget.ImageView icon) {
        if (repeatCenterGuards.containsKey(icon)) return;
        android.view.ViewTreeObserver.OnPreDrawListener listener =
                new android.view.ViewTreeObserver.OnPreDrawListener() {
                    @Override public boolean onPreDraw() {
                        if (icon.isAttachedToWindow() && icon.getVisibility() == View.VISIBLE)
                            applyRepeatCenter(icon);
                        return true;
                    }
                };
        repeatCenterGuards.put(icon, listener);
        icon.getViewTreeObserver().addOnPreDrawListener(listener);
    }

    private static ViewGroup findMessageRow(View child) {
        View current = child;
        ViewGroup fallback = null;
        while (current != null) {
            if (current instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) current;
                fallback = group;
                try {
                    if ("root".equals(group.getResources().getResourceEntryName(group.getId())))
                        return group;
                } catch (Throwable ignored) { }
                if (findViewGroupByClassName(group,
                        "com.tencent.qqnt.aio.holder.template.BubbleLayoutCompatPress") != null)
                    return group;
            }
            ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return fallback;
    }

    /** 顶部会话栏：2wi 是群名/好友名，2wg 是群人数。 */
    static void refreshHeaderAnonymize(Activity activity) {
        if (activity == null) return;
        final View root = activity.getWindow() == null ? null
                : activity.getWindow().getDecorView();
        if (root == null) return;
        root.post(new Runnable() {
            @Override public void run() { applyHeaderAnonymize(root, Cfg.on("anonymize")); }
        });
        root.postDelayed(new Runnable() {
            @Override public void run() { applyHeaderAnonymize(root, Cfg.on("anonymize")); }
        }, 350L);
    }

    /** 立即刷新当前可见聊天内容，供泡泡菜单中的匿名化开关调用。 */
    static void refreshAnonymize(Activity activity) {
        if (activity == null || activity.getWindow() == null) return;
        final View root = activity.getWindow().getDecorView();
        if (root == null) return;
        final boolean enabled = Cfg.on("anonymize");
        refreshAnonymizeComponents(enabled);
        applyHeaderAnonymize(root, enabled);
        applyVisibleChatAnonymize(root, enabled);
        root.invalidate();
        root.post(new Runnable() {
            @Override public void run() {
                refreshAnonymizeComponents(Cfg.on("anonymize"));
                applyHeaderAnonymize(root, Cfg.on("anonymize"));
                applyVisibleChatAnonymize(root, Cfg.on("anonymize"));
            }
        });
    }

    private static void applyVisibleChatAnonymize(View view, boolean enabled) {
        String name = view.getClass().getName();
        boolean nick = name.contains("AIONickTextView");
        // 昵称可以直接同步 QQ 原生 MosaicEffect。头像必须交给组件处理，
        // 对 AvatarContainer 做 RenderEffect 会把头像挂件一起模糊成一大团。
        if (nick) {
            applyNativeNickMosaic(view, enabled);
            view.invalidate();
        } else if (view instanceof TextView && isNickRowDecoration(view)) {
            applyTitleTextAnonymize((TextView) view, enabled);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                applyVisibleChatAnonymize(group.getChildAt(i), enabled);
        }
    }

    /** 群头衔/等级文字位于昵称组件同一行，但不是 AIONickTextView。 */
    private static boolean isNickRowDecoration(View view) {
        if (!(view instanceof TextView) || ((TextView) view).length() == 0) return false;
        ViewParent parent = view.getParent();
        for (int depth = 0; parent instanceof View && depth < 5; depth++, parent = parent.getParent()) {
            String name = parent.getClass().getName().toLowerCase(java.util.Locale.ROOT);
            if (name.contains("nick") || name.contains("nickname")) return true;
            if (name.contains("bubble") || name.contains("content")) break;
            // 部分群头衔父容器使用混淆类名，因此用同一昵称行内的 AIONickTextView 定位。
            if (depth <= 2 && containsNickView((View) parent, 0, 3)) return true;
        }
        return false;
    }

    private static boolean containsNickView(View view, int depth, int maxDepth) {
        if (view == null || depth > maxDepth) return false;
        if (view.getClass().getName().contains("AIONickTextView")) return true;
        if (!(view instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            if (containsNickView(group.getChildAt(i), depth + 1, maxDepth)) return true;
        }
        return false;
    }

    private static void applyTitleTextAnonymize(TextView text, boolean enabled) {
        if (android.os.Build.VERSION.SDK_INT < 31) return;
        if (enabled) {
            text.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                    Ui.dp(text.getContext(), 7), Ui.dp(text.getContext(), 7),
                    android.graphics.Shader.TileMode.CLAMP));
            anonymizedTitleTexts.add(text);
        } else if (anonymizedTitleTexts.remove(text)) {
            text.setRenderEffect(null);
        }
        text.invalidate();
    }

    private static void refreshAnonymizeComponents(boolean enabled) {
        java.util.ArrayList<java.util.Map.Entry<Object, java.lang.reflect.Method>> snapshot;
        synchronized (anonymizeComponents) {
            snapshot = new java.util.ArrayList<java.util.Map.Entry<Object, java.lang.reflect.Method>>(
                    anonymizeComponents.entrySet());
        }
        for (java.util.Map.Entry<Object, java.lang.reflect.Method> entry : snapshot) {
            try {
                Object component = entry.getKey();
                java.lang.reflect.Method method = entry.getValue();
                if (component != null && method != null) method.invoke(component, enabled);
            } catch (Throwable t) {
                logOnce("anonymize_component_refresh", "匿名化组件实时刷新失败: " + t);
            }
        }
    }

    /** 同步 QQ 原生昵称马赛克对象；关闭时也要显式传 null，避免旧效果残留。 */
    private static void applyNativeNickMosaic(View nick, boolean enabled) {
        try {
            for (java.lang.reflect.Method method : nick.getClass().getMethods()) {
                if (!"setMosaicEffect".equals(method.getName())
                        || method.getParameterTypes().length != 1) continue;
                Class<?> effect = method.getParameterTypes()[0];
                Object value = enabled ? effect.getConstructor(int.class).newInstance(10) : null;
                method.invoke(nick, value);
                return;
            }
        } catch (Throwable t) {
            logOnce("anonymize_live_nick", "当前昵称马赛克刷新失败: " + t);
        }
    }

    private static void applyHeaderAnonymize(View view, boolean enabled) {
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            String id = "";
            try { id = text.getResources().getResourceEntryName(text.getId()); }
            catch (Throwable ignored) { }
            boolean title = "2wi".equals(id) || "2wg".equals(id);
            if ("2wi".equals(id) && currentGroupUin().length() > 0) {
                CharSequence value = text.getText();
                String name = value == null ? "" : value.toString().trim();
                name = name.replaceFirst("\\s*[（(]\\d+[）)]\\s*$", "");
                if (name.length() > 0) currentGroupName = name;
            }
            if (title) applyHeaderTextAnonymize(text, enabled);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                applyHeaderAnonymize(group.getChildAt(i), enabled);
        }
    }

    /** QQ 会在 Activity 恢复之后再次绑定标题；每次写入标题后重施马赛克。 */
    private static void hookHeaderAnonymize() {
        try {
            XposedBridge.hookAllMethods(TextView.class, "setText", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (!(p.thisObject instanceof TextView)) return;
                    TextView text = (TextView) p.thisObject;
                    if (!"com.tencent.mobileqq".equals(text.getContext().getPackageName())) return;
                    String id = "";
                    try { id = text.getResources().getResourceEntryName(text.getId()); }
                    catch (Throwable ignored) { }
                    if (!"2wi".equals(id) && !"2wg".equals(id)) return;
                    if ("2wi".equals(id) && currentGroupUin().length() > 0) {
                        CharSequence value = text.getText();
                        String title = value == null ? "" : value.toString().trim();
                        title = title.replaceFirst("\\s*[（(]\\d+[）)]\\s*$", "");
                        if (title.length() > 0) currentGroupName = title;
                    }
                    applyHeaderTextAnonymize(text, Cfg.on("anonymize"));
                }
            });
            dbg("顶部会话标题匿名化 Hook 已安装");
        } catch (Throwable t) {
            dbg("顶部会话标题匿名化 Hook 安装失败: " + t);
        }
    }

    private static void applyHeaderTextAnonymize(TextView text, boolean enabled) {
        if (android.os.Build.VERSION.SDK_INT < 31) return;
        if (enabled) {
            text.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                    Ui.dp(text.getContext(), 8), Ui.dp(text.getContext(), 8),
                    android.graphics.Shader.TileMode.CLAMP));
            anonymizedHeaderTexts.add(text);
        } else if (anonymizedHeaderTexts.remove(text)) {
            text.setRenderEffect(null);
        }
        text.invalidate();
    }

    /** 使用 QQ 自带的头像、群昵称马赛克状态；功能本身只有开关，没有强度。 */
    private static void hookAnonymize(final ClassLoader cl) {
        String[] classes = {
                "com.tencent.mobileqq.aio.msglist.holder.component.avatar.AIOAvatarContentComponent",
                "com.tencent.mobileqq.aio.msglist.holder.component.nick.block.MainNickNameBlock"
        };
        int hooked = 0;
        for (String name : classes) {
            try {
                Class<?> cls = cl.loadClass(name);
                for (java.lang.reflect.Method method : cls.getDeclaredMethods()) {
                    Class<?>[] types = method.getParameterTypes();
                    if (types.length != 1 || types[0] != boolean.class
                            || java.lang.reflect.Modifier.isStatic(method.getModifiers())) continue;
                    method.setAccessible(true);
                    final java.lang.reflect.Method refreshMethod = method;
                    XposedBridge.hookMethod(method, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            anonymizeComponents.put(p.thisObject, refreshMethod);
                            if (Cfg.on("anonymize")) p.args[0] = Boolean.TRUE;
                        }
                    });
                    hooked++;
                }
            } catch (Throwable t) {
                dbg("匿名化组件 Hook 失败: " + name + ", " + t);
            }
        }
        // 9.3.15 热更新版的 MainNickNameBlock 已不再暴露参考模块所用的
        // boolean 方法，直接在昵称绑定完成后给 AIONickTextView 装 QQ 自带效果。
        try {
            final Class<?> block = cl.loadClass(
                    "com.tencent.mobileqq.aio.msglist.holder.component.nick.block.MainNickNameBlock");
            final Class<?> itemClass = cl.loadClass("com.tencent.mobileqq.aio.msg.AIOMsgItem");
            final Class<?> effectClass = cl.loadClass("com.tencent.mobileqq.qqui.widget.b");
            final java.lang.reflect.Constructor<?> effectCtor =
                    effectClass.getConstructor(int.class);
            final java.lang.reflect.Method nickGetter = block.getDeclaredMethod("x");
            nickGetter.setAccessible(true);
            for (java.lang.reflect.Method method : block.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (types.length != 2 || types[0] != itemClass
                        || !java.util.List.class.isAssignableFrom(types[1])) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        try {
                            Object nick = nickGetter.invoke(p.thisObject);
                            if (nick == null) return;
                            java.lang.reflect.Method setter = nick.getClass()
                                    .getMethod("setMosaicEffect", effectClass);
                            setter.invoke(nick, Cfg.on("anonymize")
                                    ? effectCtor.newInstance(10) : null);
                            if (nick instanceof View) ((View) nick).invalidate();
                        } catch (Throwable t) {
                            logOnce("anonymize_nick_error",
                                    "群昵称马赛克应用失败: " + t);
                        }
                    }
                });
                hooked++;
            }
        } catch (Throwable t) {
            dbg("群昵称马赛克直接路径失败: " + t);
        }
        dbg("匿名化原生马赛克 Hook 已安装: " + hooked + " 个方法");
    }

    /**
     * 社区实现 AntiRevoke 的 QQ NT 路径：在 CppProxy.onMsfPush 进入内核前识别撤回包。
     * 这里只解析撤回所需的 protobuf 字段，避免为数个字段引入整套生成代码。
     */
    private static void hookAntiRevoke(final ClassLoader cl) {
        try {
            loadRevokedMessages();
            Class<?> proxy = cl.loadClass(
                    "com.tencent.qqnt.kernel.nativeinterface.IQQNTWrapperSession$CppProxy");
            java.lang.reflect.Method msfPush = null;
            for (java.lang.reflect.Method method : proxy.getDeclaredMethods()) {
                if (!"onMsfPush".equals(method.getName())) continue;
                Class<?>[] types = method.getParameterTypes();
                if (types.length == 3 && types[0] == String.class && types[1] == byte[].class
                        && "com.tencent.qqnt.kernel.nativeinterface.PushExtraInfo"
                        .equals(types[2].getName())) {
                    method.setAccessible(true);
                    msfPush = method;
                    break;
                }
            }
            if (msfPush == null) throw new NoSuchMethodException(
                    "onMsfPush(String,byte[],PushExtraInfo)");
            XposedBridge.hookMethod(msfPush, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args == null || p.args.length < 2
                            || !(p.args[0] instanceof String) || !(p.args[1] instanceof byte[])) return;
                    String command = (String) p.args[0];
                    if (!"trpc.msg.olpush.OlPushService.MsgPush".equals(command)) return;
                    // 始终保存最近推送。这样用户从泡泡菜单或设置页开启后，
                    // 当前聊天已收到的新消息可立即显示，不依赖再次重启 QQ。
                    try { captureSenderSubId((byte[]) p.args[1]); }
                    catch (Throwable t) {
                        logOnce("sender_version_push_error_" + t.getMessage(), "发送端版本PB解析失败: " + t
                                + ", len=" + ((byte[]) p.args[1]).length);
                    }
                    if (!Cfg.on("block_revoke")) return;
                    try {
                        RevokeInfo info = parseRevokePush((byte[]) p.args[1]);
                        if (info == null || info.peerUid.length() == 0 || info.msgSeq == 0) return;
                        String currentUid = currentUid(cl);
                        if (info.operatorUid.length() > 0 && info.operatorUid.equals(currentUid)) return;
                        recordRevoked(info.peerUid, info.msgSeq);
                        // 直接结束本次回调。只替换成空包时，QQ 稍后仍可能把原消息
                        // 刷成系统撤回提示；提前返回才能阻止这次撤回进入消息内核。
                        p.setResult(null);
                        dbg("已拦截撤回: peer=" + info.peerUid + ", seq=" + info.msgSeq);
                    } catch (Throwable t) {
                        dbg("撤回推送解析失败: " + t);
                    }
                }
            });
            dbg("防撤回/发送端版本精确 Hook 已安装: " + msfPush.toString());
        } catch (Throwable t) {
            dbg("防撤回 Hook 安装失败: " + t);
        }
    }

    private static String hexHead(byte[] data, int limit) {
        if (data == null) return "";
        StringBuilder out = new StringBuilder();
        int count = Math.min(data.length, limit);
        for (int i = 0; i < count; i++) {
            if (i > 0) out.append(' ');
            int value = data[i] & 0xff;
            if (value < 16) out.append('0');
            out.append(Integer.toHexString(value));
        }
        return out.toString();
    }

    /** 社区实现 DownloadCountFeature 的传统群文件列表路径。 */
    private static void hookFileDownloadCount(final ClassLoader cl) {
        tryHookFileAdapter(cl);
        try {
            XposedBridge.hookAllConstructors(dalvik.system.BaseDexClassLoader.class,
                    new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            if (p.thisObject instanceof ClassLoader)
                                tryHookFileAdapter((ClassLoader) p.thisObject);
                        }
                    });
            dbg("文件下载次数：已监听群文件插件 ClassLoader");
        } catch (Throwable t) {
            dbg("文件下载次数 ClassLoader 监听失败: " + t);
        }
    }

    private static void tryHookFileAdapter(ClassLoader loader) {
        if (loader == null) return;
        // 9.3.15 的当前群文件页走 Compose 插件。必须先尝试新路径，不能因旧 Adapter
        // 仍存在于 dex 中就提前 return。
        tryHookGroupFileRepo(loader);
        tryHookGroupFileSlotProvider(loader);
        String[] names = {
                "com.tencent.mobileqq.troop.file.data.TroopFileShowAdapter",
                "com.tencent.mobileqq.troop.data.TroopFileShowAdapter"
        };
        for (String name : names) {
            try {
                Class<?> adapter = Class.forName(name, false, loader);
                if (!fileAdaptersHooked.add(adapter)) return;
                XposedBridge.hookAllMethods(adapter, "getView", new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("file_download_count") || !(p.getResult() instanceof ViewGroup)
                                || p.args == null || p.args.length == 0) return;
                        try {
                            int position = ((Integer) p.args[0]).intValue();
                            Object item = ((android.widget.BaseAdapter) p.thisObject).getItem(position);
                            installFileCountText((ViewGroup) p.getResult(), item);
                        } catch (Throwable t) {
                            logOnce("file_count_row_error", "文件下载次数行处理失败: " + t);
                        }
                    }
                });
                dbg("文件下载次数 Hook 已安装: " + name + ".getView");
                return;
            } catch (ClassNotFoundException ignored) {
            } catch (Throwable t) {
                dbg("文件下载次数 Adapter Hook 失败: " + name + ", " + t);
            }
        }
    }

    private static void tryHookGroupFileRepo(ClassLoader loader) {
        try {
            Class<?> repo = Class.forName(
                    "group_file.group_file_common.repo.GroupFileListRepo", false, loader);
            if (!fileAdaptersHooked.add(repo)) return;
            for (java.lang.reflect.Method method : repo.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (types.length != 3 || types[0] != String.class
                        || !"l38.j".equals(types[1].getName())
                        || !types[2].getName().contains("Continuation")) continue;
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("file_download_count") || p.args[1] == null) return;
                        int found = collectDownloadCounts(p.args[1]);
                        if (found > 0) dbg("文件下载次数数据已提取: " + found + " 项");
                    }
                });
                dbg("文件下载次数 Hook 已安装: GroupFileListRepo." + method.getName());
            }
        } catch (ClassNotFoundException ignored) {
        } catch (Throwable t) {
            dbg("文件下载次数 Repo Hook 失败: " + t);
        }
    }

    /** 新版群文件 Compose 行：渲染状态文字时把“未下载”直接换成下载次数。 */
    private static void tryHookGroupFileSlotProvider(final ClassLoader loader) {
        try {
            final Class<?> provider = Class.forName(
                    "group_file.group_file_common.abstraction.slot.GroupFileCellSlotProvider",
                    false, loader);
            if (!fileAdaptersHooked.add(provider)) return;
            for (java.lang.reflect.Method method : provider.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (!"i".equals(method.getName()) || types.length != 2
                        || !"w98.f".equals(types[0].getName())) continue;
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        renderingFileDownloadCount.remove();
                        if (!Cfg.on("file_download_count") || p.args[0] == null) return;
                        try {
                            String fileId = String.valueOf(
                                    p.args[0].getClass().getMethod("getFileId").invoke(p.args[0]));
                            Integer count = fileDownloadCounts.get(fileId);
                            if (count == null) {
                                String fileName = readGroupFileName(p.args[0]);
                                if (fileName.length() > 0) count = fileDownloadCountsByName.get(fileName);
                            }
                            if (count != null) renderingFileDownloadCount.set(count);
                        } catch (Throwable t) {
                            logOnce("file_count_id_error", "文件下载次数读取 fileId 失败: " + t);
                        }
                    }
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        renderingFileDownloadCount.remove();
                    }
                });
            }

            Class<?> spans = Class.forName("qqfile_common.components.f", false, loader);
            for (java.lang.reflect.Method method : spans.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (!"j".equals(method.getName()) || types.length < 2
                        || types[0] != String.class || !"ad6.l".equals(types[1].getName())) continue;
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        Integer count = renderingFileDownloadCount.get();
                        if (!Cfg.on("file_download_count") || count == null || p.args[0] == null) return;
                        String value = String.valueOf(p.args[0]);
                        if (!value.startsWith("未下载") && !value.startsWith("已下载")) return;
                        int separator = value.indexOf(' ');
                        String tail = separator < 0 ? "" : value.substring(separator + 1);
                        renderingFileCountTail.set(new FileCountTail(method, tail, p.args[1]));
                        p.args[0] = "已下载 " + count.intValue() + " 次";
                        Object badge = createFileCountBadgeStyle(loader, p.args[1]);
                        if (badge != null) p.args[1] = badge;
                        logOnce("file_count_badge_hit", "文件下载次数卡片已注入");
                    }
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        FileCountTail pending = renderingFileCountTail.get();
                        if (pending == null || pending.method != method) return;
                        renderingFileCountTail.remove();
                        if (pending.tail.length() == 0 || p.getResult() == null) return;
                        try {
                            Object tailSpan = method.invoke(null, pending.tail, pending.originalStyle);
                            Class<?> builderClass = Class.forName("ad6.a$a", false, loader);
                            Object builder = builderClass.getConstructor().newInstance();
                            java.lang.reflect.Method appendSpan = builderClass.getMethod("c",
                                    Class.forName("ad6.a", false, loader));
                            appendSpan.invoke(builder, p.getResult());
                            builderClass.getMethod("d", String.class).invoke(builder, " · ");
                            appendSpan.invoke(builder, tailSpan);
                            p.setResult(builderClass.getMethod("j").invoke(builder));
                        } catch (Throwable t) {
                            logOnce("file_count_tail_error", "文件下载次数过期文字拼接失败: " + t);
                        }
                    }
                });
            }
            dbg("文件下载次数 Hook 已安装: GroupFileCellSlotProvider.i");
        } catch (ClassNotFoundException ignored) {
        } catch (Throwable t) {
            dbg("文件下载次数 Compose Hook 失败: " + t);
        }
    }

    /** 保留 QQ 当前排版，只把下载次数文字改为浅红色。 */
    private static Object createFileCountBadgeStyle(ClassLoader loader, Object original) {
        try {
            Class<?> colorClass = Class.forName("com.tencent.kuikly.core.base.g", false, loader);
            Object textColor = colorClass.getConstructor(long.class).newInstance(0xffd76573L);
            Class<?> styleClass = Class.forName("ad6.l", false, loader);
            for (java.lang.reflect.Constructor<?> ctor : styleClass.getDeclaredConstructors()) {
                Class<?>[] types = ctor.getParameterTypes();
                if (types.length != 23 || types[0] != colorClass || types[14] != colorClass) continue;
                Object[] args = new Object[23];
                args[0] = textColor;
                // QQ 的 Compose 富文本不接受这里强行覆盖行高，否则整段状态会被丢弃。
                // 保留原状态字号/行高，只缩短文字本身与描边宽度。
                try { args[1] = original.getClass().getMethod("c").invoke(original); }
                catch (Throwable ignored) {}
                args[1] = Float.valueOf(11f);
                args[21] = Integer.valueOf(0);
                ctor.setAccessible(true);
                return ctor.newInstance(args);
            }
        } catch (Throwable t) {
            logOnce("file_count_style_error", "文件下载次数卡片样式创建失败: " + t);
        }
        return original;
    }

    private static void hideTimestampComponentViews(Object component) {
        if (component == null) return;
        int hidden = 0;
        for (Class<?> type = component.getClass(); type != null; type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    Object value = field.get(component);
                    if (!(value instanceof View)) continue;
                    View view = (View) value;
                    view.setVisibility(View.GONE);
                    ViewGroup.LayoutParams lp = view.getLayoutParams();
                    if (lp != null && lp.height != 0) {
                        lp.height = 0;
                        view.setLayoutParams(lp);
                    }
                    hidden++;
                } catch (Throwable ignored) {}
            }
        }
        if (hidden > 0) logOnce("hide_time_component_views",
                "已隐藏系统时间 View 并清除占位");
    }

    private static final class FileCountTail {
        final java.lang.reflect.Method method;
        final String tail;
        final Object originalStyle;
        FileCountTail(java.lang.reflect.Method method, String tail, Object originalStyle) {
            this.method = method;
            this.tail = tail;
            this.originalStyle = originalStyle;
        }
    }

    private static int collectDownloadCounts(Object response) {
        int found = 0;
        try {
            Object items = readPublicFieldByNameOrType(response, "i", java.lang.Iterable.class);
            if (!(items instanceof java.lang.Iterable)) return 0;
            for (Object wrapper : (java.lang.Iterable) items) {
                if (wrapper == null) continue;
                // wrapper 的 protobuf 字段 3 才是文件实体。反编译器显示为 f6422f，
                // 热更新 dex 中数字后缀会变化，所以按声明类型 m38.a 读取。
                Object file = readPublicFieldByClassName(wrapper, "m38.a");
                if (file == null) continue;
                // 通过 pbandk 消息自己的字段号映射读取：1=fileId，9=downloadTimes。
                Object id = readProtoField(file, 1);
                Object name = readProtoField(file, 2);
                Object count = readProtoField(file, 9);
                if (id != null && count instanceof Integer) {
                    fileDownloadCounts.put(String.valueOf(id), (Integer) count);
                    if (name != null && String.valueOf(name).length() > 0)
                        fileDownloadCountsByName.put(String.valueOf(name), (Integer) count);
                    found++;
                }
            }
        } catch (Throwable t) { dbg("文件下载次数数据解析失败: " + t); }
        return found;
    }

    private static String readGroupFileName(Object model) {
        String[] methods = {"getFileName", "i"};
        for (String name : methods) {
            try {
                Object value = model.getClass().getMethod(name).invoke(model);
                if (value != null) return String.valueOf(value);
            } catch (Throwable ignored) {}
        }
        return "";
    }

    private static Object readPublicFieldByNameOrType(Object target, String name, Class<?> type)
            throws IllegalAccessException {
        for (java.lang.reflect.Field field : target.getClass().getFields()) {
            if (!field.getName().equals(name) && !type.isAssignableFrom(field.getType())) continue;
            field.setAccessible(true);
            Object value = field.get(target);
            if (value != null && type.isInstance(value)) return value;
        }
        return null;
    }

    private static Object readPublicFieldByClassName(Object target, String className)
            throws IllegalAccessException {
        for (java.lang.reflect.Field field : target.getClass().getFields()) {
            if (!className.equals(field.getType().getName())) continue;
            field.setAccessible(true);
            Object value = field.get(target);
            if (value != null) return value;
        }
        return null;
    }

    private static Object readProtoField(Object message, int number) throws Exception {
        Object descriptors = message.getClass().getMethod("d").invoke(message);
        if (!(descriptors instanceof java.util.Map)) return null;
        Object descriptor = ((java.util.Map) descriptors).get(Integer.valueOf(number));
        if (descriptor == null) return null;
        // pbandk.h#a() 是字段当前值，字段名经过混淆仍由 protobuf 运行库稳定提供。
        try { return descriptor.getClass().getMethod("a").invoke(descriptor); }
        catch (NoSuchMethodException ignored) {}
        // 描述对象没直接暴露值时，按 protobuf 字段声明顺序兜底。
        int seen = 0;
        for (java.lang.reflect.Field field : message.getClass().getFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
            seen++;
            if (seen == number) {
                field.setAccessible(true);
                return field.get(message);
            }
        }
        return null;
    }

    private static void installFileCountText(ViewGroup root, Object item) {
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof TextView) {
                final TextView text = (TextView) child;
                Object tag = text.getTag();
                if (tag == item || (tag != null && item != null && tag.equals(item))) {
                    if (fileCountWatchers.add(text)) {
                        text.addTextChangedListener(new android.text.TextWatcher() {
                            private boolean changing;
                            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
                            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
                            @Override public void afterTextChanged(android.text.Editable e) {
                                if (changing || e == null) return;
                                String suffix = fileDownloadSuffix(text.getTag());
                                if (suffix.length() == 0 || e.toString().endsWith(suffix)) return;
                                changing = true;
                                e.append(suffix);
                                changing = false;
                            }
                        });
                    }
                    appendFileDownloadCount(text);
                    return;
                }
            }
            if (child instanceof ViewGroup) installFileCountText((ViewGroup) child, item);
        }
    }

    private static void appendFileDownloadCount(TextView text) {
        String suffix = fileDownloadSuffix(text.getTag());
        CharSequence current = text.getText();
        if (suffix.length() > 0 && current != null && !current.toString().endsWith(suffix))
            text.append(suffix);
    }

    private static String fileDownloadSuffix(Object model) {
        if (model == null) return "";
        java.util.regex.Matcher matcher = DOWNLOAD_TIMES.matcher(String.valueOf(model));
        if (!matcher.find()) return "";
        int count;
        try { count = Integer.parseInt(matcher.group(1)); } catch (Throwable t) { return ""; }
        return count <= 0 ? "" : " · " + count + " 次";
    }

    private static void updateAntiRevokeRow(View root, Object record) {
        if (!(root instanceof ViewGroup) || record == null) return;
        try {
            // 服务端稍后可能把原消息替换成 QQ 的灰色撤回提示。这类系统行不能
            // 继承原消息的浅红区域，也不能登记成普通消息行。
            if (containsNativeRevokeNotice(root, record)) {
                clearAntiRevokeStyle(root);
                return;
            }
            String peerUid = String.valueOf(record.getClass().getField("peerUid").get(record));
            long seq = record.getClass().getField("msgSeq").getLong(record);
            // 新发消息在服务端回填 seq/peerUid 前会短暂复用旧行，必须先清掉旧撤回样式。
            if (seq <= 0 || peerUid.length() == 0 || "null".equals(peerUid)) {
                clearAntiRevokeStyle(root);
                return;
            }
            String key = revokeKey(peerUid, seq);
            String oldKey = boundRowKeys.get(root);
            // RecyclerView 反复绑定同一条消息时保留现有样式，避免清空一帧后再画造成闪动。
            if (oldKey != null && !oldKey.equals(key)) clearAntiRevokeStyle(root);
            boundMessageRows.put(key, new java.lang.ref.WeakReference<View>(root));
            boundRowKeys.put(root, key);
            applyAntiRevokeStyle(root, Cfg.on("block_revoke") && revokedMessages.contains(key));
        } catch (Throwable t) {
            logOnce("anti_revoke_row_error", "防撤回消息行更新失败: " + t);
        }
    }

    private static void clearAntiRevokeStyle(View root) {
        if (!(root instanceof ViewGroup)) return;
        String oldKey = boundRowKeys.remove(root);
        if (oldKey != null) {
            java.lang.ref.WeakReference<View> old = boundMessageRows.get(oldKey);
            if (old != null && old.get() == root) boundMessageRows.remove(oldKey);
        }
        TextView known = revokeRowBadges.remove(root);
        if (known != null) {
            try { ((ViewGroup) root).getOverlay().remove(known); } catch (Throwable ignored) {}
        }
        if (revokeOriginalBackgrounds.containsKey(root)) {
            android.graphics.drawable.Drawable original = revokeOriginalBackgrounds.remove(root);
            root.setBackground(original);
        }
        int[] padding = revokeOriginalPaddings.remove(root);
        if (padding != null) root.setPadding(padding[0], padding[1], padding[2], padding[3]);
        revokeStyledBounds.remove(root);
    }

    private static boolean containsNativeRevokeNotice(View root, Object record) {
        if (containsRevokeNoticeText(root, "撤回了一条消息")
                || containsRevokeNoticeText(root, "撤回一条消息")) return true;
        String value = String.valueOf(record);
        return value.contains("撤回了一条消息") || value.contains("撤回一条消息");
    }

    private static boolean containsRevokeNoticeText(View view, String needle) {
        if (view instanceof TextView) {
            CharSequence value = ((TextView) view).getText();
            if (value != null && value.toString().contains(needle)) return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                if (containsRevokeNoticeText(group.getChildAt(i), needle)) return true;
        }
        return false;
    }

    private static volatile ClassLoader groupTitleClassLoader;
    private static final java.util.Set<Long> handledTitleMessages =
            java.util.Collections.synchronizedSet(new java.util.LinkedHashSet<Long>());

    /**
     * 群成员发送“指令前缀 + 空格 + 头衔”后，调用 QQ 原生 OIDB 接口授予专属头衔。
     * 消息行会反复绑定，因此用 msgId 去重，并只响应一分钟内的新消息。
     */
    private static void handleGroupTitleCommand(Object record) {
        if (!Cfg.on("group_title") || record == null || groupTitleClassLoader == null) return;
        try {
            int chatType = record.getClass().getField("chatType").getInt(record);
            if (chatType != 2) return;
            long msgId = record.getClass().getField("msgId").getLong(record);
            long msgTime = record.getClass().getField("msgTime").getLong(record);
            long now = System.currentTimeMillis() / 1000L;
            if (msgId == 0 || Math.abs(now - msgTime) > 60L || handledTitleMessages.contains(msgId)) return;

            String text = plainText(record);
            String prefix = Cfg.value("group_title", "我要头衔").trim();
            if (prefix.length() == 0 || !text.startsWith(prefix)) return;
            String title = text.substring(prefix.length()).trim();
            // 前缀后可直接接头衔，也兼容带空格的写法。
            if (title.length() == 0) return;

            long groupUin = record.getClass().getField("peerUin").getLong(record);
            long senderUin = record.getClass().getField("senderUin").getLong(record);
            if (groupUin <= 0 || senderUin <= 0) return;
            handledTitleMessages.add(msgId);
            while (handledTitleMessages.size() > 256) {
                java.util.Iterator<Long> it = handledTitleMessages.iterator();
                if (!it.hasNext()) break;
                it.next();
                it.remove();
            }
            sendGroupTitle(groupTitleClassLoader, groupUin, senderUin, title);
            dbg("群头衔指令已提交: group=" + groupUin + ", member=" + senderUin
                    + ", title=" + title);
        } catch (Throwable t) {
            logOnce("group_title_error", "群头衔处理失败: " + t);
        }
    }

    private static String plainText(Object record) throws Throwable {
        Object raw = record.getClass().getField("elements").get(record);
        if (!(raw instanceof java.lang.Iterable)) return "";
        StringBuilder out = new StringBuilder();
        for (Object element : (java.lang.Iterable) raw) {
            if (element == null || element.getClass().getField("elementType").getInt(element) != 1) {
                continue;
            }
            Object textElement = element.getClass().getField("textElement").get(element);
            if (textElement != null) {
                Object content = textElement.getClass().getField("content").get(textElement);
                if (content != null) out.append(content);
            }
        }
        return out.toString();
    }

    private static void sendGroupTitle(ClassLoader cl, long groupUin, long memberUin,
                                       String title) throws Throwable {
        byte[] member = pbMessage(
                pbVarint(1, memberUin),
                pbBytes(5, title.getBytes("UTF-8")),
                pbVarint(6, 0xffffffffL));
        byte[] group = pbMessage(pbVarint(1, groupUin), pbBytes(3, member));
        byte[] request = pbMessage(pbVarint(1, 2300), pbVarint(2, 2), pbBytes(4, group));

        Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                .getMethod("getMobileQQ").invoke(null);
        Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
        String account = String.valueOf(runtime.getClass().getMethod("getCurrentUin")
                .invoke(runtime));
        Class<?> serviceClass = cl.loadClass("com.tencent.qphone.base.remote.ToServiceMsg");
        Object service = serviceClass.getConstructor(String.class, String.class, String.class)
                .newInstance("mobileqq.service", account, "OidbSvc.0x8fc_2");
        serviceClass.getMethod("putWupBuffer", byte[].class).invoke(service, request);
        serviceClass.getMethod("addAttribute", String.class, Object.class)
                .invoke(service, "req_pb_protocol_flag", Boolean.TRUE);
        java.lang.reflect.Method send = null;
        for (Class<?> c = runtime.getClass(); c != null && send == null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if ("sendToService".equals(m.getName()) && m.getParameterTypes().length == 1) {
                    send = m;
                    break;
                }
            }
        }
        if (send == null) throw new NoSuchMethodException("sendToService");
        send.setAccessible(true);
        send.invoke(runtime, service);
    }

    private static byte[] pbMessage(byte[]... parts) throws Throwable {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        for (byte[] part : parts) out.write(part);
        return out.toByteArray();
    }

    private static byte[] pbVarint(int field, long value) throws Throwable {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        writePbVarint(out, ((long) field) << 3);
        writePbVarint(out, value);
        return out.toByteArray();
    }

    private static byte[] pbBytes(int field, byte[] value) throws Throwable {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        writePbVarint(out, (((long) field) << 3) | 2L);
        writePbVarint(out, value.length);
        out.write(value);
        return out.toByteArray();
    }

    private static void writePbVarint(java.io.ByteArrayOutputStream out, long value) {
        while ((value & ~0x7fL) != 0) {
            out.write(((int) value & 0x7f) | 0x80);
            value >>>= 7;
        }
        out.write((int) value);
    }

    private static void applyAntiRevokeStyle(View root, boolean revoked) {
        TextView label = revokeRowBadges.get(root);
        if (!revoked) {
            if (revokeOriginalBackgrounds.containsKey(root))
                root.setBackground(revokeOriginalBackgrounds.remove(root));
            int[] padding = revokeOriginalPaddings.remove(root);
            if (padding != null) root.setPadding(padding[0], padding[1], padding[2], padding[3]);
            if (label != null) {
                try { ((ViewGroup) root).getOverlay().remove(label); } catch (Throwable ignored) { }
                revokeRowBadges.remove(root);
            }
            revokeStyledBounds.remove(root);
            return;
        }
        if (!revokeOriginalBackgrounds.containsKey(root))
            revokeOriginalBackgrounds.put(root, root.getBackground());
        final int badgeHeight = Ui.dp(root.getContext(), 72);
        if (label == null) {
            TextView badge = new TextView(root.getContext());
            badge.setTag(REVOKE_LABEL_TAG);
            badge.setText("撤\n回\n的\n消\n息");
            badge.setTextSize(9f);
            badge.setTextColor(android.graphics.Color.rgb(174, 41, 51));
            badge.setGravity(android.view.Gravity.CENTER);
            badge.setPadding(Ui.dp(root.getContext(), 3), Ui.dp(root.getContext(), 3),
                    Ui.dp(root.getContext(), 3), Ui.dp(root.getContext(), 3));
            badge.setBackground(Ui.round(android.graphics.Color.rgb(255, 235, 237),
                    10, android.graphics.Color.rgb(245, 174, 181), 1f, root.getContext()));
            // Overlay 完全不参与 QQ 消息行的 measure/layout，灰字、昵称与气泡不会被挤动。
            ((ViewGroup) root).getOverlay().add(badge);
            revokeRowBadges.put(root, badge);
            label = badge;
        }
        final TextView badge = label;
        badge.setVisibility(View.VISIBLE);
        if (root.getWidth() <= 0 || root.getHeight() <= 0) {
            final android.view.ViewTreeObserver observer = root.getViewTreeObserver();
            observer.addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    if (root.getViewTreeObserver().isAlive())
                        root.getViewTreeObserver().removeOnPreDrawListener(this);
                    layoutAntiRevokeStyle(root, badge, badgeHeight);
                    return true;
                }
            });
        } else {
            layoutAntiRevokeStyle(root, badge, badgeHeight);
        }
    }

    private static void layoutAntiRevokeStyle(View root, TextView badge, int badgeHeight) {
        android.graphics.Rect body = findMessageBodyBounds(root);
        android.graphics.Rect avatar = findAvatarBounds(root);
        // 头像是消息行最稳定的纵向锚点；引用消息高度变化时也从头像顶部开始。
        int redTop = avatar == null ? Math.max(0, body.top) : Math.max(0, avatar.top);
        int contentBottom = avatar == null ? body.bottom : Math.max(body.bottom, avatar.bottom);
        int redBottom = Math.min(root.getHeight(), Math.max(redTop + 1, contentBottom));
        int[] old = revokeStyledBounds.get(root);
        if (old == null || old[0] != redTop || old[1] != redBottom
                || old[2] != root.getWidth() || old[3] != root.getHeight()) {
                android.graphics.drawable.GradientDrawable red =
                        new android.graphics.drawable.GradientDrawable();
                red.setColor(android.graphics.Color.argb(24, 220, 53, 69));
                android.graphics.drawable.LayerDrawable background =
                        new android.graphics.drawable.LayerDrawable(
                                new android.graphics.drawable.Drawable[]{red});
                background.setLayerInset(0, 0, redTop, 0,
                        Math.max(0, root.getHeight() - redBottom));
                root.setBackground(background);
            revokeStyledBounds.put(root, new int[]{redTop, redBottom, root.getWidth(), root.getHeight()});
        }
        int redHeight = Math.max(1, redBottom - redTop);
        int margin = Ui.dp(root.getContext(), 4);
        int actualHeight = Math.max(1,
                Math.min(badgeHeight, redHeight - Math.min(redHeight - 1, margin * 2)));
        int badgeWidth = Ui.dp(root.getContext(), 24);
        int widthSpec = View.MeasureSpec.makeMeasureSpec(badgeWidth, View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(actualHeight, View.MeasureSpec.EXACTLY);
        badge.measure(widthSpec, heightSpec);
        int left = Math.max(0,
                root.getWidth() - badge.getMeasuredWidth() - Ui.dp(root.getContext(), 6));
        int badgeTop = redTop + Math.max(0, (redHeight - actualHeight) / 2);
        badge.layout(left, badgeTop,
                left + badge.getMeasuredWidth(), badgeTop + actualHeight);
    }

    /** 引用、图片等高消息以实际气泡矩形为准，避免 RecyclerView 行内空白也染红。 */
    private static android.graphics.Rect findMessageBodyBounds(View root) {
        android.graphics.Rect out = new android.graphics.Rect(0, 0, root.getWidth(), root.getHeight());
        if (!(root instanceof ViewGroup)) return out;
        ViewGroup bubble = findViewGroupByClassName((ViewGroup) root,
                "com.tencent.qqnt.aio.holder.template.BubbleLayoutCompatPress");
        if (bubble != null && bubble.getWidth() > 0 && bubble.getHeight() > 0) {
            out.set(0, 0, bubble.getWidth(), bubble.getHeight());
            ((ViewGroup) root).offsetDescendantRectToMyCoords(bubble, out);
            return out;
        }
        int top = findMessageContentTop(root);
        out.top = Math.max(0, top);
        return out;
    }

    /**
     * 头像是消息行稳定的顶部锚点；引用消息的气泡高度变化不会影响它。
     */
    private static android.graphics.Rect findAvatarBounds(View root) {
        if (!(root instanceof ViewGroup)) return null;
        View avatar = findAvatarView((ViewGroup) root);
        if (avatar == null || avatar.getWidth() <= 0 || avatar.getHeight() <= 0) return null;
        android.graphics.Rect rect = new android.graphics.Rect(
                0, 0, avatar.getWidth(), avatar.getHeight());
        ((ViewGroup) root).offsetDescendantRectToMyCoords(avatar, rect);
        return rect;
    }

    private static View findAvatarView(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            String className = child.getClass().getName();
            if (className.contains("AvatarContainer")) return child;
            try {
                String id = child.getResources().getResourceEntryName(child.getId());
                if ("mh4".equals(id)) return child;
            } catch (Throwable ignored) { }
            if (child instanceof ViewGroup) {
                View found = findAvatarView((ViewGroup) child);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** 合并聊天记录中的消息头像：只在记录来源会话与当前会话不同时接管。 */
    private static void updateHistorySenderProfile(View root, final Object item, final Object record,
                                                   final ClassLoader cl) {
        if (!Cfg.on("history_sender_profile") || !(root instanceof ViewGroup)
                || item == null || record == null) return;
        try {
            String sourcePeer=String.valueOf(record.getClass().getField("peerUid").get(record));
            if (sourcePeer.equals(currentPeerUid())) return;
            final View avatar=findAvatarView((ViewGroup)root);if(avatar==null)return;
            avatar.setClickable(true);avatar.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){
                try{Activity activity=lastActivity();if(activity==null)return;Class<?> route=cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
                    Class<?> apiType=cl.loadClass("com.tencent.qqnt.aio.adapter.api.IContactApi");Object api=route.getMethod("api",Class.class).invoke(null,apiType);
                    for(java.lang.reflect.Method m:api.getClass().getMethods())if("openProfileCard".equals(m.getName())&&m.getParameterTypes().length==2){m.invoke(api,activity,item);return;}
                    throw new NoSuchMethodException("IContactApi.openProfileCard");
                }catch(Throwable t){
                    try{String uid=String.valueOf(record.getClass().getField("senderUid").get(record));
                        android.content.ClipboardManager cm=(android.content.ClipboardManager)v.getContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("发送者 UID",uid));showHostToast("无法打开主页，已复制发送者 UID");
                    }catch(Throwable ignored){showHostToast("无法识别消息发送者");}
                }
            }});
        }catch(Throwable ignored){ }
    }

    /** 返回整条消息中时间行底部；没有独立时间行时返回 0。 */
    private static int findMessageContentTop(View root) {
        if (!(root instanceof ViewGroup)) return 0;
        int bottom = findTimeBottom((ViewGroup) root, root);
        return Math.max(0, bottom);
    }

    private static int findTimeBottom(ViewGroup group, View root) {
        int best = 0;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof TextView && child.getVisibility() == View.VISIBLE) {
                CharSequence value = ((TextView) child).getText();
                if (value != null && value.toString().matches("^\\d{1,2}:\\d{2}$")) {
                    android.graphics.Rect rect = new android.graphics.Rect(
                            0, 0, child.getWidth(), child.getHeight());
                    ((ViewGroup) root).offsetDescendantRectToMyCoords(child, rect);
                    // 系统时间一定独立位于整条消息的水平中央。引用卡片内部也可能
                    // 出现“13:22”，但它靠近气泡一侧，不能作为红色区域起点。
                    int center = (rect.left + rect.right) / 2;
                    int tolerance = Ui.dp(root.getContext(), 28);
                    if (rect.top < root.getHeight() / 2
                            && Math.abs(center - root.getWidth() / 2) <= tolerance
                            && rect.width() <= Ui.dp(root.getContext(), 72))
                        best = Math.max(best, rect.bottom);
                }
            }
            if (child instanceof ViewGroup) {
                best = Math.max(best, findTimeBottom((ViewGroup) child, root));
            }
        }
        return best;
    }

    private static String revokeKey(String peerUid, long seq) {
        return peerUid + "\u0000" + seq;
    }

    private static void recordRevoked(final String peerUid, final long seq) {
        final String key = revokeKey(peerUid, seq);
        if (!revokedMessages.add(key)) return;
        try {
            Cfg.ctx().getSharedPreferences("zero_anti_revoke", 0).edit()
                    .putStringSet("messages", new java.util.HashSet<String>(revokedMessages)).apply();
        } catch (Throwable t) { dbg("保存防撤回记录失败: " + t); }
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                java.lang.ref.WeakReference<View> ref = boundMessageRows.get(key);
                View row = ref == null ? null : ref.get();
                if (row != null && key.equals(boundRowKeys.get(row))
                        && !containsNativeRevokeNotice(row, null))
                    applyAntiRevokeStyle(row, true);
            }
        });
    }

    private static void loadRevokedMessages() {
        try {
            java.util.Set<String> saved = Cfg.ctx().getSharedPreferences(
                    "zero_anti_revoke", 0).getStringSet("messages", null);
            if (saved != null) revokedMessages.addAll(saved);
        } catch (Throwable t) { dbg("读取防撤回记录失败: " + t); }
    }

    private static String currentUid(ClassLoader cl) {
        try {
            Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                    .getMethod("getMobileQQ").invoke(null);
            Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
            return String.valueOf(runtime.getClass().getMethod("getCurrentUid").invoke(runtime));
        } catch (Throwable ignored) { return ""; }
    }

    private static final class RevokeInfo {
        String peerUid = "";
        String operatorUid = "";
        long msgSeq;
    }

    private static RevokeInfo parseRevokePush(byte[] push) throws Throwable {
        byte[] qqMessage = Proto.fieldBytes(push, 1);
        if (qqMessage == null) return null;
        byte[] content = Proto.fieldBytes(qqMessage, 2);
        byte[] body = Proto.fieldBytes(qqMessage, 3);
        if (content == null || body == null) return null;
        long type = Proto.fieldVarint(content, 1, 0);
        long subType = Proto.fieldVarint(content, 2, 0);
        byte[] operation = Proto.fieldBytes(body, 2);
        if (operation == null) return null;
        if ((type == 732 && subType == 17) || (type == 528 && subType == 138)) {
            dbg("收到撤回推送: type=" + type + ", subType=" + subType
                    + ", operationLen=" + operation.length);
        }
        if (type == 732 && subType == 17) return parseGroupRevoke(operation);
        if (type == 528 && subType == 138) return parseC2CRevoke(operation);
        return null;
    }

    private static RevokeInfo parseGroupRevoke(byte[] operation) throws Throwable {
        if (operation.length <= 7) return null;
        byte[] data = java.util.Arrays.copyOfRange(operation, 7, operation.length);
        RevokeInfo out = new RevokeInfo();
        out.peerUid = String.valueOf(Proto.fieldVarint(data, 4, 0));
        byte[] info = Proto.fieldBytes(data, 11);
        if (info == null) return null;
        out.operatorUid = Proto.fieldString(info, 1);
        byte[] msgInfo = Proto.fieldBytes(info, 3);
        if (msgInfo == null) return null;
        out.msgSeq = Proto.fieldVarint(msgInfo, 1, 0);
        return out;
    }

    private static RevokeInfo parseC2CRevoke(byte[] operation) throws Throwable {
        // 与 社区实现 的生成协议类保持一致：C2C operationInfo 没有 7 字节业务头，
        // 外层字段 1 是 Info；Info 内字段 1/2/5/6/20 分别为操作者、接收者、
        // 时间、random、seq。禁止逐字节扫描，避免把嵌套内容误认成另一份 protobuf。
        byte[] info = Proto.fieldBytes(operation, 1);
        if (info == null) throw new java.io.IOException("C2C info missing");
        String operatorUid = Proto.fieldString(info, 1);
        String receiverUid = Proto.fieldString(info, 2);
        long msgSeq = Proto.fieldVarint(info, 20, 0);
        if (!looksLikeUid(operatorUid) || msgSeq <= 0) {
            throw new java.io.IOException("invalid C2C recall: operatorLen="
                    + (operatorUid == null ? -1 : operatorUid.length())
                    + ", receiverLen=" + (receiverUid == null ? -1 : receiverUid.length())
                    + ", seq=" + msgSeq);
        }
        RevokeInfo out = new RevokeInfo();
        out.operatorUid = operatorUid;
        out.peerUid = operatorUid;
        out.msgSeq = msgSeq;
        dbg("私聊撤回结构已识别: seq=" + msgSeq + ", peer=" + operatorUid);
        return out;
    }

    private static boolean looksLikeUid(String value) {
        if (value == null || value.length() < 3 || value.length() > 128) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isISOControl(c)) return false;
        }
        return true;
    }

    /** 最小 protobuf wire reader：支持本功能使用的 varint 与 length-delimited 字段。 */
    private static final class Proto {
        static long fieldVarint(byte[] data, int wanted, long fallback) throws Throwable {
            int[] pos = new int[]{0};
            while (pos[0] < data.length) {
                long tag = varint(data, pos);
                int field = (int) (tag >>> 3), wire = (int) (tag & 7);
                if (field == wanted && wire == 0) return varint(data, pos);
                skip(data, pos, wire);
            }
            return fallback;
        }

        static byte[] fieldBytes(byte[] data, int wanted) throws Throwable {
            int[] pos = new int[]{0};
            while (pos[0] < data.length) {
                long tag = varint(data, pos);
                int field = (int) (tag >>> 3), wire = (int) (tag & 7);
                if (wire == 2) {
                    int len = (int) varint(data, pos);
                    if (len < 0 || pos[0] + len > data.length) throw new java.io.EOFException();
                    if (field == wanted) return java.util.Arrays.copyOfRange(data, pos[0], pos[0] + len);
                    pos[0] += len;
                } else skip(data, pos, wire);
            }
            return null;
        }

        static String fieldString(byte[] data, int wanted) throws Throwable {
            byte[] value = fieldBytes(data, wanted);
            return value == null ? "" : new String(value, "UTF-8");
        }

        static long varint(byte[] data, int[] pos) throws Throwable {
            long value = 0;
            for (int shift = 0; shift < 64; shift += 7) {
                if (pos[0] >= data.length) throw new java.io.EOFException();
                int b = data[pos[0]++] & 255;
                value |= (long) (b & 127) << shift;
                if ((b & 128) == 0) return value;
            }
            throw new java.io.IOException("bad varint");
        }

        static void skip(byte[] data, int[] pos, int wire) throws Throwable {
            if (wire == 0) { varint(data, pos); return; }
            if (wire == 1) { pos[0] += 8; }
            else if (wire == 2) {
                // 不能写成 pos[0] += varint(data, pos)：Java 复合赋值会先保存
                // 旧 pos，覆盖 varint() 对游标的推进，导致少跳过长度字段本身。
                int len = (int) varint(data, pos);
                pos[0] += len;
            }
            else if (wire == 5) { pos[0] += 4; }
            else throw new java.io.IOException("unsupported wire=" + wire);
            if (pos[0] < 0 || pos[0] > data.length) throw new java.io.EOFException();
        }
    }

    /**
     * 与 社区实现 CommunityProto.fromBytes 对齐的读取器。QQ 的部分推送把 wire type 1
     * 按 raw varint 使用；标准 protobuf 跳过固定 8 字节会造成后续字段错位。
     */
    private static final class PushProto {
        static long fieldVarint(byte[] data, int wanted, long fallback) throws Throwable {
            int[] pos = new int[]{0};
            while (pos[0] < data.length) {
                long tag = varint(data, pos);
                int field = (int) (tag >>> 3), wire = (int) (tag & 7);
                if (field <= 0 || wire == 3 || wire == 4 || wire > 5)
                    throw new java.io.IOException("unexpected wire=" + wire);
                if (field == wanted && wire == 0) return varint(data, pos);
                skip(data, pos, wire);
            }
            return fallback;
        }

        static byte[] fieldBytes(byte[] data, int wanted) throws Throwable {
            int[] pos = new int[]{0};
            while (pos[0] < data.length) {
                long tag = varint(data, pos);
                int field = (int) (tag >>> 3), wire = (int) (tag & 7);
                if (field <= 0 || wire == 3 || wire == 4 || wire > 5)
                    throw new java.io.IOException("unexpected wire=" + wire);
                if (wire == 2) {
                    int len = (int) varint(data, pos);
                    if (len < 0 || pos[0] + len > data.length) throw new java.io.EOFException();
                    if (field == wanted)
                        return java.util.Arrays.copyOfRange(data, pos[0], pos[0] + len);
                    pos[0] += len;
                } else skip(data, pos, wire);
            }
            return null;
        }

        static long varint(byte[] data, int[] pos) throws Throwable {
            long value = 0;
            for (int shift = 0; shift < 64; shift += 7) {
                if (pos[0] >= data.length) throw new java.io.EOFException();
                int b = data[pos[0]++] & 255;
                value |= (long) (b & 127) << shift;
                if ((b & 128) == 0) return value;
            }
            throw new java.io.IOException("bad varint");
        }

        static void skip(byte[] data, int[] pos, int wire) throws Throwable {
            if (wire == 0 || wire == 1) { varint(data, pos); return; }
            if (wire == 2) {
                int len = (int) varint(data, pos);
                pos[0] += len;
            }
            else if (wire == 5) pos[0] += 4;
            else throw new java.io.IOException("unexpected wire=" + wire);
            if (pos[0] < 0 || pos[0] > data.length) throw new java.io.EOFException();
        }
    }

    private static void updateFlashLabel(View root, boolean visible) {
        View existing = root.findViewWithTag(FLASH_LABEL_TAG);
        if (!visible) {
            if (existing != null) existing.setVisibility(View.GONE);
            return;
        }
        if (existing != null) {
            existing.setVisibility(View.VISIBLE);
            return;
        }
        if (!(root instanceof ViewGroup)) return;
        ViewGroup bubble = findViewGroupByClassName((ViewGroup) root,
                "com.tencent.qqnt.aio.holder.template.BubbleLayoutCompatPress");
        if (bubble == null || bubble.getChildCount() == 0) return;
        bubble.setClipChildren(false);
        bubble.setClipToPadding(false);

        View child = bubble.getChildAt(0);
        FrameLayout frame;
        if (FLASH_FRAME_TAG.equals(child.getTag()) && child instanceof FrameLayout) {
            frame = (FrameLayout) child;
        } else {
            ViewGroup.LayoutParams oldLp = child.getLayoutParams();
            bubble.removeViewAt(0);
            frame = new FrameLayout(bubble.getContext());
            frame.setTag(FLASH_FRAME_TAG);
            frame.setClipChildren(false);
            frame.setClipToPadding(false);
            frame.addView(child);
            bubble.addView(frame, 0, oldLp);
        }

        final TextView label = new TextView(root.getContext());
        label.setTag(FLASH_LABEL_TAG);
        label.setText("闪照");
        label.setTextSize(12);
        label.setTextColor(android.graphics.Color.rgb(174, 41, 51));
        label.setGravity(android.view.Gravity.CENTER);
        label.setSingleLine(true);
        label.setPadding(Ui.dp(root.getContext(), 10), Ui.dp(root.getContext(), 4),
                Ui.dp(root.getContext(), 10), Ui.dp(root.getContext(), 4));
        label.setBackground(Ui.round(android.graphics.Color.rgb(255, 235, 237),
                8, android.graphics.Color.rgb(245, 174, 181), 1f, root.getContext()));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL);
        frame.addView(label, lp);
        label.post(new Runnable() {
            @Override public void run() {
                label.setTranslationY(-label.getHeight() / 2f);
                label.bringToFront();
            }
        });
        logOnce("flash_label_hit", "已为闪照图片添加顶部标签");
    }

    /** FunBox 风格：在消息气泡右上角放一个可直接点击的复读按钮。 */
    private static void updateRepeatButton(View root, Object msgItem,
                                           final Object record, final ClassLoader cl) {
        // 消息行会被 RecyclerView 复用。每次绑定时先恢复上一次隐藏的 QQ 原生按钮，
        // 再根据当前 Zero 按钮的新位置重新判断，避免原生按钮在别的消息上永久消失。
        restoreNativeRepeatViews(root);
        View old = root.findViewWithTag(REPEAT_BUTTON_TAG);
        boolean visible = repeatUsesButton() && Cfg.on("repeat") && isRepeatable(msgItem, record);
        if (!visible) {
            if (old != null) old.setVisibility(View.GONE);
            removeNativeRepeatGuard(root);
            return;
        }
        if (!(root instanceof ViewGroup)) return;
        installNativeRepeatGuard(root);
        hideNativeRepeatButtons((ViewGroup) root);

        final android.widget.ImageView button;
        if (old instanceof android.widget.ImageView) {
            button = (android.widget.ImageView) old;
            button.setVisibility(View.VISIBLE);
        } else {
            if (!(root instanceof ViewGroup)) return;
            final ViewGroup row = (ViewGroup) root;
            row.setClipChildren(false);
            row.setClipToPadding(false);
            button = new android.widget.ImageView(root.getContext());
            button.setTag(REPEAT_BUTTON_TAG);
            button.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            button.setElevation(Ui.dp(root.getContext(), 2));
            button.setBackground(Ui.round(0x00000000, 12, 0x00000000, 0f,
                    root.getContext()));
            button.setClipToOutline(true);
            int size = Ui.dp(root.getContext(), 24);
            row.addView(button, new ViewGroup.LayoutParams(size, size));
            synchronized (repeatIconViews) { repeatIconViews.add(button); }
            logOnce("repeat_corner_added", "已在消息气泡右上角添加复读按钮");
        }
        applyRepeatIcon(button);
        repeatButtonsByRows.put(root, button);
        positionRepeatButton(root, button, record, cl);
        button.setClickable(true);
        button.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent event) {
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                    v.setPressed(true);
                    if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_CANCEL) {
                    v.setPressed(false);
                    if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                }
                if (event.getActionMasked() != android.view.MotionEvent.ACTION_UP) return true;
                v.setPressed(false);
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                long now = android.os.SystemClock.uptimeMillis();
                Long before;
                synchronized (repeatTapTimes) {
                    before = repeatTapTimes.put(v, Long.valueOf(now));
                }
                if (before != null && now - before.longValue() <= 500L) {
                    synchronized (repeatTapTimes) { repeatTapTimes.remove(v); }
                    performRepeatFromButton(v, record, cl);
                }
                return true;
            }
        });
    }

    private static boolean hasBoundNativeRepeat(View root) {
        synchronized (repeatComponentBindings) {
            for (android.widget.ImageView icon : repeatComponentBindings.keySet()) {
                if (icon != null && isDescendant(root, icon)) return true;
            }
        }
        return false;
    }

    private static void performRepeatFromButton(View v, Object record, ClassLoader cl) {
        try {
            repeatMessage(cl, record, v.getContext());
            v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
        } catch (Throwable t) {
            android.widget.Toast.makeText(v.getContext(),
                    "复读失败：" + t.getClass().getSimpleName(),
                    android.widget.Toast.LENGTH_SHORT).show();
            dbg("气泡复读执行失败: " + t);
        }
    }

    private static void applyRepeatIcon(android.widget.ImageView view) {
        view.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        try {
            String encoded = Cfg.value("repeat_icon_b64", "");
            if (encoded != null && encoded.length() > 0) {
                byte[] bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT);
                android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(
                        bytes, 0, bytes.length);
                if (bitmap != null) {
                    view.setImageBitmap(bitmap);
                    fitRepeatIconInNativeSlot(view);
                    return;
                }
            }
            android.content.Context module = view.getContext().createPackageContext(
                    "com.zero.qqmod", android.content.Context.CONTEXT_IGNORE_SECURITY);
            android.content.pm.ApplicationInfo info = module.getApplicationInfo();
            view.setImageDrawable(module.getResources().getDrawable(info.icon, module.getTheme()));
            fitRepeatIconInNativeSlot(view);
        } catch (Throwable t) {
            view.setImageDrawable(null);
            view.setBackground(Ui.round(Ui.ACCENT, 12, Ui.ACCENT, 0f, view.getContext()));
        }
    }

    static void refreshRepeatIcons() {
        synchronized (repeatIconViews) {
            for (android.widget.ImageView view : repeatIconViews) {
                if (view != null) applyRepeatIcon(view);
            }
        }
    }


    private static void positionRepeatButton(final View root,
                                             final android.widget.ImageView button,
                                             final Object record, final ClassLoader cl) {
        if (!(root instanceof ViewGroup)) return;
        final ViewGroup row = (ViewGroup) root;
        button.post(new Runnable() {
            @Override public void run() {
                try {
                    if (placeAtNativeRepeatSlot(row, button)) {
                        hideNativeRepeatButtons(row);
                        applyRepeatCenter(button);
                        installRepeatCenterGuard(button);
                        return;
                    }
                    android.graphics.Rect screenRect = findRepeatContentRect(row, button);
                    if (screenRect == null) return;
                    int[] rowAt = new int[2];
                    row.getLocationOnScreen(rowAt);
                    android.graphics.Rect rect = new android.graphics.Rect(screenRect);
                    rect.offset(-rowAt[0], -rowAt[1]);
                    boolean mine = isOwnMessage(record, cl);
                    int gap = Ui.dp(button.getContext(), 8);
                    float x = mine ? rect.left - button.getWidth() - gap
                            : rect.right + gap;
                    float max = row.getWidth() - button.getWidth();
                    button.setX(Math.max(0, Math.min(x, max)));
                    button.setY(rect.centerY() - button.getHeight() / 2f);
                    button.bringToFront();
                    installRepeatCenterGuard(button);
                    hideNativeRepeatButtons(row);
                } catch (Throwable t) {
                    logOnce("repeat_position_error", "复读按钮定位失败: " + t);
                }
            }
        });
    }

    private static boolean placeAtNativeRepeatSlot(ViewGroup row, android.widget.ImageView button) {
        View nativeButton = findNativeRepeatButton(row);
        if (nativeButton == null || nativeButton.getWidth() <= 0 || nativeButton.getHeight() <= 0)
            return false;
        android.graphics.Rect rect = new android.graphics.Rect(
                0, 0, nativeButton.getWidth(), nativeButton.getHeight());
        row.offsetDescendantRectToMyCoords(nativeButton, rect);
        float x = rect.centerX() - button.getWidth() / 2f;
        float y = rect.centerY() - button.getHeight() / 2f;
        button.setX(Math.max(0, Math.min(x, row.getWidth() - button.getWidth())));
        button.setY(y);
        button.bringToFront();
        return true;
    }

    private static View findNativeRepeatButton(ViewGroup row) {
        int max = Ui.dp(row.getContext(), 56);
        java.util.ArrayList<View> stack = new java.util.ArrayList<View>();
        stack.add(row);
        for (int index = 0; index < stack.size(); index++) {
            View current = stack.get(index);
            if (current instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) current;
                for (int i = 0; i < group.getChildCount(); i++) stack.add(group.getChildAt(i));
            }
            if (REPEAT_BUTTON_TAG.equals(current.getTag()) || !isNativeRepeatButton(current)) continue;
            boolean wasHiddenByZero = hiddenNativeRepeatViews.containsKey(current);
            if ((!wasHiddenByZero && current.getVisibility() != View.VISIBLE)
                    || current.getWidth() <= 0 || current.getHeight() <= 0
                    || current.getWidth() > max || current.getHeight() > max) continue;
            return current;
        }
        return null;
    }

    private static boolean isNativeRepeatButton(View current) {
        boolean match = false;
        if (current instanceof android.widget.TextView) {
            CharSequence text = ((android.widget.TextView) current).getText();
            String value = text == null ? "" : text.toString().replace(" ", "").trim();
            match = "+1".equals(value) || "＋1".equals(value);
        }
        CharSequence description = current.getContentDescription();
        if (description != null) {
            String value = description.toString().replace(" ", "").trim();
            match |= "+1".equals(value) || "＋1".equals(value) || value.contains("复读");
        }
        return match;
    }

    private static void hideNativeRepeatButtons(ViewGroup row) {
        View current = findNativeRepeatButton(row);
        if (current != null) {
            if (!hiddenNativeRepeatViews.containsKey(current))
                hiddenNativeRepeatViews.put(current, Integer.valueOf(current.getVisibility()));
            if (current.getVisibility() != View.INVISIBLE) current.setVisibility(View.INVISIBLE);
            logOnce("native_repeat_hidden", "已隐藏与 Zero Logo 重叠的 QQ 原生复读按钮");
        }
    }

    private static void installNativeRepeatGuard(final View root) {
        if (!(root instanceof ViewGroup) || nativeRepeatGuards.containsKey(root)) return;
        android.view.ViewTreeObserver.OnPreDrawListener listener =
                new android.view.ViewTreeObserver.OnPreDrawListener() {
                    @Override public boolean onPreDraw() {
                        if (repeatUsesButton() && Cfg.on("repeat")) {
                            android.widget.ImageView button = repeatButtonsByRows.get(root);
                            if (button != null && button.getVisibility() == View.VISIBLE)
                                placeAtNativeRepeatSlot((ViewGroup) root, button);
                            hideNativeRepeatButtons((ViewGroup) root);
                        }
                        return true;
                    }
                };
        nativeRepeatGuards.put(root, listener);
        root.getViewTreeObserver().addOnPreDrawListener(listener);
    }

    private static void removeNativeRepeatGuard(View root) {
        android.view.ViewTreeObserver.OnPreDrawListener listener = nativeRepeatGuards.remove(root);
        if (listener != null && root.getViewTreeObserver().isAlive())
            root.getViewTreeObserver().removeOnPreDrawListener(listener);
        repeatButtonsByRows.remove(root);
        restoreNativeRepeatViews(root);
    }

    private static void restoreNativeRepeatViews(View root) {
        java.util.ArrayList<View> restore = new java.util.ArrayList<View>();
        synchronized (hiddenNativeRepeatViews) {
            for (View view : hiddenNativeRepeatViews.keySet()) {
                if (view != null && isDescendant(root, view)) restore.add(view);
            }
            for (View view : restore) {
                Integer visibility = hiddenNativeRepeatViews.remove(view);
                if (visibility != null) view.setVisibility(visibility.intValue());
            }
        }
    }

    private static boolean isDescendant(View root, View child) {
        for (View current = child; current != null; ) {
            if (current == root) return true;
            ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    private static boolean isOwnMessage(Object record, ClassLoader cl) {
        try {
            long sender = record.getClass().getField("senderUin").getLong(record);
            Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                    .getMethod("getMobileQQ").invoke(null);
            Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
            String current = String.valueOf(runtime.getClass()
                    .getMethod("getCurrentUin").invoke(runtime));
            return sender == Long.parseLong(current);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isRepeatable(Object msgItem, Object record) {
        if (record == null) return false;
        try {
            String itemName = msgItem == null ? "" : msgItem.getClass().getName();
            if (itemName.contains("GrayTip") || itemName.contains("GrayTips")) return false;
            String names = (itemName + " " + record.getClass().getName())
                    .toLowerCase(java.util.Locale.ROOT);
            if (names.contains("intimate") || names.contains("relation")
                    || names.contains("mutual") || names.contains("bind")) return false;
            String text = "";
            try { text = plainText(record); } catch (Throwable ignored) { }
            if (text.contains("密友绑定提醒") || text.contains("点击绑定")
                    || text.contains("你们亲密度")) return false;
            int msgType = record.getClass().getField("msgType").getInt(record);
            Object elements = record.getClass().getField("elements").get(record);
            return elements instanceof java.util.List
                    && !((java.util.List) elements).isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static FrameLayout ensureBubbleFrame(View root) {
        if (!(root instanceof ViewGroup)) return null;
        ViewGroup bubble = findViewGroupByClassName((ViewGroup) root,
                "com.tencent.qqnt.aio.holder.template.BubbleLayoutCompatPress");
        if (bubble == null || bubble.getChildCount() == 0) return null;
        bubble.setClipChildren(false);
        bubble.setClipToPadding(false);
        View child = bubble.getChildAt(0);
        if (FLASH_FRAME_TAG.equals(child.getTag()) && child instanceof FrameLayout)
            return (FrameLayout) child;
        ViewGroup.LayoutParams oldLp = child.getLayoutParams();
        bubble.removeViewAt(0);
        FrameLayout frame = new FrameLayout(bubble.getContext());
        frame.setTag(FLASH_FRAME_TAG);
        frame.setClipChildren(false);
        frame.setClipToPadding(false);
        frame.addView(child);
        bubble.addView(frame, 0, oldLp);
        ViewParent parent = bubble.getParent();
        while (parent instanceof ViewGroup) {
            ((ViewGroup) parent).setClipChildren(false);
            ((ViewGroup) parent).setClipToPadding(false);
            if (parent == root) break;
            parent = parent.getParent();
        }
        return frame;
    }

    private static ViewGroup findViewGroupByClassName(ViewGroup parent, String className) {
        if (className.equals(parent.getClass().getName())) return parent;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof ViewGroup) {
                ViewGroup found = findViewGroupByClassName((ViewGroup) child, className);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final String REPEAT_MENU_KEY = "[Zero],RepeatMsg,复读,,";

    private static boolean repeatUsesButton() {
        return !"menu".equals(Cfg.value("repeat_trigger", "button"));
    }

    /** 长按消息菜单增加“复读”，结构与 社区实现 MenuHook/RepeatMsg 一致。 */
    private static void hookRepeatMenu(final ClassLoader cl) {
        try {
            final Class<?> menuLayout = cl.loadClass(
                    "com.tencent.qqnt.aio.menu.ui.QQCustomMenuExpandableLayout");
            final Class<?> menuModel = cl.loadClass("com.tencent.qqnt.aio.menu.ui.c");
            final Class<?> menuItemBase = cl.loadClass("com.tencent.qqnt.aio.menu.ui.f");
            final Class<?> copyItem = cl.loadClass("com.tencent.qqnt.aio.menu.c");
            final Class<?> msgItemClass = cl.loadClass("com.tencent.mobileqq.aio.msg.AIOMsgItem");
            final java.lang.reflect.Constructor<?> copyCtor = copyItem.getConstructor(
                    android.content.Context.class, msgItemClass);
            final java.lang.reflect.Field keyField = copyItem.getDeclaredField("d");
            keyField.setAccessible(true);
            final java.lang.reflect.Method itemGetter = menuItemBase.getMethod("d");

            java.lang.reflect.Method setMenu = menuLayout.getMethod(
                    "setMenu", menuModel, View.class);
            XposedBridge.hookMethod(setMenu, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("repeat") || repeatUsesButton()
                            || p.args == null || p.args.length == 0) return;
                    try {
                        Object model = p.args[0];
                        java.lang.reflect.Field listField = menuModel.getDeclaredField("a");
                        listField.setAccessible(true);
                        Object value = listField.get(model);
                        if (!(value instanceof java.util.List)) return;
                        java.util.List list = (java.util.List) value;
                        if (list.isEmpty()) return;
                        for (Object old : list) {
                            if (old != null && copyItem.isInstance(old)
                                    && REPEAT_MENU_KEY.equals(keyField.get(old))) return;
                        }
                        Object msgItem = itemGetter.invoke(list.get(0));
                        if (msgItem == null) return;
                        android.content.Context context = p.thisObject instanceof View
                                ? ((View) p.thisObject).getContext() : Cfg.ctx();
                        Object repeatItem = copyCtor.newInstance(context, msgItem);
                        keyField.set(repeatItem, REPEAT_MENU_KEY);
                        int insert = 0;
                        for (int i = 0; i < list.size(); i++) {
                            Object old = list.get(i);
                            if (old != null && copyItem.isInstance(old)) {
                                Object key = keyField.get(old);
                                if (key == null || !String.valueOf(key).startsWith("[Zero]")) {
                                    insert = i + 1;
                                    break;
                                }
                            }
                        }
                        list.add(insert, repeatItem);
                        logOnce("repeat_menu_added", "已向长按菜单加入复读");
                    } catch (Throwable t) {
                        logOnce("repeat_menu_add_error", "复读菜单插入失败: " + t);
                    }
                }
            });

            java.lang.reflect.Method render = menuLayout.getDeclaredMethod("l",
                    int.class, menuItemBase, boolean.class, float[].class);
            render.setAccessible(true);
            XposedBridge.hookMethod(render, new XC_MethodHook() {
                @Override protected void afterHookedMethod(final MethodHookParam p) {
                    if (!Cfg.on("repeat") || repeatUsesButton()
                            || p.args == null || p.args.length < 2) return;
                    try {
                        Object item = p.args[1];
                        if (!copyItem.isInstance(item)
                                || !REPEAT_MENU_KEY.equals(keyField.get(item))) return;
                        final Object msgItem = itemGetter.invoke(item);
                        final View menuView = (View) p.getResult();
                        if (menuView == null || msgItem == null) return;
                        setFirstText(menuView, "复读");
                        setModuleMenuIcon(menuView);
                        menuView.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                try {
                                    Object record = msgItem.getClass()
                                            .getMethod("getMsgRecord").invoke(msgItem);
                                    repeatMessage(cl, record, v.getContext());
                                } catch (Throwable t) {
                                    android.widget.Toast.makeText(v.getContext(),
                                            "复读失败：" + t.getClass().getSimpleName(),
                                            android.widget.Toast.LENGTH_SHORT).show();
                                    dbg("复读执行失败: " + t);
                                } finally {
                                    try { de.robv.android.xposed.XposedHelpers
                                            .callMethod(p.thisObject, "dismiss"); }
                                    catch (Throwable ignored) { }
                                }
                            }
                        });
                    } catch (Throwable t) {
                        logOnce("repeat_menu_render_error", "复读菜单渲染失败: " + t);
                    }
                }
            });
            dbg("复读 Hook 已安装: QQCustomMenuExpandableLayout");
        } catch (Throwable t) {
            dbg("复读 Hook 安装失败: " + t);
        }
    }

    private static boolean setFirstText(View view, String text) {
        if (view instanceof TextView) {
            ((TextView) view).setText(text);
            return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (setFirstText(group.getChildAt(i), text)) return true;
            }
        }
        return false;
    }

    /** 模块新增的长按菜单项统一使用 Zero Logo。 */
    private static boolean setModuleMenuIcon(View view) {
        if (view instanceof android.widget.ImageView) {
            try {
                android.graphics.drawable.Drawable logo = view.getContext().getPackageManager()
                        .getApplicationIcon("com.zero.qqmod");
                ((android.widget.ImageView) view).setImageDrawable(logo);
                ((android.widget.ImageView) view).setScaleType(
                        android.widget.ImageView.ScaleType.CENTER_INSIDE);
                return true;
            } catch (Throwable ignored) { return false; }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                if (setModuleMenuIcon(group.getChildAt(i))) return true;
        }
        return false;
    }

    private static void repeatMessage(ClassLoader cl, Object record, android.content.Context context)
            throws Throwable {
        if (record == null) throw new IllegalArgumentException("消息记录为空");
        int msgType = record.getClass().getField("msgType").getInt(record);
        Object elementsObj = record.getClass().getField("elements").get(record);
        if (!(elementsObj instanceof java.util.ArrayList)
                || ((java.util.ArrayList) elementsObj).isEmpty()) {
            android.widget.Toast.makeText(context, "该消息不支持复读",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                .getMethod("getMobileQQ").invoke(null);
        Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
        Class<?> kernelApi = cl.loadClass("com.tencent.qqnt.kernel.api.IKernelService");
        Object kernel = runtime.getClass().getMethod("getRuntimeService",
                Class.class, String.class).invoke(runtime, kernelApi, "");
        Object msgService = kernel.getClass().getMethod("getMsgService").invoke(kernel);
        Object service = msgService.getClass().getMethod("getService").invoke(msgService);

        int sourceChatType = record.getClass().getField("chatType").getInt(record);
        String sourcePeerUid = (String) record.getClass().getField("peerUid").get(record);
        String sourceGuildId = (String) record.getClass().getField("guildId").get(record);
        int targetChatType = currentChatType();
        String targetPeerUid = currentPeerUid();
        String targetGuildId = currentGuildId();
        if (targetChatType <= 0 || targetPeerUid == null || targetPeerUid.length() == 0)
            throw new IllegalStateException("当前聊天目标无效，请返回聊天页重试");
        Class<?> contactClass = cl.loadClass(
                "com.tencent.qqnt.kernelpublic.nativeinterface.Contact");
        Object sourceContact = contactClass.getConstructor(int.class, String.class, String.class)
                .newInstance(sourceChatType, sourcePeerUid, sourceGuildId);
        Object targetContact = contactClass.getConstructor(int.class, String.class, String.class)
                .newInstance(targetChatType, targetPeerUid, targetGuildId);
        Object attrs = record.getClass().getField("msgAttrs").get(record);

        if (needsForward(record, msgType)) {
            java.util.ArrayList<Long> ids = new java.util.ArrayList<Long>();
            ids.add(record.getClass().getField("msgId").getLong(record));
            java.util.ArrayList<Object> contacts = new java.util.ArrayList<Object>();
            contacts.add(targetContact);
            invokeNamed(service, "forwardMsg", ids, sourceContact, contacts, attrs, null);
        } else {
            Object unique = invokeNamed(service, "generateMsgUniqueId",
                    targetChatType, System.currentTimeMillis());
            // CommunityFeature 的“关闭保留效果”使用空 HashMap 调 sendMsg，而不是 null。
            // 引用消息的 QQ 9.3.15 sendMsg 路径会解引用 attrs，传 null 会直接崩溃。
            invokeNamed(service, "sendMsg", unique, targetContact, elementsObj, attrs, null);
        }
        logOnce("repeat_sent", "复读消息已提交，msgType=" + msgType);
    }

    private static boolean needsForward(Object record, int msgType) throws Throwable {
        // 保持 1.14.2 已验收的发送分流：图片/视频使用 QQ 原消息转发，
        // 语音、卡片、聊天记录、群接龙等保留原始 elements 重新发送。
        // 把所有非文本都改成 forwardMsg 会使同会话复读静默失败。
        // msgType 11 是 Ark 类消息，其中包括合并聊天记录。复制 Ark elements
        // 只会复制展示壳，缺少服务端合并记录索引，打开后会提示“消息加载失败”。
        // 使用原消息 ID 模拟 QQ 原生转发，聊天记录和小程序卡片都能保留资源。
        if (msgType == 3 || msgType == 7 || msgType == 11) return true;
        if (msgType != 2) return false;
        Object elements = record.getClass().getField("elements").get(record);
        if (!(elements instanceof java.lang.Iterable)) return true;
        for (Object element : (java.lang.Iterable) elements) {
            if (element == null) continue;
            try {
                Object text = element.getClass().getField("textElement").get(element);
                if (text != null && text.getClass().getField("atType").getInt(text) == 2)
                    return false;
            } catch (NoSuchFieldException ignored) { }
        }
        return true;
    }

    private static Object invokeNamed(Object target, String name, Object... args) throws Throwable {
        for (java.lang.reflect.Method method : target.getClass().getMethods()) {
            if (!name.equals(method.getName()) || method.getParameterTypes().length != args.length)
                continue;
            try {
                method.setAccessible(true);
                return method.invoke(target, args);
            } catch (IllegalArgumentException ignored) { }
        }
        throw new NoSuchMethodException(target.getClass().getName() + "#" + name
                + "/" + args.length);
    }

    private static final String BATCH_RECALL_TAG = "zero_batch_recall_button";
    private static volatile Object multiSelectBarVm;

    /**
     * 启用 QQ 9.3.15 自带的多选撤回项。QQ 原生 NtAIOShareActionSheet 已经会遍历
     * 全部选中消息，并逐条调用 IMsgService.recallMsg(Contact, long, callback)。这里仅
     * 放开 102635 灰度开关和该面板自身的角色显示条件，不再创建 Zero 底栏按钮，
     * 也不截断选中列表。确认框、回调、成功/失败提示和退出多选均继续由 QQ 处理。
     */
    private static void hookNativeBatchRecall(final ClassLoader cl) {
        try {
            final Class<?> configInterface = cl.loadClass(
                    "com.tencent.mobileqq.unitedconfig_android.api.IUnitedConfigManager");
            final Class<?> qRoute = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
            XposedBridge.hookAllMethods(qRoute, "api", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("batch_revoke") || p.args == null || p.args.length == 0
                            || p.args[0] != configInterface || p.getResult() == null) return;
                    final Object delegate = p.getResult();
                    if (java.lang.reflect.Proxy.isProxyClass(delegate.getClass())) return;
                    Object proxy = java.lang.reflect.Proxy.newProxyInstance(cl,
                            new Class<?>[]{configInterface},
                            new java.lang.reflect.InvocationHandler() {
                                @Override public Object invoke(Object proxy,
                                                               java.lang.reflect.Method method,
                                                               Object[] args) throws Throwable {
                                    if ("isSwitchOn".equals(method.getName())
                                            && args != null && args.length >= 1
                                            && "102635".equals(args[0])
                                            && Cfg.on("batch_revoke")) {
                                        logOnce("native_batch_recall_switch",
                                                "已放开 QQ 原生批量撤回灰度开关 102635");
                                        return Boolean.TRUE;
                                    }
                                    try {
                                        method.setAccessible(true);
                                        return method.invoke(delegate, args);
                                    } catch (java.lang.reflect.InvocationTargetException e) {
                                        throw e.getCause();
                                    }
                                }
                            });
                    p.setResult(proxy);
                }
            });

            final Class<?> sheet = cl.loadClass(
                    "com.tencent.qqnt.aio.helper.multiselect.NtAIOShareActionSheet");
            XC_MethodHook exposeNativeRecall = new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (Cfg.on("batch_revoke")) p.setResult(Boolean.TRUE);
                }
            };
            XposedBridge.hookAllMethods(sheet, "u", exposeNativeRecall);
            XposedBridge.hookAllMethods(sheet, "v", exposeNativeRecall);
            XposedBridge.hookAllMethods(sheet, "onItemClick", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(final MethodHookParam p) {
                    if (!Cfg.on("batch_revoke") || p.args == null || p.args.length < 2
                            || p.args[0] == null) return;
                    try {
                        java.lang.reflect.Field actionField = p.args[0].getClass().getField("action");
                        if (actionField.getInt(p.args[0]) != 228) return;
                        java.lang.reflect.Field listField = sheet.getDeclaredField("p");
                        listField.setAccessible(true);
                        Object value = listField.get(p.thisObject);
                        if (!(value instanceof java.util.List)
                                || ((java.util.List) value).size() <= 10) return;

                        // 必须先复制。QQ 退出多选模式时会清空它自己持有的列表。
                        final java.util.ArrayList selected =
                                new java.util.ArrayList((java.util.List) value);
                        final Object actionSheet = p.args[1];
                        final android.content.Context context = lastActivity() != null
                                ? lastActivity() : (android.content.Context) getFieldValue(p.thisObject, "f");
                        p.setResult(null);

                        try { invokeNamed(actionSheet, "dismiss"); }
                        catch (Throwable ignored) { }
                        submitRecallGroups(cl, selected, context);
                    } catch (Throwable t) {
                        dbg("原生撤回分组接管失败，回退 QQ 原流程: " + t);
                    }
                }
            });
            dbg("QQ 原生批量撤回 Hook 已安装: 102635 + NtAIOShareActionSheet");
        } catch (Throwable t) {
            dbg("QQ 原生批量撤回 Hook 安装失败: " + t);
        }
    }

    private static Object getFieldValue(Object target, String name) throws Throwable {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                java.lang.reflect.Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    /** 按聊天联系人归并，再以十条为一组调用 QQ 内核原生 recallMsg。 */
    private static void submitRecallGroups(final ClassLoader cl, final java.util.List selected,
                                           final android.content.Context context) {
        new Thread(new Runnable() {
            @Override public void run() {
                int submitted = 0;
                int groups = 0;
                try {
                    Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                            .getMethod("getMobileQQ").invoke(null);
                    Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
                    Class<?> kernelApi = cl.loadClass("com.tencent.qqnt.kernel.api.IKernelService");
                    Object kernel = runtime.getClass().getMethod("getRuntimeService",
                            Class.class, String.class).invoke(runtime, kernelApi, "");
                    Object wrapper = kernel.getClass().getMethod("getMsgService").invoke(kernel);
                    final Object service = wrapper.getClass().getMethod("getService").invoke(wrapper);
                    final Class<?> contactClass = cl.loadClass(
                            "com.tencent.qqnt.kernelpublic.nativeinterface.Contact");

                    // 同一次多选通常只有一个会话；仍按联系人分桶，避免混合 contact。
                    java.util.LinkedHashMap<String, java.util.ArrayList<Object>> buckets =
                            new java.util.LinkedHashMap<String, java.util.ArrayList<Object>>();
                    for (Object item : selected) {
                        Object record = item.getClass().getMethod("getMsgRecord").invoke(item);
                        int chatType = record.getClass().getField("chatType").getInt(record);
                        String peerUid = (String) record.getClass().getField("peerUid").get(record);
                        String guildId = (String) record.getClass().getField("guildId").get(record);
                        String key = chatType + "\u0000" + peerUid + "\u0000" + guildId;
                        java.util.ArrayList<Object> bucket = buckets.get(key);
                        if (bucket == null) {
                            bucket = new java.util.ArrayList<Object>();
                            buckets.put(key, bucket);
                        }
                        bucket.add(record);
                    }
                    for (java.util.ArrayList<Object> records : buckets.values()) {
                        Object first = records.get(0);
                        int chatType = first.getClass().getField("chatType").getInt(first);
                        String peerUid = (String) first.getClass().getField("peerUid").get(first);
                        String guildId = (String) first.getClass().getField("guildId").get(first);
                        Object contact = contactClass.getConstructor(int.class, String.class, String.class)
                                .newInstance(chatType, peerUid, guildId);
                        for (int start = 0; start < records.size(); start += 10) {
                            java.util.ArrayList<Long> ids = new java.util.ArrayList<Long>();
                            int end = Math.min(start + 10, records.size());
                            for (int i = start; i < end; i++) {
                                Object record = records.get(i);
                                ids.add(Long.valueOf(record.getClass().getField("msgId").getLong(record)));
                            }
                            invokeNamed(service, "recallMsg", contact, ids, null);
                            submitted += ids.size();
                            groups++;
                            // 每组仍遵循 QQ 单次最多十条的原生结构；组间留出
                            // 明确间隔，避免连续 recallMsg 请求挤在同一时间片。
                            if (end < records.size()) Thread.sleep(1500L);
                        }
                    }
                    dbg("分组撤回提交完成: " + submitted + " 条 / " + groups + " 组");
                    final int finalSubmitted = submitted;
                    final int finalGroups = groups;
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            android.widget.Toast.makeText(context, "已撤回 " + finalSubmitted + " 条消息",
                                    android.widget.Toast.LENGTH_SHORT).show();
                            Activity activity = lastActivity();
                            if (activity != null) activity.onBackPressed();
                        }
                    });
                } catch (final Throwable t) {
                    dbg("分组撤回失败: " + t);
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            android.widget.Toast.makeText(context, "撤回提交失败："
                                    + t.getClass().getSimpleName(),
                                    android.widget.Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }, "Zero-RecallGroups").start();
    }

    private static final String EDIT_TEXT_MENU_KEY = "[Zero],ModifyMsgContent,文本修改,,2,9";
    private static final String TRANSLATE_ENHANCE_MENU_KEY = "[Zero],TranslateEnhance,翻译,,2,9";
    private static final String QUOTE_RECORD_MENU_KEY = "[Zero],QuoteRecord,记录,,2,9";
    private static final String CARD_PARSER_MENU_KEY = "[Zero],CardParser,解析卡片,,2,9";
    private static final String IMAGE_DEOBFUSCATE_MENU_KEY = "[Zero],ImageDeobfuscate,解混淆,,2,9";
    private static final java.util.Map<Long, java.util.Map<Integer, String>> localTextChanges =
            java.util.Collections.synchronizedMap(
                    new java.util.LinkedHashMap<Long, java.util.Map<Integer, String>>());

    /**
     * 扩展 QQ 原生翻译入口：图片混排时补菜单；已有原生翻译菜单时也改用剥离
     * 前置艾特后的正文，从而让“@中文昵称 + English”按英文正文识别方向。
     */
    private static void hookTranslateEnhance(final ClassLoader cl) {
        try {
            final Class<?> msgItemClass=cl.loadClass("com.tencent.mobileqq.aio.msg.AIOMsgItem");
            final Class<?> menuLayout=cl.loadClass("com.tencent.qqnt.aio.menu.ui.QQCustomMenuExpandableLayout");
            final Class<?> menuModel=cl.loadClass("com.tencent.qqnt.aio.menu.ui.c");
            final Class<?> menuItemBase=cl.loadClass("com.tencent.qqnt.aio.menu.ui.f");
            final Class<?> copyItem=cl.loadClass("com.tencent.qqnt.aio.menu.c");
            final java.lang.reflect.Constructor<?> copyCtor=copyItem.getConstructor(android.content.Context.class,msgItemClass);
            final java.lang.reflect.Field keyField=copyItem.getDeclaredField("d");keyField.setAccessible(true);
            final java.lang.reflect.Method itemGetter=menuItemBase.getMethod("d");
            final java.lang.reflect.Method itemName=menuItemBase.getMethod("e");
            java.lang.reflect.Method setMenu=menuLayout.getMethod("setMenu",menuModel,View.class);
            XposedBridge.hookMethod(setMenu,new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){
                if(!Cfg.on("translate_enhance")||p.args==null||p.args.length==0)return;
                try{java.lang.reflect.Field lf=menuModel.getDeclaredField("a");lf.setAccessible(true);Object raw=lf.get(p.args[0]);if(!(raw instanceof java.util.List))return;java.util.List list=(java.util.List)raw;if(list.isEmpty())return;Object msgItem=itemGetter.invoke(list.get(0));if(msgItem==null)return;Object record=msgItem.getClass().getMethod("getMsgRecord").invoke(msgItem);if(enhancedTranslateText(record).length()==0)return;
                    // 开启增强翻译后移除 QQ 原生入口，所有消息统一使用 Zero 的位置、
                    // 正文提取与图标，避免不同消息格式出现两套翻译按钮。
                    for(int i=list.size()-1;i>=0;i--){Object old=list.get(i);if(old==null)continue;String n=String.valueOf(itemName.invoke(old));if("TranslateMenuItem".equals(n)){list.remove(i);continue;}if(copyItem.isInstance(old)&&TRANSLATE_ENHANCE_MENU_KEY.equals(keyField.get(old)))return;}
                    android.content.Context context=p.thisObject instanceof View?((View)p.thisObject).getContext():Cfg.ctx();Object added=copyCtor.newInstance(context,msgItem);keyField.set(added,TRANSLATE_ENHANCE_MENU_KEY);int insert=Math.min(2,list.size());for(int i=0;i<list.size();i++){Object old=list.get(i);if(old!=null&&copyItem.isInstance(old)){insert=i+1;break;}}list.add(insert,added);logOnce("translate_enhance_added","已补充翻译增强菜单");
                }catch(Throwable t){logOnce("translate_enhance_add_error","翻译增强菜单插入失败: "+t);}
            }});
            java.lang.reflect.Method render=menuLayout.getDeclaredMethod("l",int.class,menuItemBase,boolean.class,float[].class);render.setAccessible(true);
            XposedBridge.hookMethod(render,new XC_MethodHook(){@Override protected void afterHookedMethod(final MethodHookParam p){
                if(!Cfg.on("translate_enhance")||p.args==null||p.args.length<2)return;try{final Object item=p.args[1];boolean ours=copyItem.isInstance(item)&&TRANSLATE_ENHANCE_MENU_KEY.equals(keyField.get(item));if(!ours)return;final Object msgItem=itemGetter.invoke(item);final View view=(View)p.getResult();if(view==null||msgItem==null)return;setFirstText(view,"翻译");setModuleMenuIcon(view);view.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){try{Object record=msgItem.getClass().getMethod("getMsgRecord").invoke(msgItem);String text=enhancedTranslateText(record);Activity activity=lastActivity();if(activity!=null&&text.length()>0)openNativeTranslate(cl,activity,text);}catch(Throwable t){dbg("翻译增强执行失败: "+t);showHostToast("该消息暂不支持翻译");}finally{try{de.robv.android.xposed.XposedHelpers.callMethod(p.thisObject,"dismiss");}catch(Throwable ignored){}}}});
                }catch(Throwable t){logOnce("translate_enhance_render_error","翻译增强菜单渲染失败: "+t);}
            }});dbg("翻译增强 Hook 已安装");
        }catch(Throwable t){dbg("翻译增强 Hook 安装失败: "+t);}
    }

    private static String enhancedTranslateText(Object record){
        StringBuilder out=new StringBuilder();if(record==null)return "";try{Object raw=record.getClass().getField("elements").get(record);if(!(raw instanceof java.util.List))return "";for(Object element:(java.util.List)raw){if(element==null)continue;Object text=element.getClass().getField("textElement").get(element);if(text==null)continue;int atType=text.getClass().getField("atType").getInt(text);if(atType!=0)continue;String content=String.valueOf(text.getClass().getField("content").get(text));if(content==null||"null".equals(content)||content.trim().length()==0)continue;if(out.length()>0&&!Character.isWhitespace(out.charAt(out.length()-1))&&!Character.isWhitespace(content.charAt(0)))out.append(' ');out.append(content);}}catch(Throwable t){dbg("读取翻译增强正文失败: "+t);}return out.toString().trim();
    }

    private static void openNativeTranslate(ClassLoader cl,Activity activity,String text)throws Throwable{Class<?> qroute=cl.loadClass("com.tencent.mobileqq.qroute.QRoute");Class<?> apiClass=cl.loadClass("com.tencent.qqnt.aio.translate.api.IAIOTranslateApi");Object api=qroute.getMethod("api",Class.class).invoke(null,apiClass);for(java.lang.reflect.Method m:api.getClass().getMethods())if("openTranslatePage".equals(m.getName())&&m.getParameterTypes().length==2){m.invoke(api,activity,text);return;}throw new NoSuchMethodException("IAIOTranslateApi.openTranslatePage");}

    /** 社区实现 同路径：长按消息加入文本修改，并在 AIOMsgItem 取记录时覆盖本机文本。 */
    private static void hookLocalTextEdit(final ClassLoader cl) {
        try {
            final Class<?> msgItemClass = cl.loadClass(
                    "com.tencent.mobileqq.aio.msg.AIOMsgItem");
            java.lang.reflect.Method getRecord = msgItemClass.getDeclaredMethod("getMsgRecord");
            XposedBridge.hookMethod(getRecord, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("edit_local_text") || p.getResult() == null) return;
                    applyLocalTextChanges(p.getResult());
                }
            });

            final Class<?> menuLayout = cl.loadClass(
                    "com.tencent.qqnt.aio.menu.ui.QQCustomMenuExpandableLayout");
            final Class<?> menuModel = cl.loadClass("com.tencent.qqnt.aio.menu.ui.c");
            final Class<?> menuItemBase = cl.loadClass("com.tencent.qqnt.aio.menu.ui.f");
            final Class<?> copyItem = cl.loadClass("com.tencent.qqnt.aio.menu.c");
            final java.lang.reflect.Constructor<?> copyCtor = copyItem.getConstructor(
                    android.content.Context.class, msgItemClass);
            final java.lang.reflect.Field keyField = copyItem.getDeclaredField("d");
            keyField.setAccessible(true);
            final java.lang.reflect.Method itemGetter = menuItemBase.getMethod("d");

            java.lang.reflect.Method setMenu = menuLayout.getMethod(
                    "setMenu", menuModel, View.class);
            XposedBridge.hookMethod(setMenu, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("edit_local_text") || p.args == null || p.args.length == 0) return;
                    try {
                        Object model = p.args[0];
                        java.lang.reflect.Field listField = menuModel.getDeclaredField("a");
                        listField.setAccessible(true);
                        Object value = listField.get(model);
                        if (!(value instanceof java.util.List)) return;
                        java.util.List list = (java.util.List) value;
                        if (list.isEmpty()) return;
                        for (Object old : list) {
                            if (old != null && copyItem.isInstance(old)
                                    && EDIT_TEXT_MENU_KEY.equals(keyField.get(old))) return;
                        }
                        Object msgItem = itemGetter.invoke(list.get(0));
                        if (msgItem == null) return;
                        Object record = msgItem.getClass().getMethod("getMsgRecord").invoke(msgItem);
                        if (collectEditableTexts(record).isEmpty()) return;
                        android.content.Context context = p.thisObject instanceof View
                                ? ((View) p.thisObject).getContext() : Cfg.ctx();
                        Object editItem = copyCtor.newInstance(context, msgItem);
                        keyField.set(editItem, EDIT_TEXT_MENU_KEY);
                        int copyIndex = -1;
                        for (int i = 0; i < list.size(); i++) {
                            Object old = list.get(i);
                            if (old != null && copyItem.isInstance(old)) {
                                Object key = keyField.get(old);
                                if (key == null || !String.valueOf(key).startsWith("[Zero]")) {
                                    copyIndex = i;
                                    break;
                                }
                            }
                        }
                        list.add(copyIndex >= 0 ? copyIndex + 1 : 0, editItem);
                        logOnce("edit_text_menu_added", "已向长按菜单加入文本修改");
                    } catch (Throwable t) {
                        logOnce("edit_text_menu_add_error", "文本修改菜单插入失败: " + t);
                    }
                }
            });

            java.lang.reflect.Method render = menuLayout.getDeclaredMethod("l",
                    int.class, menuItemBase, boolean.class, float[].class);
            render.setAccessible(true);
            XposedBridge.hookMethod(render, new XC_MethodHook() {
                @Override protected void afterHookedMethod(final MethodHookParam p) {
                    if (!Cfg.on("edit_local_text") || p.args == null || p.args.length < 2) return;
                    try {
                        Object item = p.args[1];
                        if (!copyItem.isInstance(item)
                                || !EDIT_TEXT_MENU_KEY.equals(keyField.get(item))) return;
                        final Object msgItem = itemGetter.invoke(item);
                        final View menuView = (View) p.getResult();
                        if (menuView == null || msgItem == null) return;
                        setFirstText(menuView, "文本修改");
                        setModuleMenuIcon(menuView);
                        menuView.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                try {
                                    Object record = msgItem.getClass()
                                            .getMethod("getMsgRecord").invoke(msgItem);
                                    Activity activity = lastActivity();
                                    if (activity != null) Panel.showLocalTextEditor(activity, record);
                                } catch (Throwable t) {
                                    dbg("打开文本修改界面失败: " + t);
                                } finally {
                                    try { de.robv.android.xposed.XposedHelpers
                                            .callMethod(p.thisObject, "dismiss"); }
                                    catch (Throwable ignored) { }
                                }
                            }
                        });
                    } catch (Throwable t) {
                        logOnce("edit_text_menu_render_error", "文本修改菜单渲染失败: " + t);
                    }
                }
            });
            dbg("改本地文本 Hook 已安装");
        } catch (Throwable t) {
            dbg("改本地文本 Hook 安装失败: " + t);
        }
    }

    /** 图片消息长按菜单：使用小番茄 Gilbert Curve 逆置换并本地预览。 */
    private static void hookImageDeobfuscate(final ClassLoader cl) {
        try {
            final Class<?> msgItemClass=cl.loadClass("com.tencent.mobileqq.aio.msg.AIOMsgItem");
            final Class<?> menuLayout=cl.loadClass("com.tencent.qqnt.aio.menu.ui.QQCustomMenuExpandableLayout");
            final Class<?> menuModel=cl.loadClass("com.tencent.qqnt.aio.menu.ui.c");
            final Class<?> menuItemBase=cl.loadClass("com.tencent.qqnt.aio.menu.ui.f");
            final Class<?> copyItem=cl.loadClass("com.tencent.qqnt.aio.menu.c");
            final java.lang.reflect.Constructor<?> copyCtor=copyItem.getConstructor(android.content.Context.class,msgItemClass);
            final java.lang.reflect.Field keyField=copyItem.getDeclaredField("d");keyField.setAccessible(true);
            final java.lang.reflect.Method itemGetter=menuItemBase.getMethod("d");
            java.lang.reflect.Method setMenu=menuLayout.getMethod("setMenu",menuModel,View.class);
            XposedBridge.hookMethod(setMenu,new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){
                if(!Cfg.on("image_deobfuscate")||p.args==null||p.args.length==0)return;try{
                    java.lang.reflect.Field listField=menuModel.getDeclaredField("a");listField.setAccessible(true);Object raw=listField.get(p.args[0]);
                    if(!(raw instanceof java.util.List))return;java.util.List list=(java.util.List)raw;if(list.isEmpty())return;
                    for(Object old:list)if(old!=null&&copyItem.isInstance(old)&&IMAGE_DEOBFUSCATE_MENU_KEY.equals(keyField.get(old)))return;
                    Object msgItem=itemGetter.invoke(list.get(0));if(msgItem==null)return;Object record=msgItem.getClass().getMethod("getMsgRecord").invoke(msgItem);
                    if(!ImageDeobfuscator.isPicture(record))return;android.content.Context context=p.thisObject instanceof View?((View)p.thisObject).getContext():Cfg.ctx();
                    Object added=copyCtor.newInstance(context,msgItem);keyField.set(added,IMAGE_DEOBFUSCATE_MENU_KEY);list.add(Math.min(2,list.size()),added);
                }catch(Throwable t){logOnce("image_decode_menu_add_error","解混淆菜单插入失败: "+t);}
            }});
            java.lang.reflect.Method render=menuLayout.getDeclaredMethod("l",int.class,menuItemBase,boolean.class,float[].class);render.setAccessible(true);
            XposedBridge.hookMethod(render,new XC_MethodHook(){@Override protected void afterHookedMethod(final MethodHookParam p){
                if(!Cfg.on("image_deobfuscate")||p.args==null||p.args.length<2)return;try{Object item=p.args[1];
                    if(!copyItem.isInstance(item)||!IMAGE_DEOBFUSCATE_MENU_KEY.equals(keyField.get(item)))return;final Object msgItem=itemGetter.invoke(item);View menu=(View)p.getResult();if(menu==null||msgItem==null)return;
                    setFirstText(menu,"解混淆");setModuleMenuIcon(menu);menu.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){
                        try{Object record=msgItem.getClass().getMethod("getMsgRecord").invoke(msgItem);Activity a=lastActivity();if(a!=null)ImageDeobfuscator.open(a,record,cl);}
                        catch(Throwable t){dbg("解混淆执行失败: "+t);}finally{try{de.robv.android.xposed.XposedHelpers.callMethod(p.thisObject,"dismiss");}catch(Throwable ignored){}}
                    }});
                }catch(Throwable t){logOnce("image_decode_menu_render_error","解混淆菜单渲染失败: "+t);}
            }});dbg("图片解混淆 Hook 已安装");
        }catch(Throwable t){dbg("图片解混淆 Hook 安装失败: "+t);}
    }

    /** 群文本消息长按菜单加入“记录”，点击后异步生成发言卡片。 */
    private static void hookQuoteRecord(final ClassLoader cl) {
        try {
            final Class<?> msgItemClass = cl.loadClass(
                    "com.tencent.mobileqq.aio.msg.AIOMsgItem");
            final Class<?> menuLayout = cl.loadClass(
                    "com.tencent.qqnt.aio.menu.ui.QQCustomMenuExpandableLayout");
            final Class<?> menuModel = cl.loadClass("com.tencent.qqnt.aio.menu.ui.c");
            final Class<?> menuItemBase = cl.loadClass("com.tencent.qqnt.aio.menu.ui.f");
            final Class<?> copyItem = cl.loadClass("com.tencent.qqnt.aio.menu.c");
            final java.lang.reflect.Constructor<?> copyCtor = copyItem.getConstructor(
                    android.content.Context.class, msgItemClass);
            final java.lang.reflect.Field keyField = copyItem.getDeclaredField("d");
            keyField.setAccessible(true);
            final java.lang.reflect.Method itemGetter = menuItemBase.getMethod("d");
            java.lang.reflect.Method setMenu = menuLayout.getMethod(
                    "setMenu", menuModel, View.class);
            XposedBridge.hookMethod(setMenu, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("quote_record")
                            || p.args == null || p.args.length == 0) return;
                    try {
                        Object model = p.args[0];
                        java.lang.reflect.Field listField = menuModel.getDeclaredField("a");
                        listField.setAccessible(true);
                        Object value = listField.get(model);
                        if (!(value instanceof java.util.List)) return;
                        java.util.List list = (java.util.List) value;
                        if (list.isEmpty()) return;
                        for (Object old : list)
                            if (old != null && copyItem.isInstance(old)
                                    && QUOTE_RECORD_MENU_KEY.equals(keyField.get(old))) return;
                        Object msgItem = itemGetter.invoke(list.get(0));
                        if (msgItem == null) return;
                        Object record = msgItem.getClass().getMethod("getMsgRecord").invoke(msgItem);
                        java.util.LinkedHashMap<Integer, String> texts = collectEditableTexts(record);
                        boolean group = isGroupMessageRecord(record);
                        logOnce("quote_record_menu_check", "发言记录菜单检查: group=" + group
                                + ", texts=" + texts.size() + ", record="
                                + (record == null ? "null" : record.getClass().getName()));
                        if (!group || texts.isEmpty()) return;
                        android.content.Context context = p.thisObject instanceof View
                                ? ((View) p.thisObject).getContext() : Cfg.ctx();
                        Object item = copyCtor.newInstance(context, msgItem);
                        keyField.set(item, QUOTE_RECORD_MENU_KEY);
                        // QQ 9.3.15 只渲染长按菜单前面的固定数量。追加到末尾虽然已进入
                        // 数据列表，却会被菜单裁掉。与“文本修改”走同一插入策略，并优先
                        // 紧跟在文本修改后面。
                        int insertIndex = -1;
                        for (int i = 0; i < list.size(); i++) {
                            Object old = list.get(i);
                            if (old != null && copyItem.isInstance(old)
                                    && EDIT_TEXT_MENU_KEY.equals(keyField.get(old))) {
                                insertIndex = i + 1;
                                break;
                            }
                        }
                        if (insertIndex < 0) {
                            for (int i = 0; i < list.size(); i++) {
                                Object old = list.get(i);
                                if (old != null && copyItem.isInstance(old)) {
                                    Object key = keyField.get(old);
                                    if (key == null || !String.valueOf(key).startsWith("[Zero]")) {
                                        insertIndex = i + 1;
                                        break;
                                    }
                                }
                            }
                        }
                        list.add(insertIndex >= 0 ? insertIndex : 0, item);
                        logOnce("quote_record_menu_added", "已向群文本长按菜单加入记录");
                    } catch (Throwable t) {
                        logOnce("quote_record_menu_add_error", "记录菜单插入失败: " + t);
                    }
                }
            });
            java.lang.reflect.Method render = menuLayout.getDeclaredMethod("l",
                    int.class, menuItemBase, boolean.class, float[].class);
            render.setAccessible(true);
            XposedBridge.hookMethod(render, new XC_MethodHook() {
                @Override protected void afterHookedMethod(final MethodHookParam p) {
                    if (!Cfg.on("quote_record") || p.args == null || p.args.length < 2) return;
                    try {
                        Object item = p.args[1];
                        if (!copyItem.isInstance(item)
                                || !QUOTE_RECORD_MENU_KEY.equals(keyField.get(item))) return;
                        final Object msgItem = itemGetter.invoke(item);
                        final View menuView = (View) p.getResult();
                        if (menuView == null || msgItem == null) return;
                        setFirstText(menuView, "记录");
                        setModuleMenuIcon(menuView);
                        menuView.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                try {
                                    Object record = msgItem.getClass()
                                            .getMethod("getMsgRecord").invoke(msgItem);
                                    Activity activity = lastActivity();
                                    if (activity != null) QuoteCard.create(activity, record);
                                } catch (Throwable t) { dbg("发言记录执行失败: " + t); }
                                finally {
                                    try { de.robv.android.xposed.XposedHelpers
                                            .callMethod(p.thisObject, "dismiss"); }
                                    catch (Throwable ignored) { }
                                }
                            }
                        });
                    } catch (Throwable t) {
                        logOnce("quote_record_menu_render_error", "记录菜单渲染失败: " + t);
                    }
                }
            });
            dbg("发言记录 Hook 已安装");
        } catch (Throwable t) { dbg("发言记录 Hook 安装失败: " + t); }
    }

    /** 社区实现 卡片解析同路径：只给含 arkElement.bytesData 的消息增加菜单。 */
    private static void hookCardParser(final ClassLoader cl) {
        try {
            final Class<?> msgItemClass = cl.loadClass(
                    "com.tencent.mobileqq.aio.msg.AIOMsgItem");
            final Class<?> menuLayout = cl.loadClass(
                    "com.tencent.qqnt.aio.menu.ui.QQCustomMenuExpandableLayout");
            final Class<?> menuModel = cl.loadClass("com.tencent.qqnt.aio.menu.ui.c");
            final Class<?> menuItemBase = cl.loadClass("com.tencent.qqnt.aio.menu.ui.f");
            final Class<?> copyItem = cl.loadClass("com.tencent.qqnt.aio.menu.c");
            final java.lang.reflect.Constructor<?> copyCtor = copyItem.getConstructor(
                    android.content.Context.class, msgItemClass);
            final java.lang.reflect.Field keyField = copyItem.getDeclaredField("d");
            keyField.setAccessible(true);
            final java.lang.reflect.Method itemGetter = menuItemBase.getMethod("d");
            java.lang.reflect.Method setMenu = menuLayout.getMethod(
                    "setMenu", menuModel, View.class);
            XposedBridge.hookMethod(setMenu, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("card_parser") || p.args == null || p.args.length == 0) return;
                    try {
                        Object model = p.args[0];
                        java.lang.reflect.Field listField = menuModel.getDeclaredField("a");
                        listField.setAccessible(true);
                        Object value = listField.get(model);
                        if (!(value instanceof java.util.List)) return;
                        java.util.List list = (java.util.List) value;
                        if (list.isEmpty()) return;
                        for (Object old : list)
                            if (old != null && copyItem.isInstance(old)
                                    && CARD_PARSER_MENU_KEY.equals(keyField.get(old))) return;
                        Object msgItem = itemGetter.invoke(list.get(0));
                        if (msgItem == null) return;
                        Object record = msgItem.getClass().getMethod("getMsgRecord").invoke(msgItem);
                        String ark=ArkBuilder.extract(record),pb=extractPbCard(record);
                        if(ark!=null||pb!=null)Compatibility.record("卡片解析判断","Ark="+(ark!=null)+"，PB="+(pb!=null)+"，记录="+record.getClass().getSimpleName());
                        if (ark == null && pb == null) return;
                        android.content.Context context = p.thisObject instanceof View
                                ? ((View) p.thisObject).getContext() : Cfg.ctx();
                        Object parser = copyCtor.newInstance(context, msgItem);
                        keyField.set(parser, CARD_PARSER_MENU_KEY);
                        int insert = 0;
                        for (int i = 0; i < list.size(); i++) {
                            Object old = list.get(i);
                            if (old != null && copyItem.isInstance(old)) {
                                insert = i + 1;
                                break;
                            }
                        }
                        list.add(insert, parser);
                        logOnce("card_parser_menu_added", "已向 Ark/PB 长按菜单加入解析卡片");
                    } catch (Throwable t) {
                        logOnce("card_parser_menu_add_error", "卡片解析菜单插入失败: " + t);
                    }
                }
            });
            java.lang.reflect.Method render = menuLayout.getDeclaredMethod("l",
                    int.class, menuItemBase, boolean.class, float[].class);
            render.setAccessible(true);
            XposedBridge.hookMethod(render, new XC_MethodHook() {
                @Override protected void afterHookedMethod(final MethodHookParam p) {
                    if (!Cfg.on("card_parser") || p.args == null || p.args.length < 2) return;
                    try {
                        Object item = p.args[1];
                        if (!copyItem.isInstance(item)
                                || !CARD_PARSER_MENU_KEY.equals(keyField.get(item))) return;
                        final Object msgItem = itemGetter.invoke(item);
                        final View menuView = (View) p.getResult();
                        if (menuView == null || msgItem == null) return;
                        setFirstText(menuView, "解析卡片");
                        setModuleMenuIcon(menuView);
                        menuView.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                try {
                                    Object record = msgItem.getClass()
                                            .getMethod("getMsgRecord").invoke(msgItem);
                                    String json = ArkBuilder.extract(record);
                                    String type = "Ark";
                                    if(json==null){json=extractPbCard(record);type="PB";}
                                    Activity activity = lastActivity();
                                    if (activity != null && json != null)Panel.showCardParser(activity, record, json, type);
                                    else{Compatibility.record("PB 提取","已识别候选卡片，但没有找到可编辑 PB 字节；记录="+record.getClass().getName());dbg("PB_SHAPE_BEGIN "+record.getClass().getName()+"\n"+describePbShape(record,"record",0,new java.util.IdentityHashMap<Object,Boolean>(),new int[]{0})+"PB_SHAPE_END");showHostToast("暂未提取到该卡片的 PB 数据");}
                                } catch (Throwable t) { dbg("卡片解析执行失败: " + t); }
                                finally {
                                    try { de.robv.android.xposed.XposedHelpers
                                            .callMethod(p.thisObject, "dismiss"); }
                                    catch (Throwable ignored) { }
                                }
                            }
                        });
                    } catch (Throwable t) {
                        logOnce("card_parser_menu_render_error", "卡片解析菜单渲染失败: " + t);
                    }
                }
            });
            dbg("卡片解析 Hook 已安装");
        } catch (Throwable t) { dbg("卡片解析 Hook 安装失败: " + t); }
    }

    private static boolean looksLikePbCard(Object value,int depth,java.util.IdentityHashMap<Object,Boolean> seen){
        if(value==null||depth>5||seen.containsKey(value))return false;seen.put(value,Boolean.TRUE);
        String n=value.getClass().getName().toLowerCase(java.util.Locale.ROOT);
        if(n.contains("gift")||n.contains("wallet")||n.contains("lightapp")||n.contains("structmsg")||n.contains("arkelement")||n.contains("cardelement"))return true;
        if(value instanceof java.util.List){for(Object x:(java.util.List)value)if(looksLikePbCard(x,depth+1,seen))return true;return false;}
        if(value.getClass().isArray()&&!value.getClass().getComponentType().isPrimitive()){int l=java.lang.reflect.Array.getLength(value);for(int i=0;i<l;i++)if(looksLikePbCard(java.lang.reflect.Array.get(value,i),depth+1,seen))return true;return false;}
        if(n.startsWith("java.")||n.startsWith("android.")||n.startsWith("kotlin."))return false;
        for(Class<?> c=value.getClass();c!=null;c=c.getSuperclass())for(java.lang.reflect.Field f:c.getDeclaredFields()){if(java.lang.reflect.Modifier.isStatic(f.getModifiers()))continue;String fn=f.getName().toLowerCase(java.util.Locale.ROOT);if(fn.contains("gift")||fn.contains("wallet")||fn.contains("ark")||fn.contains("lightapp")||fn.contains("structmsg"))return true;try{f.setAccessible(true);if(looksLikePbCard(f.get(value),depth+1,seen))return true;}catch(Throwable ignored){}}
        return false;
    }

    private static String describePbShape(Object value,String path,int depth,java.util.IdentityHashMap<Object,Boolean> seen,int[] count){
        if(value==null||depth>7||count[0]>=220||seen.containsKey(value))return "";seen.put(value,Boolean.TRUE);count[0]++;
        StringBuilder out=new StringBuilder();Class<?> type=value.getClass();String name=type.getName();
        if(value instanceof byte[]){return path+" : byte["+((byte[])value).length+"]\n";}
        if(value instanceof java.nio.ByteBuffer){return path+" : ByteBuffer["+((java.nio.ByteBuffer)value).remaining()+"]\n";}
        byte[] converted=pbRawBytes(value);if(converted!=null)out.append(path).append(" : ").append(name).append(" -> byte[").append(converted.length).append("]\n");
        if(value instanceof java.util.List){java.util.List list=(java.util.List)value;out.append(path).append(" : ").append(name).append(" size=").append(list.size()).append('\n');for(int i=0;i<list.size()&&i<20;i++)out.append(describePbShape(list.get(i),path+"["+i+"]",depth+1,seen,count));return out.toString();}
        if(type.isArray()&&!type.getComponentType().isPrimitive()){int n=java.lang.reflect.Array.getLength(value);out.append(path).append(" : ").append(name).append(" length=").append(n).append('\n');for(int i=0;i<n&&i<20;i++)out.append(describePbShape(java.lang.reflect.Array.get(value,i),path+"["+i+"]",depth+1,seen,count));return out.toString();}
        if(name.startsWith("java.lang.")||name.startsWith("android.")||name.startsWith("kotlin."))return out.toString();
        out.append(path).append(" : ").append(name).append('\n');
        for(Class<?> c=type;c!=null;c=c.getSuperclass())for(java.lang.reflect.Field f:c.getDeclaredFields()){if(java.lang.reflect.Modifier.isStatic(f.getModifiers()))continue;try{f.setAccessible(true);Object child=f.get(value);String childPath=path+"."+f.getName();out.append("  ").append(childPath).append(" <").append(f.getType().getName()).append(">\n");out.append(describePbShape(child,childPath,depth+1,seen,count));}catch(Throwable ignored){}}
        return out.toString();
    }

    /** 菜单展开时 AIO 页面状态可能尚未同步，必须从被长按的消息本身判断会话类型。 */
    private static boolean isGroupMessageRecord(Object record) {
        if (record == null) return false;
        try {
            return record.getClass().getField("chatType").getInt(record) == 2;
        } catch (Throwable ignored) { }
        try {
            int type = record.getClass().getField("istroop").getInt(record);
            return type == 1 || type == 3000;
        } catch (Throwable ignored) { }
        return currentGroupUin().length() > 0;
    }

    static java.util.LinkedHashMap<Integer, String> collectEditableTexts(Object record) {
        java.util.LinkedHashMap<Integer, String> result =
                new java.util.LinkedHashMap<Integer, String>();
        if (record == null) return result;
        try {
            Object raw = record.getClass().getField("elements").get(record);
            if (!(raw instanceof java.util.List)) return result;
            java.util.List elements = (java.util.List) raw;
            for (int i = 0; i < elements.size(); i++) {
                Object element = elements.get(i);
                if (element == null) continue;
                Object text = element.getClass().getField("textElement").get(element);
                if (text == null) continue;
                int atType = text.getClass().getField("atType").getInt(text);
                if (atType != 0) continue;
                String content = String.valueOf(text.getClass().getField("content").get(text));
                result.put(Integer.valueOf(i), content);
            }
        } catch (Throwable t) {
            dbg("读取消息文本失败: " + t);
        }
        return result;
    }

    static long msgIdOf(Object record) throws Throwable {
        return record.getClass().getField("msgId").getLong(record);
    }

    static void saveLocalTextChanges(long msgId, java.util.Map<Integer, String> changes) {
        if (changes == null || changes.isEmpty()) localTextChanges.remove(Long.valueOf(msgId));
        else localTextChanges.put(Long.valueOf(msgId),
                new java.util.LinkedHashMap<Integer, String>(changes));
    }

    private static void applyLocalTextChanges(Object record) {
        try {
            long msgId = msgIdOf(record);
            java.util.Map<Integer, String> changes = localTextChanges.get(Long.valueOf(msgId));
            if (changes == null || changes.isEmpty()) return;
            Object raw = record.getClass().getField("elements").get(record);
            if (!(raw instanceof java.util.List)) return;
            java.util.List elements = (java.util.List) raw;
            for (java.util.Map.Entry<Integer, String> entry : changes.entrySet()) {
                int index = entry.getKey().intValue();
                if (index < 0 || index >= elements.size()) continue;
                Object element = elements.get(index);
                Object text = element.getClass().getField("textElement").get(element);
                if (text != null) text.getClass().getField("content").set(text, entry.getValue());
            }
        } catch (Throwable t) {
            logOnce("edit_text_apply_error", "应用本地文本失败: " + t);
        }
    }

    private static volatile Object voiceForwardItem;
    private static volatile int voiceForwardOriginalType = 6;
    private static volatile long voiceForwardMsgId;
    private static volatile long voiceForwardStartedAt;
    private static volatile java.util.List<java.lang.reflect.Constructor<?>> voiceForwardMenuCtors;

    /** A forward selection may report through old and new QQ callbacks. Only one may consume it. */
    private static synchronized Object consumeVoiceForwardItem(long expectedMsgId) {
        Object item = voiceForwardItem;
        if (item == null) return null;
        long age = android.os.SystemClock.elapsedRealtime() - voiceForwardStartedAt;
        if (age < 0L || age > 30000L
                || (expectedMsgId != 0L && voiceForwardMsgId != expectedMsgId)) {
            restoreVoiceForwardItemLocked();
            return null;
        }
        voiceForwardItem = null;
        voiceForwardMsgId = 0L;
        voiceForwardStartedAt = 0L;
        return item;
    }

    private static synchronized void beginVoiceForward(Object item, Object record, int type)
            throws Throwable {
        restoreVoiceForwardItemLocked();
        voiceForwardOriginalType = type;
        voiceForwardMsgId = record.getClass().getField("msgId").getLong(record);
        voiceForwardStartedAt = android.os.SystemClock.elapsedRealtime();
        voiceForwardItem = item;
    }

    private static void restoreVoiceForwardItemLocked() {
        Object previous = voiceForwardItem;
        voiceForwardItem = null;
        voiceForwardMsgId = 0L;
        voiceForwardStartedAt = 0L;
        if (previous == null) return;
        try {
            Object record = previous.getClass().getMethod("getMsgRecord").invoke(previous);
            record.getClass().getField("msgType").setInt(record, voiceForwardOriginalType);
        } catch (Throwable ignored) { }
    }

    /** 社区实现 VoiceForwardFeature 的 QQ 9.3.15 路径：原生转发选择页 + 原语音元素发送。 */
    private static void hookVoiceForward(final ClassLoader cl,
                                         android.content.pm.ApplicationInfo hostApp) {
        try {
            final Class<?> pttComponent = cl.loadClass(
                    "com.tencent.mobileqq.aio.msglist.holder.component.ptt.AIOPttContentComponent");
            final Class<?> msgItemClass = cl.loadClass(
                    "com.tencent.mobileqq.aio.msg.AIOMsgItem");
            java.lang.reflect.Method menuMethod = null;
            for (java.lang.reflect.Method method : pttComponent.getDeclaredMethods()) {
                if (method.getParameterTypes().length == 0
                        && java.util.List.class.isAssignableFrom(method.getReturnType())) {
                    if (menuMethod != null) throw new IllegalStateException(
                            "语音组件有多个零参数 List 方法");
                    menuMethod = method;
                }
            }
            if (menuMethod == null) throw new NoSuchMethodException("PTT menu List()");
            menuMethod.setAccessible(true);
            // DEX 枚举只能发生在 Hook 安装阶段。若放在长按回调里，会阻塞主线程约 2 秒。
            voiceForwardMenuCtors = findNativeForwardMenuConstructors(cl, hostApp,
                    msgItemClass, pttComponent);
            dbg("语音转发菜单候选构造已缓存: " + voiceForwardMenuCtors.size());
            XposedBridge.hookMethod(menuMethod, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("voice_forward") || !(p.getResult() instanceof java.util.List)) return;
                    try {
                        java.util.List list = (java.util.List) p.getResult();
                        Object msgItem = findObjectByType(p.thisObject, msgItemClass);
                        Activity activity = lastActivity();
                        if (msgItem == null || activity == null) return;
                        for (Object item : list) {
                            if (isForwardMenuItem(item)) return;
                        }
                        Object forward = newNativeForwardMenuItem(activity, msgItem, p.thisObject);
                        if (forward != null) {
                            list.add(0, forward);
                            logOnce("voice_forward_menu_added", "已向语音长按菜单加入原生转发");
                        }
                    } catch (Throwable t) {
                        logOnce("voice_forward_menu_error", "语音转发菜单创建失败: " + t);
                    }
                }
            });

            final Class<?> forwardUtils = cl.loadClass(
                    "com.tencent.qqnt.aio.forward.NtMsgForwardUtils");
            boolean startHooked = false;
            boolean resultHooked = false;
            for (java.lang.reflect.Method method : forwardUtils.getDeclaredMethods()) {
                Class<?>[] params = method.getParameterTypes();
                // 9.3.15 (versionCode 14880) 的实际签名为
                // boolean(Activity, AIOContact, AIOMsgItem, int)。旧版没有末尾场景参数。
                if (method.getReturnType() == boolean.class
                        && (params.length == 3 || params.length == 4)
                        && Activity.class.isAssignableFrom(params[0])
                        && msgItemClass.isAssignableFrom(params[2])) {
                    method.setAccessible(true);
                    XposedBridge.hookMethod(method, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            if (!Cfg.on("voice_forward") || p.args[2] == null) return;
                            try {
                                Object record = p.args[2].getClass()
                                        .getMethod("getMsgRecord").invoke(p.args[2]);
                                java.lang.reflect.Field type = record.getClass().getField("msgType");
                                int value = type.getInt(record);
                                if (value != 6) return;
                                beginVoiceForward(p.args[2], record, value);
                                type.setInt(record, 2);
                                dbg("语音转发已临时伪装 msgType 6 -> 2");
                            } catch (Throwable t) {
                                dbg("语音转发伪装失败: " + t);
                            }
                        }
                    });
                    startHooked = true;
                }
                if (method.getReturnType() == void.class && params.length == 5
                        && Activity.class.isAssignableFrom(params[0])
                        && params[1] == int.class && params[2] == int.class
                        && android.content.Intent.class.isAssignableFrom(params[3])) {
                    method.setAccessible(true);
                    XposedBridge.hookMethod(method, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            if (!Cfg.on("voice_forward")
                                    || !(p.args[3] instanceof android.content.Intent)) return;
                            android.content.Intent intent = (android.content.Intent) p.args[3];
                            long resultMsgId = intent.getLongExtra("forward_nt_msg_id", 0L);
                            if (resultMsgId == 0L) return;
                            final Object item = consumeVoiceForwardItem(resultMsgId);
                            if (item == null) return;
                            try {
                                Object record = item.getClass().getMethod("getMsgRecord").invoke(item);
                                record.getClass().getField("msgType")
                                        .setInt(record, voiceForwardOriginalType);
                                final java.util.LinkedHashMap<String, Integer> targets =
                                        collectForwardTargets(intent);
                                if (targets.isEmpty()) return;
                                p.setResult(null);
                            final java.util.ArrayList elements = new java.util.ArrayList(
                                    (java.util.List) record.getClass().getField("elements").get(record));
                                new Thread(new Runnable() {
                                    @Override public void run() {
                                    sendVoiceElements(cl, targets, elements);
                                    }
                                }, "Zero-VoiceForward").start();
                            } catch (Throwable t) {
                                dbg("语音转发结果处理失败: " + t);
                            }
                        }
                    });
                    resultHooked = true;
                }
            }
            // 新版 QQ 不再走 Activity Result，而是在分享面板确认后调用此 handler。
            boolean newResultHooked = hookNewVoiceForwardResult(cl);
            if (!startHooked || (!resultHooked && !newResultHooked)) throw new NoSuchMethodException(
                    "NtMsgForwardUtils start=" + startHooked + ", oldResult=" + resultHooked
                            + ", newResult=" + newResultHooked);
            dbg("语音转发 Hook 已安装: 原生菜单 + NtMsgForwardUtils, newResult="
                    + newResultHooked);
        } catch (Throwable t) {
            dbg("语音转发 Hook 安装失败: " + t);
        }
    }

    private static Object findObjectByType(Object owner, Class<?> wanted) throws Throwable {
        Class<?> type = owner.getClass();
        while (type != null) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                if (!wanted.isAssignableFrom(field.getType())) continue;
                field.setAccessible(true);
                Object value = field.get(owner);
                if (value != null) return value;
            }
            type = type.getSuperclass();
        }
        return null;
    }

    private static boolean isForwardMenuItem(Object item) {
        if (item == null) return false;
        try {
            for (java.lang.reflect.Method method : item.getClass().getMethods()) {
                if (method.getParameterTypes().length == 0
                        && method.getReturnType() == String.class
                        && "ForwardMenuItem".equals(method.invoke(item))) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    private static java.util.List<java.lang.reflect.Constructor<?>> findNativeForwardMenuConstructors(
            ClassLoader cl, android.content.pm.ApplicationInfo app, Class<?> msgItemClass,
            Class<?> componentClass) throws Throwable {
        if (app == null) throw new IllegalArgumentException("host ApplicationInfo is null");
        java.util.ArrayList<String> dexPaths = new java.util.ArrayList<String>();
        java.util.ArrayList<java.lang.reflect.Constructor<?>> result =
                new java.util.ArrayList<java.lang.reflect.Constructor<?>>();
        dexPaths.add(app.sourceDir);
        if (app.splitSourceDirs != null) java.util.Collections.addAll(dexPaths, app.splitSourceDirs);
        for (String path : dexPaths) {
            dalvik.system.DexFile dex = new dalvik.system.DexFile(path);
            try {
                java.util.Enumeration<String> entries = dex.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement();
                    if (!name.startsWith("com.tencent.qqnt.aio.menu.") || name.contains("$")) continue;
                    Class<?> candidate;
                    try { candidate = Class.forName(name, false, cl); }
                    catch (Throwable ignored) { continue; }
                    for (java.lang.reflect.Constructor<?> ctor : candidate.getDeclaredConstructors()) {
                        Class<?>[] params = ctor.getParameterTypes();
                        if (params.length != 4 || params[0].isPrimitive()
                                 || !params[1].isAssignableFrom(msgItemClass)
                                 || !params[2].isAssignableFrom(componentClass)
                                || params[3].isPrimitive()) continue;
                        try {
                            ctor.setAccessible(true);
                            result.add(ctor);
                        } catch (Throwable ignored) { }
                    }
                }
            } finally {
                try { dex.close(); } catch (Throwable ignored) { }
            }
        }
        if (result.isEmpty()) throw new ClassNotFoundException("ForwardMenuItem candidates");
        return result;
    }

    private static Object newNativeForwardMenuItem(Activity activity, Object msgItem,
                                                    Object component) throws Throwable {
        java.util.List<java.lang.reflect.Constructor<?>> ctors = voiceForwardMenuCtors;
        if (ctors == null) throw new ClassNotFoundException("ForwardMenuItem constructor cache");
        for (java.lang.reflect.Constructor<?> ctor : ctors) {
            try {
                Object value = ctor.newInstance(activity, msgItem, component, null);
                if (isForwardMenuItem(value)) {
                    voiceForwardMenuCtors = java.util.Collections.singletonList(ctor);
                    return value;
                }
            } catch (Throwable ignored) { }
        }
        throw new ClassNotFoundException("ForwardMenuItem in cached candidates");
    }

    private static boolean hookNewVoiceForwardResult(final ClassLoader cl) {
        try {
            Class<?> handler = cl.loadClass(
                    "com.tencent.mobileqq.sharepanel.forward.handler.AIOForwardHandler");
            for (java.lang.reflect.Method method : handler.getDeclaredMethods()) {
                Class<?>[] params = method.getParameterTypes();
                if (params.length != 5
                        || !java.util.Map.class.isAssignableFrom(params[0])
                        || !java.util.List.class.isAssignableFrom(params[2])
                        || params[3] != String.class) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (!Cfg.on("voice_forward")
                                || !(p.args[2] instanceof java.util.List)) return;
                        try {
                            java.util.LinkedHashMap<String, Integer> targets =
                                    new java.util.LinkedHashMap<String, Integer>();
                            for (Object target : (java.util.List) p.args[2]) {
                                if (target == null) continue;
                                try {
                                    String uin = String.valueOf(target.getClass()
                                            .getMethod("getPeerUin").invoke(target));
                                    int type = ((Number) target.getClass()
                                            .getMethod("getPeerType").invoke(target)).intValue();
                                    if (uin.length() > 0 && type != 114514)
                                        targets.put(uin, Integer.valueOf(type));
                                } catch (Throwable targetError) {
                                    dbg("语音转发目标解析失败: " + targetError);
                                }
                            }
                            if (targets.isEmpty()) return;
                            final Object item = consumeVoiceForwardItem(0L);
                            if (item == null) return;
                            Object record = item.getClass().getMethod("getMsgRecord").invoke(item);
                            record.getClass().getField("msgType")
                                    .setInt(record, voiceForwardOriginalType);
                            final java.util.ArrayList elements = new java.util.ArrayList(
                                    (java.util.List) record.getClass().getField("elements").get(record));
                            final java.util.LinkedHashMap<String, Integer> copy = targets;
                            // 让 QQ 的原转发分支跳过临时伪装的文本消息，由 Zero
                            // 使用原始语音 elements 提交。不要替换协程返回值，
                            // forward() 的真实返回类型是 ForwardErrorCode。
                            for (Object target : (java.util.List) p.args[2]) {
                                if (target == null) continue;
                                try { findField(target.getClass(), "peerType").set(target, 114514); }
                                catch (Throwable ignored) { }
                            }
                            new Thread(new Runnable() {
                                @Override public void run() {
                                    sendVoiceElements(cl, copy, elements);
                                }
                            }, "Zero-VoiceForward").start();
                            dbg("语音转发已接管新版分享面板: " + targets.size() + " 个目标");
                        } catch (Throwable t) {
                            dbg("语音转发新版结果处理失败: " + t);
                        }
                    }
                });
                dbg("语音转发新版结果方法已挂: " + method);
                return true;
            }
        } catch (Throwable t) {
            dbg("语音转发新版结果 Hook 失败: " + t);
        }
        return false;
    }

    private static java.lang.reflect.Field findField(Class<?> type, String name) throws Throwable {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    private static java.util.LinkedHashMap<String, Integer> collectForwardTargets(
            android.content.Intent intent) {
        java.util.LinkedHashMap<String, Integer> result =
                new java.util.LinkedHashMap<String, Integer>();
        addForwardTarget(result, intent.getStringExtra("uin"),
                intent.getIntExtra("uintype", 114514));
        java.util.ArrayList list = intent.getParcelableArrayListExtra("forward_multi_target");
        if (list != null) {
            for (Object target : list) {
                try {
                    String uin = String.valueOf(target.getClass().getField("uin").get(target));
                    int type = target.getClass().getField("uinType").getInt(target);
                    addForwardTarget(result, uin, type);
                } catch (Throwable ignored) { }
            }
        }
        return result;
    }

    private static void addForwardTarget(java.util.Map<String, Integer> out, String uin, int uinType) {
        if (uin == null || uin.length() == 0) return;
        int chatType = uinType == 0 ? 1 : uinType == 1 ? 2 : uinType == 1000 ? 100 : 114514;
        if (chatType != 114514) out.put(uin, Integer.valueOf(chatType));
    }

    private static void sendVoiceElements(ClassLoader cl,
                                          java.util.Map<String, Integer> targets,
                                          java.util.ArrayList elements) {
        try {
            Object service = cl.loadClass("com.tencent.mobileqq.qroute.QRoute")
                    .getMethod("api", Class.class).invoke(null,
                            cl.loadClass("com.tencent.qqnt.msg.api.IMsgService"));
            Class<?> contactClass = cl.loadClass(
                    "com.tencent.qqnt.kernelpublic.nativeinterface.Contact");
            for (java.util.Map.Entry<String, Integer> target : targets.entrySet()) {
                Object contact = contactClass.getConstructor(int.class, String.class, String.class)
                        .newInstance(target.getValue().intValue(), target.getKey(), "");
                invokeNamed(service, "sendMsg", contact,
                        new java.util.ArrayList(elements), null);
                // 多目标语音转发由 Zero 逐个提交。留出足够间隔，避免瞬间堆积
                // 多个 sendMsg 请求，也给 QQ 内核时间完成上一目标的入队。
                Thread.sleep(1200L);
            }
            dbg("语音转发提交完成: " + targets.size() + " 个目标");
        } catch (Throwable t) {
            dbg("语音转发发送失败: " + t);
        }
    }

    /** 社区实现 BatchRecallFeature 同路径：向 QQ 多选底栏加入独立的批量撤回按钮。 */
    private static void hookBatchRecall(final ClassLoader cl) {
        try {
            final Class<?> bar = cl.loadClass(
                    "com.tencent.mobileqq.aio.input.multiselect.MultiSelectBarVB");
            java.lang.reflect.Method createVm = null;
            for (java.lang.reflect.Method method : bar.getMethods()) {
                if (method.getParameterTypes().length == 0
                        && method.getReturnType().getName().contains("BaseVM")) {
                    createVm = method;
                    break;
                }
            }
            if (createVm == null) {
                for (java.lang.reflect.Method method : bar.getDeclaredMethods()) {
                    if (method.getParameterTypes().length == 0
                            && method.getReturnType() != void.class
                            && !View.class.isAssignableFrom(method.getReturnType())) {
                        createVm = method;
                        break;
                    }
                }
            }
            if (createVm == null) throw new NoSuchMethodException("MultiSelectBarVB#createVM");
            createVm.setAccessible(true);
            XposedBridge.hookMethod(createVm, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (p.getResult() != null) multiSelectBarVm = p.getResult();
                }
            });

            Class<?> operation = cl.loadClass(
                    "com.tencent.mobileqq.aio.input.multiselect.MultiSelectBarVB$mOperationLayout$2");
            java.lang.reflect.Method invoke = operation.getDeclaredMethod("invoke");
            invoke.setAccessible(true);
            XposedBridge.hookMethod(invoke, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (!Cfg.on("batch_revoke") || !(p.getResult() instanceof LinearLayout)) return;
                    try { addBatchRecallButton((LinearLayout) p.getResult(), cl); }
                    catch (Throwable t) {
                        logOnce("batch_recall_button_error", "批量撤回按钮创建失败: " + t);
                    }
                }
            });
            dbg("批量撤回 Hook 已安装: MultiSelectBarVB");
        } catch (Throwable t) {
            dbg("批量撤回 Hook 安装失败: " + t);
        }
    }

    private static void addBatchRecallButton(final LinearLayout bar, final ClassLoader cl) {
        if (bar.findViewWithTag(BATCH_RECALL_TAG) != null) return;
        TextView button = new TextView(bar.getContext());
        button.setTag(BATCH_RECALL_TAG);
        button.setText("↶\n撤回");
        button.setTextSize(11);
        button.setTextColor(Ui.TEXT_1);
        button.setGravity(android.view.Gravity.CENTER);
        button.setBackground(Ui.round(Ui.SURFACE, 10, Ui.LINE, 1f, bar.getContext()));
        button.setPadding(Ui.dp(bar.getContext(), 8), Ui.dp(bar.getContext(), 5),
                Ui.dp(bar.getContext(), 8), Ui.dp(bar.getContext(), 5));
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { performBatchRecall(cl, v.getContext()); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        int index = Math.max(0, bar.getChildCount() - 2);
        bar.addView(button, index, lp);
        logOnce("batch_recall_button_added", "已向多选底栏加入批量撤回");
    }

    private static void performBatchRecall(final ClassLoader cl,
                                           final android.content.Context context) {
        try {
            final java.util.List selected = getSelectedMessages(cl);
            if (selected == null || selected.isEmpty()) {
                android.widget.Toast.makeText(context, "请先选择消息",
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            final int limit = Math.max(1, Cfg.valueInt("batch_revoke", 50));
            final int count = Math.min(selected.size(), limit);
            android.widget.Toast.makeText(context, "开始撤回 " + count + " 条消息",
                    android.widget.Toast.LENGTH_SHORT).show();
            Activity activity = lastActivity();
            if (activity != null) activity.onBackPressed();
            new Thread(new Runnable() {
                @Override public void run() {
                    int submitted = 0;
                    for (int i = 0; i < count; i++) {
                        try {
                            Object item = selected.get(i);
                            Object record = item.getClass().getMethod("getMsgRecord").invoke(item);
                            recallRecord(cl, record);
                            submitted++;
                        } catch (Throwable t) {
                            dbg("单条批量撤回失败: " + t);
                        }
                    }
                    dbg("批量撤回提交完成: " + submitted + "/" + count);
                }
            }, "Zero-BatchRecall").start();
        } catch (Throwable t) {
            android.widget.Toast.makeText(context, "批量撤回失败："
                    + t.getClass().getSimpleName(), android.widget.Toast.LENGTH_SHORT).show();
            dbg("批量撤回执行失败: " + t);
        }
    }

    private static java.util.List getSelectedMessages(ClassLoader cl) throws Throwable {
        Object vm = multiSelectBarVm;
        if (vm == null) throw new IllegalStateException("多选状态未就绪");
        Object mContext = invokeNamed(vm, "getMContext");
        Class<?> utilClass = cl.loadClass(
                "com.tencent.mobileqq.aio.msglist.holder.component.multifoward.b");
        Object util = null;
        for (java.lang.reflect.Field field : utilClass.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers())
                    && utilClass.isAssignableFrom(field.getType())) {
                field.setAccessible(true);
                util = field.get(null);
                if (util != null) break;
            }
        }
        if (util == null) throw new IllegalStateException("MultiSelectUtil 实例为空");
        for (java.lang.reflect.Method method : utilClass.getDeclaredMethods()) {
            if (!java.util.List.class.isAssignableFrom(method.getReturnType())
                    || method.getParameterTypes().length != 1) continue;
            if (!method.getParameterTypes()[0].isAssignableFrom(mContext.getClass())) continue;
            method.setAccessible(true);
            Object result = method.invoke(util, mContext);
            if (result instanceof java.util.List) return (java.util.List) result;
        }
        throw new NoSuchMethodException("MultiSelectUtil List(context)");
    }

    private static void recallRecord(ClassLoader cl, Object record) throws Throwable {
        if (record == null) return;
        Object mobileQQ = cl.loadClass("mqq.app.MobileQQ")
                .getMethod("getMobileQQ").invoke(null);
        Object runtime = mobileQQ.getClass().getMethod("peekAppRuntime").invoke(mobileQQ);
        Class<?> kernelApi = cl.loadClass("com.tencent.qqnt.kernel.api.IKernelService");
        Object kernel = runtime.getClass().getMethod("getRuntimeService",
                Class.class, String.class).invoke(runtime, kernelApi, "");
        Object msgService = kernel.getClass().getMethod("getMsgService").invoke(kernel);
        Object service = msgService.getClass().getMethod("getService").invoke(msgService);
        int chatType = record.getClass().getField("chatType").getInt(record);
        String peerUid = (String) record.getClass().getField("peerUid").get(record);
        String guildId = (String) record.getClass().getField("guildId").get(record);
        Class<?> contactClass = cl.loadClass(
                "com.tencent.qqnt.kernelpublic.nativeinterface.Contact");
        Object contact = contactClass.getConstructor(int.class, String.class, String.class)
                .newInstance(chatType, peerUid, guildId);
        java.util.ArrayList<Long> ids = new java.util.ArrayList<Long>();
        ids.add(record.getClass().getField("msgId").getLong(record));
        invokeNamed(service, "recallMsg", contact, ids, null);
    }

    /**
     * 收到语音时自动展示转写入口/结果。
     *
     * QQ 9.3.15 的 AIOPttContentComponent 只有一个实例方法同时满足
     * "boolean 参数 + boolean 返回值"，DEX 中的方法名为 S2。社区实现 1.3.5 也是按这组
     * 签名定位并恒返回 true。这里始终安装 Hook，在每次调用时读取配置，因此切换开关后
     * 新绑定的语音消息可以立即按当前状态生效，不要求重启 QQ。
     */
    private static void hookVoiceToText(final ClassLoader cl) {
        try {
            Class<?> cls = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.aio.msglist.holder.component.ptt.AIOPttContentComponent",
                    cl);
            java.lang.reflect.Method target = null;
            for (java.lang.reflect.Method method : cls.getDeclaredMethods()) {
                Class<?>[] params = method.getParameterTypes();
                if (method.getReturnType() == boolean.class
                        && params.length == 1 && params[0] == boolean.class) {
                    if (target != null) {
                        throw new IllegalStateException("找到多个 boolean(boolean) 候选: "
                                + target.getName() + ", " + method.getName());
                    }
                    target = method;
                }
            }
            if (target == null) {
                throw new NoSuchMethodException("没有 boolean(boolean) 方法");
            }
            final String methodName = target.getName();
            XposedBridge.hookMethod(target, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            boolean enabled = Cfg.on("voice_to_text");
                            logOnce("voice_to_text_called_" + android.os.Process.myPid(),
                                    "语音组件 " + methodName + " 已调用，开关=" + enabled
                                            + "，process=" + android.app.Application.getProcessName());
                            if (!enabled) return;
                            p.setResult(Boolean.TRUE);
                            logOnce("voice_to_text_hit", "语音自动转文字已命中 S2(boolean)");
                        }
                    });
            dbg("语音自动转文字 Hook 已安装: AIOPttContentComponent."
                    + methodName + "(boolean)，开关=" + Cfg.on("voice_to_text")
                    + "，process=" + android.app.Application.getProcessName());
        } catch (Throwable t) {
            dbg("语音自动转文字 Hook 安装失败: " + t
                    + "，process=" + android.app.Application.getProcessName());
        }
    }

    /**
     * 设置页入口。
     * 锚点来源：QAuxiliary SettingEntryHook（QQ 8.9.70+ 设置主页 =
     * com.tencent.mobileqq.setting.main.MainSettingFragment）。
     * 这里不碰它的 ItemProcessor 体系，而是在 Fragment 的根 View 上插一行，
     * 并对多个生命周期方法都挂一遍，哪个先命中用哪个。
     */
    private static void hookSettingEntry(final ClassLoader cl) {
        Class<?> frag;
        try {
            frag = de.robv.android.xposed.XposedHelpers.findClass(SETTING_FRAGMENT, cl);
        } catch (Throwable t) {
            XposedBridge.log("[Zero] 找不到 MainSettingFragment: " + t);
            return;
        }

        XC_MethodHook cb = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    final View v = extractView(param);
                    if (v == null) return;
                    // onViewCreated 时 View 树还没搭好（RecyclerView 尚未 add），
                    // 等布局跑完再做插入与探测。
                    v.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                // 用户明确不要浮层：只在原生插入没成功时才保留胶囊兜底
                                if (!zeroItemInjected) {
                                    insertEntry(v);
                                }
                            } catch (Throwable t) {
                                XposedBridge.log("[Zero] 延迟插入异常: " + t);
                            }
                        }
                    }, 800);
                } catch (Throwable t) {
                    XposedBridge.log("[Zero] 设置入口异常: " + t);
                }
            }
        };

        int hooked = 0;
        String[] names = {"onViewCreated", "onCreateView", "onResume", "doOnCreateView"};
        for (String name : names) {
            try {
                java.util.Set<XC_MethodHook.Unhook> s = XposedBridge.hookAllMethods(frag, name, cb);
                if (s != null) hooked += s.size();
            } catch (Throwable ignored) {
            }
        }
        XposedBridge.log("[Zero] 设置页 hook 命中方法数=" + hooked);
        hookCount = hooked;
    }

    /** 关键调试信息同时写进 QQ 的外部文件目录，adb 可以直接 pull，不依赖 logcat。 */
    static void dbg(String s) {
        dbg(null, s);
    }

    static void dbg(android.content.Context ctx, String s) {
        XposedBridge.log("[Zero] " + s);
        Compatibility.observe(s);
        try {
            android.content.Context c = ctx != null ? ctx : Cfg.ctx();
            if (c == null) return;
            java.io.File dir = c.getExternalFilesDir(null);
            if (dir == null) {
                dir = new java.io.File("/sdcard/Android/data/com.tencent.mobileqq/files");
            }
            if (!dir.exists()) dir.mkdirs();
            java.io.FileWriter w = new java.io.FileWriter(new java.io.File(dir, "zero_debug.txt"), true);
            w.write(s + "\n");
            w.close();
        } catch (Throwable ignored) {
        }
    }

    /**
     * 原生设置项插入（QQ 9.3.15 结构）：
     *   设置页数据 = com.tencent.mobileqq.widget.listitem.Group[]
     *   由 QUIListItemAdapter.j0(Group[]) 交给列表
     *   一个可点击项 = new listitem.d(String) + 顶层基类 a.x(OnClickListener)
     *   一个分组    = new Group(CharSequence title, a... items)
     * 做法：设置页 onViewCreated 后开一个 4 秒窗口，在这段时间内拦 j0，
     *      把我们的 Group 追加进数组。
     */
    static volatile boolean settingPageActive = false;
    static boolean zeroItemInjected = false;

    private static void hookNativeSettingItem(final ClassLoader cl) {
        try {
            Class<?> frag = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.setting.main.MainSettingFragment", cl);
            de.robv.android.xposed.XposedBridge.hookAllMethods(frag, "onViewCreated",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            settingPageActive = true;
                            dbg(null, "设置页打开，开启插入窗口");
                            new android.os.Handler(android.os.Looper.getMainLooper())
                                    .postDelayed(new Runnable() {
                                        @Override
                                        public void run() {
                                            settingPageActive = false;
                                        }
                                    }, 4000);
                        }
                    });
        } catch (Throwable t) {
            dbg(null, "MainSettingFragment hook 失败: " + t);
            return;
        }

        try {
            Class<?> adapterCls = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.widget.listitem.QUIListItemAdapter", cl);
            int hooked = 0;
            for (java.lang.reflect.Method m : adapterCls.getDeclaredMethods()) {
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length != 1) continue;
                if (!pt[0].isArray()) continue;
                if (!pt[0].getComponentType().getName()
                        .equals("com.tencent.mobileqq.widget.listitem.Group")) continue;
                de.robv.android.xposed.XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam p) {
                        try {
                            if (!settingPageActive || zeroItemInjected) return;
                            Object[] groups = (Object[]) p.args[0];
                            if (groups == null) return;
                            Object group = buildZeroGroup(cl);
                            if (group == null) return;
                            Object[] grown = java.util.Arrays.copyOf(groups, groups.length + 1);
                            grown[groups.length] = group;
                            p.args[0] = grown;
                            zeroItemInjected = true;
                            dbg(null, "已把 Zero 分组追加进设置列表，原 " + groups.length + " 组");
                        } catch (Throwable t) {
                            dbg(null, "插入设置列表失败: " + t);
                        }
                    }
                });
                hooked++;
            }
            dbg(null, "QUIListItemAdapter 挂上 " + hooked + " 个 Group[] 方法");
        } catch (Throwable t) {
            dbg(null, "QUIListItemAdapter hook 失败: " + t);
        }
    }

    /**
     * 真正跟列表滚动的插入点：MainSettingFragment$createConfigs$1.invoke(Group[])
     * 这是设置页把数据交给 QUIListItemAdapter.j0 之前的最后一站，改这个数组就进了列表数据。
     */
    private static void hookCreateConfigs(final ClassLoader cl) {
        try {
            Class<?> k = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.setting.main.MainSettingFragment$createConfigs$1", cl);
            int n = 0;
            for (java.lang.reflect.Method m : k.getDeclaredMethods()) {
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length != 1 || !pt[0].isArray()) continue;
                if (!"com.tencent.mobileqq.widget.listitem.Group"
                        .equals(pt[0].getComponentType().getName())) continue;
                de.robv.android.xposed.XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam p) {
                        try {
                            if (p.args == null || p.args.length == 0) return;
                            Object[] groups = (Object[]) p.args[0];
                            if (groups == null || zeroItemInjected) return;
                            Object group = buildZeroGroup(cl);
                            if (group == null) return;
                            Object[] grown = java.util.Arrays.copyOf(groups, groups.length + 1);
                            grown[groups.length] = group;
                            p.args[0] = grown;
                            zeroItemInjected = true;
                            dbg(null, "已插入原生设置项，原 " + groups.length + " 组");
                        } catch (Throwable t) {
                            dbg(null, "createConfigs 插入失败: " + t);
                        }
                    }
                });
                n++;
            }
            dbg(null, "createConfigs$1 挂上 " + n + " 个 Group[] 方法");
        } catch (Throwable t) {
            dbg(null, "createConfigs$1 找不到: " + t);
        }
    }

    /**
     * 最后一招：设置页渲染完后，直接改它 adapter 里已经装好的数据，再让 adapter 重新 bind。
     * 位置：BaseSettingFragment.onViewCreated 之后延迟执行。
     */
    private static void hookAdapterData(final ClassLoader cl) {
        try {
            Class<?> base = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.setting.fragment.BaseSettingFragment", cl);
            de.robv.android.xposed.XposedBridge.hookAllMethods(base, "onCreateView",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(final MethodHookParam p) {
                            dbg(null, "BaseSettingFragment.onCreateView 触发");
                            new android.os.Handler(android.os.Looper.getMainLooper())
                                    .postDelayed(new Runnable() {
                                        @Override
                                        public void run() {
                                            forceInjectAdapterData(p.thisObject, cl);
                                        }
                                    }, 1500);
                        }
                    });
            dbg(null, "BaseSettingFragment.onCreateView 已挂");
        } catch (Throwable t) {
            dbg(null, "BaseSettingFragment 挂载失败: " + t);
        }
    }

    private static void forceInjectAdapterData(Object fragment, ClassLoader cl) {
        if (zeroItemInjected) return;
        try {
            Object adapter = null;
            for (java.lang.reflect.Method m : fragment.getClass().getMethods()) {
                if (m.getParameterTypes().length == 0
                        && "com.tencent.mobileqq.widget.listitem.QUIListItemAdapter"
                        .equals(m.getReturnType().getName())) {
                    adapter = m.invoke(fragment);
                    break;
                }
            }
            if (adapter == null) {
                dbg(null, "拿不到 adapter");
                return;
            }

            // QUIListItemAdapter 的数据存在字段 q（List<a>），j0() 里就是 this.q = arrayList
            java.lang.reflect.Field q = null;
            Class<?> c = adapter.getClass();
            while (c != null && q == null) {
                try {
                    q = c.getDeclaredField("q");
                } catch (NoSuchFieldException e) {
                    c = c.getSuperclass();
                }
            }
            if (q == null) {
                dbg(null, "adapter 里找不到字段 q");
                return;
            }
            q.setAccessible(true);
            Object data = q.get(adapter);
            if (!(data instanceof java.util.List)) {
                dbg(null, "字段 q 不是 List: " + (data == null ? "null" : data.getClass().getName()));
                return;
            }
            java.util.List list = (java.util.List) data;

            Object item = buildZeroItem(cl);
            if (item == null) return;
            list.add(0, item);

            java.lang.reflect.Method g0 = null;
            Class<?> c2 = adapter.getClass();
            while (c2 != null && g0 == null) {
                try {
                    g0 = c2.getDeclaredMethod("g0");
                } catch (NoSuchMethodException e) {
                    c2 = c2.getSuperclass();
                }
            }
            if (g0 != null) {
                g0.setAccessible(true);
                g0.invoke(adapter);
            } else {
                try {
                    adapter.getClass().getMethod("notifyDataSetChanged").invoke(adapter);
                } catch (Throwable ignored) {
                }
            }
            zeroItemInjected = true;
            dbg(null, "已写入 q 并刷新，共 " + list.size() + " 项");
        } catch (Throwable t) {
            dbg(null, "forceInjectAdapterData 失败: " + t);
        }
    }

    /** 造一条「Zero」设置项：listitem.d(String) + a.x(OnClickListener)。 */
    private static Object buildZeroItem(ClassLoader cl) {
        try {
            Class<?> kItem = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.widget.listitem.d", cl);
            Object item = kItem.getConstructor(String.class).newInstance("Zero");
            android.view.View.OnClickListener click = new android.view.View.OnClickListener() {
                @Override
                public void onClick(android.view.View v) {
                    try {
                        Activity a = lastActivity();
                        if (a != null) Panel.showFullScreen(a);
                    } catch (Throwable ignored) {
                    }
                }
            };
            try {
                kItem.getMethod("x", android.view.View.OnClickListener.class).invoke(item, click);
            } catch (Throwable t) {
                dbg(null, "绑定点击失败: " + t);
            }
            return item;
        } catch (Throwable t) {
            dbg(null, "构造 Zero 项失败: " + t);
            return null;
        }
    }

    /**
     * 按 社区实现 的思路来：设置页里那个 b 实例（MainSettingFragment 的字段 E）的 f(Context)
     * 就是生成设置项列表的方法；主动调它、往返回的 List 里插一条 m35.i，再触发刷新。
     */
    private static void hookProcessorList(final ClassLoader cl) {
        try {
            Class<?> frag = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.setting.main.MainSettingFragment", cl);
            de.robv.android.xposed.XposedBridge.hookAllMethods(frag, "onViewCreated",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                if (zeroItemInjected) return;
                                Object self = p.thisObject;
                                Object provider = de.robv.android.xposed.XposedHelpers
                                        .getObjectField(self, "E");
                                if (provider == null) {
                                    dbg(null, "字段 E 为空");
                                    return;
                                }
                                android.view.View v = (android.view.View) p.args[0];
                                final android.content.Context ctx = v.getContext();
                                java.lang.reflect.Method f =
                                        provider.getClass().getMethod("f", android.content.Context.class);
                                Object res = f.invoke(provider, ctx);
                                if (!(res instanceof java.util.List)) {
                                    dbg(null, "f() 返回不是 List");
                                    return;
                                }
                                java.util.List list = (java.util.List) res;
                                Object item = buildProcessorItem(cl, ctx);
                                if (item == null) return;
                                list.add(1, item);
                                zeroItemInjected = true;
                                dbg(null, "已插入 processor 列表，size=" + list.size());
                                refreshProvider(provider, self);
                            } catch (Throwable t) {
                                dbg(null, "processor 列表插入失败: " + t);
                            }
                        }
                    });
            dbg(null, "MainSettingFragment.onViewCreated(processorList) 已挂");
        } catch (Throwable t) {
            dbg(null, "hookProcessorList 失败: " + t);
        }
    }

    /** 调 provider 的刷新方法（o(Fragment) 或 g()）。 */
    private static void refreshProvider(Object provider, Object fragment) {
        for (java.lang.reflect.Method m : provider.getClass().getMethods()) {
            if (m.getParameterTypes().length == 0 && "g".equals(m.getName())) {
                try {
                    m.invoke(provider);
                    dbg(null, "已调用 g()");
                    return;
                } catch (Throwable ignored) {
                }
            }
        }
        for (java.lang.reflect.Method m : provider.getClass().getMethods()) {
            Class<?>[] pt = m.getParameterTypes();
            if (pt.length == 1 && "o".equals(m.getName())
                    && pt[0].isInstance(fragment)) {
                try {
                    m.invoke(provider, fragment);
                    dbg(null, "已调用 o(fragment)");
                    return;
                } catch (Throwable ignored) {
                }
            }
        }
        dbg(null, "没找到刷新方法");
    }

    /** 造一条 m35.i 设置项，并挂点击。 */
    private static Object buildProcessorItem(ClassLoader cl, android.content.Context ctx) {
        try {
            Class<?> kItem = de.robv.android.xposed.XposedHelpers.findClass("m35.i", cl);
            Object item = null;
            try {
                item = kItem.getConstructor(android.content.Context.class, int.class,
                                String.class, int.class, String.class)
                        .newInstance(ctx, 10, "Zero", 0, null);
            } catch (Throwable e) {
                item = kItem.getConstructor(android.content.Context.class, int.class,
                                CharSequence.class, int.class)
                        .newInstance(ctx, 10, "Zero", 0);
            }
            // B(Function0) 挂点击
            for (java.lang.reflect.Method m : kItem.getMethods()) {
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length != 1) continue;
                if (!"kotlin.jvm.functions.Function0".equals(pt[0].getName())) continue;
                final Class<?> kFunc = pt[0];
                Object unit = null;
                try {
                    unit = kFunc.getClassLoader().loadClass("kotlin.Unit")
                            .getField("INSTANCE").get(null);
                } catch (Throwable ignored) {
                }
                final Object unitVal = unit;
                Object proxy = java.lang.reflect.Proxy.newProxyInstance(cl,
                        new Class<?>[]{kFunc}, new java.lang.reflect.InvocationHandler() {
                            @Override
                            public Object invoke(Object proxyObj, java.lang.reflect.Method mm,
                                                 Object[] a) {
                                try {
                                    if ("invoke".equals(mm.getName())) {
                                        Activity act = lastActivity();
                                        if (act != null) Panel.showFullScreen(act);
                                    }
                                } catch (Throwable ignored) {
                                }
                                return unitVal;
                            }
                        });
                m.invoke(item, proxy);
                dbg(null, "已给设置项绑定点击 " + m.getName());
                break;
            }
            return item;
        } catch (Throwable t) {
            dbg(null, "构造 m35.i 失败: " + t);
            return null;
        }
    }

    /**
     * 照抄 QAuxiliary SettingEntryHook 的做法：
     * hook ConfigProvider 里「参数 Context、返回 List」的方法，after 时
     *   ① 用 result.get(0).getClass() 的 (List, CharSequence, CharSequence) 构造出“分组”
     *   ② 用 m35.i 的 (Context,int,CharSequence,int[,String]) 构造出条目
     *   ③ result.add(1, 分组)
     */
    private static void hookQauxvStyle(final ClassLoader cl) {
        // QQ 9.3.15 (14880) 的 MainSettingFragment 持有
        // com.tencent.mobileqq.setting.main.b。它的 f(Context) 返回 List<m35.b>：
        // 外层是设置分组，m35.b 内层才是 m35.i 等设置项处理器。
        // 只挂这个精确入口，避免账号设置、个性装扮等其他 Provider 抢先把
        // 全局“已注入”标志置位，导致主设置页反而被跳过。
        try {
            Class<?> provider = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.setting.main.b", cl);
            java.lang.reflect.Method target = provider.getDeclaredMethod(
                    "f", android.content.Context.class);
            target.setAccessible(true);
            de.robv.android.xposed.XposedBridge.hookMethod(target, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    qauxvInject(p, cl);
                }
            });
            dbg(null, "主设置原生入口已挂: com.tencent.mobileqq.setting.main.b#f");
        } catch (Throwable t) {
            dbg(null, "主设置原生入口挂载失败: " + t);
        }
    }

    @SuppressWarnings("unchecked")
    private static void qauxvInject(XC_MethodHook.MethodHookParam p, ClassLoader cl) {
        try {
            Object r = p.getResult();
            if (!(r instanceof java.util.List)) {
                dbg(null, "qauxv: 返回不是 List");
                return;
            }
            java.util.List result = (java.util.List) r;
            if (result.isEmpty()) {
                dbg(null, "qauxv: 列表为空");
                return;
            }
            Object ctxObj = p.args != null && p.args.length > 0 ? p.args[0] : null;
            if (!(ctxObj instanceof android.content.Context)) return;
            android.content.Context ctx = (android.content.Context) ctxObj;

            // ① 分组类 = 首元素的类
            Class<?> kGroup = result.get(0).getClass();
            dbg(null, "qauxv: 首元素类 = " + kGroup.getName());
            java.lang.reflect.Constructor<?> ctor = null;
            try {
                ctor = kGroup.getDeclaredConstructor(java.util.List.class,
                        CharSequence.class, CharSequence.class);
            } catch (NoSuchMethodException e) {
                ctor = kGroup.getDeclaredConstructor(java.util.List.class,
                        CharSequence.class, CharSequence.class, int.class,
                        Class.forName("kotlin.jvm.internal.DefaultConstructorMarker", false, cl));
            }
            ctor.setAccessible(true);

            // ② 条目 = m35.i
            Class<?> kItem = de.robv.android.xposed.XposedHelpers.findClass("m35.i", cl);
            Object item;
            try {
                java.lang.reflect.Constructor<?> ic = kItem.getDeclaredConstructor(
                        android.content.Context.class, int.class, CharSequence.class,
                        int.class, String.class);
                ic.setAccessible(true);
                item = ic.newInstance(ctx, 10, "Zero", 0, null);
            } catch (NoSuchMethodException e) {
                java.lang.reflect.Constructor<?> ic = kItem.getDeclaredConstructor(
                        android.content.Context.class, int.class, CharSequence.class, int.class);
                ic.setAccessible(true);
                item = ic.newInstance(ctx, 10, "Zero", 0);
            }

            // 点击：item 里 void (Function0) 的方法
            for (java.lang.reflect.Method m : kItem.getDeclaredMethods()) {
                if (m.getReturnType() != void.class) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length != 1
                        || !"kotlin.jvm.functions.Function0".equals(pt[0].getName())) continue;
                final Class<?> kFunc = pt[0];
                Object unit = null;
                try {
                    unit = kFunc.getClassLoader().loadClass("kotlin.Unit")
                            .getField("INSTANCE").get(null);
                } catch (Throwable ignored) {
                }
                final Object unitVal = unit;
                Object proxy = java.lang.reflect.Proxy.newProxyInstance(cl,
                        new Class<?>[]{kFunc}, new java.lang.reflect.InvocationHandler() {
                            @Override
                            public Object invoke(Object o, java.lang.reflect.Method mm, Object[] a) {
                                try {
                                    if ("invoke".equals(mm.getName())) {
                                        Activity act = lastActivity();
                                        if (act != null) Panel.showFullScreen(act);
                                    }
                                } catch (Throwable ignored) {
                                }
                                return unitVal;
                            }
                        });
                m.setAccessible(true);
                m.invoke(item, proxy);
                break;
            }

            // ③ 组一个分组塞进去
            java.util.ArrayList<Object> one = new java.util.ArrayList<Object>(1);
            one.add(item);
            Object group = ctor.getParameterTypes().length == 5
                    ? ctor.newInstance(one, "", "", 6, null)
                    : ctor.newInstance(one, "", "");
            int at = Math.min(1, result.size());
            result.add(at, group);
            // f(Context) 每次都会返回一份新模型；每份都必须注入。不能用进程级
            // boolean 短路，否则 Fragment 重建后新列表会丢失入口。
            dbg(null, "qauxv: 已插入分组，列表 size=" + result.size());
        } catch (Throwable t) {
            dbg(null, "qauxv 注入失败: " + t);
        }
    }

    /**
     * QQ 9.3.15 的稳定兜底：不依赖具体 ConfigProvider 的混淆类名。
     * MainSettingFragment.onViewCreated 完成后，从 Fragment 字段中取得真正使用的
     * SettingConfigProvider，修改它已经保存的 List<m35.b>，再调用 g() 重新发布 Group[]。
     */
    private static void hookSettingsModelFallback(final ClassLoader cl) {
        try {
            final Class<?> providerBase = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.setting.processor.SettingConfigProvider", cl);
            Class<?> fragment = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.setting.main.MainSettingFragment", cl);
            de.robv.android.xposed.XposedBridge.hookAllMethods(fragment, "onViewCreated",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                Object provider = null;
                                Class<?> c = p.thisObject.getClass();
                                while (c != null && provider == null) {
                                    for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                                        if (!providerBase.isAssignableFrom(f.getType())) continue;
                                        f.setAccessible(true);
                                        provider = f.get(p.thisObject);
                                        if (provider != null) break;
                                    }
                                    c = c.getSuperclass();
                                }
                                if (provider == null) {
                                    dbg(null, "设置兜底: 找不到 Provider 字段");
                                    return;
                                }
                                Object model = de.robv.android.xposed.XposedHelpers
                                        .callMethod(provider, "i");
                                if (!(model instanceof java.util.List)) {
                                    dbg(null, "设置兜底: Provider.i() 不是 List");
                                    return;
                                }
                                android.content.Context ctx = null;
                                if (p.args != null && p.args.length > 0
                                        && p.args[0] instanceof android.view.View) {
                                    ctx = ((android.view.View) p.args[0]).getContext();
                                }
                                if (ctx == null) {
                                    Activity a = lastActivity();
                                    if (a != null) ctx = a;
                                }
                                if (ctx == null) return;
                                if (injectSettingModel((java.util.List) model, ctx, cl, provider)) {
                                    de.robv.android.xposed.XposedHelpers.callMethod(provider, "g");
                                    dbg(null, "设置兜底: 已注入并刷新原生列表");
                                }
                            } catch (Throwable t) {
                                dbg(null, "设置兜底失败: " + t);
                            }
                        }
                    });
            dbg(null, "设置兜底已挂: MainSettingFragment.onViewCreated");
        } catch (Throwable t) {
            dbg(null, "设置兜底挂载失败: " + t);
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean injectSettingModel(java.util.List result,
                                              android.content.Context ctx,
                                              ClassLoader cl, Object provider) throws Throwable {
        if (result == null || result.isEmpty()) return false;

        // 本次模型中已有 Zero 时不重复插入。
        for (Object group : result) {
            if (group == null) continue;
            try {
                Object items = de.robv.android.xposed.XposedHelpers.callMethod(group, "b");
                if (!(items instanceof java.util.List)) continue;
                for (Object item : (java.util.List) items) {
                    if (item == null) continue;
                    for (java.lang.reflect.Field f : item.getClass().getDeclaredFields()) {
                        if (!CharSequence.class.isAssignableFrom(f.getType())) continue;
                        f.setAccessible(true);
                        Object value = f.get(item);
                        if ("Zero".contentEquals(value instanceof CharSequence
                                ? (CharSequence) value : "")) return false;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        Class<?> kItem = de.robv.android.xposed.XposedHelpers.findClass("m35.i", cl);
        java.lang.reflect.Constructor<?> ic = kItem.getDeclaredConstructor(
                android.content.Context.class, int.class, CharSequence.class,
                int.class, String.class);
        ic.setAccessible(true);
        Object item = ic.newInstance(ctx, 10, "Zero", 0, null);

        Class<?> kFunc = de.robv.android.xposed.XposedHelpers.findClass(
                "kotlin.jvm.functions.Function0", cl);
        final Object unit = de.robv.android.xposed.XposedHelpers.findClass("kotlin.Unit", cl)
                .getField("INSTANCE").get(null);
        Object click = java.lang.reflect.Proxy.newProxyInstance(cl, new Class<?>[]{kFunc},
                new java.lang.reflect.InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) {
                        if ("invoke".equals(method.getName())) {
                            Activity a = lastActivity();
                            if (a != null) Panel.showFullScreen(a);
                        }
                        return unit;
                    }
                });
        de.robv.android.xposed.XposedHelpers.callMethod(item, "B", click);

        // j(Context, LifecycleOwner) 原本会替所有 item 绑定 provider；after 兜底
        // 新增的 item 需要补做同样的 x/y 两次绑定。
        if (provider != null) {
            de.robv.android.xposed.XposedHelpers.callMethod(item, "y", provider);
            de.robv.android.xposed.XposedHelpers.callMethod(item, "x", provider);
        }

        Class<?> kGroup = result.get(0).getClass();
        java.lang.reflect.Constructor<?> gc = kGroup.getDeclaredConstructor(
                java.util.List.class, CharSequence.class, CharSequence.class, int.class,
                de.robv.android.xposed.XposedHelpers.findClass(
                        "kotlin.jvm.internal.DefaultConstructorMarker", cl));
        gc.setAccessible(true);
        java.util.ArrayList<Object> items = new java.util.ArrayList<Object>(1);
        items.add(item);
        Object group = gc.newInstance(items, "模块", "", 0, null);
        result.add(Math.min(1, result.size()), group);
        return true;
    }

    /** 造一个「Zero」分组：new d("Zero") + x(点击) → new Group("模块", item)。 */
    private static Object buildZeroGroup(ClassLoader cl) {
        try {
            Class<?> kItem = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.widget.listitem.d", cl);
            Object item = kItem.getConstructor(String.class).newInstance("Zero");

            android.view.View.OnClickListener click = new android.view.View.OnClickListener() {
                @Override
                public void onClick(android.view.View v) {
                    try {
                        Activity a = lastActivity();
                        if (a != null) Panel.showFullScreen(a);
                    } catch (Throwable ignored) {
                    }
                }
            };
            try {
                kItem.getMethod("x", android.view.View.OnClickListener.class).invoke(item, click);
            } catch (Throwable t) {
                dbg(null, "绑定点击失败: " + t);
            }

            Class<?> kGroup = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.widget.listitem.Group", cl);
            Class<?> kBase = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.widget.listitem.a", cl);
            Object arr = java.lang.reflect.Array.newInstance(kBase, 1);
            java.lang.reflect.Array.set(arr, 0, item);

            java.lang.reflect.Constructor<?> ctor =
                    kGroup.getConstructor(CharSequence.class, arr.getClass());
            return ctor.newInstance("Zero", arr);
        } catch (Throwable t) {
            dbg(null, "构造 Zero 分组失败: " + t);
            return null;
        }
    }

    private static boolean tryInsertIntoList(View root) {
        if (zeroItemInjected) return true;
        final android.content.Context ctx = root.getContext();
        try {
            int rvId = ctx.getResources().getIdentifier("i4m", "id", "com.tencent.mobileqq");
            android.view.View rv = rvId != 0 ? root.findViewById(rvId) : null;
            if (rv == null) {
                rv = findChildByClass(root, "androidx.recyclerview.widget.RecyclerView", 0);
            }
            if (rv == null) return false;

            Object adapter = rv.getClass().getMethod("getAdapter").invoke(rv);
            if (adapter == null) return false;

            for (java.lang.reflect.Field f : adapter.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object val = f.get(adapter);
                if (!(val instanceof java.util.List)) continue;
                java.util.List list = (java.util.List) val;
                if (list.isEmpty()) continue;
                Object sample = list.get(0);
                if (sample == null) continue;
                Class<?> kItem = sample.getClass();

                java.lang.reflect.Constructor<?> ctor = null;
                boolean five = false;
                try {
                    ctor = kItem.getConstructor(android.content.Context.class, int.class,
                            CharSequence.class, int.class);
                } catch (Throwable ignored) {
                }
                if (ctor == null) {
                    try {
                        ctor = kItem.getConstructor(android.content.Context.class, int.class,
                                CharSequence.class, int.class, String.class);
                        five = true;
                    } catch (Throwable ignored) {
                    }
                }
                if (ctor == null) continue;

                Object item = five
                        ? ctor.newInstance(ctx, 0, "Zero", 0, null)
                        : ctor.newInstance(ctx, 0, "Zero", 0);
                attachClick(item, kItem, ctx.getClassLoader(), ctx);
                list.add(1, item);
                try {
                    adapter.getClass().getMethod("notifyDataSetChanged").invoke(adapter);
                } catch (Throwable ignored) {
                }
                zeroItemInjected = true;
                dbg(ctx, "已插入列表 item=" + kItem.getName() + " 位置=1");
                return true;
            }
            dbg(ctx, "没有可用的 List 字段");
            return false;
        } catch (Throwable t) {
            dbg(ctx, "列表插入失败: " + t);
            return false;
        }
    }

    /**
     * 从已恢复的设置 Activity 直接修改 QUIListItemAdapter 数据。
     * 这条路径只依赖能正常工作的 Instrumentation Activity 回调，不依赖 FPA
     * 对 QQ 业务类方法的 Hook 是否生效。插入的是 QQ 自己的 listitem.a 配置。
     */
    static void tryInsertNativeForActivity(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        if (!"com.tencent.mobileqq.activity.QPublicFragmentActivity"
                .equals(activity.getClass().getName())) return;
        final View root = activity.getWindow().getDecorView();
        // onResume 发生在首帧绘制之前。此时先同步尝试；若 Fragment 的 RecyclerView
        // 尚未挂到 DecorView，就在 pre-draw 阶段继续。回调在真正绘制之前执行，
        // 因此不会先显示原列表、下一帧再跳出模块分区。
        try {
            if (insertNativeAdapterItem(activity, root)) return;
        } catch (Throwable t) {
            dbg(activity, "Activity 原生列表同步注入失败: " + t);
        }
        final android.view.ViewTreeObserver.OnPreDrawListener listener =
                new android.view.ViewTreeObserver.OnPreDrawListener() {
            private int attempts;
            @Override
            public boolean onPreDraw() {
                attempts++;
                try {
                    boolean inserted = insertNativeAdapterItem(activity, root);
                    if (inserted || attempts >= 8) {
                        if (root.getViewTreeObserver().isAlive())
                            root.getViewTreeObserver().removeOnPreDrawListener(this);
                        return true;
                    }
                    // RecyclerView/Adapter 尚未就绪：取消当前绘制，下一次 pre-draw 再试。
                    return false;
                } catch (Throwable t) {
                    dbg(activity, "Activity 原生列表注入失败: " + t);
                    if (root.getViewTreeObserver().isAlive())
                        root.getViewTreeObserver().removeOnPreDrawListener(this);
                    return true;
                }
            }
        };
        root.getViewTreeObserver().addOnPreDrawListener(listener);
    }

    @SuppressWarnings("unchecked")
    private static boolean insertNativeAdapterItem(final Activity activity, View root) throws Throwable {
        int rvId = activity.getResources().getIdentifier(
                "i4m", "id", "com.tencent.mobileqq");
        View rv = rvId == 0 ? null : root.findViewById(rvId);
        if (rv == null) rv = findChildByClass(root, "androidx.recyclerview.widget.RecyclerView", 0);
        if (rv == null || !containsText(rv, "账号与安全")) return false;

        Object adapter = rv.getClass().getMethod("getAdapter").invoke(rv);
        if (adapter == null || !adapter.getClass().getName().endsWith("QUIListItemAdapter")) return false;
        synchronized (nativeAdaptersInjected) {
            if (nativeAdaptersInjected.contains(adapter)) return true;
            // 先占位，避免 Instrumentation 与 Activity.onResume 两条回调并发重复插入。
            nativeAdaptersInjected.add(adapter);
        }

        java.lang.reflect.Field dataField = null;
        Class<?> owner = adapter.getClass();
        while (owner != null && dataField == null) {
            try {
                dataField = owner.getDeclaredField("q");
            } catch (NoSuchFieldException ignored) {
                owner = owner.getSuperclass();
            }
        }
        if (dataField == null) {
            nativeAdaptersInjected.remove(adapter);
            return false;
        }
        dataField.setAccessible(true);
        Object value = dataField.get(adapter);
        if (!(value instanceof java.util.List)) {
            nativeAdaptersInjected.remove(adapter);
            return false;
        }
        java.util.List data = (java.util.List) value;

        // Adapter 可能在恢复时重复 bind；按可见文本和配置字段双重去重。
        if (containsText(rv, "Zero") || configListContainsZero(data)) return true;

        final ClassLoader cl = activity.getClassLoader();
        Class<?> kProcessor = de.robv.android.xposed.XposedHelpers.findClass("m35.i", cl);
        java.lang.reflect.Constructor<?> ctor = kProcessor.getDeclaredConstructor(
                android.content.Context.class, int.class, CharSequence.class, int.class, String.class);
        ctor.setAccessible(true);
        // iconRes 只用于让 SimpleItemProcessor 选择“左图标 + 文字”的原生配置类型。
        // 真正的图标 Drawable 在生成 config 后从 Zero APK 读取并写入，避免跨 APK
        // 直接使用资源 ID 时被 QQ Resources 当成宿主资源解析。
        Object processor = ctor.newInstance(
                activity, 10, "Zero", android.R.drawable.sym_def_app_icon, null);

        Class<?> kFunc = de.robv.android.xposed.XposedHelpers.findClass(
                "kotlin.jvm.functions.Function0", cl);
        final Object unit = de.robv.android.xposed.XposedHelpers.findClass("kotlin.Unit", cl)
                .getField("INSTANCE").get(null);
        Object click = java.lang.reflect.Proxy.newProxyInstance(cl, new Class<?>[]{kFunc},
                new java.lang.reflect.InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) {
                        if ("invoke".equals(method.getName())) {
                            try {
                                Panel.showFullScreen(activity);
                            } catch (Throwable openError) {
                                android.widget.Toast.makeText(activity,
                                        "Zero：无法打开设置页 " + openError,
                                        android.widget.Toast.LENGTH_LONG).show();
                            }
                        }
                        return unit;
                    }
                });
        de.robv.android.xposed.XposedHelpers.callMethod(processor, "B", click);
        Object config = de.robv.android.xposed.XposedHelpers.callMethod(processor, "r");
        if (config == null) {
            nativeAdaptersInjected.remove(adapter);
            return false;
        }
        try {
            android.graphics.drawable.Drawable moduleIcon = activity.getPackageManager()
                    .getApplicationIcon("com.zero.qqmod");
            Object left = de.robv.android.xposed.XposedHelpers.callMethod(config, "I");
            de.robv.android.xposed.XposedHelpers.callMethod(left, "e", moduleIcon);
        } catch (Throwable iconError) {
            dbg(activity, "Zero 模块图标读取失败，使用系统占位图标: " + iconError);
        }

        // 使用无标题的单项 Group，让 Zero 成为独立卡片，不与其他模块共用“模块”标题。
        // Group 会为 Zero 行执行 u(group) 绑定；
        // listitem.a.k() 才会返回 true，不会被 Adapter.g0() 过滤。
        Class<?> kConfig = de.robv.android.xposed.XposedHelpers.findClass(
                "com.tencent.mobileqq.widget.listitem.a", cl);
        Object configs = java.lang.reflect.Array.newInstance(kConfig, 1);
        java.lang.reflect.Array.set(configs, 0, config);
        Class<?> kGroup = de.robv.android.xposed.XposedHelpers.findClass(
                "com.tencent.mobileqq.widget.listitem.Group", cl);
        java.lang.reflect.Constructor<?> groupCtor = kGroup.getDeclaredConstructor(configs.getClass());
        groupCtor.setAccessible(true);
        Object moduleGroup = groupCtor.newInstance(configs);
        boolean visible = (Boolean) de.robv.android.xposed.XposedHelpers.callMethod(config, "k");
        if (!visible) {
            nativeAdaptersInjected.remove(adapter);
            dbg(activity, "Zero 配置绑定 Group 后仍不可见");
            return false;
        }

        // Group.a() 的顺序是“模块”标题、Zero 行。放在账号区前面，结构与 社区实现 一致。
        Object groupItems = de.robv.android.xposed.XposedHelpers.callMethod(moduleGroup, "a");
        if (!(groupItems instanceof java.util.Collection)) {
            nativeAdaptersInjected.remove(adapter);
            dbg(activity, "模块 Group 未返回配置集合");
            return false;
        }
        // 多模块共存时索引并不固定；按配置文字定位“账号与安全”，紧随其后插入。
        int accountIndex = findConfigTextIndex(data, "账号与安全");
        int insertAt = accountIndex >= 0 ? accountIndex + 1 : Math.min(2, data.size());
        data.addAll(insertAt, (java.util.Collection) groupItems);
        // QUIListItemAdapter 实际渲染字段是 r；私有 g0() 会从 q 过滤可见项、
        // 同步 r/AsyncListDiffer 并通知 RecyclerView。单独 notify 不会更新 r。
        de.robv.android.xposed.XposedHelpers.callMethod(adapter, "g0");
        Object itemCount = de.robv.android.xposed.XposedHelpers.callMethod(adapter, "getItemCount");
        dbg(activity, "Activity 原生模块分区已插入 Zero，visible=" + visible
                + "，groupItems=" + ((java.util.Collection) groupItems).size()
                + "，qSize=" + data.size() + "，itemCount=" + itemCount);
        return true;
    }

    private static boolean containsText(View view, String wanted) {
        if (view == null) return false;
        if (view instanceof android.widget.TextView) {
            CharSequence text = ((android.widget.TextView) view).getText();
            if (text != null && wanted.contentEquals(text)) return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsText(group.getChildAt(i), wanted)) return true;
            }
        }
        return false;
    }

    private static boolean configListContainsZero(java.util.List data) {
        for (Object config : data) {
            if (config == null) continue;
            Class<?> c = config.getClass();
            while (c != null) {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (!CharSequence.class.isAssignableFrom(f.getType())) continue;
                    try {
                        f.setAccessible(true);
                        Object v = f.get(config);
                        if (v instanceof CharSequence && "Zero".contentEquals((CharSequence) v)) {
                            return true;
                        }
                    } catch (Throwable ignored) {
                    }
                }
                c = c.getSuperclass();
            }
        }
        return false;
    }

    private static int findConfigTextIndex(java.util.List data, String wanted) {
        for (int i = 0; i < data.size(); i++) {
            Object config = data.get(i);
            if (config == null) continue;
            try {
                Object title = de.robv.android.xposed.XposedHelpers.callMethod(config, "C");
                if (wanted.equals(String.valueOf(title))) return i;
            } catch (Throwable ignored) { }
            Class<?> c = config.getClass();
            while (c != null) {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (!CharSequence.class.isAssignableFrom(f.getType())) continue;
                    try {
                        f.setAccessible(true);
                        Object value = f.get(config);
                        if (value != null && wanted.contentEquals((CharSequence) value)) return i;
                    } catch (Throwable ignored) { }
                }
                c = c.getSuperclass();
            }
        }
        return -1;
    }

    /**
     * 返回键统一归口。QQ 9.3.15 在 Android 16 上走系统预测性返回（侧滑手势），
     * 弹层自己注册了 PRIORITY_OVERLAY 回调；这里再兜住 QQ 自己的 androidx 返回分发，
     * 保证无论从哪条路进来，只要 Zero 弹层还在就先把弹层关掉，而不是让 QQ 返回。
     */
    private static void hookActivityBackDispatch(final ClassLoader cl) {
        final XC_MethodHook consumeZeroBack = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                Activity activity = p.thisObject instanceof Activity
                        ? (Activity) p.thisObject : lastActivity();
                if (activity != null && Panel.closeTopOverlay(activity)) {
                    dbg("返回被 Zero 接管: " + p.method.getDeclaringClass().getName());
                    p.setResult(null);
                }
            }
        };
        // QQ 宿主没有启用 OnBackInvokedCallback，Android 16 的侧滑最终仍落到
        // 旧 Activity/ComponentActivity.onBackPressed 链。直接在实际分发入口消费。
        java.util.Set<java.lang.reflect.Method> hookedBackMethods =
                new java.util.HashSet<java.lang.reflect.Method>();
        String[] activityClasses = {
                "android.app.Activity",
                "androidx.activity.ComponentActivity",
                "com.tencent.mobileqq.app.BaseActivity",
                "com.tencent.mobileqq.activity.SplashActivity",
                "com.tencent.mobileqq.activity.QPublicFragmentActivity"
        };
        int legacyHooked = 0;
        for (String name : activityClasses) {
            try {
                Class<?> type = "android.app.Activity".equals(name)
                        ? Activity.class : Class.forName(name, false, cl);
                for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                    java.lang.reflect.Method method;
                    try { method = current.getDeclaredMethod("onBackPressed"); }
                    catch (NoSuchMethodException ignored) { continue; }
                    if (!hookedBackMethods.add(method)) continue;
                    method.setAccessible(true);
                    XposedBridge.hookMethod(method, consumeZeroBack);
                    legacyHooked++;
                }
            } catch (Throwable t) {
                dbg("旧返回入口未找到: " + name + " -> " + t);
            }
        }
        dbg("旧 Activity 返回 Hook 已安装: " + legacyHooked + " 个方法");
        // QQ 9.3.15 的“拉扯屏幕侧边返回”由自己的 TopGestureLayout 处理，
        // 最终进入 FlingGestureHandler.flingLToR()，不保证经过系统返回分发。
        try {
            Class<?> fling = Class.forName(
                    "com.tencent.mobileqq.activity.fling.FlingGestureHandler", false, cl);
            XposedBridge.hookAllMethods(fling, "flingLToR", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    Activity activity = activityFromFlingHandler(p.thisObject);
                    if (activity == null) activity = lastActivity();
                    if (activity != null && Panel.closeTopOverlay(activity)) {
                        dbg("返回被 Zero 接管: FlingGestureHandler.flingLToR");
                        p.setResult(null);
                    }
                }
            });
            dbg("QQ 侧滑返回 Hook 已安装");
        } catch (Throwable t) {
            dbg("QQ 侧滑返回 Hook 失败: " + t);
        }
        try {
            Class<?> dispatcher = Class.forName(
                    "androidx.activity.OnBackPressedDispatcher", false, cl);
            XposedBridge.hookAllMethods(dispatcher, "onBackPressed", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    Activity activity = lastActivity();
                    if (activity != null && Panel.closeTopOverlay(activity)) {
                        dbg("返回被 Zero 接管: androidx OnBackPressedDispatcher");
                        p.setResult(null);
                    }
                }
            });
            dbg("androidx 返回分发 Hook 已安装");
        } catch (Throwable t) {
            dbg("androidx 返回分发 Hook 失败: " + t);
        }
    }

    private static final java.util.Map<Activity, float[]> edgeBackStates =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Activity, float[]>());

    /**
     * 菜单 Overlay 位于 QQ 自定义手势容器之外时，子 View 收不到边缘事件；从
     * Activity.dispatchTouchEvent 观察整窗事件，在 QQ 处理前关闭最上层 Zero 页面。
     */
    private static void installActivityEdgeBackFallback() {
        try {
            XposedBridge.hookAllMethods(Activity.class, "dispatchTouchEvent", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (!(p.thisObject instanceof Activity) || p.args == null || p.args.length == 0
                            || !(p.args[0] instanceof android.view.MotionEvent)) return;
                    Activity activity = (Activity) p.thisObject;
                    if (!"com.tencent.mobileqq".equals(activity.getPackageName())
                            || !Panel.hasOverlay(activity)) return;
                    android.view.MotionEvent event = (android.view.MotionEvent) p.args[0];
                    int action = event.getActionMasked();
                    float width = activity.getResources().getDisplayMetrics().widthPixels;
                    float edge = Ui.dp(activity, 42);
                    float trigger = Ui.dp(activity, 62);
                    if (action == android.view.MotionEvent.ACTION_DOWN) {
                        float x = event.getX();
                        if (x <= edge || x >= width - edge)
                            edgeBackStates.put(activity, new float[]{x, event.getY(), width});
                        else edgeBackStates.remove(activity);
                        return;
                    }
                    float[] state = edgeBackStates.get(activity);
                    if (state == null) return;
                    float dx = event.getX() - state[0];
                    float dy = event.getY() - state[1];
                    boolean inward = state[0] <= edge ? dx > 0 : dx < 0;
                    boolean reached = inward && Math.abs(dx) >= trigger
                            && Math.abs(dx) > Math.abs(dy) * 1.1f;
                    if (reached && (action == android.view.MotionEvent.ACTION_MOVE
                            || action == android.view.MotionEvent.ACTION_UP)) {
                        edgeBackStates.remove(activity);
                        if (Panel.closeTopOverlay(activity)) {
                            dbg("返回被 Zero 接管: Activity.dispatchTouchEvent");
                            p.setResult(Boolean.TRUE);
                        }
                    } else if (action == android.view.MotionEvent.ACTION_UP
                            || action == android.view.MotionEvent.ACTION_CANCEL) {
                        edgeBackStates.remove(activity);
                    }
                }
            });

            // 某些全面屏导航由系统直接要求 Activity 结束，不经过 onBackPressed。
            // Zero 页面存在时先消费本次 finish，第二次返回才交还 QQ。
            XC_MethodHook finishGuard = new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (!(p.thisObject instanceof Activity)) return;
                    Activity activity = (Activity) p.thisObject;
                    if (!"com.tencent.mobileqq".equals(activity.getPackageName())) return;
                    if (Panel.closeTopOverlay(activity)) {
                        dbg("返回被 Zero 接管: Activity." + p.method.getName());
                        p.setResult(null);
                    }
                }
            };
            XposedBridge.hookAllMethods(Activity.class, "finish", finishGuard);
            XposedBridge.hookAllMethods(Activity.class, "finishAfterTransition", finishGuard);
            dbg("Activity 边缘返回兜底已安装");
        } catch (Throwable t) {
            dbg("Activity 边缘返回兜底失败: " + t);
        }
    }

    private static Activity activityFromFlingHandler(Object handler) {
        if (handler == null) return null;
        for (Class<?> type = handler.getClass(); type != null; type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    Object value = field.get(handler);
                    if (value instanceof Activity) return (Activity) value;
                    if (value instanceof java.lang.ref.Reference) {
                        Object target = ((java.lang.ref.Reference) value).get();
                        if (target instanceof Activity) return (Activity) target;
                    }
                } catch (Throwable ignored) { }
            }
        }
        return null;
    }

    /** 只在泡泡菜单总开关开启时接管聊天工具栏的“泡泡”按钮。 */
    private static void hookBubbleButton() {
        try {
            de.robv.android.xposed.XposedHelpers.findAndHookMethod(
                    android.view.View.class, "performClick", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            if (!Cfg.bubbleEnabled() || !(p.thisObject instanceof View)) return;
                            View view = (View) p.thisObject;
                            CharSequence desc = view.getContentDescription();
                            if (desc == null || !"泡泡".contentEquals(desc)) return;
                            Activity activity = Panel.findActivity(view.getContext());
                            if (activity == null) activity = lastActivity();
                            if (activity == null) return;
                            Panel.showFeatureMenu(activity, true);
                            p.setResult(true);
                        }
                    });
            XposedBridge.log("[Zero] 泡泡按钮条件接管已挂");
        } catch (Throwable t) {
            XposedBridge.log("[Zero] 泡泡按钮接管失败: " + t);
        }
    }

    /** 探测设置页的 RecyclerView 与它的 adapter 数据源，用来真正插进列表。 */
    private static void probeRecycler(View root) {
        dbg("=== 开始探测设置页列表 ===");
        try {
            android.content.Context ctx = root.getContext();
            // 设置页 RecyclerView 的资源名是 i4m（uiautomator dump 确认过）
            int rvId = ctx.getResources().getIdentifier("i4m", "id", "com.tencent.mobileqq");
            dbg("RecyclerView id=" + rvId);
            View rv = rvId != 0 ? root.findViewById(rvId) : null;
            if (rv == null) {
                rv = findChildByClass(root, "androidx.recyclerview.widget.RecyclerView", 0);
            }
            if (rv == null) {
                dbg("没找到 RecyclerView");
                return;
            }
            dbg("RecyclerView=" + rv.getClass().getName()
                    + " 父=" + (rv.getParent() == null ? "null" : rv.getParent().getClass().getName()));
            Object adapter = rv.getClass().getMethod("getAdapter").invoke(rv);
            if (adapter == null) {
                dbg("adapter 为 null");
                return;
            }
            dbg("adapter=" + adapter.getClass().getName());

            // 找 adapter 里的数据源 List，并试着插入一项
            java.util.List data = null;
            Class<?> dataOwner = adapter.getClass();
            for (java.lang.reflect.Field f : dataOwner.getDeclaredFields()) {
                f.setAccessible(true);
                Object val = f.get(adapter);
                if (val instanceof java.util.List) {
                    java.util.List l = (java.util.List) val;
                    String first = l.isEmpty() ? "empty"
                            : (l.get(0) == null ? "null" : l.get(0).getClass().getName());
                    dbg("List 字段 " + f.getName() + " size=" + l.size() + " 首元素=" + first);
                    if (data == null && !l.isEmpty()) data = l;
                } else {
                    dbg("字段 " + f.getName() + " : " + f.getType().getSimpleName());
                }
            }
            if (data == null || data.isEmpty()) {
                dbg("没有可用的数据 List");
                return;
            }
            Object sample = null;
            for (Object o : data) {
                if (o != null) {
                    sample = o;
                    break;
                }
            }
            if (sample == null) return;
            Class<?> kItem = sample.getClass();
            dbg("数据元素类=" + kItem.getName());
            for (java.lang.reflect.Constructor<?> c : kItem.getDeclaredConstructors()) {
                StringBuilder sb = new StringBuilder("  构造: (");
                Class<?>[] pt = c.getParameterTypes();
                for (int i = 0; i < pt.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(pt[i].getSimpleName());
                }
                dbg(sb.append(')').toString());
            }
        } catch (Throwable t) {
            dbg("探测失败: " + t);
        }
    }

    private static void dumpViewTree(android.view.View v, int depth) {
        if (v == null || depth > 8) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < depth; i++) sb.append("  ");
        sb.append(v.getClass().getSimpleName());
        try {
            int id = v.getId();
            if (id != -1) {
                String name = v.getResources().getResourceEntryName(id);
                sb.append("#").append(name);
            }
        } catch (Throwable ignored) {
        }
        if (v instanceof android.view.ViewGroup) {
            sb.append(" (").append(((android.view.ViewGroup) v).getChildCount()).append(")");
        }
        dbg("T " + sb);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount() && i < 12; i++) {
                dumpViewTree(g.getChildAt(i), depth + 1);
            }
        }
    }

    private static android.view.View findChildByClass(android.view.View v, String cls, int depth) {
        if (v == null || depth > 12) return null;
        if (cls.equals(v.getClass().getName())) return v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.view.View r = findChildByClass(g.getChildAt(i), cls, depth + 1);
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 从 hook 回调里想办法拿到一个 View。 */
    private static View extractView(XC_MethodHook.MethodHookParam p) {
        if (p.args != null) {
            for (Object a : p.args) {
                if (a instanceof View) return (View) a;
            }
        }
        Object r = p.getResult();
        if (r instanceof View) return (View) r;
        try {
            Object self = p.thisObject;
            Object v = self.getClass().getMethod("getView").invoke(self);
            if (v instanceof View) return (View) v;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 把入口行插进一个容器：优先挂到 RecyclerView 的父容器，并保证在最上层。 */
    static void insertEntry(View v) {
        ViewGroup target = findRecyclerParent(v);

        if (target == null) {
            target = v instanceof ViewGroup && !isRecycler(v) ? (ViewGroup) v : null;
        }
        if (target == null) {
            View cur = v;
            for (int i = 0; i < 4 && cur != null; i++) {
                Object par = cur.getParent();
                if (!(par instanceof View)) break;
                if (par instanceof ViewGroup && !isRecycler(par)) {
                    target = (ViewGroup) par;
                    break;
                }
                cur = (View) par;
            }
        }
        if (target == null) {
            XposedBridge.log("[Zero] 设置入口：没找到可插入的容器");
            return;
        }
        if (target.findViewWithTag(TAG_ENTRY) != null) return;

        View entry = Panel.buildSettingEntry(target.getContext());
        entry.setTag(TAG_ENTRY);

        try {
            android.content.Context c = target.getContext();
            ViewGroup.LayoutParams lp;
            if (target instanceof android.widget.FrameLayout) {
                android.widget.FrameLayout.LayoutParams flp =
                        new android.widget.FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                // 贴在标题栏下方，视觉上等同设置列表的第一项
                flp.gravity = android.view.Gravity.TOP;
                flp.topMargin = (target.getPaddingTop() > 0 ? target.getPaddingTop() : Ui.dp(c, 28))
                        + Ui.dp(c, 56);
                flp.leftMargin = Ui.dp(c, 12);
                flp.rightMargin = Ui.dp(c, 12);
                lp = flp;
            } else {
                lp = new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            target.addView(entry, lp);
            entry.bringToFront();
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                entry.setElevation(Ui.dp(c, 12));
            }
        } catch (Throwable t1) {
            XposedBridge.log("[Zero] 设置入口插入失败: " + t1);
            return;
        }
        targetClass = target.getClass().getName();
        entryInserted = true;
        XposedBridge.log("[Zero] 设置入口已插入 -> " + targetClass);
    }

    /** 深度找第一个 RecyclerView，返回它的父容器。 */
    private static ViewGroup findRecyclerParent(View root) {
        try {
            if (!(root instanceof ViewGroup)) return null;
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                if (c == null) continue;
                if (isRecycler(c)) {
                    Object p = c.getParent();
                    if (p instanceof ViewGroup && !isRecycler(p)) return (ViewGroup) p;
                }
                ViewGroup r = findRecyclerParent(c);
                if (r != null) return r;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean isRecycler(Object o) {
        return o != null && "androidx.recyclerview.widget.RecyclerView"
                .equals(o.getClass().getName());
    }

    /** Activity 级兜底：设置页是 QPublicFragmentActivity 承载 MainSettingFragment。 */
    static void tryInsertForActivity(Activity a) {
        try {
            android.content.Intent it = a.getIntent();
            if (it == null) return;
            String fragCls = it.getStringExtra("public_fragment_class");
            if (!SETTING_FRAGMENT.equals(fragCls)) return;
            View decor = a.getWindow().getDecorView();
            if (decor instanceof ViewGroup) insertEntry(decor);
            showDiag(a);
        } catch (Throwable ignored) {
        }
    }

    /** 不用连电脑也能看到诊断：进设置页时弹一次。 */
    private static void showDiag(Activity a) {
        if (diagShown) return;
        diagShown = true;
        try {
            final String msg = "Zero：hook=" + hookCount
                    + " 插入=" + (entryInserted ? "ok" : "失败")
                    + " 容器=" + targetClass;
            final Activity act = a;
            act.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        android.widget.Toast.makeText(act, msg, android.widget.Toast.LENGTH_LONG).show();
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    /**
     * 首页右上角 + 菜单里加一项「Zero」。
     * 社区 QQ 模块的常见入口注入路径：
     *   类 com.tencent.widget.PopupMenuDialog，方法 conversationPlusBuild，
     *   args[1] 是 List<MenuItem>，args[2] 是 OnClickActionListener。
     */
    private static void hookPlusMenu(final ClassLoader cl) {
        final int ID_ZERO = 0x5A4F0001;
        try {
            Class<?> kDialog = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.widget.PopupMenuDialog", cl);
            final Class<?> kItem = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.widget.PopupMenuDialog$MenuItem", cl);
            final Class<?> kListener = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.widget.PopupMenuDialog$OnClickActionListener", cl);

            de.robv.android.xposed.XposedBridge.hookAllMethods(kDialog, "conversationPlusBuild",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            try {
                                if (p.args == null || p.args.length < 3) return;
                                Object listObj = p.args[1];
                                if (!(listObj instanceof java.util.List)) return;
                                final java.util.List list = (java.util.List) listObj;

                                for (Object o : list) {
                                    if (o == null) continue;
                                    try {
                                        if (de.robv.android.xposed.XposedHelpers
                                                .getIntField(o, "id") == ID_ZERO) return;
                                    } catch (Throwable ignored) {
                                    }
                                }

                                java.lang.reflect.Constructor<?> ctor = kItem.getConstructor(
                                        int.class, CharSequence.class, CharSequence.class, int.class);
                                Object item = ctor.newInstance(ID_ZERO, "Zero", "Zero",
                                        iconRes(p.args[0]));
                                list.add(0, item);

                                final Object original = p.args[2];
                                p.args[2] = java.lang.reflect.Proxy.newProxyInstance(cl,
                                        new Class<?>[]{kListener},
                                        new java.lang.reflect.InvocationHandler() {
                                            @Override
                                            public Object invoke(Object proxy,
                                                                 java.lang.reflect.Method m,
                                                                 Object[] a) throws Throwable {
                                                try {
                                                    if ("onClickAction".equals(m.getName())
                                                            && a != null && a.length > 0) {
                                                        int id = de.robv.android.xposed.XposedHelpers
                                                                .getIntField(a[0], "id");
                                                        if (id == ID_ZERO) {
                                                            Activity act = lastActivity();
                                                            if (act != null) Panel.showFullScreen(act);
                                                            return null;
                                                        }
                                                    }
                                                } catch (Throwable ignored) {
                                                }
                                                return original == null ? null : m.invoke(original, a);
                                            }
                                        });
                                XposedBridge.log("[Zero] 加号菜单入口已注入");
                            } catch (Throwable t) {
                                XposedBridge.log("[Zero] 加号菜单注入失败: " + t);
                            }
                        }
                    });
            XposedBridge.log("[Zero] PopupMenuDialog.conversationPlusBuild 已挂");
        } catch (Throwable t) {
            XposedBridge.log("[Zero] PopupMenuDialog 未找到: " + t);
        }
    }

    /** 一次性诊断提示，不用连电脑也能看。 */
    private static final java.util.HashSet<String> shownMsgs = new java.util.HashSet<String>();

    private static final java.util.HashSet<String> loggedOnce = new java.util.HashSet<String>();

    /** 关键路径只打一次日志，避免刷屏。 */
    static void logOnce(String key, String msg) {
        if (loggedOnce.contains(key)) return;
        loggedOnce.add(key);
        XposedBridge.log("[Zero] " + msg);
        Compatibility.observe(msg);
    }

    static void diagToast(final String msg) {
        if (msg == null || shownMsgs.contains(msg) || shownMsgs.size() > 6) return;
        shownMsgs.add(msg);
        final Activity a = lastActivity();
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    android.widget.Toast.makeText(a, msg, android.widget.Toast.LENGTH_LONG).show();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    /** 借宿主的 drawable 当图标，取不到就用 0。 */
    private static int iconRes(Object ctxObj) {
        try {
            if (ctxObj instanceof android.content.Context) {
                android.content.Context c = (android.content.Context) ctxObj;
                int id = c.getResources().getIdentifier("qui_delete_light_selector",
                        "drawable", "com.tencent.mobileqq");
                if (id != 0) return id;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /**
     * 真正把 Zero 作为一条原生设置项插进 QQ 的设置列表（不是浮层）。
     * 锚点：com.tencent.mobileqq.setting.main.NewSettingConfigProvider 里
     *       参数为 Context、返回 List 的方法（QQ 设置项列表的构建入口）。
     * 插法：从列表里已有的元素反推 ItemProcessor 类与构造签名，new 一个我们的项，
     *      再用 Proxy 实现它的点击回调（kotlin Function0）。
     */
    private static void hookSettingsNative(final ClassLoader cl) {
        // 先把两个关键类的方法签名全部打到日志里，一次看清结构，不用反复试
        dumpMethods(cl, "com.tencent.mobileqq.setting.main.MainSettingFragment");
        dumpMethods(cl, "com.tencent.mobileqq.setting.main.b");

        // 1) MainSettingFragment 里所有名字含 config 的方法
        try {
            Class<?> frag = de.robv.android.xposed.XposedHelpers.findClass(
                    "com.tencent.mobileqq.setting.main.MainSettingFragment", cl);
            for (java.lang.reflect.Method m : frag.getDeclaredMethods()) {
                if (m.getName().toLowerCase().contains("config")) {
                    de.robv.android.xposed.XposedBridge.hookAllMethods(frag, m.getName(),
                            new XC_MethodHook() {
                                @Override
                                protected void afterHookedMethod(MethodHookParam p) {
                                    informListHook(p, cl);
                                }
                            });
                    XposedBridge.log("[Zero] 挂了 MainSettingFragment#" + m.getName());
                }
            }
        } catch (Throwable t) {
            XposedBridge.log("[Zero] MainSettingFragment 方法扫描失败: " + t);
        }

        // 2) ConfigProvider 里所有「参数是 Context」的方法都挂上，回调里按返回值筛 List
        String[] candidates = {
                "com.tencent.mobileqq.setting.main.b",
                "com.tencent.mobileqq.setting.main.NewSettingConfigProvider",
                "com.tencent.mobileqq.setting.main.MainSettingConfigProvider"
        };
        for (String cn : candidates) {
            try {
                Class<?> k = de.robv.android.xposed.XposedHelpers.findClass(cn, cl);
                int hooked = 0;
                for (java.lang.reflect.Method m : k.getDeclaredMethods()) {
                    Class<?>[] pt = m.getParameterTypes();
                    if (pt.length != 1
                            || !"android.content.Context".equals(pt[0].getName())) continue;
                    de.robv.android.xposed.XposedBridge.hookAllMethods(k, m.getName(),
                            new XC_MethodHook() {
                                @Override
                                protected void afterHookedMethod(MethodHookParam p) {
                                    Object rr = p.getResult();
                                    logOnce("call_" + p.method.getName(),
                                            p.method.getDeclaringClass().getSimpleName() + "#"
                                                    + p.method.getName() + " 被调用，返回="
                                                    + (rr == null ? "null" : rr.getClass().getName()));
                                    informListHook(p, cl);
                                }
                            });
                    hooked++;
                }
                XposedBridge.log("[Zero] " + cn + " 挂了 " + hooked + " 个 Context 方法");
            } catch (Throwable t) {
                XposedBridge.log("[Zero] " + cn + " 尝试失败: " + t);
            }
        }
    }

    /** 打印一个类的全部方法签名，用来精确定位列表构建方法。 */
    private static void dumpMethods(ClassLoader cl, String className) {
        try {
            Class<?> k = de.robv.android.xposed.XposedHelpers.findClass(className, cl);
            StringBuilder sb = new StringBuilder();
            for (java.lang.reflect.Method m : k.getDeclaredMethods()) {
                sb.append(m.getName()).append('(');
                Class<?>[] pt = m.getParameterTypes();
                for (int i = 0; i < pt.length; i++) {
                    if (i > 0) sb.append(',');
                    String n = pt[i].getName();
                    int dot = n.lastIndexOf('.');
                    sb.append(dot > 0 ? n.substring(dot + 1) : n);
                }
                sb.append(")->");
                String rn = m.getReturnType().getName();
                int dot2 = rn.lastIndexOf('.');
                sb.append(dot2 > 0 ? rn.substring(dot2 + 1) : rn).append("  ");
            }
            XposedBridge.log("[Zero] " + className.substring(className.lastIndexOf('.') + 1)
                    + " 方法表: " + sb);
        } catch (Throwable t) {
            XposedBridge.log("[Zero] dump " + className + " 失败: " + t);
        }
    }

    /** 任何一个候选方法返回 List 时都试一次注入。 */
    private static void informListHook(XC_MethodHook.MethodHookParam p, ClassLoader cl) {
        try {
            Object r = p.getResult();
            if (!(r instanceof java.util.List)) return;
            java.util.List list = (java.util.List) r;
            if (list.isEmpty()) return;
            if (nativeItemInjected) return;
            XposedBridge.log("[Zero] 命中一个返回 List 的方法，size=" + list.size()
                    + "，首元素类=" + list.get(0).getClass().getName());
            injectNativeItem(p, cl);
        } catch (Throwable t) {
            XposedBridge.log("[Zero] informListHook 异常: " + t);
        }
    }

    private static boolean nativeItemInjected = false;

    @SuppressWarnings("unchecked")
    private static void injectNativeItem(XC_MethodHook.MethodHookParam p, ClassLoader cl) {
        try {
            Object r = p.getResult();
            if (!(r instanceof java.util.List)) return;
            java.util.List list = (java.util.List) r;
            if (list.isEmpty()) return;
            if (nativeItemInjected) return;

            Object ctxObj = p.args != null && p.args.length > 0 ? p.args[0] : null;
            if (!(ctxObj instanceof android.content.Context)) return;
            android.content.Context ctx = (android.content.Context) ctxObj;

            int icon = ctx.getResources().getIdentifier("qui_delete_light_selector",
                    "drawable", "com.tencent.mobileqq");

            // 从已有元素反推 ItemProcessor 的构造签名
            for (Object sample : list) {
                if (sample == null) continue;
                Class<?> kItem = sample.getClass();
                java.lang.reflect.Constructor<?> ctor = null;
                boolean withString = false;
                try {
                    ctor = kItem.getConstructor(android.content.Context.class, int.class,
                            CharSequence.class, int.class);
                } catch (Throwable ignored) {
                }
                if (ctor == null) {
                    try {
                        ctor = kItem.getConstructor(android.content.Context.class, int.class,
                                CharSequence.class, int.class, String.class);
                        withString = true;
                    } catch (Throwable ignored) {
                    }
                }
                if (ctor == null) continue;

                Object item = withString
                        ? ctor.newInstance(ctx, 0, "Zero", icon, null)
                        : ctor.newInstance(ctx, 0, "Zero", icon);

                // 点击回调：ItemProcessor 里那个 (Function0)V 的方法
                attachClick(item, kItem, cl, ctx);

                list.add(1, item);
                nativeItemInjected = true;
                XposedBridge.log("[Zero] 已插入原生设置项 (" + kItem.getName() + ")");
                diagToast("Zero：已插入原生设置项");
                return;
            }
            XposedBridge.log("[Zero] 列表里没有可复用的 ItemProcessor 构造");
        } catch (Throwable t) {
            XposedBridge.log("[Zero] 插入原生设置项失败: " + t);
        }
    }

    private static void attachClick(final Object item, Class<?> kItem, ClassLoader cl,
                                    final android.content.Context ctx) {
        try {
            for (java.lang.reflect.Method m : kItem.getMethods()) {
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length != 1) continue;
                if (!"kotlin.jvm.functions.Function0".equals(pt[0].getName())) continue;

                final Class<?> kFunc = pt[0];
                Object unit = null;
                try {
                    unit = kFunc.getClassLoader().loadClass("kotlin.Unit")
                            .getField("INSTANCE").get(null);
                } catch (Throwable ignored) {
                }
                final Object unitVal = unit;

                Object proxy = java.lang.reflect.Proxy.newProxyInstance(cl,
                        new Class<?>[]{kFunc}, new java.lang.reflect.InvocationHandler() {
                            @Override
                            public Object invoke(Object proxyObj, java.lang.reflect.Method mm,
                                                 Object[] a) throws Throwable {
                                try {
                                    if ("invoke".equals(mm.getName())) {
                                        Activity act = lastActivity();
                                        if (act != null) Panel.showFullScreen(act);
                                    }
                                } catch (Throwable ignored) {
                                }
                                return unitVal;
                            }
                        });
                m.invoke(item, proxy);
                XposedBridge.log("[Zero] 设置项点击回调已绑定");
                return;
            }
            XposedBridge.log("[Zero] 没找到 Function0 方法，项会点不动");
        } catch (Throwable t) {
            XposedBridge.log("[Zero] 绑定点击失败: " + t);
        }
    }

    private static void tryInstall(String name, String id, Runnable installer) {
        if (!Cfg.on(id)) return;
        try {
            installer.run();
            XposedBridge.log("[Zero] 已挂载: " + name);
        } catch (Throwable t) {
            XposedBridge.log("[Zero] 挂载失败: " + name + " -> " + t);
        }
    }

    private Hooks() {
    }
}

