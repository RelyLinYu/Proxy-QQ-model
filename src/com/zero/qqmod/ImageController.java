package com.zero.qqmod;

import android.app.Activity;
import android.text.Editable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 把 QQ 已组装的图片暂存为输入框令牌，发送令牌时恢复图片并修改展示尺寸。 */
public final class ImageController {
    private static final Pattern TOKEN = Pattern.compile("<图片:([a-z0-9]+):px=(\\d{1,7})>", Pattern.CASE_INSENSITIVE);
    private static final Map<String, Object> PICTURES = new ConcurrentHashMap<String, Object>();
    public static boolean beforeSend(List elements) {
        if (!Cfg.on("image_controller") || elements == null || elements.isEmpty())
            return false;
        // QQ 从相册选图时，会把输入框里已有的文字/图片代码与新图片一起提交。
        // 必须先截获本次新增图片；若先解析旧代码，就会把这次操作误认为正式发送。
        ArrayList<Object> pics = new ArrayList<Object>();
        for (Object element : elements) if (picOf(element) != null) pics.add(element);
        if (pics.isEmpty()) return restoreTokens(elements);
        // 固定尺寸下可选择直接发送：只改 QQ 已组装好的图片元素，不生成输入框代码。
        // 三个条件缺一不可，子配置绝不能绕过图片控制器主开关。
        boolean fixedEnabled = "1".equals(Cfg.value("image_controller_fixed", "0"));
        boolean directEnabled = fixedEnabled
                && "1".equals(Cfg.value("image_controller_direct", "0"));
        if (directEnabled) {
            int px = Cfg.valueInt("image_controller_px", 240);
            for (Object element : pics) resize(picOf(element), px);
            return false;
        }
        // 多选消息的“截图转发”同样会经过图片发送入口，但它所在页面没有
        // 聊天输入框。此时必须交还 QQ 原生流程，不能当作相册选图截获。
        final Activity activity = Hooks.lastActivity();
        if (activity == null || activity.getWindow() == null
                || !(activity.getWindow().getDecorView() instanceof ViewGroup)
                || findInput((ViewGroup) activity.getWindow().getDecorView()) == null) return false;
        final String submittedText = collectSubmittedText(elements);
        final StringBuilder codes = new StringBuilder();
        int fixed = Cfg.valueInt("image_controller_px", 240);
        boolean useFixed = fixedEnabled;
        for (Object element : pics) {
            String id = Long.toString(System.nanoTime(), 36);
            PICTURES.put(id, element);
            int px = useFixed ? fixed : longestSide(picOf(element));
            if (px <= 0) px = fixed;
            if (codes.length() > 0) codes.append(' ');
            codes.append("<图片:").append(id).append(":px=").append(px).append('>');
        }
        if (activity != null) activity.runOnUiThread(new Runnable() {
            @Override public void run() { restoreDraft(activity, submittedText, codes.toString()); }
        });
        return true;
    }

    /**
     * 相册发送入口会先把输入框清空，再把“原文字 + 新图片”交给 sendMsg。
     * 从这批待发送元素取回文字，避免插入图片代码时覆盖原草稿。
     */
    private static String collectSubmittedText(List elements) {
        StringBuilder result = new StringBuilder();
        for (Object element : elements) {
            Object text = member(element, "textElement", "getTextElement");
            Object content = member(text, "content", "getContent");
            if (content != null) result.append(String.valueOf(content));
        }
        return result.toString();
    }

    /** 允许图片代码与普通文字、@、引用等元素共存。 */
    private static boolean restoreTokens(List elements) {
        ArrayList<Object> output = new ArrayList<Object>();
        ArrayList<String> consumed = new ArrayList<String>();
        boolean found = false;
        for (Object original : new ArrayList<Object>(elements)) {
            Object textElement = member(original, "textElement", "getTextElement");
            Object contentValue = member(textElement, "content", "getContent");
            if (contentValue == null) {
                output.add(original);
                continue;
            }
            String content = String.valueOf(contentValue);
            Matcher matcher = TOKEN.matcher(content);
            ArrayList<Object> ordered = new ArrayList<Object>();
            int cursor = 0;
            boolean elementFound = false;
            while (matcher.find()) {
                String id = matcher.group(1).toLowerCase(Locale.ROOT);
                Object picture = PICTURES.get(id);
                // 已失效或被手改的编号保持原文，避免静默吞掉用户内容。
                if (picture == null) continue;
                String before = content.substring(cursor, matcher.start());
                Object textPart = buildPlainTextLike(original, textElement, before);
                if (textPart != null) ordered.add(textPart);
                resize(picOf(picture), Integer.parseInt(matcher.group(2)));
                ordered.add(picture);
                consumed.add(id);
                found = true;
                elementFound = true;
                cursor = matcher.end();
            }
            if (!elementFound) {
                output.add(original);
                continue;
            }
            Object tail = buildPlainTextLike(original, textElement, content.substring(cursor));
            if (tail != null) ordered.add(tail);
            output.addAll(ordered);
        }
        if (!found) return false;
        elements.clear();
        elements.addAll(output);
        for (String id : consumed) PICTURES.remove(id);
        return false;
    }

    /** 按原 MsgElement 类型构造普通文本段，使文字与图片严格按代码位置交替。 */
    private static Object buildPlainTextLike(Object originalElement, Object originalText, String content) {
        if (content == null || content.length() == 0) return null;
        try {
            Object text = originalText.getClass().getDeclaredConstructor().newInstance();
            setMember(text, "content", content);
            // 普通文本段不能继承原 @ 信息，否则 QQ 会把每一段都识别成艾特。
            setNumber(text, 0, "atType");
            Object element = originalElement.getClass().getDeclaredConstructor().newInstance();
            setNumber(element, 1, "elementType");
            setMember(element, "textElement", text);
            return element;
        } catch (Throwable error) {
            Hooks.dbg("图片代码文字分段构造失败: " + error);
            return null;
        }
    }

    private static Object picOf(Object element) {
        return member(element, "picElement", "getPicElement");
    }

    private static Object member(Object target, String fieldName, String getter) {
        if (target == null) return null;
        try {
            Field field;
            try { field = target.getClass().getField(fieldName); }
            catch (Throwable e) { field = target.getClass().getDeclaredField(fieldName); field.setAccessible(true); }
            return field.get(target);
        } catch (Throwable ignored) {
            try { Method method = target.getClass().getMethod(getter); return method.invoke(target); }
            catch (Throwable ignoredAgain) { return null; }
        }
    }

    private static void setMember(Object target, String name, Object value) {
        if (target == null) return;
        try {
            Field field;
            try { field = target.getClass().getField(name); }
            catch (Throwable e) { field = target.getClass().getDeclaredField(name); field.setAccessible(true); }
            field.set(target, value);
        } catch (Throwable ignored) {
            try {
                Method method = target.getClass().getMethod("set"
                        + Character.toUpperCase(name.charAt(0)) + name.substring(1), value.getClass());
                method.invoke(target, value);
            } catch (Throwable ignoredAgain) { }
        }
    }

    private static int longestSide(Object pic) {
        return Math.max(number(pic, "picWidth", "width"), number(pic, "picHeight", "height"));
    }

    private static int number(Object target, String... names) {
        if (target == null) return 0;
        for (String name : names) try {
            Field field;
            try { field = target.getClass().getField(name); }
            catch (Throwable e) { field = target.getClass().getDeclaredField(name); field.setAccessible(true); }
            Object value = field.get(target);
            if (value instanceof Number) return ((Number) value).intValue();
        } catch (Throwable ignored) { }
        return 0;
    }

    private static void resize(Object pic, int px) {
        if (pic == null) return;
        px = Math.max(16, Math.min(1000000, px));
        int width = number(pic, "picWidth", "width");
        int height = number(pic, "picHeight", "height");
        if (width <= 0 || height <= 0) width = height = px;
        else if (width >= height) { height = Math.max(1, Math.round(height * (px / (float) width))); width = px; }
        else { width = Math.max(1, Math.round(width * (px / (float) height))); height = px; }
        setNumber(pic, width, "picWidth", "width");
        setNumber(pic, height, "picHeight", "height");
    }

    private static void setNumber(Object target, int value, String... names) {
        for (String name : names) try {
            Field field;
            try { field = target.getClass().getField(name); }
            catch (Throwable e) { field = target.getClass().getDeclaredField(name); field.setAccessible(true); }
            if (field.getType() == long.class) field.setLong(target, value);
            else if (field.getType() == int.class) field.setInt(target, value);
            else field.set(target, Integer.valueOf(value));
            return;
        } catch (Throwable ignored) { }
    }

    private static void restoreDraft(Activity activity, String submittedText, String code) {
        EditText input = findInput((ViewGroup) activity.getWindow().getDecorView());
        if (input == null) return;
        Editable editable = input.getText();
        String current = editable == null ? "" : editable.toString();
        String base;
        // QQ 9.3.15 通常已经清空输入框；若它还保留着内容，则以界面上的最新草稿为准。
        if (current.length() == 0) base = submittedText == null ? "" : submittedText;
        else if (submittedText != null && submittedText.length() > current.length()
                && submittedText.startsWith(current)) base = submittedText;
        else base = current;
        String separator = base.length() > 0
                && !Character.isWhitespace(base.charAt(base.length() - 1)) ? " " : "";
        String restored = base + separator + code;
        input.setText(restored);
        input.setSelection(restored.length());
        input.requestFocus();
    }

    private static EditText findInput(ViewGroup root) {
        EditText fallback = null;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof EditText && child.isShown()) {
                EditText edit = (EditText) child;
                if (edit.hasFocus() || edit.isFocused()) return edit;
                if (edit.getMaxLines() != 1) fallback = edit;
            } else if (child instanceof ViewGroup) {
                EditText found = findInput((ViewGroup) child);
                if (found != null) fallback = found;
            }
        }
        return fallback;
    }

    private ImageController() { }
}
