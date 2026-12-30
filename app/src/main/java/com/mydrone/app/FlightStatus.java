package com.mydrone.app;

/** Estado de vuelo y qué acciones tienen sentido en cada momento. */
final class FlightStatus {
    static final FlightStatus DISCONNECTED = new FlightStatus(false, false, false, false, false, false, false, false, 0, 0);

    final boolean connected;
    final boolean flying;
    final boolean motorsOn;
    final boolean takingOff;
    final boolean landing;
    final boolean goingHome;
    final boolean needsLandingConfirmation;
    final boolean homeSet;
    final int goHomeHeight;
    final int satellites;

    FlightStatus(boolean connected, boolean flying, boolean motorsOn, boolean takingOff, boolean landing,
                 boolean goingHome, boolean needsLandingConfirmation, boolean homeSet,
                 int goHomeHeight, int satellites) {
        this.connected = connected;
        this.flying = flying;
        this.motorsOn = motorsOn;
        this.takingOff = takingOff;
        this.landing = landing;
        this.goingHome = goingHome;
        this.needsLandingConfirmation = needsLandingConfirmation;
        this.homeSet = homeSet;
        this.goHomeHeight = goHomeHeight;
        this.satellites = satellites;
    }

    boolean canTakeOff() {
        return connected && !flying && !motorsOn;
    }

    boolean canLand() {
        return connected && flying && !landing;
    }

    boolean canGoHome() {
        return connected && flying && homeSet && !goingHome;
    }

    boolean canStop() {
        return connected && (takingOff || landing || goingHome);
    }

    boolean canConfirmLanding() {
        return connected && needsLandingConfirmation;
    }
}
