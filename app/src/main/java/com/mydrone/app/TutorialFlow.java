package com.mydrone.app;

/** Decide qué pantalla del tutorial toca según lo que está conectado. */
final class TutorialFlow {
    enum Screen {NO_CONTROL, CONTROL_FOUND, NO_DRONE, DRONE_FOUND, DONE}

    /** Cuánto se ven las pantallas de "detectado" antes de avanzar. */
    static final long SUCCESS_MS = 2000;
    /** Cuánto debe durar una desconexión para volver al tutorial. */
    static final long LOST_MS = 3000;

    private Screen screen = Screen.NO_CONTROL;
    private long since;
    private long lostSince = -1;

    Screen update(boolean control, boolean drone, boolean wasFlying, long now) {
        boolean hasControl = control || drone;
        switch (screen) {
            case NO_CONTROL:
                if (drone) {
                    go(Screen.DRONE_FOUND, now);
                } else if (hasControl) {
                    go(Screen.CONTROL_FOUND, now);
                }
                break;
            case CONTROL_FOUND:
            case NO_DRONE:
                if (drone) {
                    go(Screen.DRONE_FOUND, now);
                } else if (!hasControl) {
                    go(Screen.NO_CONTROL, now);
                } else if (screen == Screen.CONTROL_FOUND && now - since >= SUCCESS_MS) {
                    go(Screen.NO_DRONE, now);
                }
                break;
            case DRONE_FOUND:
                if (!drone) {
                    go(hasControl ? Screen.NO_DRONE : Screen.NO_CONTROL, now);
                } else if (now - since >= SUCCESS_MS) {
                    go(Screen.DONE, now);
                }
                break;
            case DONE:
                // En el aire nunca se tapa la pantalla con el tutorial.
                if (drone || wasFlying) {
                    lostSince = -1;
                } else if (lostSince < 0) {
                    lostSince = now;
                } else if (now - lostSince >= LOST_MS) {
                    go(hasControl ? Screen.NO_DRONE : Screen.NO_CONTROL, now);
                }
                break;
        }
        return screen;
    }

    private void go(Screen next, long now) {
        screen = next;
        since = now;
        lostSince = -1;
    }
}
