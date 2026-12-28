package io.github.waldas1981.universalhammer.animation;

import org.bukkit.util.Transformation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Covers the pure parts of {@link DisplaySpring}: the TRS-to-transformation
 * mapping and interpolation-duration clamping. Gated packet sending itself
 * needs a live display entity and is exercised in-server.
 */
class DisplaySpringTest {

    @Test
    void identityValueMapsToIdentityTransformation() {
        Transformation t = DisplaySpring.toTransformation(TransformTrack.IDENTITY);
        assertEquals(0.0, t.getTranslation().x(), 1.0e-6);
        assertEquals(0.0, t.getTranslation().y(), 1.0e-6);
        assertEquals(0.0, t.getTranslation().z(), 1.0e-6);
        assertEquals(1.0, t.getScale().x(), 1.0e-6);
        assertEquals(1.0, Math.abs(t.getLeftRotation().w()), 1.0e-6);
    }

    @Test
    void degreesBecomeQuaternionComponents() {
        Transformation t = DisplaySpring.toTransformation(
                new TransformTrack.Value(1, 2, 3, 90, 0, 0, 2, 2, 2));
        assertEquals(1.0, t.getTranslation().x(), 1.0e-6);
        assertEquals(3.0, t.getTranslation().z(), 1.0e-6);
        assertEquals(2.0, t.getScale().y(), 1.0e-6);
        // 90 degrees about X: x = sin(45deg), w = cos(45deg).
        assertEquals(Math.sin(Math.PI / 4), Math.abs(t.getLeftRotation().x()), 1.0e-5);
        assertEquals(Math.cos(Math.PI / 4), Math.abs(t.getLeftRotation().w()), 1.0e-5);
    }

    @Test
    void interpolationTicksClampAtZeroAndDefaultToTwo() {
        assertEquals(0, new DisplaySpring(-3).interpolationTicks());
        assertEquals(2, new DisplaySpring().interpolationTicks());
        DisplaySpring spring = new DisplaySpring();
        spring.setInterpolationTicks(-1);
        assertEquals(0, spring.interpolationTicks());
        spring.setInterpolationTicks(4);
        assertEquals(4, spring.interpolationTicks());
    }
}
