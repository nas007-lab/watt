package app.watt.charging;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.service.dreams.DreamService;
import android.text.format.DateFormat;
import android.view.View;
import java.util.Date;

/** A dim, non-interactive charging screen saver. Tap once to leave. */
public final class WattDream extends DreamService implements Meter.Listener {
    private Face face;
    private boolean wasConnected;
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        face = new Face(this);
        setContentView(face);
    }
    @Override public void onDreamingStarted() {
        super.onDreamingStarted();
        wasConnected = false;
        Meter.of(this).subscribe(this);
    }
    @Override public void changed(Reading r) {
        if (wasConnected && !r.plugged()) { finish(); return; }
        wasConnected = r.plugged();
        if (face != null) face.show(r);
    }
    @Override public void onDreamingStopped() {
        Meter.of(this).unsubscribe(this);
        super.onDreamingStopped();
    }
    @Override public void onDetachedFromWindow() {
        Meter.of(this).unsubscribe(this);
        face = null;
        super.onDetachedFromWindow();
    }

    static final class Face extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Reading reading;
        private final java.text.DateFormat clock;
        private final Runnable minute = this::invalidate;
        Face(Context c) {
            super(c);
            setBackgroundColor(Color.BLACK);
            clock = DateFormat.getTimeFormat(c);
        }
        void show(Reading r) {
            reading = r;
            setContentDescription(r.title());
            invalidate();
        }
        private void line(Canvas c,String text,int color,float size,float y, Typeface t) {
            p.setTypeface(t);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(color);
            p.setTextSize(size);
            if (p.measureText(text) > 283) p.setTextSize(size*283/p.measureText(text));
            c.drawText(text,0,y,p);
        }
        @Override protected void onDraw(Canvas c) {
            if (reading == null || getWidth() == 0) return;
            long time = System.currentTimeMillis();
            long min = time / 60000L;
            float dx = (((min * 7) % 17) / 16f - .5f) * .14f;
            float dy = (((min * 11) % 29) / 28f - .5f) * .43f;
            float unit = Math.min(getWidth()/365f,getHeight()/380f);
            c.translate(getWidth()*(.5f+dx),getHeight()*(.5f+dy));
            c.scale(unit,unit);
            line(c,clock.format(new Date(time)),0xffaaada9,22,-54,Typeface.DEFAULT);
            line(c,reading.lead(),0xffd5e1b4,reading.live()?61:24,18,UI.MED);
            String sub = reading.live() ? reading.status() : (reading.plugged()?reading.source():"Connect power");
            line(c,sub + "  ·  " + reading.level(),0xff959994,16,58,Typeface.DEFAULT);
            removeCallbacks(minute);
            postDelayed(minute,60020 - time % 60000);
        }
        @Override protected void onDetachedFromWindow() {
            removeCallbacks(minute);
            super.onDetachedFromWindow();
        }
    }
}
