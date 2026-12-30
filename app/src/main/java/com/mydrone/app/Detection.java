package com.mydrone.app;

/** Persona o carro visto en un cuadro. Las posiciones van de 0 a 1 respecto al video. */
final class Detection {
    final boolean person;
    final float left;
    final float top;
    final float right;
    final float bottom;
    /** Histograma de color normalizado, para no confundir objetivos parecidos en posición. */
    final float[] colors;

    Detection(boolean person, float left, float top, float right, float bottom, float[] colors) {
        this.person = person;
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        this.colors = colors;
    }

    float centerX() {
        return (left + right) / 2;
    }

    float centerY() {
        return (top + bottom) / 2;
    }

    float width() {
        return right - left;
    }

    float height() {
        return bottom - top;
    }
}
