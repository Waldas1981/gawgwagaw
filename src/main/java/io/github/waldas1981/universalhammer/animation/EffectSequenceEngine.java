package io.github.waldas1981.universalhammer.animation;

import io.github.waldas1981.universalhammer.core.TaskRegistry;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Runs ordered effect timelines with one bounded repeating task per sequence.
 * All display and sound work remains on Paper's main thread through TaskRegistry.
 */
public final class EffectSequenceEngine {
    private final TaskRegistry tasks;
    private final Set<SequenceHandle> active = new LinkedHashSet<>();

    public EffectSequenceEngine(TaskRegistry tasks) {
        this.tasks = Objects.requireNonNull(tasks, "tasks");
    }

    /** Starts a sequence, or returns null when the task budget is exhausted. */
    public SequenceHandle play(UUID owner, EffectSequence sequence) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(sequence, "sequence");
        if (sequence.steps().isEmpty()) {
            return null;
        }
        SequenceHandle handle = new SequenceHandle(owner, sequence);
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = tasks.timer(owner, () -> run(handle), 1L, 1L);
        if (reference[0] == null) {
            return null;
        }
        handle.scheduled = reference[0];
        active.add(handle);
        return handle;
    }

    private void run(SequenceHandle handle) {
        if (handle.cancelled) {
            return;
        }
        try {
            List<EffectStep> steps = handle.sequence.steps();
            long tick = handle.nextTick;
            while (handle.cursor < steps.size() && steps.get(handle.cursor).tick() <= tick) {
                EffectStep step = steps.get(handle.cursor++);
                step.action().run();
                if (handle.cancelled) {
                    return;
                }
            }
            if (tick >= handle.sequence.durationTicks()) {
                finish(handle);
            } else {
                handle.nextTick++;
            }
        } catch (RuntimeException exception) {
            handle.cancel();
            throw exception;
        }
    }

    private void finish(SequenceHandle handle) {
        if (handle.cancelled) {
            return;
        }
        handle.cancelled = true;
        if (handle.scheduled != null) {
            handle.scheduled.cancel();
        }
        active.remove(handle);
    }

    public void cancelOwner(UUID owner) {
        for (SequenceHandle handle : new ArrayList<>(active)) {
            if (handle.owner.equals(owner)) {
                handle.cancel();
            }
        }
    }

    public void close() {
        for (SequenceHandle handle : new ArrayList<>(active)) {
            handle.cancel();
        }
        active.clear();
    }

    public int size() {
        return active.size();
    }

    public final class SequenceHandle {
        private final UUID owner;
        private final EffectSequence sequence;
        private TaskRegistry.Scheduled scheduled;
        private long nextTick;
        private int cursor;
        private boolean cancelled;

        private SequenceHandle(UUID owner, EffectSequence sequence) {
            this.owner = owner;
            this.sequence = sequence;
        }

        public void cancel() {
            if (cancelled) {
                return;
            }
            cancelled = true;
            if (scheduled != null) {
                scheduled.cancel();
            }
            active.remove(this);
        }

        public boolean isCancelled() {
            return cancelled;
        }

        public UUID owner() {
            return owner;
        }
    }
}
