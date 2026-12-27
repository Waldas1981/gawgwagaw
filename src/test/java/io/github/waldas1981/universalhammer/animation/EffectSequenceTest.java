package io.github.waldas1981.universalhammer.animation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectSequenceTest {
    @Test
    void easingIsBoundedAndHasIntentionalMidpoints() {
        assertEquals(0.0, Easing.easeInOutCubic(-1.0), 0.0);
        assertEquals(1.0, Easing.easeInOutCubic(2.0), 0.0);
        assertEquals(0.5, Easing.easeInOutCubic(0.5), 1.0e-9);
        assertEquals(1.0, Easing.pulse(0.5), 1.0e-9);
        assertEquals(0.0, Easing.pulse(0.0), 1.0e-9);
        assertEquals(0.0, Easing.pulse(1.0), 1.0e-9);
        assertEquals(7.5, Easing.lerp(5.0, 10.0, 0.5), 1.0e-9);
        assertEquals(0.0, Easing.clamp01(Double.NaN), 0.0);
    }

    @Test
    void sequenceSortsStepsAndTracksDuration() {
        List<String> events = new ArrayList<>();
        EffectSequence sequence = EffectSequence.builder()
                .at(8, () -> events.add("release"))
                .at(0, () -> events.add("charge"))
                .at(4, () -> events.add("rise"))
                .build();
        assertEquals(8L, sequence.durationTicks());
        assertEquals(List.of(0L, 4L, 8L), sequence.steps().stream().map(EffectStep::tick).toList());
        for (EffectStep step : sequence.steps()) {
            step.action().run();
        }
        assertEquals(List.of("charge", "rise", "release"), events);
    }

    @Test
    void sampledTimelineIncludesExactFinalFrame() {
        List<String> events = new ArrayList<>();
        EffectSequence sequence = EffectSequence.builder()
                .every(2, 5, (tick, progress) -> events.add(tick + ":" + progress))
                .build();
        assertEquals(5L, sequence.durationTicks());
        assertEquals(List.of(0L, 2L, 4L, 5L), sequence.steps().stream().map(EffectStep::tick).toList());
        for (EffectStep step : sequence.steps()) {
            step.action().run();
        }
        assertEquals("5:1.0", events.get(events.size() - 1));
        assertTrue(events.get(0).startsWith("0:0.0"));
    }

    @Test
    void invalidTimelinesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new EffectStep(-1, () -> { }));
        assertThrows(IllegalArgumentException.class,
                () -> EffectSequence.builder().every(0, 10, (tick, progress) -> { }));
        assertThrows(IllegalArgumentException.class,
                () -> EffectSequence.builder().every(1, -1, (tick, progress) -> { }));
    }
}
