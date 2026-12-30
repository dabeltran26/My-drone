package com.mydrone.app;

import static com.mydrone.app.AlertPolicy.Alert.BATTERY_CRITICAL;
import static com.mydrone.app.AlertPolicy.Alert.BATTERY_LOW;
import static com.mydrone.app.AlertPolicy.Alert.CONTROL_WEAK;
import static com.mydrone.app.AlertPolicy.Alert.GPS_WEAK;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HealthTest {
    private static final Health FINE = new Health(false, false, "LEVEL_4", 90);
    private static final Health WEAK = new Health(false, false, "LEVEL_2", 10);

    @Test
    public void thresholds() {
        assertTrue(WEAK.gpsWeak() && WEAK.controlWeak());
        assertFalse(FINE.gpsWeak() || FINE.controlWeak());
        Health unknown = new Health(false, false, null, Health.UNKNOWN);
        assertFalse(unknown.gpsWeak() || unknown.controlWeak());
    }

    @Test
    public void signalAndGpsOnlyInFlightAndOnce() {
        AlertPolicy policy = new AlertPolicy();
        assertNull(policy.next(WEAK, false, 0));
        assertEquals(CONTROL_WEAK, policy.next(WEAK, true, 1));
        assertEquals(GPS_WEAK, policy.next(WEAK, true, 2));
        assertNull(policy.next(WEAK, true, 3));
    }

    @Test
    public void rearmsOnlyAfterStayingClear() {
        AlertPolicy policy = new AlertPolicy();
        Health signal = new Health(false, false, "LEVEL_4", 10);
        assertEquals(CONTROL_WEAK, policy.next(signal, true, 0));
        policy.next(FINE, true, 1000);
        assertNull(policy.next(signal, true, 2000));
        policy.next(FINE, true, 3000);
        policy.next(FINE, true, 3000 + AlertPolicy.REARM_MS);
        assertEquals(CONTROL_WEAK, policy.next(signal, true, 4000 + AlertPolicy.REARM_MS));
    }

    @Test
    public void batteryEscalates() {
        AlertPolicy policy = new AlertPolicy();
        assertEquals(BATTERY_LOW, policy.next(new Health(true, false, null, 90), false, 0));
        assertEquals(BATTERY_CRITICAL, policy.next(new Health(true, true, null, 90), true, 1));
        assertNull(policy.next(new Health(true, false, null, 90), true, 2));
    }
}
