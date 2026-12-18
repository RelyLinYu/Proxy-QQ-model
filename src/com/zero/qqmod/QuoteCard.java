package com.zero.qqmod;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 将群文本消息绘制成可保存、分享的横版发言记录卡。 */
public final class QuoteCard {
    public static void create(final Activity activity, final Object record) {
        if (activity == null || record == null) return;
        android.widget.Toast.makeText(activity, "正在生成发言记录…",
                android.widget.Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final Data data = readData(activity, record);
                    final Bitmap avatar = downloadAvatar(data.uin);
                    final Bitmap card = draw(data, avatar);
                    activity.runOnUiThread(new Runnable() {
                        @Override public void run() { Panel.showQuoteCard(activity, card); }
                    });
                } catch (final Throwable t) {
                    Hooks.dbg("发言记录生成失败: " + t);
                    activity.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            android.widget.Toast.makeText(activity, "生成失败："
                                    + t.getClass().getSimpleName(),
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        }, "Zero-QuoteCard").start();
    }

    private static Data readData(Activity activity, Object record) throws Throwable {
        Data d = new Data();
        d.text = joinTexts(record);
        if (d.text.length() == 0) throw new IllegalArgumentException("不是文本消息");
        d.uin = longField(record, "senderUin", 0L);
        d.nick = resolveGroupMemberName(activity, record);
        if (d.nick.length() == 0) d.nick = firstString(record, "sendNickName",
                "senderNickName", "senderNick", "nickName", "memberName",
                "remarkName", "cardName", "displayName", "sendMemberName");
        if (d.nick.length() == 0 || d.nick.matches("\\d{5,}")) d.nick = "群成员";
        long seconds = longField(record, "msgTime", System.currentTimeMillis() / 1000L);
        d.time = new SimpleDateFormat("yyyy.MM.dd  ·  HH:mm", Locale.CHINA)
                .format(new Date(seconds * 1000L));
        d.group = Hooks.currentGroupName();
        if (d.group.length() == 0) d.group = visibleGroupName(activity);
        if (d.group.length() == 0) {
            d.group = "群聊";
        }
        return d;
    }

    /** 按消息自身的群号与发送者 UIN 查询 QQ 群成员仓库，避免从可见列表猜昵称。 */
    private static String resolveGroupMemberName(Activity activity, Object record) {
        try {
            long group = longField(record, "peerUin", 0L);
            long sender = longField(record, "senderUin", 0L);
            if (group <= 0 || sender <= 0) return "";
            ClassLoader cl = activity.getClassLoader();
            Class<?> qroute = cl.loadClass("com.tencent.mobileqq.qroute.QRoute");
            Class<?> apiClass = cl.loadClass(
                    "com.tencent.qqnt.troopmemberlist.ITroopMemberListRepoApi");
            Object api = qroute.getMethod("api", Class.class).invoke(null, apiClass);
            Object member = null;
            for (java.lang.reflect.Method method : apiClass.getMethods()) {
                if (!"getTroopMemberInfoSync".equals(method.getName())
                        || method.getParameterTypes().length != 4) continue;
                member = method.invoke(api, String.valueOf(group), String.valueOf(sender),
                        null, "ZeroQuoteCard");
                break;
            }
            if (member == null) return "";
            // 与 QQ 自己的群成员显示顺序一致：群名片优先，其次综合展示名和好友昵称。
            String name = firstString(member, "troopnick");
            if (name.length() == 0) {
                try {
                    Object nickInfo = member.getClass().getField("nickInfo").get(member);
                    if (nickInfo != null) {
                        Object value = nickInfo.getClass().getMethod("getShowName").invoke(nickInfo);
                        if (value != null) name = String.valueOf(value).trim();
                    }
                } catch (Throwable ignored) { }
            }
            if (name.length() == 0) name = firstString(member, "autoremark", "friendnick");
            if (name.matches("\\d{5,}")) return "";
            return name;
        } catch (Throwable t) {
            Hooks.dbg("发言记录群昵称查询失败: " + t);
            return "";
        }
    }

    private static String joinTexts(Object record) {
        StringBuilder out = new StringBuilder();
        try {
            Object raw = record.getClass().getField("elements").get(record);
            if (!(raw instanceof List)) return "";
            for (Object element : (List) raw) {
                if (element == null) continue;
                Object text = element.getClass().getField("textElement").get(element);
                if (text == null) continue;
                Object value = text.getClass().getField("content").get(text);
                if (value != null) out.append(String.valueOf(value));
            }
        } catch (Throwable ignored) { }
        return out.toString().trim();
    }

    private static String visibleGroupName(Activity activity) {
        // 群名只可能出现在聊天页顶部。遍历全页面会误取消息正文中的“小程序”等字样。
        final ArrayList<TitleCandidate> candidates = new ArrayList<TitleCandidate>();
        collectTitleTexts(activity.getWindow().getDecorView(), candidates);
        TitleCandidate best = null;
        for (TitleCandidate item : candidates) {
            String s = item.text == null ? "" : item.text.trim();
            if (s.length() < 2 || s.length() > 60) continue;
            if (item.y < 35 || item.y > 260) continue;
            if (s.matches(".*\\d{2}:\\d{2}.*") || "消息".equals(s)
                    || "发送".equals(s) || "返回".equals(s)) continue;
            // QQ 群标题通常形如“群名(1792)”，优先级最高。
            int score = s.matches(".*[（(]\\d+[）)]$") ? 1000 : 0;
            score += Math.max(0, 260 - item.y);
            score += Math.min(80, item.width / 4);
            item.score = score;
            if (best == null || item.score > best.score) best = item;
        }
        if (best == null) return "";
        return best.text.trim().replaceFirst("\\s*[（(]\\d+[）)]\\s*$", "");
    }

    private static void collectTitleTexts(android.view.View view, List<TitleCandidate> result) {
        if (view instanceof android.widget.TextView && view.getVisibility() == android.view.View.VISIBLE) {
            CharSequence text = ((android.widget.TextView) view).getText();
            if (text != null && text.length() > 0) {
                int[] location = new int[2];
                view.getLocationOnScreen(location);
                result.add(new TitleCandidate(text.toString(), location[1], view.getWidth()));
            }
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                collectTitleTexts(group.getChildAt(i), result);
        }
    }

    private static Bitmap downloadAvatar(long uin) {
        if (uin <= 0) return null;
        HttpURLConnection connection = null;
        try {
            URL url = new URL("https://q1.qlogo.cn/g?b=qq&nk=" + uin + "&s=640");
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(4500);
            connection.setReadTimeout(6500);
            connection.setInstanceFollowRedirects(true);
            InputStream input = connection.getInputStream();
            Bitmap result = BitmapFactory.decodeStream(input);
            input.close();
            return result;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static Bitmap draw(Data d, Bitmap avatar) {
        final int width = 1280, height = 720;
        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        int base = avatar == null ? 0xFF5D6685 : dominant(avatar);
        int accent = avatar == null ? 0xFF99B8FF : accent(avatar);
        int ink = mix(base, 0xFF090C14, .74f);

        // 头像主题色背景：低分辨率放大形成自然色块，再叠加多层环境光。
        if (avatar != null) {
            Bitmap haze = Bitmap.createScaledBitmap(avatar, 22, 22, true);
            drawCover(canvas, haze, new Rect(0, 0, width, height), paint);
            haze.recycle();
        } else canvas.drawColor(ink);
        paint.setShader(new LinearGradient(0, 0, width, height,
                new int[]{withAlpha(ink, 206), withAlpha(mix(base, ink, .58f), 220),
                        withAlpha(0xFF080B12, 238)}, new float[]{0f, .48f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(new RadialGradient(180, 110, 500,
                new int[]{withAlpha(accent, 125), withAlpha(base, 36), 0x00000000},
                new float[]{0f, .52f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, 760, 650, paint);
        paint.setShader(new RadialGradient(1150, 660, 560,
                new int[]{withAlpha(mix(accent, base, .55f), 88), 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(560, 120, width, height, paint);
        paint.setShader(null);

        // 外框和玻璃主体。
        RectF frame = new RectF(42, 36, 1238, 684);
        paint.setColor(0x1CFFFFFF); canvas.drawRoundRect(frame, 46, 46, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2f); paint.setColor(0x42FFFFFF);
        canvas.drawRoundRect(frame, 46, 46, paint); paint.setStyle(Paint.Style.FILL);
        RectF glass = new RectF(66, 60, 1214, 660);
        paint.setColor(withAlpha(0xFF0D111C, 150)); canvas.drawRoundRect(glass, 34, 34, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.5f); paint.setColor(0x32FFFFFF);
        canvas.drawRoundRect(glass, 34, 34, paint); paint.setStyle(Paint.Style.FILL);

        // 左上头像：圆角方形、柔光边框和在线状态点。
        RectF avatarShadow = new RectF(99, 91, 291, 283);
        paint.setColor(withAlpha(accent, 64)); canvas.drawRoundRect(avatarShadow, 48, 48, paint);
        RectF avatarRect = new RectF(107, 99, 283, 275);
        // 背景和柔光大量复用半透明 Paint。头像必须使用全新的不透明画笔，
        // 否则会继承上一层环境光的 alpha，看起来像蒙了一层主题色。
        if (avatar != null) drawRoundedCover(canvas, avatar, avatarRect, 42,
                new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        else { paint.setColor(mix(base, 0xFFFFFFFF, .18f)); canvas.drawRoundRect(avatarRect, 42, 42, paint); }
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(3f); paint.setColor(0x70FFFFFF);
        canvas.drawRoundRect(avatarRect, 42, 42, paint); paint.setStyle(Paint.Style.FILL);
        paint.setColor(mix(accent, 0xFFFFFFFF, .18f)); canvas.drawCircle(268, 260, 14, paint);
        paint.setColor(0xFF0D111C); canvas.drawCircle(268, 260, 6, paint);

        // 身份信息区。
        paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        paint.setTextSize(42); paint.setColor(Color.WHITE);
        canvas.drawText(ellipsize(d.nick, 440, paint), 323, 142, paint);
        paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
        paint.setTextSize(25); paint.setColor(0xC8D8DBE8);
        canvas.drawText(ellipsize(d.group, 520, paint), 323, 186, paint);
        paint.setTextSize(22); paint.setColor(0x9CBFC4D4);
        canvas.drawText(d.time, 323, 225, paint);

        // 右上品牌章。
        RectF badge = new RectF(1010, 95, 1167, 142);
        paint.setColor(withAlpha(accent, 48)); canvas.drawRoundRect(badge, 24, 24, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.5f); paint.setColor(withAlpha(accent, 125));
        canvas.drawRoundRect(badge, 24, 24, paint); paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        paint.setTextSize(20); paint.setColor(mix(accent, 0xFFFFFFFF, .38f));
        canvas.drawText("QUOTE / 记录", 1035, 126, paint);

        // 正文区域，细亮条代替旧版大标题，让内容成为视觉中心。
        paint.setColor(mix(accent, 0xFFFFFFFF, .22f));
        canvas.drawRoundRect(new RectF(107, 325, 113, 578), 3, 3, paint);
        paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        paint.setTextSize(25); paint.setColor(mix(accent, 0xFFFFFFFF, .30f));
        canvas.drawText(">>> 发言记录", 137, 346, paint);
        paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
        paint.setTextSize(48); paint.setColor(0xFFF7F8FC);
        drawEllipsized(canvas, d.text, 137, 414, 1000, 62, 3, paint);

        // 底部细节：编号取发送者 QQ 尾号，不展示完整隐私信息。
        paint.setColor(0x22FFFFFF); canvas.drawRoundRect(new RectF(107, 600, 1170, 602), 1, 1, paint);
        paint.setTextSize(20); paint.setColor(0x80D7DAE5);
        String tail = String.valueOf(d.uin); if (tail.length() > 4) tail = tail.substring(tail.length() - 4);
        canvas.drawText("ARCHIVED SPEECH  ·  #" + tail, 107, 631, paint);
        paint.setTextAlign(Paint.Align.RIGHT); paint.setColor(0x6FFFFFFF);
        canvas.drawText("ZERO", 1170, 631, paint); paint.setTextAlign(Paint.Align.LEFT);
        return output;
    }

    private static void drawRoundedCover(Canvas canvas, Bitmap bitmap, RectF dst, float radius, Paint paint) {
        int save = canvas.saveLayer(dst, null);
        Path path = new Path(); path.addRoundRect(dst, radius, radius, Path.Direction.CW);
        canvas.clipPath(path);
        drawCover(canvas, bitmap, new Rect((int) dst.left, (int) dst.top,
                (int) dst.right, (int) dst.bottom), paint);
        canvas.restoreToCount(save);
    }

    private static String ellipsize(String text, float width, Paint paint) {
        if (text == null) return "";
        if (paint.measureText(text) <= width) return text;
        String value = text;
        while (value.length() > 0 && paint.measureText(value + "…") > width)
            value = value.substring(0, value.length() - 1);
        return value + "…";
    }
    private static float drawEllipsized(Canvas c, String text, float x, float y, float maxWidth,
                                         float lineHeight, int maxLines, Paint p) {
        text = text.replace('\n', ' ').replace('\r', ' ').trim();
        int start = 0; float baseline = y;
        for (int line = 0; line < maxLines && start < text.length(); line++) {
            int count = p.breakText(text, start, text.length(), true, maxWidth, null);
            if (count <= 0) break;
            int end = start + count;
            boolean last = line == maxLines - 1 && end < text.length();
            String draw = text.substring(start, end).trim();
            if (last) {
                while (draw.length() > 0 && p.measureText(draw + "…") > maxWidth)
                    draw = draw.substring(0, draw.length() - 1);
                draw += "…";
            }
            c.drawText(draw, x, baseline, p);
            baseline += lineHeight; start = end;
            if (last) break;
        }
        return baseline;
    }

    private static void drawCover(Canvas c, Bitmap b, Rect dst, Paint p) {
        float scale = Math.max(dst.width() / (float) b.getWidth(), dst.height() / (float) b.getHeight());
        int sw = Math.round(dst.width() / scale), sh = Math.round(dst.height() / scale);
        int sx = Math.max(0, (b.getWidth() - sw) / 2), sy = Math.max(0, (b.getHeight() - sh) / 2);
        c.drawBitmap(b, new Rect(sx, sy, Math.min(b.getWidth(), sx + sw),
                Math.min(b.getHeight(), sy + sh)), dst, p);
    }

    private static int dominant(Bitmap b) {
        long r = 0, g = 0, bl = 0, n = 0;
        for (int y = 0; y < b.getHeight(); y += Math.max(1, b.getHeight() / 24))
            for (int x = 0; x < b.getWidth(); x += Math.max(1, b.getWidth() / 24)) {
                int c = b.getPixel(x, y); r += Color.red(c); g += Color.green(c); bl += Color.blue(c); n++;
            }
        return n == 0 ? 0xFF846278 : Color.rgb((int)(r/n), (int)(g/n), (int)(bl/n));
    }

    private static int accent(Bitmap b) {
        int best = 0xFFC47791; float bestScore = -1f;
        int stepX = Math.max(1, b.getWidth() / 30), stepY = Math.max(1, b.getHeight() / 30);
        for (int y = 0; y < b.getHeight(); y += stepY)
            for (int x = 0; x < b.getWidth(); x += stepX) {
                int c = b.getPixel(x, y);
                float max = Math.max(Color.red(c), Math.max(Color.green(c), Color.blue(c)));
                float min = Math.min(Color.red(c), Math.min(Color.green(c), Color.blue(c)));
                float score = (max - min) * .8f + max * .2f;
                if (score > bestScore && max > 70) { bestScore = score; best = c; }
            }
        return Color.rgb(Color.red(best), Color.green(best), Color.blue(best));
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int mix(int a, int b, float amount) {
        return Color.rgb((int)(Color.red(a)*(1-amount)+Color.red(b)*amount),
                (int)(Color.green(a)*(1-amount)+Color.green(b)*amount),
                (int)(Color.blue(a)*(1-amount)+Color.blue(b)*amount));
    }
    private static long longField(Object o, String name, long def) {
        try { return o.getClass().getField(name).getLong(o); } catch (Throwable ignored) { return def; }
    }
    private static String firstString(Object o, String... names) {
        for (String name : names) try {
            Object value = o.getClass().getField(name).get(o);
            if (value != null && String.valueOf(value).trim().length() > 0) return String.valueOf(value).trim();
        } catch (Throwable ignored) { }
        return "";
    }
    private static final class TitleCandidate {
        final String text; final int y; final int width; int score;
        TitleCandidate(String text, int y, int width) {
            this.text = text; this.y = y; this.width = width;
        }
    }
    private static final class Data { String text, nick, time, group; long uin; }
    private QuoteCard() { }
}
