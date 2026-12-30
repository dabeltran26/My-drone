package com.mydrone.app;

/** Batería, GPS y señal del control, con las reglas de cuándo avisar. */
final class Health {
    static final int UNKNOWN = -1;
    static final int WEAK_SIGNAL = 40;

    /** Umbrales de batería que calcula el propio drone. */
    final boolean batteryLow;
    final boolean batteryCritical;
    /** Nombre del enum GPSSignalLevel del SDK, o null sin dato. */
    final String gps;
    final int controlSignal;

    Health(boolean batteryLow, boolean batteryCritical, String gps, int controlSignal) {
        this.batteryLow = batteryLow;
        this.batteryCritical = batteryCritical;
        this.gps = gps;
        this.controlSignal = controlSignal;
    }

    /** Según el SDK, desde LEVEL_3 el drone puede mantenerse estable en el aire. */
    boolean gpsWeak() {
        return "NONE".equals(gps) || "LEVEL_0".equals(gps) || "LEVEL_1".equals(gps) || "LEVEL_2".equals(gps);
    }

    boolean controlWeak() {
        return controlSignal != UNKNOWN && controlSignal < WEAK_SIGNAL;
    }
}
