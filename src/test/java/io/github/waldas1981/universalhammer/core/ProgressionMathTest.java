package io.github.waldas1981.universalhammer.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProgressionMathTest {
    @Test
    void levelsAndThresholdsAreConsistent() {
        assertEquals(1, ProgressionMath.levelForExperience(0, 250, 20));
        assertEquals(2, ProgressionMath.levelForExperience(250, 250, 20));
        assertEquals(20, ProgressionMath.levelForExperience(Long.MAX_VALUE, 250, 20));
        assertEquals(750, ProgressionMath.experienceForLevel(4, 250));
    }

    @Test
    void upgradesHavePredictableCostsAndLimits() {
        assertEquals(100, ProgressionMath.upgradeCost(100, 0));
        assertEquals(300, ProgressionMath.upgradeCost(100, 2));
        assertTrue(ProgressionMath.canUpgrade(300, 100, 2, 5));
        assertFalse(ProgressionMath.canUpgrade(299, 100, 2, 5));
        assertFalse(ProgressionMath.canUpgrade(9999, 100, 5, 5));
    }
}
