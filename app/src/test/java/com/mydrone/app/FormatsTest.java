package com.mydrone.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FormatsTest {
    @Test
    public void headingIsNormalized() {
        assertEquals(270f, Formats.normalizeHeading(-90f), 0.001f);
        assertEquals(180f, Formats.normalizeHeading(-180f), 0.001f);
        assertEquals(10f, Formats.normalizeHeading(370f), 0.001f);
    }

    @Test
    public void cardinalPoints() {
        assertEquals("N", Formats.cardinal(0f));
        assertEquals("N", Formats.cardinal(-10f));
        assertEquals("E", Formats.cardinal(90f));
        assertEquals("O", Formats.cardinal(-90f));
        assertEquals("S", Formats.cardinal(180f));
    }

    @Test
    public void texts() {
        assertEquals("0° N", Formats.heading(359.8f));
        assertEquals("sin dato", Formats.heading(Float.NaN));
        assertEquals("32 m", Formats.height(32.2f));
        assertEquals("0.5 m", Formats.height(0.5f));
        assertEquals("0 m", Formats.height(0f));
        assertEquals("sin dato", Formats.height(Float.NaN));
        assertEquals("sin alerta", Formats.windWarning("LEVEL_0"));
        assertEquals("viento MUY fuerte", Formats.windWarning("LEVEL_2"));
        assertEquals("sin dato", Formats.windWarning("UNKNOWN"));
        assertEquals("3.5 m/s", Formats.windSpeed(35));
        assertEquals("SO", Formats.windDirection("SOUTH_WEST"));
    }
}
