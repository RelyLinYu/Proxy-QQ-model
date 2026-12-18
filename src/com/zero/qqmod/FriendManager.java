package com.zero.qqmod;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** QQ 好友服务的薄封装，列表读取和删除均在宿主进程完成。 */
final class FriendManager {
    static final class Item {
        final String uin, uid, nick, remark; boolean selected;
        Item(String uin,String uid,String nick,String remark){this.uin=uin;this.uid=uid;this.nick=nick;this.remark=remark;}
        String name(){return remark!=null&&remark.length()>0?remark:(nick!=null&&nick.length()>0?nick:uin);}
    }
    interface Loaded { void done(List<Item> items,String error); }
    interface Deleted { void done(int ok,int failed); }

    static void load(final ClassLoader cl,final Loaded callback){new Thread(new Runnable(){@Override public void run(){
        final ArrayList<Item> out=new ArrayList<Item>();String error=null;
        try{Object api=qroute(cl,cl.loadClass("com.tencent.qqnt.ntrelation.friendsinfo.api.IFriendsInfoService"));
            Object all=MediaFeatures.callNamed(api,"getAllFriend","");
            if(all instanceof Iterable)for(Object raw:(Iterable)all)try{
                String[] part=String.valueOf(raw).split(" ");if(part.length<5)continue;String uin=part[2],uid=part[4];
                String nick=String.valueOf(MediaFeatures.callNamed(api,"getNickWithUid",uid,""));
                String remark=String.valueOf(MediaFeatures.callNamed(api,"getRemarkWithUid",uid,""));
                if("null".equals(nick))nick="";if("null".equals(remark))remark="";out.add(new Item(uin,uid,nick,remark));
            }catch(Throwable ignored){}
        }catch(Throwable t){error=t.getMessage();}
        final String e=error;new Handler(Looper.getMainLooper()).post(new Runnable(){@Override public void run(){callback.done(out,e);}});
    }}).start();}

    static void delete(final ClassLoader cl,final List<Item> targets,final Deleted callback){new Thread(new Runnable(){@Override public void run(){int ok=0,fail=0;
        try{Object runtime=runtime(cl);Class<?> serviceClass=cl.loadClass("com.tencent.mobileqq.addfriend.api.IDelFriendService");
            Object service=runtime.getClass().getMethod("getRuntimeService",Class.class,String.class).invoke(runtime,serviceClass,"");
            Method del=null;for(Method m:service.getClass().getMethods())if("delFriend".equals(m.getName())&&m.getParameterTypes().length==4){del=m;break;}
            if(del==null)throw new NoSuchMethodException("delFriend");
            for(Item item:targets){try{del.invoke(service,"FriendsManager_deleteFriend",item.uin,(byte)0,0);ok++;}catch(Throwable t){fail++;}try{Thread.sleep(500);}catch(InterruptedException ignored){}}
        }catch(Throwable t){fail+=targets.size()-ok;}final int a=ok,b=fail;new Handler(Looper.getMainLooper()).post(new Runnable(){@Override public void run(){callback.done(a,b);}});
    }}).start();}
    private static Object qroute(ClassLoader cl,Class<?> api)throws Throwable{Class<?> q=cl.loadClass("com.tencent.mobileqq.qroute.QRoute");return q.getMethod("api",Class.class).invoke(null,api);}
    private static Object runtime(ClassLoader cl)throws Throwable{Object m=cl.loadClass("mqq.app.MobileQQ").getMethod("getMobileQQ").invoke(null);return m.getClass().getMethod("peekAppRuntime").invoke(m);}
    private FriendManager(){}
}
