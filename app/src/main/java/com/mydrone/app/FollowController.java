package com.mydrone.app;

/** Decide cuánto girar y avanzar. Avanza a velocidad constante y nunca retrocede. */
final class FollowController {
    static final float MIN_DISTANCE = 6;
    static final float MAX_DISTANCE = 20;
    private static final float RESTART_MARGIN = 2;
    private static final float CENTERED = 3;
    private static final float ALIGNED = 20;
    private static final float TURN_GAIN = 1.5f;
    private static final float MAX_TURN = 45;

    private final float speed;
    private final float followDistance;
    private boolean moving;

    FollowController(float speed, float startDistance) {
        this.speed = speed;
        followDistance = Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, startDistance));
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

    /** Metros por segundo. Sin objetivo o sin distancia fiable, se detiene. */
    float forward(FollowMath.Position target) {
        if (target == null || Float.isNaN(target.distance)
                || target.distance <= followDistance || Math.abs(target.bearing) > ALIGNED) {
            moving = false;
        } else if (target.distance > followDistance + RESTART_MARGIN) {
            moving = true;
        }
        return moving ? speed : 0;
    }
}
