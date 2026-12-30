package com.mydrone.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class TargetTrackerTest {
    private static final float[] RED = {1, 0};
    private static final float[] BLUE = {0, 1};

    private static Detection at(float x, float[] colors) {
        return new Detection(true, x - 0.05f, 0.3f, x + 0.05f, 0.6f, colors);
    }

    private static TargetTracker following(Detection first) {
        TargetTracker tracker = new TargetTracker();
        tracker.update(Collections.singletonList(first), 0);
        tracker.select(tracker.visible(0).get(0).id);
        return tracker;
    }

    @Test
    public void followsTheSelectedOne() {
        TargetTracker tracker = following(at(0.3f, RED));
        tracker.update(Arrays.asList(at(0.8f, RED), at(0.34f, RED)), 100);
        assertEquals(0.34f, tracker.selected().detection.centerX(), 0.001f);
        assertEquals(1, tracker.selected().id);
    }

    @Test
    public void lostAfterOneSecondAndDoesNotComeBack() {
        TargetTracker tracker = following(at(0.3f, RED));
        tracker.update(Collections.emptyList(), 900);
        assertNotNull(tracker.selected());
        tracker.update(Collections.emptyList(), 1100);
        assertTrue(tracker.lost());
        tracker.update(Collections.singletonList(at(0.3f, RED)), 1200);
        assertNull(tracker.selected());
    }

    @Test
    public void doesNotJumpToADifferentColor() {
        TargetTracker tracker = following(at(0.3f, RED));
        tracker.update(Collections.singletonList(at(0.31f, BLUE)), 100);
        assertEquals(0, tracker.selected().seenAt);
    }

    @Test
    public void twoAlikeCandidatesMeanLost() {
        TargetTracker tracker = following(at(0.5f, RED));
        tracker.update(Arrays.asList(at(0.47f, RED), at(0.53f, RED)), 100);
        assertTrue(tracker.lost());
    }
}
