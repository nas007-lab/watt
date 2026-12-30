package app.watt.charging;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

import static app.watt.charging.UI.*;

/** Segments show state of charge only. There is no assumed wattage ceiling. */
final class Dial extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Reading r;
    Dial(Context c) {
        super(c);
        setBackground(bg(c,PANEL,32));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    void show(Reading reading) {
        r = reading;
        setContentDescription(r.title() + ". " + r.detail());
        invalidate();
    }
    @Override protected void onMeasure(int ws,int hs) {
        int w = MeasureSpec.getSize(ws);
        setMeasuredDimension(w,Math.min(dp(getContext(),260), Math.round(w * 0.79f)));
    }
    private void text(Canvas c,String s,float x,float y,float size,int color,Typeface font) {
        p.setStyle(Paint.Style.FILL); p.setTypeface(font); p.setTextAlign(Paint.Align.CENTER);
        p.setColor(color); p.setTextSize(size);
        c.drawText(s,x,y,p);
    }
    @Override protected void onDraw(Canvas c) {
        if (r == null) return;
        c.translate(getWidth()/2f,0); c.scale(getHeight()/260f,getHeight()/260f);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
        for (int n=0; n<81; n++) {
            double theta = Math.toRadians(145 + n * 250.0 / 80);
            float dx = (float)Math.cos(theta), dy = (float)Math.sin(theta);
            boolean full = n < Math.round(r.percent*81/100f);
            float inner = n%8 == 0 ? 93f : 99f;
            p.setStrokeWidth(n%8 == 0 ? 3.2f : 2.8f);
            p.setColor(full ? LIME : 0xff464a4d);
            c.drawLine(dx*inner,134+dy*inner,dx*110,134+dy*110,p);
        }
        String num = r.number();
        p.setTypeface(MED); p.setTextSize(58); p.setLetterSpacing(-0.04f);
        float size = Math.min(58,58*144f/p.measureText(num));
        p.setTextSize(size);
        float numWidth = p.measureText(num);
        text(c,num,-15,144,size,TEXT,MED);
        p.setLetterSpacing(0f);
        text(c,"W",numWidth/2+2,143,22,r.live()?LIME:MUTED,MED);
        text(c,r.status(),0,83,14,r.live()?LIME:MUTED,MED);
        text(c,r.detail(),0,171,13.4f,MUTED,Typeface.DEFAULT);
        p.setTextSize(15);p.setTypeface(MED);
        float x = -0.5f*(p.measureText(r.level())+31);
        p.setStyle(Paint.Style.STROKE); p.setColor(TEXT); p.setStrokeWidth(1.4f);
        c.drawRoundRect(x,214,x+20,225,2.4f,2.4f,p);
        c.drawLine(x+22.5f,218,x+22.5f,221,p);
        p.setStyle(Paint.Style.FILL);p.setColor(LIME);
        if (r.percent>0) c.drawRoundRect(x+2,216,x+2+0.16f*r.percent,223,1,1,p);
        text(c,r.level(),15.5f,225,15,TEXT,MED);
    }
}
