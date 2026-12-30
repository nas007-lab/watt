package app.watt.charging;

import android.app.KeyguardManager;
import android.app.WallpaperManager;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/** Lives below System UI. Does not cover the lock screen with an activity or overlay. */
public final class LockWallpaper extends WallpaperService {
    @Override public Engine onCreateEngine() { return new Layer(); }

    static boolean show(boolean preview, boolean lockOnly, boolean locked, boolean connected) {
        return preview || (connected && (lockOnly || locked));
    }

    private final class Layer extends Engine implements Meter.Listener, SharedPreferences.OnSharedPreferenceChangeListener {
        private final WallpaperArt art = new WallpaperArt();
        private final SharedPreferences prefs = Meter.prefs(LockWallpaper.this);
        private final KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        private boolean visible, ready, dead;
        private Reading reading;
        private Bitmap photo;
        private float offset = .5f;
        private String last;

        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(false);
            prefs.registerOnSharedPreferenceChangeListener(this);
            reload();
        }
        private void reload() {
            WallpaperArt.load(LockWallpaper.this,img -> {
                if (dead) return;
                photo = img;
                draw(true);
            });
        }
        @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {
            if (WallpaperArt.PHOTO.equals(key)) reload();
            else draw(true);
        }
        @Override public void onVisibilityChanged(boolean v) {
            if (visible == v) return;
            visible = v;
            if (v) {
                last = null;
                Meter.of(LockWallpaper.this).subscribe(this);
            } else Meter.of(LockWallpaper.this).unsubscribe(this);
        }
        @Override public void changed(Reading r) { reading = r; draw(false); }
        @Override public void onOffsetsChanged(float x,float y,float xs,float ys,int xp,int yp) {
            offset = Math.max(0,Math.min(1,x));
            if (visible) draw(true);
        }
        @Override public void onSurfaceCreated(SurfaceHolder holder) {
            super.onSurfaceCreated(holder);
            ready = true;
            reading = Meter.of(LockWallpaper.this).once();
            draw(true);
        }
        @Override public void onSurfaceChanged(SurfaceHolder holder,int format,int w,int h) {
            super.onSurfaceChanged(holder,format,w,h);
            draw(true);
        }
        @Override public void onSurfaceRedrawNeeded(SurfaceHolder holder) { draw(true); }
        @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
            ready = false;
            super.onSurfaceDestroyed(holder);
        }
        @Override public void onDestroy() {
            dead = true;
            prefs.unregisterOnSharedPreferenceChangeListener(this);
            Meter.of(LockWallpaper.this).unsubscribe(this);
            photo = null;
            super.onDestroy();
        }
        private void draw(boolean force) {
            if (!ready || dead || (!force && !visible) || reading == null) return;
            boolean onlyLock = Build.VERSION.SDK_INT >= 34 && getWallpaperFlags() == WallpaperManager.FLAG_LOCK;
            boolean display = show(isPreview(),onlyLock,keyguard != null && keyguard.isKeyguardLocked(),reading.plugged());
            String value = display ? (reading.plugged() ? reading.lead() : WallpaperArt.EXAMPLE + " · Sample") : "";
            if (!force && value.equals(last)) return;
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c == null) return;
                int w = c.getWidth(), h = c.getHeight();
                art.background(c,w,h,photo);
                if (display) {
                    android.util.DisplayMetrics metrics = getDisplayContext().getResources().getDisplayMetrics();
                    float width = Math.min(w,metrics.widthPixels);
                    if (width < 1) width = w;
                    int saved = c.save();
                    c.translate((w-width)*offset,0);
                    art.badge(c,width,h,Math.min(metrics.density,width/280f),value,
                        prefs.getInt(WallpaperArt.HEIGHT,WallpaperArt.DEFAULT),prefs.getInt(WallpaperArt.SIDE,0));
                    c.restoreToCount(saved);
                }
                last = value;
            } catch (IllegalArgumentException | IllegalStateException surfaceGone) {
                last = null;
            } finally {
                if (c != null) try { holder.unlockCanvasAndPost(c); }
                catch (IllegalStateException | IllegalArgumentException surfaceGone) { last = null; }
            }
        }
    }
}
