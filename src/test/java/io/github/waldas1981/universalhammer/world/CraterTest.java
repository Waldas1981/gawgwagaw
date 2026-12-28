package io.github.waldas1981.universalhammer.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraterTest {

    @Test
    void radiiDefineTheDamageAndEffectFootprint() {
        // Summon impact particles and the fall telegraph ring are sized from
        // these constants, so they must stay glued to the dug profile.
        assertEquals(1.5, Crater.DEEP_RADIUS, 0.0);
        assertEquals(2.5, Crater.MID_RADIUS, 0.0);
        assertEquals(3.0, Crater.RADIUS, 0.0);
    }

    @Test
    void depthProfileStepsDownFromCentre() {
        assertEquals(3, Crater.depthAt(0.0));
        assertEquals(3, Crater.depthAt(1.4));
        assertEquals(2, Crater.depthAt(1.5));
        assertEquals(2, Crater.depthAt(2.4));
        assertEquals(1, Crater.depthAt(2.5));
        assertEquals(1, Crater.depthAt(2.99));
        assertEquals(0, Crater.depthAt(3.0));
        assertEquals(0, Crater.depthAt(12.0));
    }
}
