package app.watt.charging;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import static app.watt.charging.UI.*;

public final class MainActivity extends Activity implements Meter.Listener {
    private static final int NOTICE = 101;
    private Dial dial;
    private Switch toggle;
    private TextView hint;
    private LinearLayout control;
    private boolean running, syncing;
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        Monitor.channels(this);
        LinearLayout main = page(this);
        LinearLayout bar = row(this);
        bar.setPadding(dp(this,2),dp(this,2),0,dp(this,15));
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.flash);
        mark.setColorFilter(LIME);
        bar.addView(mark,dp(this,29),dp(this,29));
        space(bar,6);
        TextView name = label(this,"Watt",30,TEXT,true);
        name.setLetterSpacing(-0.04f);
        flex(bar,name);
        TextView help = label(this,"?",21,TEXT,true);
        help.setContentDescription("About the readings and settings");
        help.setGravity(Gravity.CENTER);
        action(help,PANEL,26,v -> about());
        bar.addView(help,dp(this,46),dp(this,46));
        main.addView(bar);
        dial = new Dial(this);
        main.addView(dial);
        gap(main,13);
        control = row(this);
        control.setPadding(dp(this,19),dp(this,17),dp(this,14),dp(this,17));
        LinearLayout words = col(this);
        words.addView(label(this,"Charging monitor",18,TEXT,true));
        gap(words,5);
        hint = label(this,"",14,MUTED,false);
        words.addView(hint);
        flex(control,words);
        space(control,12);
        toggle = new Switch(this);
        toggle.setShowText(false);
        toggle.setSwitchMinWidth(dp(this,51));
        toggle.setContentDescription("Charging monitor");
        int[][] states = {{android.R.attr.state_checked},{}};
        toggle.setTrackTintList(new ColorStateList(states,new int[]{0xff657933,0xff484c4e}));
        toggle.setThumbTintList(new ColorStateList(states,new int[]{LIME,0xffd0d2d3}));
        toggle.setMinHeight(dp(this,48));
        toggle.setOnCheckedChangeListener((v,checked) -> {
            if (!syncing) request(checked);
        });
        control.addView(toggle);
        action(control,PANEL,25,v -> toggle.performClick());
        main.addView(control);
        main.addView(section(this,"DISPLAY OPTIONS"));
        LinearLayout options = col(this);
        options.setBackground(bg(this,PANEL,26));
        main.addView(options);
        option(options,"aod","Always-on display","Show whole watts in the icon",v -> ambient());
        divider(options);
        option(options,"wall","Lock screen placement","Put watts near the charging text",v ->
            startActivity(new Intent(this,PlacementActivity.class)));
        divider(options);
        option(options,"sleep","Charging screen saver","Large digits on a dim screen",v -> saver());
        TextView note = label(this,"Estimated power going into the battery. Your charger may supply more.",13,MUTED,false);
        note.setPadding(dp(this,7),dp(this,17),dp(this,7),0);
        main.addView(note);
    }

    private void option(LinearLayout parent,String icon,String title,String sub,View.OnClickListener tap) {
        LinearLayout line = row(this);
        line.setPadding(dp(this,19),dp(this,16),dp(this,15),dp(this,16));
        line.addView(glyph(this,icon,25,LIME));
        space(line,15);
        LinearLayout body = col(this);
        body.addView(label(this,title,16,TEXT,true));
        gap(body,4);
        body.addView(label(this,sub,13,MUTED,false));
        flex(line,body);
        space(line,5);
        line.addView(glyph(this,"arrow",18,MUTED));
        action(line,Color.TRANSPARENT,24,tap);
        parent.addView(line);
    }

    @Override protected void onResume() {
        super.onResume();
        running = Meter.enabled(this) && Monitor.liveAllowed(this) && Monitor.begin(this);
        if (Meter.enabled(this) && !Monitor.liveAllowed(this)) {
            stopService(new Intent(this,Monitor.class));
            WattWidget.update(this,null);
        }
        renderSwitch();
        Meter.of(this).subscribe(this);
    }
    @Override protected void onPause() {
        Meter.of(this).unsubscribe(this);
        super.onPause();
    }
    @Override public void changed(Reading r) { dial.show(r); }

    private void renderSwitch() {
        boolean enabled = Meter.enabled(this);
        syncing = true;
        toggle.setChecked(enabled && running && Monitor.liveAllowed(this));
        syncing = false;
        if (enabled && !Monitor.liveAllowed(this))
            hint.setText("Notifications blocked. Tap to allow charging readings.");
        else if (enabled && !running)
            hint.setText("Monitor paused. Tap to try again.");
        else if (enabled) hint.setText("Watts appear on the lock screen when you plug in.");
        else hint.setText("Show watts on the lock screen whenever you plug in.");
    }
    private void request(boolean enable) {
        if (!enable) {
            Meter.prefs(this).edit().putBoolean("monitor",false).apply();
            stopService(new Intent(this,Monitor.class));
            running = false;
            WattWidget.update(this,null);
        } else if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTICE);
        } else if (!Monitor.liveAllowed(this)) {
            notices();
        } else activate();
        renderSwitch();
    }
    private void activate() {
        Meter.prefs(this).edit().putBoolean("monitor",true).apply();
        running = Monitor.begin(this);
        renderSwitch();
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] results) {
        super.onRequestPermissionsResult(code,perms,results);
        if (code != NOTICE) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            if (Monitor.liveAllowed(this)) activate(); else notices();
        } else {
            new AlertDialog.Builder(this).setTitle("Allow notifications")
                .setMessage("Watt uses a notification to show power while your phone is locked. The wallpaper and screen saver work separately.")
                .setPositiveButton("Settings",(d,w) -> notices()).setNegativeButton("Cancel",null).show();
        }
        renderSwitch();
    }
    private void notices() {
        Intent n = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());
        if (!launch(this,n)) toast(this,"Open Settings → Apps → Watt → Notifications.");
    }
    private void ambient() {
        new AlertDialog.Builder(this).setTitle("Always-on display")
            .setMessage("1. Turn on Charging monitor and allow Watt notifications on the lock screen.\n\n"
                + "2. In your Android settings, look for Always-on display or lock screen display. Availability and controls vary by phone.\n\n"
                + "The small notification icon shows rounded watts. Some versions hide or replace icons. Wake the lock screen for the decimal reading.")
            .setPositiveButton("Notifications",(d,w) -> notices())
            .setNeutralButton("Settings",(d,w) -> launch(this,new Intent(Settings.ACTION_SETTINGS)))
            .setNegativeButton("Close",null).show();
    }
    private void saver() {
        new AlertDialog.Builder(this).setTitle("Charging screen saver")
            .setMessage("Select Watt and set When to start to While charging. Let the screen time out on its own. Pressing the power button skips the screen saver.\n\n"
                + "The dim readout shifts position every minute. Tap to return to your phone.")
            .setPositiveButton("Open settings",(d,w) -> {
                if (!launch(this,new Intent(Settings.ACTION_DREAM_SETTINGS))) {
                    launch(this,new Intent(Settings.ACTION_DISPLAY_SETTINGS));
                    toast(this,"Look for Screen saver in Display settings.");
                }
            }).setNegativeButton("Cancel",null).show();
    }
    private void about() {
        new AlertDialog.Builder(this).setTitle("About Watt")
            .setMessage("Watt multiplies battery voltage by net current. Your phone also draws power while it charges. The arc shows the battery level.\n\n"
                + "The meter checks about every 2 seconds while awake and less often when asleep. Avg. means Android only supplied an average. A dash means there is no charging reading.\n\n"
                + "The monitor waits silently between charges, with a standby notification in the shade. Switch it off here to stop it. Add the Watt widget from your home screen for a second readout.\n\n"
                + "Your phone controls its own charging label. The optional wallpaper draws a separate value near it. Watt works offline.")
            .setPositiveButton("Done",null).setNeutralButton("Notifications",(d,w) -> notices()).show();
    }
}
