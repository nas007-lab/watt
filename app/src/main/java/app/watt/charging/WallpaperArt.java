package app.watt.charging;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** An optional background is decoded down to screen scale and stored only in app-private storage. */
final class WallpaperArt {
    static final String HEIGHT = "height", SIDE = "side", PHOTO = "photo";
    static final int LOW = 4, HIGH = 39, DEFAULT = 8;
    static final String EXAMPLE = "18.4 W";
    static final ExecutorService io = Executors.newSingleThreadExecutor();
    static final Handler ui = new Handler(Looper.getMainLooper());
    private static WeakReference<Bitmap> cached = new WeakReference<>(null);
    interface Result { void loaded(Bitmap image); }
    private static AtomicFile path(Context c) {
        return new AtomicFile(new File(c.getNoBackupFilesDir(), "background.jpg"));
    }
    static void load(Context c,Result target) {
        Context app = c.getApplicationContext();
        io.execute(() -> {
            Bitmap img = cached.get();
            if (img == null && path(app).getBaseFile().isFile()) {
                try { img = BitmapFactory.decodeFile(path(app).getBaseFile().getPath()); }
                catch (RuntimeException | OutOfMemoryError ignore) { img = null; }
                cached = new WeakReference<>(img);
            }
            Bitmap finished = img;
            ui.post(() -> target.loaded(finished));
        });
    }
    interface Saved { void done(boolean ok); }
    static void save(Context c, Uri source, Saved callback) {
        Context app = c.getApplicationContext();
        io.execute(() -> {
            AtomicFile dest = path(app);
            FileOutputStream out = null;
            boolean ok = false;
            try {
                if (source == null) {
                    dest.delete();
                    cached.clear();
                } else {
                    Bitmap img = ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.getContentResolver(),source),
                        (decoder,info,src) -> {
                            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                            double scale = Math.min(1.0,Math.min(3000.0/Math.max(w,h),Math.sqrt(4_800_000.0/((double)w*h))));
                            if (scale < 1) decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
                        });
                    out = dest.startWrite();
                    if (!img.compress(Bitmap.CompressFormat.JPEG, 94, out)) throw new IOException("Image encode failed");
                    dest.finishWrite(out);
                    out = null;
                    cached = new WeakReference<>(img);
                }
                ok = true;
            } catch (IOException | RuntimeException | OutOfMemoryError ex) {
                if (out != null) dest.failWrite(out);
            }
            final boolean saved = ok;
            ui.post(() -> {
                if (saved) {
                    SharedPreferences pref = Meter.prefs(app);
                    pref.edit().putLong(PHOTO,pref.getLong(PHOTO,0L)+1).apply();
                }
                callback.done(saved);
            });
        });
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    void background(Canvas c,float w,float h,Bitmap image) {
        c.drawColor(Color.BLACK);
        if (image != null && !image.isRecycled()) {
            float scale = Math.max(w/image.getWidth(),h/image.getHeight());
            float x = (w-image.getWidth()*scale)/2, y = (h-image.getHeight()*scale)/2;
            rect.set(x,y,w-x,h-y);
            p.setColor(Color.WHITE);
            c.drawBitmap(image,null,rect,p);
        }
    }

    static float centerY(float h,int pct) {
        return h*(1-Math.max(LOW,Math.min(HIGH,pct))/100f);
    }
    static float centerX(float w, float badge, int side) {
        if (side == 1) return w*0.07f + badge/2;
        if (side == 2) return w*0.93f - badge/2;
        return w/2;
    }
    void badge(Canvas c,float w,float h,float unit,String value,int height,int side) {
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(UI.MED);
        p.setStyle(Paint.Style.FILL);
        p.setTextSize(17*unit);
        if (p.measureText(value) > w*0.7f) p.setTextSize(p.getTextSize()*w*0.7f/p.measureText(value));
        float tw = p.measureText(value);
        float pill = tw + unit*43;
        float x = centerX(w,pill,side);
        float y = centerY(h,height);
        y = Math.max(19*unit,Math.min(y,h-19*unit));
        rect.set(x-pill/2,y-17*unit,x+pill/2,y+17*unit);
        p.setColor(0xe2131516);
        c.drawRoundRect(rect,18*unit,18*unit,p);
        p.setColor(UI.LIME);
        c.drawCircle(rect.left+15*unit,y,3.8f*unit,p);
        p.setColor(Color.WHITE);
        c.drawText(value,x+7*unit,y-(p.descent()+p.ascent())/2,p);
    }
}
