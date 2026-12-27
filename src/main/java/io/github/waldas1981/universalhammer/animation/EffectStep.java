package io.github.waldas1981.universalhammer.animation;

import java.util.Objects;

/** One action at an absolute tick in an effect sequence. */
public record EffectStep(long tick, Runnable action) {
    public EffectStep {
        if (tick < 0L) {
            throw new IllegalArgumentException("Effect step tick cannot be negative");
        }
        Objects.requireNonNull(action, "action");
    }
}
