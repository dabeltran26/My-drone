package com.mydrone.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FollowMathTest {
    private static Detection box(float x, float bottom) {
        return new Detection(true, x - 0.05f, bottom - 0.2f, x + 0.05f, bottom, new float[0]);
    }

    @Test
    public void centeredAt45Degrees() {
        FollowMath.Position p = FollowMath.locate(box(0.5f, 0.5f), -45, 10);
        assertEquals(0, p.bearing, 0.001f);
        assertEquals(10, p.distance, 0.01f);
    }

    @Test
    public void rightIsPositiveAndHigherInFrameIsFarther() {
        assertTrue(FollowMath.locate(box(0.8f, 0.5f), -45, 10).bearing > 0);
        assertTrue(FollowMath.locate(box(0.5f, 0.3f), -45, 10).distance > 10);
    }

    @Test
    public void noDistanceAtTheHorizonAndUpperBoundWhenCutOff() {
        assertTrue(Float.isNaN(FollowMath.locate(box(0.5f, 0.5f), 0, 10).distance));
        FollowMath.Position cut = FollowMath.locate(box(0.5f, 0.99f), -45, 10);
        assertTrue(cut.cutOff);
        assertTrue(cut.distance < 10);
    }
}
