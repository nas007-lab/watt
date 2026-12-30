package app.watt.charging;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Restart extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            if (Meter.enabled(c) && Monitor.liveAllowed(c)) Monitor.begin(c);
            else WattWidget.update(c, null);
        }
    }
}
