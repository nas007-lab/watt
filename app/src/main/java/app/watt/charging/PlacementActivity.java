package app.watt.charging;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import static app.watt.charging.UI.*;

/** Lets the user compensate for different OS layouts without reading the screen. */
public final class PlacementActivity extends Activity {
    private static final int PICK = 42;
    private SharedPreferences prefs;
    private Preview preview;
    private TextView heightLabel, choose, reset, apply;
    private final TextView[] sideButtons = new TextView[3];
    private int height, side;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Meter.prefs(this);
        height = prefs.getInt(WallpaperArt.HEIGHT,WallpaperArt.DEFAULT);
        side = prefs.getInt(WallpaperArt.SIDE,0);
        LinearLayout main = page(this);
        LinearLayout bar = row(this);
        LinearLayout back = row(this);
        back.setGravity(Gravity.CENTER);
        back.addView(glyph(this,"back",24,TEXT));
        back.setContentDescription("Back");
        back.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        action(back,PANEL,24,v -> finish());
        bar.addView(back,dp(this,46),dp(this,46));
        space(bar,12);
        flex(bar,label(this,"Lock screen placement",21,TEXT,true));
        main.addView(bar);
        gap(main,16);
        main.addView(label(this,"This option replaces your wallpaper. Choose an image or use black. Position changes apply immediately if Watt is already set.",14,MUTED,false));
        main.addView(section(this,"LOWER SCREEN  /  EXAMPLE"));
        preview = new Preview();
        preview.setBackground(bg(this,0xff000000,25));
        preview.setClipToOutline(true);
        main.addView(preview);
        gap(main,17);
        heightLabel = label(this,"",15,TEXT,true);
        main.addView(heightLabel);
        SeekBar adjust = new SeekBar(this);
        adjust.setContentDescription("Height above bottom edge, in percent");
        adjust.setMin(WallpaperArt.LOW);
        adjust.setMax(WallpaperArt.HIGH);
        adjust.setProgress(height);
        adjust.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s,int pos,boolean user) {
                if (user) {
                    height = pos;
                    sync();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { persist(); }
        });
        main.addView(adjust,FILL,dp(this,49));
        LinearLayout sides = row(this);
        for (int i : new int[]{1,0,2}) {
            if (i != 1) space(sides,7);
            sideButtons[i] = button(this,new String[]{"Center","Left","Right"}[i],false,v -> {
                side = i;
                sync();
                persist();
            });
            sideButtons[i].setMinHeight(dp(this,48));
            flex(sides,sideButtons[i]);
        }
        main.addView(sides);
        gap(main,16);
        LinearLayout photo = row(this);
        choose = button(this,"Choose photo",false,v -> pick());
        reset = button(this,"Use black",false,v -> changePhoto(null));
        flex(photo,choose); space(photo,8); flex(photo,reset);
        main.addView(photo);
        gap(main,14);
        apply = button(this,"Open wallpaper preview",true,v -> apply());
        main.addView(apply);
        gap(main,12);
        main.addView(label(this,"Choose Lock screen in Android’s preview, or Home and lock screens if required. The badge appears only when plugged in and locked. System elements can cover it.",13,MUTED,false));
        sync();
        loadImage();
    }

    @Override protected void onPause() {
        persist();
        super.onPause();
    }
    private void persist() {
        prefs.edit().putInt(WallpaperArt.HEIGHT,height).putInt(WallpaperArt.SIDE,side).apply();
    }
    private void sync() {
        heightLabel.setText("Height from bottom   ·   " + height + "%");
        preview.invalidate();
        for (int i=0;i<3;i++) {
            TextView b = sideButtons[i];
            b.setSelected(i==side);
            b.setTextColor(i==side ? LIME : TEXT);
            b.setBackground(bg(this,i==side ? 0xff344221 : PANEL,26));
        }
    }
    private void loadImage() {
        WallpaperArt.load(this,bitmap -> {
            if (isDestroyed() || isFinishing()) return;
            preview.photo = bitmap;
            preview.invalidate();
        });
    }
    private void pick() {
        Intent open = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(open,PICK); }
        catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            toast(this,"No image picker is available.");
        }
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (requestCode == PICK && resultCode == RESULT_OK && data != null && data.getData() != null)
            changePhoto(data.getData());
    }
    private void changePhoto(Uri image) {
        choose.setEnabled(false); reset.setEnabled(false); apply.setEnabled(false);
        choose.setText("Updating…");
        WallpaperArt.save(this,image,ok -> {
            if (isDestroyed() || isFinishing()) return;
            choose.setEnabled(true); reset.setEnabled(true); apply.setEnabled(true);
            choose.setText("Choose photo");
            if (ok) loadImage();
            else toast(this,"Couldn’t open that photo. Try a different one.");
        });
    }
    private void apply() {
        persist();
        Intent applyWallpaper = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,new ComponentName(this,LockWallpaper.class));
        if (!launch(this,applyWallpaper) && !launch(this,new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)))
            toast(this,"Look for Watt under live wallpapers in your wallpaper settings.");
    }
    private final class Preview extends View {
        private final WallpaperArt art = new WallpaperArt();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap photo;
        Preview() {
            super(PlacementActivity.this);
            setContentDescription("Sample charging badge and system label. Actual layout varies.");
        }
        @Override protected void onMeasure(int ws,int hs) {
            int w = MeasureSpec.getSize(ws);
            setMeasuredDimension(w,Math.min(dp(getContext(),228),Math.round(w*.66f)));
        }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(),h = getHeight();
            float phoneHeight = h/.45f;
            float unit = Math.min(phoneHeight/650f, w/355f);
            c.translate(0,h-phoneHeight);
            art.background(c,w,phoneHeight,photo);
            p.setTypeface(MED);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(15*unit);p.setColor(0xffe6e8e4);
            p.setShadowLayer(4*unit,0,1,0xff000000);
            c.drawText("Charging rapidly",w/2f,phoneHeight*.976f,p);
            p.clearShadowLayer();
            art.badge(c,w,phoneHeight,unit,WallpaperArt.EXAMPLE,height,side);
        }
    }
}
