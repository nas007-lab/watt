package app.watt.charging;

import android.Manifest;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.BatteryManager;
import android.os.Looper;
import android.os.PowerManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Switch;
import android.widget.TextView;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowBatteryManager;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static android.os.BatteryManager.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w392dp-h873dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class WattTest {
    private Application app;
    private ShadowBatteryManager battery;
    private NotificationManager notices;
    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        notices = app.getSystemService(NotificationManager.class);
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        shadowOf(notices).setNotificationsEnabled(true);
        battery = shadowOf(app.getSystemService(BatteryManager.class));
        Meter.prefs(app).edit().clear().commit();
    }
    private void connect(int plug,int status,int ua) {
        battery.setIntProperty(BATTERY_PROPERTY_CURRENT_NOW,ua);
        app.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(EXTRA_PLUGGED,plug).putExtra(EXTRA_VOLTAGE,4000).putExtra(EXTRA_STATUS,status)
            .putExtra(EXTRA_LEVEL,140).putExtra(EXTRA_SCALE,200));
        shadowOf(Looper.getMainLooper()).idle();
    }
    private static Reading sample() { return new Reading(71,1,2,4111,4476000,false); }

    @Test public void liveNotificationAndStandbyPrivacy() {
        Monitor.channels(app);
        Notification n = Monitor.compose(app,sample());
        assertEquals(Notification.VISIBILITY_PUBLIC,n.visibility);
        assertEquals("18.4 W  ·  Charging  ·  71%",n.extras.getCharSequence(Notification.EXTRA_TITLE));
        assertEquals(R.drawable.watts_18,n.getSmallIcon().getResId());
        assertEquals(Monitor.LIVE,n.getChannelId());
        assertEquals(Notification.FLAG_ONGOING_EVENT,n.flags & Notification.FLAG_ONGOING_EVENT);
        assertEquals(Notification.FLAG_ONLY_ALERT_ONCE,n.flags & Notification.FLAG_ONLY_ALERT_ONCE);
        assertNull(notices.getNotificationChannel(Monitor.LIVE).getSound());
        assertFalse(notices.getNotificationChannel(Monitor.LIVE).shouldVibrate());
        Notification wait = Monitor.compose(app,new Reading(71,0,3,3990,-500000,false));
        assertEquals(Notification.VISIBILITY_SECRET,wait.visibility);
        assertEquals(Monitor.WAIT,wait.getChannelId());
        assertNotNull(wait.contentIntent);
        assertFalse(wait.extras.getCharSequence(Notification.EXTRA_TITLE).toString().contains(" W"));
    }

    @Test public void allNumericIconsAndSpecialStates() {
        HashSet<Integer> set = new HashSet<>();
        for (int n=0;n<100;n++) {
            int id = Monitor.smallIcon(app,new Reading(50,1,2,4000,n*250000,false));
            assertTrue(set.add(id));
            assertNotNull(app.getDrawable(id));
            assertEquals("watts_"+n,app.getResources().getResourceEntryName(id));
        }
        assertEquals(R.drawable.under_one,Monitor.smallIcon(app,new Reading(50,1,2,4000,150000,false)));
        assertEquals(R.drawable.flash,Monitor.smallIcon(app,new Reading(50,1,2,4000,30000000,false)));
        assertEquals(R.drawable.flash,Monitor.smallIcon(app,new Reading(100,1,5,4220,0,false)));
        assertEquals(R.drawable.idle,Monitor.smallIcon(app,new Reading(70,0,3,4220,0,false)));
    }

    @Test public void sensorAverageFallbackAndMissing() {
        battery.setIntProperty(BATTERY_PROPERTY_CURRENT_AVERAGE,1250000);
        connect(2,2,Integer.MIN_VALUE);
        Reading r = Meter.of(app).once();
        assertEquals(70,r.percent);
        assertTrue(r.average);
        assertEquals("Avg. 5.0 W",r.lead());
        battery.setIntProperty(BATTERY_PROPERTY_CURRENT_AVERAGE,Integer.MIN_VALUE);
        assertEquals(Reading.State.NO_DATA,Meter.of(app).once().state);
    }

    @Test public void plugInUpdatesAndDisconnectStaysIdle() {
        connect(0,3,-250000);
        List<Reading> log = new ArrayList<>();
        Meter.Listener l = log::add;
        Meter m = Meter.of(app);
        m.subscribe(l);
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(log.get(log.size()-1).plugged());
        int count = log.size();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60));
        assertEquals(count,log.size());
        connect(1,2,4250000);
        assertEquals(17.0,log.get(log.size()-1).watts,.01);
        battery.setIntProperty(BATTERY_PROPERTY_CURRENT_NOW,5000000);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2010));
        assertEquals(20,log.get(log.size()-1).watts,.01);
        connect(0,3,-1000000);
        assertFalse(log.get(log.size()-1).live());
        count = log.size();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60));
        assertEquals(count,log.size());
        m.unsubscribe(l);
        connect(4,2,2250000);
        assertEquals(count,log.size());
    }

    @Test public void wakeSamplesCurrentBeforeNextSleepPoll() {
        connect(1,2,2000000);
        shadowOf(app.getSystemService(PowerManager.class)).setIsInteractive(false);
        Meter m = Meter.of(app);
        List<Reading> log = new ArrayList<>();
        Meter.Listener l = log::add; m.subscribe(l);
        shadowOf(Looper.getMainLooper()).idle();
        battery.setIntProperty(BATTERY_PROPERTY_CURRENT_NOW,4500000);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
        assertEquals(8,log.get(log.size()-1).watts,.01);
        app.sendBroadcast(new Intent(Intent.ACTION_SCREEN_ON));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(18,log.get(log.size()-1).watts,.01);
        m.unsubscribe(l);
    }

    @Test public void serviceTransitionsAndWidgetUpdates() {
        connect(0,3,-300000);
        Meter.prefs(app).edit().putBoolean("monitor",true).commit();
        ServiceController<Monitor> controller = Robolectric.buildService(Monitor.class).create();
        Monitor s = controller.get();
        assertEquals(Service.START_STICKY,s.onStartCommand(new Intent(app,Monitor.class),0,1));
        assertEquals(Monitor.STANDBY,shadowOf(s).getLastForegroundNotificationId());
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,s.getForegroundServiceType());
        connect(1,2,3200000);
        assertEquals(Monitor.CHARGING,shadowOf(s).getLastForegroundNotificationId());
        assertEquals(R.drawable.watts_13,shadowOf(s).getLastForegroundNotification().getSmallIcon().getResId());
        connect(4,2,2000000);
        Notification wireless = shadowOf(notices).getNotification(Monitor.CHARGING);
        assertTrue(wireless.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("Wireless"));
        connect(0,3,-150000);
        assertEquals(Monitor.STANDBY,shadowOf(s).getLastForegroundNotificationId());
        assertNull(shadowOf(notices).getNotification(Monitor.CHARGING));
        controller.destroy();
        assertTrue(shadowOf(s).isForegroundStopped());
    }
    @Test public void widgetRendersAndRevertsToSetup() {
        FrameLayout host = new FrameLayout(app);
        View v = WattWidget.views(app,sample()).apply(app,host);
        assertEquals("18.4 W",((TextView)v.findViewById(R.id.power)).getText().toString());
        assertEquals("Charging · 71%",((TextView)v.findViewById(R.id.detail)).getText().toString());
        WattWidget.views(app,null).reapply(app,v);
        assertEquals("Tap to enable",((TextView)v.findViewById(R.id.detail)).getText().toString());
    }
    @Test public void restartRequiresOptInAndPermission() {
        Restart receiver = new Restart();
        Intent boot = new Intent(Intent.ACTION_BOOT_COMPLETED);
        receiver.onReceive(app,boot);
        assertNull(shadowOf(app).getNextStartedService());
        Meter.prefs(app).edit().putBoolean("monitor",true).commit();
        receiver.onReceive(app,boot);
        assertEquals(new ComponentName(app,Monitor.class),shadowOf(app).getNextStartedService().getComponent());
        shadowOf(notices).setNotificationsEnabled(false);
        receiver.onReceive(app,boot);
        assertNull(shadowOf(app).getNextStartedService());
    }
    @Test public void onlyLockedAndConnectedOrExplicitPreview() {
        assertTrue(LockWallpaper.show(false,false,true,true));
        assertTrue(LockWallpaper.show(false,true,false,true));
        assertTrue(LockWallpaper.show(true,false,false,false));
        assertFalse(LockWallpaper.show(false,false,false,true));
        assertFalse(LockWallpaper.show(false,true,true,false));
        assertFalse(LockWallpaper.show(false,false,true,false));
        assertEquals(2208f,WallpaperArt.centerY(2400,8),.1f);
        assertEquals(540f,WallpaperArt.centerX(1080,180,0),.1f);
        assertTrue(WallpaperArt.centerX(1080,180,1) < 280);
        assertTrue(WallpaperArt.centerX(1080,180,2) > 800);
    }
    private View find(View v,String label) {
        if (v instanceof TextView && label.contentEquals(((TextView)v).getText())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)v;
            for (int i=0;i<group.getChildCount();i++) {
                View result = find(group.getChildAt(i),label);
                if (result != null) return result;
            }
        }
        return null;
    }
    private Switch findSwitch(View v) {
        if (v instanceof Switch) return (Switch)v;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)v;
            for (int i=0;i<group.getChildCount();i++) {
                Switch result = findSwitch(group.getChildAt(i));
                if (result != null) return result;
            }
        }
        return null;
    }
    @Test public void monitorStartsOnlyAfterBeingEnabled() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        Switch toggle = findSwitch(controller.get().findViewById(android.R.id.content));
        assertFalse(toggle.isChecked());
        toggle.performClick();
        assertTrue(Meter.enabled(app));
        assertTrue(toggle.isChecked());
        toggle.performClick();
        assertFalse(toggle.isChecked());
        assertFalse(Meter.enabled(app));
        controller.pause().stop().destroy();
    }
    @Test public void monitorAlsoRespondsToSwitchStateChange() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        Switch toggle = findSwitch(controller.get().findViewById(android.R.id.content));
        toggle.setChecked(true);
        assertTrue(Meter.enabled(app));
        toggle.setChecked(false);
        assertFalse(Meter.enabled(app));
        controller.pause().stop().destroy();
    }

    @Test public void disabledNotificationsPreventStartup() {
        Meter.prefs(app).edit().putBoolean("monitor",true).commit();
        shadowOf(notices).setNotificationsEnabled(false);
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        Switch toggle = findSwitch(controller.get().findViewById(android.R.id.content));
        assertFalse(toggle.isChecked());
        assertNull(shadowOf(app).getNextStartedService());
        controller.pause().stop().destroy();
    }

    @Test public void photoSelectionUsesSystemPickerWithoutChangingWallpaper() {
        ActivityController<PlacementActivity> controller = Robolectric.buildActivity(PlacementActivity.class).setup();
        PlacementActivity a = controller.get();
        find(a.findViewById(android.R.id.content),"Choose photo").performClick();
        Intent pick = shadowOf(a).getNextStartedActivity();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,pick.getAction());
        assertEquals("image/*",pick.getType());
        assertTrue(pick.hasCategory(Intent.CATEGORY_OPENABLE));
        controller.pause().stop().destroy();
    }

    @Test public void wallpaperIsAppliedOnlyViaAndroidPreview() {
        ActivityController<PlacementActivity> controller = Robolectric.buildActivity(PlacementActivity.class).setup();
        PlacementActivity a = controller.get();
        View root = a.findViewById(android.R.id.content);
        assertNull(shadowOf(a).getNextStartedActivity());
        find(root,"Left").performClick();
        assertEquals(1,Meter.prefs(app).getInt(WallpaperArt.SIDE,0));
        find(root,"Open wallpaper preview").performClick();
        Intent i = shadowOf(a).getNextStartedActivity();
        assertEquals(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER,i.getAction());
        assertEquals(new ComponentName(app,LockWallpaper.class),i.getParcelableExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName.class));
        controller.pause().stop().destroy();
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void wallpaperAndDreamDrawWithinBounds() {
        Bitmap b = Bitmap.createBitmap(1080,2400,Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        WallpaperArt art = new WallpaperArt();
        art.background(c,1080,2400,null);
        assertEquals(Color.BLACK,b.getPixel(540,2208));
        art.badge(c,1080,2400,2.75f,"18.4 W",8,0);
        assertNotEquals(Color.BLACK,b.getPixel(540,2208));
        assertEquals(Color.BLACK,b.getPixel(540,2370));
        WattDream.Face face = new WattDream.Face(app);
        face.show(sample());face.layout(0,0,1080,2400);face.draw(c);
        assertEquals(Color.BLACK,b.getPixel(540,2208));
        int lit=0;
        for(int x=0;x<1080;x+=8) for(int y=0;y<2400;y+=8) if(b.getPixel(x,y)!=Color.BLACK) lit++;
        assertTrue(lit>40 && lit<3000);
    }
}
