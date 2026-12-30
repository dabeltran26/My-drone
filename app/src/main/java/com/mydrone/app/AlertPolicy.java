package com.mydrone.app;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;

/**
 * Decide qué ventana de alerta mostrar. Cada alerta sale una vez y solo vuelve a salir
 * si el problema desapareció durante un rato (la señal suele oscilar).
 */
final class AlertPolicy {
    /** En orden de prioridad. */
    enum Alert {BATTERY_CRITICAL, BATTERY_LOW, CONTROL_WEAK, GPS_WEAK}

    static final long REARM_MS = 30_000;

    private final EnumSet<Alert> shown = EnumSet.noneOf(Alert.class);
    private final Map<Alert, Long> clearedSince = new EnumMap<>(Alert.class);

    /** Devuelve la alerta nueva que toca mostrar, o null. */
    Alert next(Health health, boolean flying, long now) {
        if (health == null) {
            shown.clear();
            clearedSince.clear();
            return null;
        }
        Alert result = null;
        for (Alert alert : Alert.values()) {
            if (!active(alert, health, flying)) {
                Long since = clearedSince.get(alert);
                if (since == null) {
                    clearedSince.put(alert, now);
                } else if (now - since >= REARM_MS) {
                    shown.remove(alert);
                }
                continue;
            }
            clearedSince.remove(alert);
            if (result == null && !shown.contains(alert)) {
                result = alert;
                shown.add(alert);
                if (alert == Alert.BATTERY_CRITICAL) {
                    shown.add(Alert.BATTERY_LOW);
                }
            }
        }
        return result;
    }

    private static boolean active(Alert alert, Health health, boolean flying) {
        switch (alert) {
            case BATTERY_CRITICAL:
                return health.batteryCritical;
            case BATTERY_LOW:
                return health.batteryLow || health.batteryCritical;
            case CONTROL_WEAK:
                return flying && health.controlWeak();
            default:
                return flying && health.gpsWeak();
        }
    }
}
