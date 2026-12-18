package com.zero.qqmod;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** 自绘开关：40dp x 23dp，开启时使用柔和雾蓝。 */
public class ToggleView extends View {

    public interface OnChange {
        void onChange(boolean on);
    }

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private boolean on;
    private float progress;
    private OnChange cb;

    public ToggleView(Context c) {
        super(c);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Ui.dp(c, 1.5f));
        setClickable(true);
    }

    public void setOn(boolean v) {
        on = v;
        progress = v ? 1f : 0f;
        invalidate();
    }

    public boolean isOn() {
        return on;
    }

    public void setOnChange(OnChange l) {
        cb = l;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(Ui.dp(getContext(), 40), Ui.dp(getContext(), 23));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Context c = getContext();
        float stroke = Ui.dp(c, 1.5f);
        rect.set(stroke, stroke, getWidth() - stroke, getHeight() - stroke);

        track.setColor(on ? Ui.ACCENT : Ui.SURFACE_3);
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, track);

        border.setColor(on ? Ui.ACCENT : Ui.LINE_DIM);
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, border);

        float r = Ui.dp(c, 7.5f);
        float cy = getHeight() / 2f;
        float left = stroke + r + Ui.dp(c, 1.5f);
        float right = getWidth() - stroke - r - Ui.dp(c, 1.5f);
        float cx = left + (right - left) * progress;
        knob.setColor(on ? Ui.ACCENT_INK : Ui.TEXT_3);
        canvas.drawCircle(cx, cy, r, knob);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            performClick();
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        final float start=progress;on=!on;final float end=on?1f:0f;
        android.animation.ValueAnimator animator=android.animation.ValueAnimator.ofFloat(start,end);
        animator.setDuration(180);animator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        animator.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener(){@Override public void onAnimationUpdate(android.animation.ValueAnimator a){progress=((Float)a.getAnimatedValue()).floatValue();invalidate();}});
        animator.start();
        if (cb != null) cb.onChange(on);
        return true;
    }
}
