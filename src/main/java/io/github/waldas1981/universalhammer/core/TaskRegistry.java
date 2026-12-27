package io.github.waldas1981.universalhammer.core;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/** Owns all delayed/repeating work and enforces a hard active-task ceiling. */
public final class TaskRegistry {
    private final JavaPlugin plugin;
    private final int maximumTasks;
    private final Map<UUID, Set<Scheduled>> byOwner = new HashMap<>();
    private final Set<Scheduled> all = new LinkedHashSet<>();

    public TaskRegistry(JavaPlugin plugin, int maximumTasks) {
        this.plugin = plugin;
        this.maximumTasks = maximumTasks;
    }

    public Scheduled later(UUID owner, Runnable body, long delayTicks) {
        return schedule(owner, body, Math.max(1L, delayTicks), 0L, false);
    }

    public Scheduled timer(UUID owner, Runnable body, long delayTicks, long periodTicks) {
        return schedule(owner, body, Math.max(1L, delayTicks), Math.max(1L, periodTicks), true);
    }

    private Scheduled schedule(UUID owner, Runnable body, long delay, long period, boolean repeating) {
        if (owner == null || body == null) {
            throw new IllegalArgumentException("owner and body are required");
        }
        if (all.size() >= maximumTasks) {
            plugin.getLogger().warning("Visual task budget reached (" + maximumTasks + "); skipping new task");
            return null;
        }
        Scheduled scheduled = new Scheduled(owner, body, repeating);
        if (repeating) {
            scheduled.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> run(scheduled), delay, period);
        } else {
            scheduled.task = Bukkit.getScheduler().runTaskLater(plugin, () -> run(scheduled), delay);
        }
        track(scheduled);
        return scheduled;
    }

    private void run(Scheduled scheduled) {
        if (scheduled.cancelled) {
            return;
        }
        try {
            scheduled.body.run();
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "A visual/combat task failed; cancelling it", exception);
            cancel(scheduled);
        } finally {
            if (!scheduled.repeating) {
                untrack(scheduled);
            }
        }
    }

    public void cancel(Scheduled scheduled) {
        if (scheduled == null || scheduled.cancelled) {
            return;
        }
        scheduled.cancelled = true;
        if (scheduled.task != null) {
            scheduled.task.cancel();
        }
        untrack(scheduled);
    }

    public void cancelOwner(UUID owner) {
        for (Scheduled scheduled : new ArrayList<>(byOwner.getOrDefault(owner, Set.of()))) {
            cancel(scheduled);
        }
        byOwner.remove(owner);
    }

    public void close() {
        for (Scheduled scheduled : new ArrayList<>(all)) {
            cancel(scheduled);
        }
        byOwner.clear();
    }

    public int size() {
        return all.size();
    }

    private void track(Scheduled scheduled) {
        all.add(scheduled);
        byOwner.computeIfAbsent(scheduled.owner, ignored -> new LinkedHashSet<>()).add(scheduled);
    }

    private void untrack(Scheduled scheduled) {
        all.remove(scheduled);
        Set<Scheduled> owned = byOwner.get(scheduled.owner);
        if (owned != null) {
            owned.remove(scheduled);
            if (owned.isEmpty()) {
                byOwner.remove(scheduled.owner);
            }
        }
    }

    public final class Scheduled {
        private final UUID owner;
        private final Runnable body;
        private final boolean repeating;
        private BukkitTask task;
        private boolean cancelled;

        private Scheduled(UUID owner, Runnable body, boolean repeating) {
            this.owner = owner;
            this.body = body;
            this.repeating = repeating;
        }

        public void cancel() {
            TaskRegistry.this.cancel(this);
        }

        public boolean isCancelled() {
            return cancelled;
        }
    }
}
