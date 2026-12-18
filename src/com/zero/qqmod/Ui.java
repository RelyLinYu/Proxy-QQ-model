package com.zero.qqmod;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

/** 颜色、尺寸与常用控件的小工具。整套色值只在这里出现。 */
public final class Ui {

    // 柔和现代深色：中性蓝灰承载信息，雾蓝只用于交互和状态。
    public static int BG, BG_DEEP, SURFACE, SURFACE_2, SURFACE_3, LINE, LINE_DIM;
    public static int TEXT_1, TEXT_2, TEXT_3, ACCENT, ACCENT_INK, ACCENT_SOFT;
    public static final int CORAL = 0xFFFF6B6B;
    public static final int CORAL_SOFT = 0x33FF6B6B;
    public static final int MINT = 0xFF4CC38A;
    public static final int MINT_SOFT = 0x334CC38A;

    static { applyTheme(false); }

    public static void applyTheme(boolean light) {
        if (light) {
            BG=0xFFF4F6F9; BG_DEEP=0xFFE9EDF3; SURFACE=0xFFFFFFFF;
            SURFACE_2=0xFFF0F3F7; SURFACE_3=0xFFDDE4ED; LINE=0xFFD5DDE7;
            LINE_DIM=0xA6D5DDE7; TEXT_1=0xFF1C2530; TEXT_2=0xFF4F5D6D;
            TEXT_3=0xFF7C8998; ACCENT=0xFF5F86C9; ACCENT_INK=0xFFFFFFFF;
            ACCENT_SOFT=0x245F86C9;
        } else {
            BG=0xFF12161C; BG_DEEP=0xFF0E1217; SURFACE=0xFF1B2129;
            SURFACE_2=0xFF222A34; SURFACE_3=0xFF2C3541; LINE=0xFF313B48;
            LINE_DIM=0x80313B48; TEXT_1=0xFFF2F5F8; TEXT_2=0xFFBBC4CF;
            TEXT_3=0xFF818D9C; ACCENT=0xFF789FE0; ACCENT_INK=0xFFFFFFFF;
            ACCENT_SOFT=0x33789FE0;
        }
    }

    public static int dp(Context c, float v) {
        return (int) (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()) + 0.5f);
    }

    public static GradientDrawable round(int fill, float radiusDp, Context c) {
        return round(fill, radiusDp, 0, 0, c);
    }

    public static GradientDrawable round(int fill, float radiusDp, int strokeColor,
                                        float strokeDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        if (strokeColor != 0 && strokeDp > 0) {
            d.setStroke(dp(c, strokeDp), strokeColor);
        }
        return d;
    }

    public static android.graphics.drawable.Drawable interactive(int fill,float radiusDp,
                                                                  int strokeColor,Context c){
        GradientDrawable base=round(fill,radiusDp,strokeColor,1f,c);
        if(android.os.Build.VERSION.SDK_INT<21)return base;
        return new RippleDrawable(ColorStateList.valueOf(0x28789FE0),base,null);
    }

    public static void pressMotion(final View view){
        // RippleDrawable 已提供足够的点击反馈。不要缩放或降低整卡透明度，
        // 否则会露出功能卡背后的菜单分配层，形成右侧“虚影”。
        view.setOnTouchListener(null);
    }

    public static TextView text(Context c, CharSequence s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    /** 等宽字（编号、品牌标、计数用） */
    public static TextView mono(Context c, CharSequence s, float sizeSp, int color) {
        TextView t = text(c, s, sizeSp, color, false);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        return t;
    }

    public static View space(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new android.widget.LinearLayout.LayoutParams(1, dp(c, hDp)));
        return v;
    }

    public static void pad(View v, Context c, float l, float t, float r, float b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }

    private Ui() {
    }
}
