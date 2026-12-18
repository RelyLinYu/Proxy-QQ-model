package com.zero.qqmod;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** 顶栏深浅色切换图标：深色显示太阳，浅色显示月亮。 */
final class ThemeModeView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean light;
    ThemeModeView(Context context,boolean isLight){super(context);light=isLight;setClickable(true);setContentDescription("切换深浅色主题");}
    void setLight(boolean value){light=value;invalidate();}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float cx=getWidth()/2f,cy=getHeight()/2f;paint.setColor(Ui.TEXT_2);paint.setStyle(Paint.Style.FILL);
        if(light){float r=Ui.dp(getContext(),8);canvas.drawCircle(cx,cy,r,paint);paint.setStrokeWidth(Ui.dp(getContext(),1.8f));paint.setStyle(Paint.Style.STROKE);for(int i=0;i<8;i++){double q=i*Math.PI/4;float x1=cx+(float)Math.cos(q)*Ui.dp(getContext(),12),y1=cy+(float)Math.sin(q)*Ui.dp(getContext(),12);float x2=cx+(float)Math.cos(q)*Ui.dp(getContext(),15),y2=cy+(float)Math.sin(q)*Ui.dp(getContext(),15);canvas.drawLine(x1,y1,x2,y2,paint);}}
        else{float r=Ui.dp(getContext(),10);canvas.drawCircle(cx,cy,r,paint);paint.setColor(Ui.BG);canvas.drawCircle(cx+Ui.dp(getContext(),5),cy-Ui.dp(getContext(),4),r,paint);}
    }
}
