package io.github.waldas1981.universalhammer.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeometryTest {
    @Test
    void ringHasRequestedNumberOfDistinctPoints() {
        List<Geometry.Point> points = Geometry.ring(10.0, 64.0, -3.0, 4.0, 8);
        assertEquals(8, points.size());
        assertEquals(14.0, points.get(0).x(), 0.0001);
        assertEquals(10.0, points.get(2).x(), 0.0001);
        assertEquals(1.0, points.get(2).z(), 0.0001);
    }

    @Test
    void radiusChecksIncludeBoundaryAndRejectInvalidValues() {
        assertTrue(Geometry.withinRadius(0, 0, 0, 3, 4, 0, 5));
        assertFalse(Geometry.withinRadius(0, 0, 0, 3, 4, 1, 5));
        assertFalse(Geometry.withinRadius(0, 0, 0, 0, 0, 0, -1));
    }

    @Test
    void interpolationIsClamped() {
        assertEquals(10.0, Geometry.lerp(0.0, 20.0, 0.5));
        assertEquals(0.0, Geometry.lerp(0.0, 20.0, -1.0));
        assertEquals(20.0, Geometry.lerp(0.0, 20.0, 2.0));
    }
}
