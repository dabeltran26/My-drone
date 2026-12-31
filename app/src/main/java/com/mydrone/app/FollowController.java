package com.mydrone.app;

/**
 * Decide cuánto girar y moverse para mantener la separación que había al iniciar.
 * Hacia atrás va a ciegas: lento y con un recorrido máximo.
 */
final class FollowController {
    static final float MAX_DISTANCE = 20;
    static final float MAX_BACK_SPEED = 1;
    static final float MAX_BACK_METERS = 10;
    private static final float ARRIVED = 0.3f;
    private static final float CENTERED = 3;
    private static final float ALIGNED = 20;
    private static final float TURN_GAIN = 1.5f;
    private static final float MAX_TURN = 45;

    private final FollowProfile profile;
    private final float speed;
    private final float followDistance;
    /** Últimas distancias, para que el ruido de la detección no lo haga oscilar. */
    private final float[] recent = new float[4];
    private int readings;
    private int moving;
    private float backed;

    FollowController(FollowProfile profile, float speed, float startDistance) {
        this.profile = profile;
        this.speed = speed;
        followDistance = Math.max(profile.minSeparation, Math.min(MAX_DISTANCE, startDistance));
    }

    float followDistance() {
        return followDistance;
    }

    /** Grados por segundo. */
    float turn(FollowMath.Position target) {
        if (target == null || Math.abs(target.bearing) < CENTERED) {
            return 0;
        }
        return Math.max(-MAX_TURN, Math.min(MAX_TURN, TURN_GAIN * target.bearing));
    }

    /**
     * Metros por segundo; negativo es hacia atrás. seconds es el tiempo que durará la orden.
     * Sin objetivo o sin distancia fiable, se detiene.
     */
    float forward(FollowMath.Position target, float seconds) {
        if (target == null || Float.isNaN(target.distance) || Math.abs(target.bearing) > ALIGNED) {
            moving = 0;
            readings = 0;
            return 0;
        }
        recent[readings++ % recent.length] = target.distance;
        int count = Math.min(readings, recent.length);
        float average = 0;
        for (int i = 0; i < count; i++) {
            average += recent[i] / count;
        }
        if (target.cutOff) {
            // La distancia real es menor o igual: solo sirve para saber que está cerca.
            average = target.distance;
        }

        if (average < followDistance - profile.retreatMargin) {
            moving = -1;
        } else if (!target.cutOff && average > followDistance + profile.advanceMargin) {
            moving = 1;
        }
        // Al llegar se detiene; para frenar el avance basta con la lectura más reciente.
        if (moving > 0 && (target.cutOff || Math.min(average, target.distance) <= followDistance + ARRIVED)) {
            moving = 0;
        } else if (moving < 0 && average >= followDistance - ARRIVED) {
            moving = 0;
        }

        if (moving > 0) {
            return speed;
        }
        if (moving < 0 && backed < MAX_BACK_METERS) {
            float back = Math.min(speed, MAX_BACK_SPEED);
            backed += back * seconds;
            return -back;
        }
        return 0;
    }
}
