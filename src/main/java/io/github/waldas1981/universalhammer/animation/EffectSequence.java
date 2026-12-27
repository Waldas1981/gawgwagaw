package io.github.waldas1981.universalhammer.animation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

/** Immutable, ordered timeline used by the native display/effect engine. */
public final class EffectSequence {
    private final List<EffectStep> steps;
    private final long durationTicks;

    public EffectSequence(List<EffectStep> steps) {
        Objects.requireNonNull(steps, "steps");
        List<EffectStep> copy = new ArrayList<>(steps.size());
        for (EffectStep step : steps) {
            copy.add(Objects.requireNonNull(step, "step"));
        }
        copy.sort(Comparator.comparingLong(EffectStep::tick));
        this.steps = List.copyOf(copy);
        this.durationTicks = this.steps.isEmpty() ? 0L : this.steps.get(this.steps.size() - 1).tick();
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<EffectStep> steps() {
        return steps;
    }

    public long durationTicks() {
        return durationTicks;
    }

    /** Builder helpers keep ability code declarative instead of spawning particle tasks. */
    public static final class Builder {
        private final List<EffectStep> steps = new ArrayList<>();

        public Builder at(long tick, Runnable action) {
            steps.add(new EffectStep(tick, action));
            return this;
        }

        /**
         * Adds a sampled timeline, including an exact final step. The callback
         * receives the absolute tick and a clamped 0..1 progress value.
         */
        public Builder every(long periodTicks, long durationTicks, BiConsumer<Long, Double> action) {
            if (periodTicks <= 0L) {
                throw new IllegalArgumentException("periodTicks must be positive");
            }
            if (durationTicks < 0L) {
                throw new IllegalArgumentException("durationTicks cannot be negative");
            }
            Objects.requireNonNull(action, "action");
            long last = -1L;
            for (long tick = 0L; tick <= durationTicks; tick += periodTicks) {
                long current = tick;
                double progress = durationTicks == 0L ? 1.0 : (double) current / durationTicks;
                steps.add(new EffectStep(current, () -> action.accept(current, progress)));
                last = current;
                if (tick > durationTicks - periodTicks) {
                    break;
                }
            }
            if (last != durationTicks) {
                steps.add(new EffectStep(durationTicks, () -> action.accept(durationTicks, 1.0)));
            }
            return this;
        }

        public EffectSequence build() {
            return new EffectSequence(steps);
        }
    }
}
