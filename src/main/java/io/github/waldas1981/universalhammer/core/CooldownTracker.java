package io.github.waldas1981.universalhammer.core;

import io.github.waldas1981.universalhammer.ability.AbilityId;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** Thread-confined cooldown state. The Bukkit adapter persists its snapshots. */
public final class CooldownTracker {
    private final LongSupplier clock;
    private final EnumMap<AbilityId, Long> expiries = new EnumMap<>(AbilityId.class);

    public CooldownTracker(LongSupplier clock) {
        this.clock = clock;
    }

    public boolean tryStart(AbilityId id, double cooldownSeconds) {
        if (id == null) {
            throw new IllegalArgumentException("id must not be null");
        }
        if (!Double.isFinite(cooldownSeconds) || cooldownSeconds < 0.0 || cooldownSeconds > 3600.0) {
            throw new IllegalArgumentException("cooldownSeconds must be between 0 and 3600");
        }
        long now = clock.getAsLong();
        if (remainingMillis(id, now) > 0L) {
            return false;
        }
        long duration = (long) (cooldownSeconds * 1000.0);
        if (duration == 0L) {
            expiries.remove(id);
        } else {
            expiries.put(id, saturatingAdd(now, duration));
        }
        return true;
    }

    public long remainingMillis(AbilityId id) {
        return remainingMillis(id, clock.getAsLong());
    }

    public long remainingMillis(AbilityId id, long now) {
        Long expiry = expiries.get(id);
        if (expiry == null) {
            return 0L;
        }
        if (expiry <= now) {
            expiries.remove(id);
            return 0L;
        }
        return expiry - now;
    }

    public void clear(AbilityId id) {
        expiries.remove(id);
    }

    public void clearAll() {
        expiries.clear();
    }

    public Map<AbilityId, Long> snapshot() {
        return Collections.unmodifiableMap(new EnumMap<>(expiries));
    }

    public void restore(Map<AbilityId, Long> saved) {
        expiries.clear();
        if (saved == null) {
            return;
        }
        saved.forEach((id, expiry) -> {
            if (id != null && expiry != null && expiry > clock.getAsLong()) {
                expiries.put(id, expiry);
            }
        });
    }

    private static long saturatingAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }
}
