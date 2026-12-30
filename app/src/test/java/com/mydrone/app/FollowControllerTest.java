package com.mydrone.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FollowControllerTest {
    private static FollowMath.Position at(float bearing, float distance) {
        return new FollowMath.Position(bearing, distance);
    }

    @Test
    public void constantSpeedUntilTheFollowDistance() {
        FollowController c = new FollowController(2, 8);
        assertEquals(0, c.forward(at(0, 9)), 0);
        assertEquals(2, c.forward(at(0, 11)), 0);
        assertEquals(2, c.forward(at(0, 8.5f)), 0);
        assertEquals(0, c.forward(at(0, 8)), 0);
    }

    @Test
    public void neverGoesBackAndStopsWithoutData() {
        FollowController c = new FollowController(2, 8);
        assertEquals(0, c.forward(at(0, 2)), 0);
        assertEquals(0, c.forward(null), 0);
        assertEquals(0, c.forward(at(0, Float.NaN)), 0);
        assertEquals(0, c.forward(at(30, 15)), 0);
    }

    @Test
    public void turnsTowardsTheTargetWithALimit() {
        FollowController c = new FollowController(1, 8);
        assertEquals(0, c.turn(at(2, 10)), 0);
        assertEquals(15, c.turn(at(10, 10)), 0.001f);
        assertEquals(-45, c.turn(at(-60, 10)), 0);
    }

    @Test
    public void followDistanceHasLimits() {
        assertEquals(6, new FollowController(1, 2).followDistance(), 0);
        assertEquals(20, new FollowController(1, 35).followDistance(), 0);
    }
}
