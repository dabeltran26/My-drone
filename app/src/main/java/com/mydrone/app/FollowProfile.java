package com.mydrone.app;

/** Alturas y distancias, en metros, según se siga a una persona o a un carro. */
enum FollowProfile {
    PERSON(2, 4, 1, 1),
    CAR(3, 6, 2, 1);

    /** Altura mínima para iniciar y seguir. */
    final float minHeight;
    /** Nunca avanza hasta quedar más cerca que esto. */
    final float minSeparation;
    /** Cuánto debe alejarse el objetivo para que avance. */
    final float advanceMargin;
    /** Cuánto debe acercarse para que retroceda. */
    final float retreatMargin;

    FollowProfile(float minHeight, float minSeparation, float advanceMargin, float retreatMargin) {
        this.minHeight = minHeight;
        this.minSeparation = minSeparation;
        this.advanceMargin = advanceMargin;
        this.retreatMargin = retreatMargin;
    }
}
