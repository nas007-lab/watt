package app.watt.charging;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.TypedArray;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;

/** Event-driven when disconnected. One quiet, user-controlled notification. */
public final class Monitor extends Service implements Meter.Listener {
    static final String LIVE = "charging", WAIT = "standby";
    static final int CHARGING = 27, STANDBY = 28;
    private int shown;
    private String notificationKey, widgetKey;
    private long postedAt;
    private boolean listening;

    static boolean begin(Context c) {
        try {
            c.startForegroundService(new Intent(c, Monitor.class));
            return true;
        } catch (IllegalStateException | SecurityException blocked) {
            return false;
        }
    }

    static void channels(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        if (m.getNotificationChannel(LIVE) == null) {
            NotificationChannel live = new NotificationChannel(LIVE, "Charging watts", NotificationManager.IMPORTANCE_DEFAULT);
            live.setDescription("Battery power while connected. The small icon shows watts rounded to a whole number.");
            live.setSound(null, null);
            live.enableLights(false);
            live.enableVibration(false);
            live.setShowBadge(false);
            live.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            m.createNotificationChannel(live);
        }
        if (m.getNotificationChannel(WAIT) == null) {
            NotificationChannel idle = new NotificationChannel(WAIT, "Waiting for power", NotificationManager.IMPORTANCE_LOW);
            idle.setDescription("Quiet background listener for the next plug-in. No polling while unplugged.");
            idle.setSound(null, null);
            idle.enableLights(false);
            idle.enableVibration(false);
            idle.setShowBadge(false);
            idle.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
            m.createNotificationChannel(idle);
        }
    }
    static boolean liveAllowed(Context c) {
        NotificationChannel live = c.getSystemService(NotificationManager.class).getNotificationChannel(LIVE);
        return Meter.allowed(c) && (live == null || live.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static int smallIcon(Context c, Reading r) {
        if (!r.plugged()) return R.drawable.idle;
        if (!r.live() || r.watts >= 99.5) return R.drawable.flash;
        if (r.watts > 0 && r.watts < 1) return R.drawable.under_one;
        TypedArray array = c.getResources().obtainTypedArray(R.array.watt_icons);
        try {
            return array.getResourceId((int) Math.round(r.watts), R.drawable.flash);
        } finally { array.recycle(); }
    }

    static Notification compose(Context c, Reading r) {
        boolean live = r.plugged();
        return new Notification.Builder(c, live ? LIVE : WAIT)
            .setSmallIcon(smallIcon(c, r))
            .setColor(0xFF597525)
            .setCategory(live ? Notification.CATEGORY_STATUS : Notification.CATEGORY_SERVICE)
            .setVisibility(live ? Notification.VISIBILITY_PUBLIC : Notification.VISIBILITY_SECRET)
            .setContentTitle(live ? r.title() : "Waiting for a charger")
            .setContentText(live ? r.subtitle() : "Tap to manage automatic readings.")
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(WattWidget.open(c))
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        channels(this);
        if (!listening) {
            listening = true;
            Meter.of(this).subscribe(this);
        } else {
            notificationKey = null;
            changed(Meter.of(this).once());
        }
        if (!Meter.enabled(this) || !liveAllowed(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override public void changed(Reading r) {
        int wanted = r.plugged() ? CHARGING : STANDBY;
        String next = r.plugged() ? r.title() + r.subtitle() : WAIT;
        long now = SystemClock.elapsedRealtime();
        if (wanted != shown || !next.equals(notificationKey) || (r.plugged() && now - postedAt >= 60000)) {
            Notification n = compose(this, r);
            NotificationManager m = getSystemService(NotificationManager.class);
            if (wanted != shown) {
                if (Build.VERSION.SDK_INT >= 34) startForeground(wanted, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
                else startForeground(wanted, n);
                if (shown != 0) m.cancel(shown);
                shown = wanted;
            } else {
                m.notify(wanted, n);
            }
            notificationKey = next;
            postedAt = now;
        }
        String tile = r.widgetTitle() + r.widgetText();
        if (!tile.equals(widgetKey)) {
            widgetKey = tile;
            WattWidget.update(this, r);
        }
    }
    @Override public void onDestroy() {
        if (listening) Meter.of(this).unsubscribe(this);
        listening = false;
        stopForeground(STOP_FOREGROUND_REMOVE);
        WattWidget.update(this, null);
        super.onDestroy();
    }
}
