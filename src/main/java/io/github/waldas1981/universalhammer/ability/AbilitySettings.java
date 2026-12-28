package io.github.waldas1981.universalhammer.ability;

/** Validated, immutable settings for one ability. */
public record AbilitySettings(
        boolean enabled,
        double cooldownSeconds,
        double damage,
        double radius,
        int unlockLevel,
        int durationTicks) {

    public AbilitySettings {
        if (!Double.isFinite(cooldownSeconds) || cooldownSeconds < 0.0 || cooldownSeconds > 3600.0) {
            throw new IllegalArgumentException("cooldownSeconds must be between 0 and 3600");
        }
        if (!Double.isFinite(damage) || damage < 0.0 || damage > 1000.0) {
            throw new IllegalArgumentException("damage must be between 0 and 1000");
        }
        if (!Double.isFinite(radius) || radius < 0.0 || radius > 32.0) {
            throw new IllegalArgumentException("radius must be between 0 and 32");
        }
        if (unlockLevel < 1 || unlockLevel > 100) {
            throw new IllegalArgumentException("unlockLevel must be between 1 and 100");
        }
        if (durationTicks < 1 || durationTicks > 400) {
            throw new IllegalArgumentException("durationTicks must be between 1 and 400");
        }
    }

    public long cooldownMillis() {
        return (long) (cooldownSeconds * 1000.0);
    }
}
