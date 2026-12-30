package com.mydrone.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FlightStatusTest {
    private static FlightStatus status(boolean flying, boolean motors, boolean landing,
                                       boolean goingHome, boolean homeSet) {
        return new FlightStatus(true, flying, motors, false, landing, goingHome, false, homeSet, 30, 10);
    }

    @Test
    public void nothingWhenDisconnected() {
        FlightStatus s = FlightStatus.DISCONNECTED;
        assertFalse(s.canTakeOff() || s.canLand() || s.canGoHome() || s.canStop() || s.canConfirmLanding());
    }

    @Test
    public void onTheGroundOnlyTakeOff() {
        FlightStatus s = status(false, false, false, false, true);
        assertTrue(s.canTakeOff());
        assertFalse(s.canLand() || s.canGoHome() || s.canStop());
        assertFalse(status(false, true, false, false, true).canTakeOff());
    }

    @Test
    public void inTheAir() {
        assertTrue(status(true, true, false, false, true).canLand());
        assertTrue(status(true, true, false, false, true).canGoHome());
        assertFalse(status(true, true, false, false, false).canGoHome());
        assertTrue(status(true, true, false, true, true).canStop());
        assertTrue(status(true, true, true, false, true).canStop());
        assertFalse(status(true, true, true, false, true).canLand());
    }
}
