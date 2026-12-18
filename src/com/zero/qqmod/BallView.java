package com.zero.qqmod;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * QQ 界面上的悬浮球：点一下打开 Zero 主面板，可拖动。
 * 用 Activity 自己的 DecorView 承载，不需要悬浮窗权限。
 */
public class BallView extends View {

    private static final String TAG = "zero_ball";
    private static java.lang.ref.WeakReference<ViewGroup> lastDecor =
            new java.lang.ref.WeakReference<ViewGroup>(null);
    private static int attachGeneration;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float downRawX, downRawY;
    private float startTx, startTy;
    private boolean dragging;
    private long downTime;

    public BallView(Context c) {
        this(c, null);
    }

    public BallView(Context c, AttributeSet attrs) {
        super(c, attrs);
        fill.setColor(Ui.ACCENT);
        glyph.setColor(Ui.ACCENT_INK);
        glyph.setTextAlign(Paint.Align.CENTER);
        glyph.setFakeBoldText(true);
        setClickable(true);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        float pad = Ui.dp(getContext(), 1.5f);
        rect.set(pad, pad, w - pad, h - pad);
        canvas.drawRoundRect(rect, w / 2f, h / 2f, fill);

        glyph.setTextSize(h * 0.42f);
        float cy = h / 2f - (glyph.descent() + glyph.ascent()) / 2f;
        canvas.drawText("Z", w / 2f, cy, glyph);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = e.getRawX();
                downRawY = e.getRawY();
                startTx = getTranslationX();
                startTy = getTranslationY();
                dragging = false;
                downTime = System.currentTimeMillis();
                setAlpha(0.8f);
                return true;

            case MotionEvent.ACTION_MOVE: {
                float dx = e.getRawX() - downRawX;
                float dy = e.getRawY() - downRawY;
                if (!dragging && (Math.abs(dx) > Ui.dp(getContext(), 6)
                        || Math.abs(dy) > Ui.dp(getContext(), 6))) {
                    dragging = true;
                }
                if (dragging) {
                    setTranslationX(startTx + dx);
                    setTranslationY(startTy + dy);
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                setAlpha(1f);
                if (!dragging && System.currentTimeMillis() - downTime < 600) {
                    openPanel();
                }
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void openPanel() {
        try {
            Activity a = Panel.findActivity(getContext());
            if (a == null) a = Hooks.lastActivity();
            if (a != null) {
                Panel.showFeatureMenu(a, false);
            } else {
                android.util.Log.e("Zero", "openPanel: no activity");
            }
        } catch (Throwable t) {
            android.util.Log.e("Zero", "open panel failed", t);
        }
    }

    /** 往当前 Activity 的 DecorView 上挂悬浮球：全局只保留一个。 */
    public static void attach(final Activity a) {
        if (!Cfg.ballEnabled()) {
            detach();
            return;
        }
        try {
            final int generation = ++attachGeneration;
            final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
            ViewGroup old = lastDecor.get();

            if (old == decor) return;   // 当前页已经有了

            // 把上一个页面上的球摘掉
            if (old != null) {
                View prev = old.findViewWithTag(TAG);
                if (prev != null) {
                    try {
                        old.removeView(prev);
                    } catch (Throwable ignored) {
                    }
                }
            }

            if (decor.findViewWithTag(TAG) != null) {
                lastDecor = new java.lang.ref.WeakReference<ViewGroup>(decor);
                return;
            }

            final BallView ball = new BallView(a);
            ball.setTag(TAG);

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    Ui.dp(a, 44), Ui.dp(a, 44));
            lp.gravity = Gravity.TOP | Gravity.RIGHT;
            lp.rightMargin = Ui.dp(a, 10);
            lp.topMargin = Ui.dp(a, 110);

            decor.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (generation != attachGeneration || !Cfg.ballEnabled()) return;
                        if (decor.findViewWithTag(TAG) == null) {
                            decor.addView(ball, lp);
                        }
                        lastDecor = new java.lang.ref.WeakReference<ViewGroup>(decor);
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    public static void detach() {
        attachGeneration++;
        ViewGroup decor = lastDecor.get();
        if (decor != null) {
            View ball = decor.findViewWithTag(TAG);
            if (ball != null) {
                try { decor.removeView(ball); } catch (Throwable ignored) { }
            }
        }
        lastDecor = new java.lang.ref.WeakReference<ViewGroup>(null);
    }
}
