package app.watt.charging;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public final class WattWidget extends AppWidgetProvider {
    static PendingIntent open(Context context) {
        Intent i = new Intent(context, MainActivity.class).addFlags(
            Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(context, 1, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static RemoteViews views(Context c, Reading r) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.power, r == null ? "Watt" : r.widgetTitle());
        v.setTextViewText(R.id.detail, r == null ? "Tap to enable" : r.widgetText());
        v.setOnClickPendingIntent(R.id.tile, open(c));
        return v;
    }

    static void update(Context c, Reading r) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        if (manager == null) return;
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, WattWidget.class));
        if (ids.length > 0) manager.updateAppWidget(ids, views(c, r));
    }

    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        boolean on = Meter.enabled(c) && Monitor.liveAllowed(c);
        manager.updateAppWidget(ids, views(c, on ? Meter.of(c).once() : null));
    }
}
