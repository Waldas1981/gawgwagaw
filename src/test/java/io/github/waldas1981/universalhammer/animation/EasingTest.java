package io.github.waldas1981.universalhammer.animation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins the GeckoLib-adapted easing families: exact endpoints, input
 * clamping, and known mid-curve values (including intentional overshoot
 * outside 0..1 for back/elastic/bounce).
 */
class EasingTest {

    private static final List<DoubleUnaryOperator> EXTENDED_FAMILIES = List.of(
            Easing::easeInQuad, Easing::easeOutQuad, Easing::easeInOutQuad,
            Easing::easeInSine, Easing::easeOutSine, Easing::easeInOutSine,
            Easing::easeInQuart, Easing::easeOutQuart, Easing::easeInOutQuart,
            Easing::easeInBack, Easing::easeOutBack, Easing::easeInOutBack,
            Easing::easeInElastic, Easing::easeOutElastic, Easing::easeInOutElastic,
            Easing::easeInBounce, Easing::easeOutBounce, Easing::easeInOutBounce);

    @Test
    void extendedFamiliesHitExactEndpoints() {
        for (DoubleUnaryOperator easing : EXTENDED_FAMILIES) {
            assertEquals(0.0, easing.applyAsDouble(0.0), 1.0e-9);
            assertEquals(1.0, easing.applyAsDouble(1.0), 1.0e-9);
            // Inputs clamp like the cubic family; outputs then hit endpoints.
            assertEquals(0.0, easing.applyAsDouble(-2.0), 1.0e-9);
            assertEquals(1.0, easing.applyAsDouble(3.0), 1.0e-9);
        }
    }

    @Test
    void knownMidCurveValues() {
        assertEquals(0.25, Easing.easeInQuad(0.5), 1.0e-12);
        assertEquals(0.75, Easing.easeOutQuad(0.5), 1.0e-12);
        assertEquals(0.125, Easing.easeInOutQuad(0.25), 1.0e-12);
        assertEquals(0.0625, Easing.easeInQuart(0.5), 1.0e-12);
        assertEquals(0.29289321881345254, Easing.easeInSine(0.5), 1.0e-9);
        assertEquals(0.5, Easing.easeInOutSine(0.5), 1.0e-12);

        // Back (c = 1.70158) overshoots past the target on purpose.
        assertEquals(1.0876975, Easing.easeOutBack(0.5), 1.0e-9);
        assertEquals(-0.0876975, Easing.easeInBack(0.5), 1.0e-9);
        assertEquals(-0.04384875, Easing.easeInOutBack(0.25), 1.0e-9);
        assertEquals(1.04384875, Easing.easeInOutBack(0.75), 1.0e-9);

        // GeckoLib's cosine elastic reaches the target at its midpoint and
        // its ease-out mirror starts by dipping slightly below zero.
        assertEquals(1.0, Easing.easeInElastic(0.5), 1.0e-9);
        assertEquals(0.0, Easing.easeOutElastic(0.5), 1.0e-9);
        assertEquals(-0.0396281669, Easing.easeOutElastic(0.25), 1.0e-7);
        assertEquals(0.5, Easing.easeInOutElastic(0.5), 1.0e-9);

        // GeckoLib's adjustable bounce (min of four parabolas, n = 0.5).
        assertEquals(0.53125, Easing.easeInBounce(0.5), 1.0e-12);
        assertEquals(0.46875, Easing.easeOutBounce(0.5), 1.0e-12);
        assertEquals(0.5, Easing.easeInOutBounce(0.5), 1.0e-12);
    }
}
