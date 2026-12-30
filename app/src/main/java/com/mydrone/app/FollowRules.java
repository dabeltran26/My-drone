package com.mydrone.app;

/** Cuándo se puede iniciar el seguimiento y cuándo hay que cortarlo. */
final class FollowRules {
    /** Por debajo se puede seguir, pero solo girando: avanzar podría llevarlo contra la persona. */
    static final float MIN_ADVANCE_HEIGHT = 4;
    static final int MIN_BATTERY = 30;
    static final int MIN_SIGNAL = 50;
    static final float MAX_HOME_DISTANCE = 50;
    static final float MAX_START_TARGET_DISTANCE = 40;
    static final long MAX_DELAY_MS = 500;

    enum Block {
        NOT_FLYING, BUSY, NO_TARGET, TARGET_LOST, VIDEO_LATE, STICKS_UNKNOWN, STICKS_MOVED,
        BATTERY, SIGNAL, GPS, COMPASS, WIND, HEIGHT, NO_HOME, NO_POSITION, TOO_FAR, CAMERA_ANGLE, NOT_ACCEPTED
    }

    /** Lo que se sabe en este instante. */
    static final class State {
        boolean flying;
        /** Despegando, aterrizando o volviendo a casa. */
        boolean busy;
        boolean hasTarget;
        boolean targetLost;
        float height = Float.NaN;
        /** El seguimiento en curso puede avanzar. */
        boolean advancing;
        boolean batteryLow;
        int batteryPercent = -1;
        int controlSignal = -1;
        String gps;
        boolean compassError;
        String wind;
        boolean sticksKnown;
        boolean sticksMoved;
        long videoAgeMs = Long.MAX_VALUE;
        long detectionAgeMs = Long.MAX_VALUE;
        long flightDataAgeMs = Long.MAX_VALUE;
        boolean homeSet;
        float homeDistance = Float.NaN;
        float targetDistance = Float.NaN;
    }

    static boolean canAdvance(float height) {
        return height >= MIN_ADVANCE_HEIGHT;
    }

    /** null si se puede iniciar. */
    static Block startBlock(State s) {
        Block block = common(s);
        if (block != null) {
            return block;
        }
        if (!s.hasTarget) {
            return Block.NO_TARGET;
        }
        if (s.controlSignal < MIN_SIGNAL) {
            return Block.SIGNAL;
        }
        if (!gpsAtLeast4(s.gps)) {
            return Block.GPS;
        }
        // El drone no puede mantener una altura por debajo de donde despegó.
        if (s.height <= 0) {
            return Block.HEIGHT;
        }
        // La distancia solo hace falta para avanzar.
        if (canAdvance(s.height) && !(s.targetDistance <= MAX_START_TARGET_DISTANCE)) {
            return Block.CAMERA_ANGLE;
        }
        return null;
    }

    /** null si se puede seguir. Los márgenes son algo más amplios que al iniciar. */
    static Block stopReason(State s) {
        Block block = common(s);
        if (block != null) {
            return block;
        }
        if (s.targetLost || !s.hasTarget) {
            return Block.TARGET_LOST;
        }
        if (s.controlSignal < Health.WEAK_SIGNAL) {
            return Block.SIGNAL;
        }
        if (new Health(false, false, s.gps, 0).gpsWeak() || s.gps == null) {
            return Block.GPS;
        }
        // Si estaba avanzando y baja demasiado, se corta.
        if (s.advancing && s.height < MIN_ADVANCE_HEIGHT - 1) {
            return Block.HEIGHT;
        }
        return null;
    }

    private static Block common(State s) {
        if (!s.flying) {
            return Block.NOT_FLYING;
        }
        if (s.busy) {
            return Block.BUSY;
        }
        if (!s.sticksKnown) {
            return Block.STICKS_UNKNOWN;
        }
        if (s.sticksMoved) {
            return Block.STICKS_MOVED;
        }
        if (s.videoAgeMs > MAX_DELAY_MS || s.detectionAgeMs > MAX_DELAY_MS
                || s.flightDataAgeMs > 1000 || Float.isNaN(s.height)) {
            return Block.VIDEO_LATE;
        }
        if (s.batteryLow || s.batteryPercent < MIN_BATTERY) {
            return Block.BATTERY;
        }
        if (s.compassError) {
            return Block.COMPASS;
        }
        if ("LEVEL_1".equals(s.wind) || "LEVEL_2".equals(s.wind)) {
            return Block.WIND;
        }
        // Sin punto de casa no hay forma de limitar lo lejos que va.
        if (!s.homeSet) {
            return Block.NO_HOME;
        }
        if (Float.isNaN(s.homeDistance)) {
            return Block.NO_POSITION;
        }
        if (s.homeDistance > MAX_HOME_DISTANCE) {
            return Block.TOO_FAR;
        }
        return null;
    }

    private static boolean gpsAtLeast4(String gps) {
        return gps != null && !"NONE".equals(gps) && Integer.parseInt(gps.substring("LEVEL_".length())) >= 4;
    }
}
