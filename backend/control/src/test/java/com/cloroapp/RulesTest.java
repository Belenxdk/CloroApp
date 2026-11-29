package com.cloroapp;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class RulesTest {
    private final Rules.Range limits = new Rules.Range(2, 3, 5, 6);

    @Test void classifiesBeforeRounding() {
        assertEquals("CRITICAL", limits.level(1.9999));
        assertEquals("WARNING", limits.level(2));
        assertEquals("NORMAL", limits.level(3));
        assertEquals("NORMAL", limits.level(5));
        assertEquals("WARNING", limits.level(5.0001));
        assertEquals("WARNING", limits.level(6));
        assertEquals("CRITICAL", limits.level(6.0001));
    }

    @Test void rejectsInvalidNumbersAndThresholds() {
        assertThrows(IllegalArgumentException.class, () -> limits.level(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> limits.level(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> limits.level(-1));
        assertThrows(IllegalArgumentException.class, () -> new Rules.Range(2, 5, 3, 6));
    }
}
