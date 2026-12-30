package app.watt.charging;

import org.junit.Test;
import static org.junit.Assert.*;
import static android.os.BatteryManager.*;

public class ReadingTest {
    private static Reading wired(int mv,int ua) {
        return new Reading(71,BATTERY_PLUGGED_AC,BATTERY_STATUS_CHARGING,mv,ua,false);
    }
    @Test public void voltsTimesAmpsInCorrectUnits() {
        Reading r = wired(4100,4500000);
        assertEquals(18.45,r.watts,0.000001);
        assertEquals("18.5 W",r.power());
        assertEquals("4.100 V   ×   4.500 A",r.detail());
        assertEquals("18.5 W  ·  Charging  ·  71%",r.title());
        assertEquals(33.0,wired(4400,7500000).watts,0.0001);
        assertEquals("0.0 W",wired(3900,0).power());
        assertEquals("<0.1 W",wired(3900,1000).power());
    }
    @Test public void disconnectDoesNotLeaveChargingReading() {
        Reading r = new Reading(90,0,BATTERY_STATUS_CHARGING,4010,3000000,false);
        assertFalse(r.plugged());
        assertFalse(r.live());
        assertTrue(Double.isNaN(r.watts));
        assertEquals("Unplugged",r.status());
        assertEquals(0,Meter.delay(r,true));
        assertEquals(0,Meter.delay(r,false));
    }
    @Test public void noFalsePositiveFromDrainingOrMissingSensor() {
        assertEquals(Reading.State.DRAINING,wired(4000,-470000).state);
        assertEquals(Reading.State.NO_DATA,wired(4000,Integer.MIN_VALUE).state);
        assertEquals(Reading.State.NO_DATA,wired(-1,4700000).state);
        assertEquals(Reading.State.NO_DATA,wired(4200000,4700000).state);
        assertEquals(Reading.State.NO_DATA,wired(4000,Integer.MAX_VALUE).state);
        assertEquals(Reading.State.DRAINING,new Reading(20,1,BATTERY_STATUS_DISCHARGING,4200,5100000,false).state);
    }
    @Test public void statusPrecedesStaleCurrentAndPercentage() {
        Reading full = new Reading(100,1,BATTERY_STATUS_FULL,4500,1600000,false);
        assertEquals("Fully charged",full.lead());
        Reading paused = new Reading(80,1,BATTERY_STATUS_NOT_CHARGING,4150,-100000,false);
        assertEquals("Charging paused",paused.lead());
        assertEquals(30000,Meter.delay(paused,false));
        assertFalse(paused.live());
        assertFalse(full.live());
        assertEquals("—",new Reading(130,0,1,0,0,false).level());
    }
    @Test public void sourceAndAverageAreExplicit() {
        Reading r = new Reading(88,BATTERY_PLUGGED_WIRELESS,BATTERY_STATUS_CHARGING,4100,2500000,true);
        assertEquals("Wireless",r.source());
        assertEquals("Avg. 10.3 W",r.lead());
        assertTrue(r.title().contains("Avg."));
        assertEquals(2000,Meter.delay(r,true));
        assertEquals(12000,Meter.delay(r,false));
        assertEquals("USB",new Reading(55,2,2,4000,3000000,false).source());
    }
}
