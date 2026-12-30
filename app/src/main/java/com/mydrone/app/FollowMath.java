package com.mydrone.app;

/** Calcula dónde está el objetivo respecto al drone, suponiendo suelo plano. */
final class FollowMath {
    /** Tangentes de medio campo de visión del video 16:9 del Mavic Mini (valores aproximados). */
    private static final double TAN_HALF_WIDTH = 0.708;
    private static final double TAN_HALF_HEIGHT = 0.398;
    /** Si la caja toca el borde de abajo, los pies no se ven: está más cerca de lo calculado. */
    private static final float CUT_OFF = 0.97f;

    static final class Position {
        /** Grados a girar; positivo, a la derecha. */
        final float bearing;
        /** Metros en horizontal; NaN si no se puede calcular. */
        final float distance;

        Position(float bearing, float distance) {
            this.bearing = bearing;
            this.distance = distance;
        }
    }

    /** cameraPitch en grados, negativo hacia abajo; height, metros sobre el suelo. */
    static Position locate(Detection target, float cameraPitch, float height) {
        double right = (target.centerX() - 0.5) * 2 * TAN_HALF_WIDTH;
        double below = (target.bottom - 0.5) * 2 * TAN_HALF_HEIGHT;
        double tilt = Math.toRadians(-cameraPitch);
        double forward = Math.cos(tilt) - below * Math.sin(tilt);
        double down = Math.sin(tilt) + below * Math.cos(tilt);
        double flat = Math.hypot(forward, right);
        float bearing = (float) Math.toDegrees(Math.atan2(right, forward));
        // Con menos de 5 grados hacia abajo el cálculo no es fiable.
        boolean usable = down > flat * Math.tan(Math.toRadians(5))
                && target.bottom < CUT_OFF && height > 0;
        return new Position(bearing, usable ? (float) (height * flat / down) : Float.NaN);
    }
}
