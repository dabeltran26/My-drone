package com.mydrone.app;

/**
 * Recuerda la última posición de las palancas. El control puede avisar solo cuando algo cambia,
 * así que el silencio no significa ni que dejaron de leerse ni que se soltaron.
 */
final class StickWatch {
    static final int DEADZONE = 60;
    static final long HOLD_MS = 1000;

    private int leftX;
    private int leftY;
    private int rightX;
    private int rightY;
    private boolean pause;
    private boolean goHome;
    private boolean verified;
    private long activeAt = -HOLD_MS;
    private int readings;

    synchronized void left(int x, int y, long now) {
        boolean before = active();
        leftX = x;
        leftY = y;
        stickRead(before, outside(x, y), now);
    }

    synchronized void right(int x, int y, long now) {
        boolean before = active();
        rightX = x;
        rightY = y;
        stickRead(before, outside(x, y), now);
    }

    synchronized void pauseButton(boolean pressed, long now) {
        boolean before = active();
        pause = pressed;
        touched(before, now);
    }

    synchronized void goHomeButton(boolean pressed, long now) {
        boolean before = active();
        goHome = pressed;
        touched(before, now);
    }

    private void stickRead(boolean before, boolean movedNow, long now) {
        readings++;
        verified |= movedNow;
        touched(before, now);
    }

    /** Al moverse y también al soltar empieza a contar el margen. */
    private void touched(boolean before, long now) {
        if (before || active()) {
            activeAt = now;
        }
    }

    private boolean active() {
        return pause || goHome || outside(leftX, leftY) || outside(rightX, rightY);
    }

    private static boolean outside(int x, int y) {
        return Math.abs(x) > DEADZONE || Math.abs(y) > DEADZONE;
    }

    /** Se ha visto moverse una palanca desde que se conectó el control. */
    synchronized boolean verified() {
        return verified;
    }

    synchronized boolean moved(long now) {
        return active() || now - activeAt < HOLD_MS;
    }

    synchronized void reset() {
        leftX = leftY = rightX = rightY = 0;
        pause = goHome = verified = false;
        activeAt = -HOLD_MS;
        readings = 0;
    }

    synchronized String describe() {
        return "Palancas I " + leftX + "," + leftY + " · D " + rightX + "," + rightY + " · " + readings + " lecturas";
    }
}
