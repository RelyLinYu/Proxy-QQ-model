package com.zero.qqmod;

import android.os.Handler;
import android.os.Looper;

/** 每天 00:00 调用 QQ 原生 TroopClockInHandler；当天未执行时启动 QQ 自动补签。 */
final class AutoGroupClockIn {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final java.util.Random RANDOM=new java.util.Random();
    private static ClassLoader loader;private static Runnable task;private static long nextAt;
    static void init(ClassLoader cl){loader=cl;reschedule();fallbackIfNeeded();}
    static void fallbackNow(){fallbackIfNeeded();}
    static java.util.List<AutoFire.Group> groups(){return AutoFire.groups();}
    static java.util.LinkedHashSet<String> selected(){java.util.LinkedHashSet<String> out=new java.util.LinkedHashSet<String>();String raw=Cfg.value("auto_group_clock_groups","");if(raw.length()>0)for(String s:raw.split(","))if(s.trim().length()>0)out.add(s.trim());return out;}
    static void setSelected(java.util.Set<String> values){StringBuilder b=new StringBuilder();for(String s:values){if(b.length()>0)b.append(',');b.append(s);}Cfg.setValue("auto_group_clock_groups",b.toString());reschedule();fallbackIfNeeded();}
    static long nextAt(){return nextAt;}
    static void reschedule(){if(task!=null)MAIN.removeCallbacks(task);task=null;nextAt=0;if(loader==null||!Cfg.on("auto_group_clock")||selected().isEmpty())return;java.util.Calendar c=java.util.Calendar.getInstance();long now=System.currentTimeMillis();c.set(java.util.Calendar.HOUR_OF_DAY,0);c.set(java.util.Calendar.MINUTE,0);c.set(java.util.Calendar.SECOND,0);c.set(java.util.Calendar.MILLISECOND,0);if(c.getTimeInMillis()<=now)c.add(java.util.Calendar.DAY_OF_YEAR,1);nextAt=c.getTimeInMillis();task=new Runnable(){@Override public void run(){new Thread(new Runnable(){@Override public void run(){runAll();}},"Zero-GroupClock").start();reschedule();}};MAIN.postDelayed(task,Math.max(1,nextAt-now));}
    private static java.util.LinkedHashSet<String> doneToday(){java.util.LinkedHashSet<String> out=new java.util.LinkedHashSet<String>();String raw=Cfg.value("auto_group_clock_done_groups","");String prefix=day()+"|";if(raw.startsWith(prefix)){String body=raw.substring(prefix.length());for(String s:body.split(","))if(s.trim().length()>0)out.add(s.trim());}return out;}
    private static void fallbackIfNeeded(){if(loader==null||!Cfg.on("auto_group_clock")||selected().isEmpty())return;java.util.LinkedHashSet<String> pending=selected();pending.removeAll(doneToday());if(pending.isEmpty())return;new Thread(new Runnable(){@Override public void run(){try{Thread.sleep(3500);}catch(Throwable ignored){}runAll();}},"Zero-GroupClockFallback").start();}
    private static void saveDone(java.util.LinkedHashSet<String> done){
        StringBuilder b=new StringBuilder(day()).append('|');
        for(String group:done){if(b.charAt(b.length()-1)!='|')b.append(',');b.append(group);}
        Cfg.setValue("auto_group_clock_done_groups",b.toString());
    }
    private static synchronized void runAll(){
        if(loader==null||!Cfg.on("auto_group_clock"))return;
        try{Thread.sleep(5000L+RANDOM.nextInt(10001));}catch(InterruptedException e){Thread.currentThread().interrupt();return;}
        java.util.LinkedHashSet<String> chosen=selected(),done=doneToday();int total=chosen.size(),ok=0,attempted=0;
        for(String group:chosen){
            if(done.contains(group)){ok++;continue;}
            if(!Cfg.on("auto_group_clock"))break;
            try{clockIn(group);done.add(group);ok++;saveDone(done);}catch(Throwable t){Hooks.dbg("群打卡失败 "+group+": "+t);}
            attempted++;
            if(attempted<chosen.size()&&Cfg.on("auto_group_clock")){
                long gap=5000L+RANDOM.nextInt(25001);android.util.Log.i("Zero","自动群打卡随机等待 "+gap+"ms");
                try{Thread.sleep(gap);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}
            }
        }
        saveDone(done);if(total>0&&ok==total)Cfg.setValue("auto_group_clock_done",day());Cfg.setValue("auto_group_clock_state","已签到 "+ok+"/"+total+" 个群");
    }
    private static String day(){return new java.text.SimpleDateFormat("yyyyMMdd",java.util.Locale.getDefault()).format(new java.util.Date());}
    private static void clockIn(String group)throws Throwable{Object runtime=runtime();Class<?> handlerClass=loader.loadClass("com.tencent.mobileqq.troop.clockin.handler.TroopClockInHandler");Object handler=null;for(java.lang.reflect.Method m:runtime.getClass().getMethods())if("getBusinessHandler".equals(m.getName())&&m.getParameterTypes().length==1){try{handler=m.invoke(runtime,handlerClass.getName());if(handler!=null)break;}catch(Throwable ignored){}}if(handler==null)throw new IllegalStateException("TroopClockInHandler unavailable");String self=currentUin(runtime);for(java.lang.reflect.Method m:handlerClass.getDeclaredMethods()){Class<?>[] p=m.getParameterTypes();if(m.getReturnType()==Void.TYPE&&p.length==2&&p[0]==String.class&&p[1]==String.class){m.setAccessible(true);m.invoke(handler,group,self);return;}}throw new NoSuchMethodException("clockIn(String,String)");}
    private static Object runtime()throws Throwable{Object mobile=loader.loadClass("mqq.app.MobileQQ").getMethod("getMobileQQ").invoke(null);return mobile.getClass().getMethod("peekAppRuntime").invoke(mobile);}
    private static String currentUin(Object runtime)throws Throwable{for(String n:new String[]{"getCurrentAccountUin","getAccount"})try{return String.valueOf(MediaFeatures.callNamed(runtime,n));}catch(Throwable ignored){}return "";}
    private AutoGroupClockIn(){}
}
