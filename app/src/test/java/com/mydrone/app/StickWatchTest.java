package com.mydrone.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StickWatchTest {
    @Test
    public void centeredReadingsDoNotVerify() {
        StickWatch watch = new StickWatch();
        assertFalse(watch.verified());
        watch.left(0, 0, 100);
        watch.right(20, -30, 200);
        assertFalse(watch.verified());
        assertFalse(watch.moved(300));
    }

    @Test
    public void staysVerifiedWhileTheSticksRest() {
        StickWatch watch = new StickWatch();
        watch.left(0, 400, 100);
        watch.left(0, 0, 200);
        assertTrue(watch.verified());
        assertTrue(watch.moved(1100));
        assertFalse(watch.moved(1200));
        assertTrue(watch.verified());
    }

    @Test
    public void heldStickKeepsCountingWithoutNewReadings() {
        StickWatch watch = new StickWatch();
        watch.right(-300, 0, 100);
        assertTrue(watch.moved(60_000));
        watch.left(0, 0, 60_000);
        assertTrue(watch.moved(120_000));
        watch.right(0, 0, 120_000);
        assertFalse(watch.moved(121_000));
    }

    @Test
    public void buttonsCountAsMovedButDoNotVerify() {
        StickWatch watch = new StickWatch();
        watch.pauseButton(true, 100);
        assertTrue(watch.moved(5000));
        watch.pauseButton(false, 5000);
        assertFalse(watch.moved(6000));
        assertFalse(watch.verified());
    }

    @Test
    public void resetForgetsEverything() {
        StickWatch watch = new StickWatch();
        watch.left(500, 0, 100);
        watch.reset();
        assertFalse(watch.verified());
        assertFalse(watch.moved(200));
    }
}
