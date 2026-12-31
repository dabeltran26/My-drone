package com.mydrone.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FollowControllerTest {
    private static FollowMath.Position at(float bearing, float distance) {
        return new FollowMath.Position(bearing, distance);
    }

    /** La misma lectura varias veces, como si el objetivo se quedara ahí. */
    private static float settle(FollowController c, float distance) {
        float result = 0;
        for (int i = 0; i < 4; i++) {
            result = c.forward(at(0, distance), 0.1f);
        }
        return result;
    }

    @Test
    public void personForwardAndBack() {
        FollowController c = new FollowController(FollowProfile.PERSON, 2, 8);
        assertEquals(0, settle(c, 8.8f), 0);
        assertEquals(2, settle(c, 9.5f), 0);
        assertEquals(2, settle(c, 8.6f), 0);
        assertEquals(0, settle(c, 8.2f), 0);
        assertEquals(0, settle(c, 7.2f), 0);
        assertEquals(-1, settle(c, 6.5f), 0);
        assertEquals(0, settle(c, 7.8f), 0);
    }

    @Test
    public void carNeedsTwoMetersToAdvance() {
        FollowController c = new FollowController(FollowProfile.CAR, 1, 10);
        assertEquals(0, settle(c, 11.8f), 0);
        assertEquals(1, settle(c, 12.5f), 0);
    }

    @Test
    public void cutOffOnlyMovesBack() {
        FollowController c = new FollowController(FollowProfile.PERSON, 1, 8);
        assertEquals(0, c.forward(new FollowMath.Position(0, 15, true), 0.1f), 0);
        assertEquals(-1, c.forward(new FollowMath.Position(0, 5, true), 0.1f), 0);
    }

    @Test
    public void stopsWithoutDataOrWhenNotAligned() {
        FollowController c = new FollowController(FollowProfile.PERSON, 2, 8);
        assertEquals(0, c.forward(null, 0.1f), 0);
        assertEquals(0, c.forward(at(0, Float.NaN), 0.1f), 0);
        assertEquals(0, c.forward(at(30, 15), 0.1f), 0);
    }

    @Test
    public void backingHasALimit() {
        FollowController c = new FollowController(FollowProfile.PERSON, 1, 12);
        float total = 0;
        for (int i = 0; i < 300; i++) {
            total -= c.forward(at(0, 5), 0.1f) * 0.1f;
        }
        assertTrue(total > 9.8f && total < 10.2f);
    }

    @Test
    public void turnsTowardsTheTargetWithALimit() {
        FollowController c = new FollowController(FollowProfile.PERSON, 1, 8);
        assertEquals(0, c.turn(at(2, 10)), 0);
        assertEquals(15, c.turn(at(10, 10)), 0.001f);
        assertEquals(-45, c.turn(at(-60, 10)), 0);
    }

    @Test
    public void followDistanceHasLimits() {
        assertEquals(4, new FollowController(FollowProfile.PERSON, 1, 2).followDistance(), 0);
        assertEquals(6, new FollowController(FollowProfile.CAR, 1, 2).followDistance(), 0);
        assertEquals(20, new FollowController(FollowProfile.PERSON, 1, 35).followDistance(), 0);
    }
}
