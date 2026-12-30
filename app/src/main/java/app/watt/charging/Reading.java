package app.watt.charging;

import android.os.BatteryManager;
import java.util.Locale;

final class Reading {
    enum State { UNPLUGGED, CHARGING, FULL, PAUSED, DRAINING, NO_DATA }
    final State state;
    final int percent, plug, mv, ua;
    final boolean average;
    final double watts;

    Reading(int percent, int plug, int status, int millivolts, int microamps, boolean average) {
        this.percent = percent >= 0 && percent <= 100 ? percent : -1;
        this.plug = Math.max(0, plug);
        this.mv = millivolts;
        this.ua = microamps;
        this.average = average;
        // Never silently turn a discharge into a positive charge. Android reports
        // unsupported int properties as MIN_VALUE for modern target versions.
        if (this.plug == 0) state = State.UNPLUGGED;
        else if (status == BatteryManager.BATTERY_STATUS_FULL) state = State.FULL;
        else if (status == BatteryManager.BATTERY_STATUS_NOT_CHARGING) state = State.PAUSED;
        else if (microamps == Integer.MIN_VALUE || Math.abs((long) microamps) > 40000000L
                || millivolts < 1800 || millivolts > 15000) state = State.NO_DATA;
        else if (microamps < 0 || status == BatteryManager.BATTERY_STATUS_DISCHARGING) state = State.DRAINING;
        else state = State.CHARGING;
        watts = state == State.CHARGING ? millivolts * (double) microamps / 1_000_000_000.0 : Double.NaN;
    }

    boolean plugged() { return plug > 0; }
    boolean live() { return state == State.CHARGING; }
    String level() { return percent < 0 ? "—" : percent + "%"; }
    String number() {
        if (!live()) return "—";
        if (watts > 0 && watts < 0.05) return "<0.1";
        return String.format(Locale.US, "%.1f", watts);
    }
    String power() { return number() + " W"; }
    String status() {
        switch (state) {
            case FULL: return "Fully charged";
            case PAUSED: return "Charging paused";
            case DRAINING: return "Battery draining";
            case NO_DATA: return "Reading unavailable";
            case CHARGING: return average ? "Avg. charging" : "Charging";
            default: return "Unplugged";
        }
    }
    String lead() { return live() ? (average ? "Avg. " : "") + power() : status(); }
    String source() {
        if ((plug & BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0) return "Wireless";
        if ((plug & BatteryManager.BATTERY_PLUGGED_USB) != 0) return "USB";
        if ((plug & BatteryManager.BATTERY_PLUGGED_AC) != 0) return "Wired";
        return "Connected";
    }
    String detail() {
        switch (state) {
            case UNPLUGGED: return "Plug in to measure power";
            case FULL: return "Battery is full";
            case PAUSED: return "Connected to power";
            case NO_DATA: return "Waiting for battery data";
            case DRAINING: return "No net power going in";
            default: return String.format(Locale.US, "%.3f V   ×   %.3f A", mv / 1000.0, ua / 1000000.0);
        }
    }
    String title() {
        if (live()) return power() + "  ·  " + status() + "  ·  " + level();
        return status() + "  ·  " + level();
    }
    String subtitle() {
        return live() ? source() + "   ·   " + detail() : detail();
    }
    String widgetTitle() {
        if (live()) return power();
        switch (state) {
            case FULL: return "Full";
            case PAUSED: return "Paused";
            case DRAINING: return "Draining";
            default: return "— W";
        }
    }
    String widgetText() { return (live() ? status() : (plugged() ? source() : status())) + " · " + level(); }
}
