package io.github.waldas1981.universalhammer.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraterTest {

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
