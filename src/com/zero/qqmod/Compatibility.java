package com.zero.qqmod;

import android.content.Context;
import android.content.pm.PackageInfo;

/** 正式版兼容指纹、Hook 诊断和安全模式状态。 */
final class Compatibility {
    private static final java.util.LinkedHashMap<String,String> runtime = new java.util.LinkedHashMap<String,String>();
    private static boolean safeActive;

    static boolean prepare(Context context) {
        String process=android.app.Application.getProcessName();
        if(process!=null&&!context.getPackageName().equals(process)){safeActive="1".equals(Cfg.value("safe_mode_active","0"));return safeActive;}
        String fingerprint=fingerprint(context);
        String old=Cfg.value("compat_fingerprint","");
        boolean changed=!fingerprint.equals(old);
        if(changed){Cfg.setValue("compat_fingerprint",fingerprint);Cfg.setValue("compat_report","");Cfg.setValue("compat_restart_required","1");}
        boolean requested="1".equals(Cfg.value("safe_mode_next","0"));
        int failed=Cfg.valueInt("startup_incomplete_count",0);
        boolean incomplete="1".equals(Cfg.value("startup_incomplete","0"));
        if(incomplete) failed++; else failed=0;
        safeActive=requested||failed>=2;
        Cfg.setValue("safe_mode_active",safeActive?"1":"0");
        Cfg.setValue("safe_mode_next","0");
        Cfg.setValue("startup_incomplete_count",String.valueOf(failed));
        Cfg.setValue("startup_incomplete","1");
        record("环境",changed?"检测到 QQ 版本变化，正在重新建立兼容记录":"QQ 指纹与缓存一致");
        if(safeActive)record("安全模式",requested?"用户指定，本次跳过功能 Hook":"连续启动未完成，已自动跳过功能 Hook");
        return safeActive;
    }

    static void markHealthy(){Cfg.setValue("startup_incomplete","0");Cfg.setValue("startup_incomplete_count","0");}
    static boolean safeActive(){return safeActive;}
    static void finishScan(){
        if("1".equals(Cfg.value("compat_restart_required","0"))){
            Cfg.setValue("compat_restart_required","0");
            record("方法检测","检测完成；关键结果已缓存");
            final Context c=Cfg.ctx();if(c!=null)new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable(){@Override public void run(){try{android.widget.Toast.makeText(c,"方法检测完成，请重启 QQ",android.widget.Toast.LENGTH_LONG).show();}catch(Throwable ignored){}}});
        }
    }
    static void requestSafeMode(){Cfg.setValue("safe_mode_next","1");}
    static void exitSafeMode(){Cfg.setValue("safe_mode_next","0");Cfg.setValue("safe_mode_active","0");Cfg.setValue("startup_incomplete","0");Cfg.setValue("startup_incomplete_count","0");safeActive=false;}
    static boolean safeRequestedOrActive(){return safeActive||"1".equals(Cfg.value("safe_mode_active","0"))||"1".equals(Cfg.value("safe_mode_next","0"));}
    static void requestRescan(){Cfg.setValue("compat_fingerprint","");Cfg.setValue("compat_report","");}

    static synchronized void record(String key,String value){
        if(key==null||value==null)return;runtime.put(key,value);
        StringBuilder out=new StringBuilder();for(java.util.Map.Entry<String,String> e:runtime.entrySet())out.append(e.getKey()).append("：").append(e.getValue()).append('\n');
        Cfg.setValue("compat_report",out.toString().trim());
    }
    static void observe(String message){
        if(message==null)return;
        Context c=Cfg.ctx();String process=android.app.Application.getProcessName();
        if(c==null||process==null||!c.getPackageName().equals(process))return;
        if(message.contains("Hook 已安装")||message.contains("已挂载")||message.contains("安装失败")||message.contains("Hook 安装失败")||message.contains("菜单插入失败")){
            String key=message;int i=message.indexOf(':');if(i>0)key=message.substring(0,i);if(key.length()>32)key=key.substring(0,32);record(key,message);
        }
    }
    static String report(){String v=Cfg.value("compat_report","");return v.length()==0?"尚无诊断记录。重启 QQ 后再查看。":v;}
    static String fingerprint(Context c){
        try{PackageInfo p=c.getPackageManager().getPackageInfo("com.tencent.mobileqq",0),m=c.getPackageManager().getPackageInfo("com.zero.qqmod",0);return "QQ "+p.versionName+" ("+p.versionCode+") · Proxy "+m.versionName+" ("+m.versionCode+") · "+p.lastUpdateTime;}catch(Throwable e){return "未知 QQ 版本";}
    }
    private Compatibility(){}
}
