package com.mydrone.app;

import static com.mydrone.app.FollowRules.Block;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.function.Consumer;

public class FollowRulesTest {
    private static FollowRules.State good() {
        FollowRules.State s = new FollowRules.State();
        s.flying = true;
        s.hasTarget = true;
        s.height = 10;
        s.batteryPercent = 80;
        s.controlSignal = 90;
        s.gps = "LEVEL_5";
        s.wind = "LEVEL_0";
        s.sticksKnown = true;
        s.videoAgeMs = 30;
        s.detectionAgeMs = 100;
        s.flightDataAgeMs = 100;
        s.homeSet = true;
        s.homeDistance = 10;
        s.targetDistance = 12;
        return s;
    }

    private static Block start(Consumer<FollowRules.State> change) {
        FollowRules.State s = good();
        change.accept(s);
        return FollowRules.startBlock(s);
    }

    private static Block stop(Consumer<FollowRules.State> change) {
        FollowRules.State s = good();
        change.accept(s);
        return FollowRules.stopReason(s);
    }

    @Test
    public void allGood() {
        assertNull(FollowRules.startBlock(good()));
        assertNull(FollowRules.stopReason(good()));
    }

    @Test
    public void lowBatteryOrSignalForbidsAndStops() {
        assertEquals(Block.BATTERY, start(s -> s.batteryPercent = 29));
        assertEquals(Block.BATTERY, stop(s -> s.batteryLow = true));
        assertEquals(Block.BATTERY, start(s -> s.batteryPercent = -1));
        assertEquals(Block.SIGNAL, start(s -> s.controlSignal = 49));
        assertEquals(Block.SIGNAL, start(s -> s.controlSignal = -1));
        assertEquals(Block.SIGNAL, stop(s -> s.controlSignal = 39));
    }

    @Test
    public void lostTargetAndSticksStop() {
        assertEquals(Block.TARGET_LOST, stop(s -> s.targetLost = true));
        assertEquals(Block.STICKS_MOVED, stop(s -> s.sticksMoved = true));
        assertEquals(Block.STICKS_UNKNOWN, start(s -> s.sticksKnown = false));
    }

    @Test
    public void carsNeedMoreHeightAndDistance() {
        assertEquals(Block.HEIGHT, start(s -> {
            s.profile = FollowProfile.CAR;
            s.height = 2.5f;
        }));
        assertEquals(Block.TOO_CLOSE, start(s -> {
            s.profile = FollowProfile.CAR;
            s.targetDistance = 5;
        }));
        assertNull(start(s -> s.targetDistance = 5));
    }

    @Test
    public void startNeedsDistanceAndVisibleFeet() {
        assertEquals(Block.TOO_CLOSE, start(s -> s.targetDistance = 3));
        assertEquals(Block.FEET_HIDDEN, start(s -> s.targetCutOff = true));
        assertNull(stop(s -> s.targetCutOff = true));
        assertEquals(Block.HEIGHT, stop(s -> s.height = 1.4f));
        assertNull(stop(s -> s.height = 1.6f));
    }

    @Test
    public void flightConditions() {
        assertEquals(Block.NOT_FLYING, start(s -> s.flying = false));
        assertEquals(Block.BUSY, stop(s -> s.busy = true));
        assertEquals(Block.HEIGHT, start(s -> s.height = 1.9f));
        assertNull(start(s -> s.height = 2));
        assertEquals(Block.GPS, start(s -> s.gps = "LEVEL_3"));
        assertNull(stop(s -> s.gps = "LEVEL_3"));
        assertEquals(Block.GPS, stop(s -> s.gps = "LEVEL_2"));
        assertEquals(Block.TOO_FAR, stop(s -> s.homeDistance = 51));
        assertEquals(Block.NO_POSITION, start(s -> s.homeDistance = Float.NaN));
        assertEquals(Block.NO_HOME, start(s -> s.homeSet = false));
        assertEquals(Block.WIND, stop(s -> s.wind = "LEVEL_1"));
        assertEquals(Block.VIDEO_LATE, stop(s -> s.detectionAgeMs = 600));
        assertEquals(Block.CAMERA_ANGLE, start(s -> s.targetDistance = Float.NaN));
    }
}
