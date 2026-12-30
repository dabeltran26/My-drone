package com.mydrone.app;

import java.util.Locale;

/** Conversión de los datos del drone a texto. Sin dependencias de Android ni del SDK. */
final class Formats {
    private static final String NONE = "sin dato";
    private static final String[] CARDINALS = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};

    private Formats() {
    }

    /** DJI entrega el rumbo entre -180 y 180; se pasa a 0-360. */
    static float normalizeHeading(float degrees) {
        float value = degrees % 360f;
        return value < 0 ? value + 360f : value;
    }

    static String cardinal(float degrees) {
        return CARDINALS[Math.round(normalizeHeading(degrees) / 45f) % 8];
    }

    static String heading(float degrees) {
        if (Float.isNaN(degrees)) {
            return NONE;
        }
        int rounded = Math.round(normalizeHeading(degrees)) % 360;
        return rounded + "° " + cardinal(degrees);
    }

    static String height(float meters) {
        if (Float.isNaN(meters)) {
            return NONE;
        }
        float tenths = Math.round(meters * 10) / 10f;
        if (Math.abs(tenths) >= 10 || tenths == Math.round(tenths)) {
            return Math.round(tenths) + " m";
        }
        return String.format(Locale.US, "%.1f m", tenths);
    }

    /** level es el nombre del enum FlightWindWarning del SDK. */
    static String windWarning(String level) {
        if ("LEVEL_0".equals(level)) {
            return "sin alerta";
        }
        if ("LEVEL_1".equals(level)) {
            return "viento fuerte";
        }
        if ("LEVEL_2".equals(level)) {
            return "viento MUY fuerte";
        }
        return "sin dato";
    }

    /** La velocidad llega en decímetros por segundo. */
    static String windSpeed(int decimetersPerSecond) {
        return String.format(Locale.US, "%.1f m/s", decimetersPerSecond / 10f);
    }

    static String windDirection(String direction) {
        switch (direction) {
            case "WINDLESS": return "en calma";
            case "NORTH": return "N";
            case "NORTH_EAST": return "NE";
            case "EAST": return "E";
            case "SOUTH_EAST": return "SE";
            case "SOUTH": return "S";
            case "SOUTH_WEST": return "SO";
            case "WEST": return "O";
            case "NORTH_WEST": return "NO";
            default: return NONE;
        }
    }
}
