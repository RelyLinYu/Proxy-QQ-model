package com.zero.qqmod;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** 使用 QQ 包内的完整相册页选取预览图，避免系统的“离开 QQ”确认。 */
final class HostImagePicker {
    private static final int REQUEST=0x5A31;
    private static volatile String pendingKey;
    private static volatile boolean installed;
    static synchronized void install(){if(installed)return;installed=true;try{XposedBridge.hookAllMethods(android.app.Instrumentation.class,"callActivityOnActivityResult",new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){if(p.args==null||p.args.length<4||!(p.args[0] instanceof Activity))return;int request=((Integer)p.args[1]).intValue(),result=((Integer)p.args[2]).intValue();Intent data=p.args[3] instanceof Intent?(Intent)p.args[3]:null;if(request!=REQUEST||pendingKey==null)return;final Activity a=(Activity)p.args[0];final String key=pendingKey;pendingKey=null;if(result!=Activity.RESULT_OK||data==null)return;final Object source=findSource(data);if(source==null){Toast.makeText(a,"未读取到所选图片",Toast.LENGTH_SHORT).show();return;}new Thread(new Runnable(){@Override public void run(){try{final String value=read(a,source,key);Cfg.setValue(key,value);a.runOnUiThread(new Runnable(){@Override public void run(){Toast.makeText(a,"预览图已选择",Toast.LENGTH_SHORT).show();}});}catch(final Throwable e){Hooks.dbg("QQ 相册图片读取失败: "+e);a.runOnUiThread(new Runnable(){@Override public void run(){Toast.makeText(a,"图片读取失败",Toast.LENGTH_SHORT).show();}});}}},"Zero-QQAlbumRead").start();}});}catch(Throwable t){Hooks.dbg("QQ 相册结果 Hook 失败: "+t);}}
    static void pick(Activity a,String key){if(a==null||a.isFinishing())return;install();pendingKey=key;try{Intent i=new Intent("com.tencent.mobileqq.action.takephoto");i.setComponent(new ComponentName("com.tencent.mobileqq","com.tencent.mobileqq.activity.photo.album.NewPhotoListActivity"));i.addCategory(Intent.CATEGORY_DEFAULT);i.putExtra("PhotoConst.MAXUM_SELECTED_NUM",1);i.putExtra("PhotoConst.IS_SINGLE_MODE",true);i.putExtra("PhotoConst.SINGLE_PHOTO",true);i.putExtra("PhotoConst.SHOULD_SEND_RAW_PHOTO",true);i.putExtra("PhotoConst.MY_UIN",currentUin());i.putExtra("PhotoConst.INIT_ACTIVITY_PACKAGE_NAME",a.getPackageName());i.putExtra("PhotoConst.INIT_ACTIVITY_CLASS_NAME",a.getClass().getName());i.putExtra("PhotoConst.BACK_TO_INIT_CLASS",true);i.putExtra("PhotoConst.DEST_ACTIVITY_PACKAGE_NAME",a.getPackageName());i.putExtra("PhotoConst.DEST_ACTIVITY_CLASS_NAME",a.getClass().getName());i.putExtra("KEY_PHOTO_LIST_CLASS_NAME","com.tencent.mobileqq.activity.photo.albumlogicImp.PhotoListCustomizationAIO");i.putExtra("KEY_PHOTO_PREVIEW_CLASS_NAME","com.tencent.mobileqq.activity.photo.albumlogicImp.PhotoPreviewCustomizationAIO");a.startActivityForResult(i,REQUEST);}catch(Throwable t){pendingKey=null;Hooks.dbg("打开 QQ 相册失败: "+t);Toast.makeText(a,"QQ 相册打开失败",Toast.LENGTH_SHORT).show();}}
    private static Object findSource(Intent d){Uri uri=d.getData();if(uri!=null)return uri;String one=d.getStringExtra("PhotoConst.SINGLE_PHOTO_PATH");if(one!=null&&one.length()>0)return one;ArrayList<String> paths=d.getStringArrayListExtra("PhotoConst.PHOTO_PATHS");if(paths!=null&&!paths.isEmpty())return paths.get(0);if(d.getClipData()!=null&&d.getClipData().getItemCount()>0)return d.getClipData().getItemAt(0).getUri();return null;}
    private static String currentUin(){try{Object m=Class.forName("mqq.app.MobileQQ",false,Cfg.ctx().getClassLoader()).getMethod("getMobileQQ").invoke(null);Object r=m.getClass().getMethod("peekAppRuntime").invoke(m);for(String n:new String[]{"getCurrentAccountUin","getAccount"})try{return String.valueOf(MediaFeatures.callNamed(r,n));}catch(Throwable ignored){}}catch(Throwable ignored){}return "";}
    private static String read(Activity a,Object source,String key)throws Exception{InputStream in=source instanceof Uri?a.getContentResolver().openInputStream((Uri)source):new FileInputStream(new File(String.valueOf(source)));Bitmap bitmap;try{bitmap=BitmapFactory.decodeStream(in);}finally{if(in!=null)in.close();}if(bitmap==null)throw new IllegalArgumentException("decode null");float scale=Math.min(1f,1200f/Math.max(bitmap.getWidth(),bitmap.getHeight()));Bitmap out=scale<1f?Bitmap.createScaledBitmap(bitmap,Math.max(1,Math.round(bitmap.getWidth()*scale)),Math.max(1,Math.round(bitmap.getHeight()*scale)),true):bitmap;ByteArrayOutputStream bytes=new ByteArrayOutputStream();out.compress(Bitmap.CompressFormat.JPEG,90,bytes);if(out!=bitmap)out.recycle();bitmap.recycle();return Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP);}
    private HostImagePicker(){}
}
