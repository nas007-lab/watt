package app.watt.charging;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import java.util.LinkedHashSet;
import java.util.ArrayList;

/** A single main-thread sampler is shared by the UI and all display surfaces. */
final class Meter {
    interface Listener { void changed(Reading reading); }
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("watt", Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c) { return prefs(c).getBoolean("monitor", false); }
    static boolean allowed(Context c) {
        return c.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }
    static final int MISSING = Integer.MIN_VALUE;
    private static Meter instance;
    static Meter of(Context c) {
        if (instance == null) instance = new Meter(c.getApplicationContext());
        return instance;
    }

    private final Context app;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final LinkedHashSet<Listener> listeners = new LinkedHashSet<>();
    private final BatteryManager battery;
    private final PowerManager power;
    private Intent info;
    private final Runnable tick = this::refresh;
    private final Runnable reread = this::reload;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) {
                info = i;
                refresh();
            } else {
                // Screen-on and user-present also refresh wallpaper lock visibility.
                reload();
                timer.removeCallbacks(reread);
                timer.postDelayed(reread, 650);
            }
        }
    };
    private Meter(Context c) {
        app = c;
        battery = c.getSystemService(BatteryManager.class);
        power = c.getSystemService(PowerManager.class);
    }
    private Intent sticky() {
        return app.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    private int property(int id) {
        try {
            return battery == null ? MISSING : battery.getIntProperty(id);
        } catch (RuntimeException unavailable) { return MISSING; }
    }
    Reading once() { return read(sticky()); }
    private Reading read(Intent i) {
        int level = -1, plug = 0, mv = 0, status = BatteryManager.BATTERY_STATUS_UNKNOWN;
        if (i != null) {
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int raw = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            if (scale > 0 && raw >= 0 && raw <= scale) level = Math.round(100f * raw / scale);
            plug = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            status = i.getIntExtra(BatteryManager.EXTRA_STATUS, status);
        }
        int ua = MISSING;
        boolean average = false;
        if (plug > 0 && status != BatteryManager.BATTERY_STATUS_FULL &&
                status != BatteryManager.BATTERY_STATUS_NOT_CHARGING) {
            ua = property(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (ua == MISSING) {
                ua = property(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE);
                average = ua != MISSING;
            }
        }
        return new Reading(level, plug, status, mv, ua, average);
    }

    void subscribe(Listener l) {
        if (!listeners.add(l)) return;
        if (listeners.size() == 1) {
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(Intent.ACTION_POWER_CONNECTED);
            f.addAction(Intent.ACTION_POWER_DISCONNECTED);
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_USER_PRESENT);
            if (Build.VERSION.SDK_INT >= 33)
                info = app.registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
            else info = app.registerReceiver(receiver, f);
        }
        reload();
    }
    void unsubscribe(Listener l) {
        if (listeners.remove(l) && listeners.isEmpty()) {
            timer.removeCallbacksAndMessages(null);
            app.unregisterReceiver(receiver);
            info = null;
        }
    }
    private void reload() {
        if (listeners.isEmpty()) return;
        Intent fresh = sticky();
        if (fresh != null) info = fresh;
        refresh();
    }
    static int delay(Reading r, boolean interactive) {
        if (!r.plugged()) return 0;
        if (r.state == Reading.State.FULL || r.state == Reading.State.PAUSED) return 30000;
        return interactive ? 2000 : 12000;
    }
    private void refresh() {
        timer.removeCallbacks(tick);
        if (listeners.isEmpty()) return;
        Reading r = read(info);
        for (Listener listener : new ArrayList<>(listeners))
            if (listeners.contains(listener)) listener.changed(r);
        int next = delay(r, power != null && power.isInteractive());
        if (!listeners.isEmpty() && next > 0) timer.postDelayed(tick, next);
    }
}
