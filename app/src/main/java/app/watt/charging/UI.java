package app.watt.charging;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

final class UI {
    static final int BG = 0xff0b0c0d, PANEL = 0xff1a1c1e, TEXT = 0xfff3f5f2,
        LIME = 0xffd9fc68, MUTED = 0xffafb3b5, SOFT = 0xff2b2e30, STROKE = 0xff343738;
    static final int FILL = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static int dp(Context c, float d) { return Math.round(d * c.getResources().getDisplayMetrics().density); }
    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    static LinearLayout page(Activity a) {
        a.getWindow().setDecorFitsSystemWindows(false);
        FrameLayout root = new FrameLayout(a);
        root.setBackgroundColor(BG);
        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout main = col(a);
        main.setPadding(dp(a,19), dp(a,8), dp(a,19), dp(a,22));
        scroll.addView(main, new FrameLayout.LayoutParams(FILL, WRAP));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FILL,FILL,Gravity.CENTER_HORIZONTAL);
        int width = a.getResources().getDisplayMetrics().widthPixels;
        if (width > dp(a,540)) lp.width = dp(a,540);
        root.addView(scroll,lp);
        root.setOnApplyWindowInsetsListener((v, wi) -> {
            android.graphics.Insets in = wi.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(in.left,in.top,in.right,in.bottom);
            return wi;
        });
        a.setContentView(root);
        return main;
    }
    static TextView label(Context c, String text, float size, int color, boolean medium) {
        TextView t = new TextView(c);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setText(text);
        t.setTypeface(medium ? MED : Typeface.DEFAULT);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0,1.08f);
        return t;
    }
    static TextView section(Context c,String s) {
        TextView t = label(c,s,12,MUTED,true);
        t.setLetterSpacing(0.10f);
        t.setPadding(dp(c,6),dp(c,23),0,dp(c,10));
        return t;
    }
    static void gap(LinearLayout l,int d) { l.addView(new View(l.getContext()),new LinearLayout.LayoutParams(1,dp(l.getContext(),d))); }
    static void space(LinearLayout l,int d) { l.addView(new View(l.getContext()),new LinearLayout.LayoutParams(dp(l.getContext(),d),1)); }
    static void flex(LinearLayout l, View v) { l.addView(v, new LinearLayout.LayoutParams(0, WRAP,1)); }
    static GradientDrawable bg(Context c, int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c,radius));
        return g;
    }
    static void action(View v, int color, int radius, View.OnClickListener tap) {
        Context c = v.getContext();
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(color == LIME ? 0x30000000 : 0x28ffffff),
                bg(c,color,radius),bg(c, Color.WHITE,radius)));
        v.setFocusable(true);
        v.setOnClickListener(tap);
    }
    static TextView button(Context c, String text, boolean primary, View.OnClickListener tap) {
        TextView b = label(c,text,15,primary ? BG : TEXT,true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c,52));
        b.setPadding(dp(c,10),dp(c,10),dp(c,10),dp(c,10));
        action(b,primary ? LIME : SOFT,28,tap);
        b.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(v,info);
                info.setClassName("android.widget.Button");
            }
        });
        return b;
    }
    static void divider(LinearLayout l) {
        View line = new View(l.getContext()); line.setBackgroundColor(STROKE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(FILL,1);
        p.setMargins(dp(l.getContext(),60),0,dp(l.getContext(),18),0);
        l.addView(line,p);
    }
    static boolean launch(Activity a, Intent intent) {
        try { a.startActivity(intent); return true; }
        catch (android.content.ActivityNotFoundException | SecurityException cannotOpen) { return false; }
    }
    static void toast(Context c, String msg) { Toast.makeText(c,msg,Toast.LENGTH_LONG).show(); }
    static View glyph(Context c, String kind, int size, int color) {
        View v = new Glyph(c,kind,color);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c,size),dp(c,size)));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }
    private static class Glyph extends View {
        private final String kind;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(Context c, String k, int color) {
            super(c); kind = k;
            p.setColor(color);
            p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.7f);
        }
        @Override protected void onDraw(Canvas canvas) {
            float s = Math.min(getWidth(), getHeight())/24f;
            canvas.scale(s,s);
            switch (kind) {
            case "back":
                canvas.drawLine(4,12,20,12,p); canvas.drawLine(4,12,11,5,p); canvas.drawLine(4,12,11,19,p); break;
            case "arrow":
                canvas.drawLine(9,6,15,12,p); canvas.drawLine(9,18,15,12,p); break;
            case "go":
                canvas.drawLine(6,18,18,6,p); canvas.drawLine(7,6,18,6,p); canvas.drawLine(18,6,18,17,p);break;
            case "lock":
                canvas.drawRoundRect(5,10,19,21,3,3,p); canvas.drawArc(8,3,16,11,180,180,false,p);
                canvas.drawLine(8,7,8,10,p); canvas.drawLine(16,7,16,10,p); canvas.drawLine(12,14.4f,12,16.5f,p);break;
            case "wall":
                canvas.drawRoundRect(2.5f,4,21.5f,20,3,3,p); canvas.drawCircle(8.5f,9.5f,1.6f,p);
                Path img = new Path();img.moveTo(3,17);img.lineTo(8,13.8f);img.lineTo(11,16);img.lineTo(16.5f,10);img.lineTo(21.3f,15);canvas.drawPath(img,p);break;
            case "sleep":
                Path moon = new Path(); moon.moveTo(19.8f,15); moon.cubicTo(16,24.5f,2,21.6f,3.3f,11);
                moon.quadTo(4,5.5f,10,4); moon.cubicTo(7.5f,11,13,17,19.8f,15);canvas.drawPath(moon,p);
                canvas.drawLine(16.8f,3,16.8f,8.5f,p);canvas.drawLine(14.1f,5.75f,19.6f,5.75f,p);break;
            case "aod":
                canvas.drawRoundRect(5,2,19,22,3,3,p);
                canvas.drawLine(10.5f,18.9f,13.5f,18.9f,p);
                Path pulse = new Path();pulse.moveTo(7.5f,11.7f);pulse.lineTo(9.5f,11.7f);pulse.lineTo(11.5f,7.8f);
                pulse.lineTo(13.5f,14);pulse.lineTo(15,10.8f);pulse.lineTo(16.5f,10.8f);canvas.drawPath(pulse,p);break;
            }
        }
    }
}
