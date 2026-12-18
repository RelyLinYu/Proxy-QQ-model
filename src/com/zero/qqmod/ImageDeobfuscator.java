package com.zero.qqmod;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/** 兼容 xiaofanqiehunxiao.com 的 Gilbert Curve 图片逆置换。 */
final class ImageDeobfuscator {
    static boolean isPicture(Object record) {
        try {
            Object raw = record.getClass().getField("elements").get(record);
            if (!(raw instanceof Iterable)) return false;
            for (Object element : (Iterable) raw) if (picOf(element) != null) return true;
        } catch (Throwable ignored) { }
        return false;
    }

    static void open(final Activity activity, final Object record, final ClassLoader cl) {
        if (activity == null || record == null) return;
        new Thread(new Runnable() { @Override public void run() {
            try {
                Object pic = firstPic(record);
                String path = picturePath(cl, pic);
                if (path == null || path.length() == 0 || !new java.io.File(path).isFile())
                    throw new java.io.FileNotFoundException("请先点开原图，等待下载完成");
                Bitmap source = BitmapFactory.decodeFile(path);
                if (source == null) throw new IllegalStateException("图片读取失败");
                final Bitmap result = decode(source);
                if (result != source) source.recycle();
                activity.runOnUiThread(new Runnable() { @Override public void run() {
                    Panel.showDeobfuscatedImage(activity, result);
                }});
            } catch (final Throwable error) {
                Hooks.dbg("图片解混淆失败: " + error);
                activity.runOnUiThread(new Runnable() { @Override public void run() {
                    android.widget.Toast.makeText(activity, "解混淆失败：" + shortMessage(error),
                            android.widget.Toast.LENGTH_SHORT).show();
                }});
            }
        }
        }, "Zero-ImageDecode").start();
    }

    private static Bitmap decode(Bitmap source) {
        int width = source.getWidth(), height = source.getHeight();
        long countLong = (long) width * height;
        if (countLong <= 0 || countLong > 8000000L || width > 4000 || height > 4000)
            throw new IllegalArgumentException("图片超过 800 万像素或单边 4000px");
        int count = (int) countLong;
        int[] curve = new int[count];
        Cursor cursor = new Cursor(curve, width);
        if (width >= height) generate(0, 0, width, 0, 0, height, cursor);
        else generate(0, 0, 0, height, width, 0, cursor);
        if (cursor.index != count) throw new IllegalStateException("曲线生成不完整");
        int[] input = new int[count], output = new int[count];
        source.getPixels(input, 0, width, 0, 0, width, height);
        int shift = (int) Math.round(((Math.sqrt(5d) - 1d) / 2d) * count) % count;
        // 网页 dec: output[curve[s]] = input[curve[(s + shift) % count]]
        for (int s = 0; s < count; s++) output[curve[s]] = input[curve[(s + shift) % count]];
        return Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888);
    }

    private static void generate(int x, int y, int ax, int ay, int bx, int by, Cursor out) {
        int w = Math.abs(ax + ay), h = Math.abs(bx + by);
        int dax = Integer.signum(ax), day = Integer.signum(ay);
        int dbx = Integer.signum(bx), dby = Integer.signum(by);
        if (h == 1) { for (int i = 0; i < w; i++) { out.add(x, y); x += dax; y += day; } return; }
        if (w == 1) { for (int i = 0; i < h; i++) { out.add(x, y); x += dbx; y += dby; } return; }
        int ax2 = ax / 2, ay2 = ay / 2, bx2 = bx / 2, by2 = by / 2;
        int w2 = Math.abs(ax2 + ay2), h2 = Math.abs(bx2 + by2);
        if (2 * w > 3 * h) {
            if ((w2 & 1) != 0 && w > 2) { ax2 += dax; ay2 += day; }
            generate(x, y, ax2, ay2, bx, by, out);
            generate(x + ax2, y + ay2, ax - ax2, ay - ay2, bx, by, out);
        } else {
            if ((h2 & 1) != 0 && h > 2) { bx2 += dbx; by2 += dby; }
            generate(x, y, bx2, by2, ax2, ay2, out);
            generate(x + bx2, y + by2, ax, ay, bx - bx2, by - by2, out);
            generate(x + (ax - dax) + (bx2 - dbx), y + (ay - day) + (by2 - dby),
                    -bx2, -by2, -(ax - ax2), -(ay - ay2), out);
        }
    }

    private static Object firstPic(Object record) throws Throwable {
        Object raw = record.getClass().getField("elements").get(record);
        for (Object element : (Iterable) raw) { Object pic = picOf(element); if (pic != null) return pic; }
        throw new IllegalArgumentException("不是图片消息");
    }
    private static Object picOf(Object element) {
        if (element == null) return null;
        try { return element.getClass().getField("picElement").get(element); }
        catch (Throwable ignored) { return null; }
    }
    private static String picturePath(ClassLoader cl, Object pic) throws Throwable {
        Class<?> route = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
        Class<?> apiType = cl.loadClass("com.tencent.qqnt.aio.gallery.api.INTGalleryApi");
        Object api = route.getMethod("api", Class.class).invoke(null, apiType);
        for (java.lang.reflect.Method method : api.getClass().getMethods())
            if ("getPicPath".equals(method.getName()) && method.getParameterTypes().length == 1)
                return String.valueOf(method.invoke(api, pic));
        throw new NoSuchMethodException("INTGalleryApi.getPicPath");
    }
    private static String shortMessage(Throwable t) {
        String text = t.getMessage();
        return text == null || text.length() == 0 ? t.getClass().getSimpleName() : text;
    }
    private static final class Cursor {
        final int[] data; final int width; int index;
        Cursor(int[] data, int width) { this.data = data; this.width = width; }
        void add(int x, int y) { data[index++] = x + y * width; }
    }
    private ImageDeobfuscator() { }
}
