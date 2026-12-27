package io.github.waldas1981.universalhammer.fabric.client;

import io.github.waldas1981.universalhammer.fabric.AbilityPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Bounded, client-only state and effect storage populated by network payloads. */
public final class VisualEffects {
    private static final int MAX_STATES = 64;
    private static final int MAX_EFFECTS = 32;
    private static final long MAX_DURATION_NANOS = 200L * 50_000_000L;

    private final Map<UUID, VisualState> states = new ConcurrentHashMap<>();
    private final List<Effect> effects = new CopyOnWriteArrayList<>();

    public void onPayload(AbilityPayload payload) {
        if (!valid(payload)) {
            return;
        }
        if (payload.eventType() == AbilityPayload.EVENT_REMOVE) {
            states.remove(payload.playerId());
            effects.removeIf(effect -> effect.payload().playerId().equals(payload.playerId()));
            return;
        }
        if (payload.eventType() == AbilityPayload.EVENT_STATE) {
            if ((payload.flags() & AbilityPayload.FLAG_HIDDEN) != 0) {
                states.remove(payload.playerId());
            } else if (states.size() < MAX_STATES || states.containsKey(payload.playerId())) {
                states.put(payload.playerId(), new VisualState(payload, System.nanoTime()));
            }
            return;
        }
        if (payload.eventType() < AbilityPayload.EVENT_ABILITY
                || payload.eventType() > AbilityPayload.EVENT_IMPACT) {
            return;
        }
        long duration = Math.max(1, Math.min(200, payload.durationTicks())) * 50_000_000L;
        Effect effect = new Effect(payload, System.nanoTime(), Math.min(duration, MAX_DURATION_NANOS));
        effects.add(effect);
        while (effects.size() > MAX_EFFECTS) {
            effects.remove(0);
        }
    }

    public List<VisualState> states() {
        return new ArrayList<>(states.values());
    }

    public List<Effect> effects() {
        long now = System.nanoTime();
        effects.removeIf(effect -> now - effect.startedAt() >= effect.duration());
        return new ArrayList<>(effects);
    }

    public void clear() {
        states.clear();
        effects.clear();
    }

    private static boolean valid(AbilityPayload payload) {
        if (payload.playerId() == null || payload.eventType() < AbilityPayload.EVENT_STATE
                || payload.eventType() > AbilityPayload.EVENT_REMOVE
                || payload.abilityId() < -1 || payload.abilityId() >= 10) {
            return false;
        }
        double[] coordinates = {
                payload.x(), payload.y(), payload.z(),
                payload.targetX(), payload.targetY(), payload.targetZ()
        };
        for (double coordinate : coordinates) {
            if (!Double.isFinite(coordinate) || Math.abs(coordinate) > 30_000_000.0) {
                return false;
            }
        }
        return Float.isFinite(payload.yaw()) && Float.isFinite(payload.pitch())
                && Float.isFinite(payload.radius()) && payload.radius() >= 0.0f && payload.radius() <= 32.0f;
    }

    public record VisualState(AbilityPayload payload, long receivedAt) {
    }

    public record Effect(AbilityPayload payload, long startedAt, long duration) {
        public float progress(long now) {
            return Math.max(0.0f, Math.min(1.0f, (float) (now - startedAt) / (float) duration));
        }
    }
}
