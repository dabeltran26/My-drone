package com.mydrone.app;

import static com.mydrone.app.TutorialFlow.Screen.CONTROL_FOUND;
import static com.mydrone.app.TutorialFlow.Screen.DONE;
import static com.mydrone.app.TutorialFlow.Screen.DRONE_FOUND;
import static com.mydrone.app.TutorialFlow.Screen.NO_CONTROL;
import static com.mydrone.app.TutorialFlow.Screen.NO_DRONE;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TutorialFlowTest {
    @Test
    public void controlThenDroneThenInterface() {
        TutorialFlow flow = new TutorialFlow();
        assertEquals(NO_CONTROL, flow.update(false, false, false, 0));
        assertEquals(CONTROL_FOUND, flow.update(true, false, false, 100));
        assertEquals(CONTROL_FOUND, flow.update(true, false, false, 2000));
        assertEquals(NO_DRONE, flow.update(true, false, false, 2100));
        assertEquals(DRONE_FOUND, flow.update(true, true, false, 3000));
        assertEquals(DONE, flow.update(true, true, false, 5000));
    }

    @Test
    public void bothAlreadyConnected() {
        TutorialFlow flow = new TutorialFlow();
        assertEquals(DRONE_FOUND, flow.update(true, true, false, 0));
        assertEquals(DONE, flow.update(true, true, false, 2000));
    }

    @Test
    public void controlUnplugged() {
        TutorialFlow flow = new TutorialFlow();
        flow.update(true, false, false, 0);
        assertEquals(NO_CONTROL, flow.update(false, false, false, 500));
    }

    @Test
    public void lostOnGroundReturnsAfterDelay() {
        TutorialFlow flow = done();
        assertEquals(DONE, flow.update(true, false, false, 10_000));
        assertEquals(DONE, flow.update(true, true, false, 11_000));
        assertEquals(DONE, flow.update(true, false, false, 12_000));
        assertEquals(NO_DRONE, flow.update(true, false, false, 15_000));
    }

    @Test
    public void neverCoversTheScreenInFlight() {
        TutorialFlow flow = done();
        assertEquals(DONE, flow.update(false, false, true, 10_000));
        assertEquals(DONE, flow.update(false, false, true, 60_000));
    }

    private static TutorialFlow done() {
        TutorialFlow flow = new TutorialFlow();
        flow.update(true, true, false, 0);
        flow.update(true, true, false, 2000);
        return flow;
    }
}
