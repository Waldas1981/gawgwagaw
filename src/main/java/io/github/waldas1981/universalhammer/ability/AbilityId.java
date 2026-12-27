package io.github.waldas1981.universalhammer.ability;

import java.util.Locale;

/** Stable identifiers used by configuration, permissions, commands and saved data. */
public enum AbilityId {
    TITAN_IMPACT("Titan Impact", "A customized ground shockwave with a heavy radial impact.", 8.0, 7.0, 4.0, 1, 20),
    GRAVITY_CRUSH("Gravity Crush", "Pulls eligible targets into a gravity well before the impact.", 12.0, 5.0, 5.0, 2, 24),
    THUNDERFALL("Thunderfall", "Calls a visual lightning hammer strike without causing fire.", 10.0, 9.0, 3.0, 3, 24),
    EARTHBREAKER("Earthbreaker", "Sends a terrain-safe shattering ring through the ground.", 14.0, 8.0, 5.0, 4, 24),
    VOID_COLLAPSE("Void Collapse", "Collapses dark-energy rings into a concise void burst.", 16.0, 7.0, 5.0, 5, 30),
    METEOR_DESCENT("Meteor Descent", "Drops a meteor-inspired column of fire from overhead.", 18.0, 12.0, 4.5, 6, 32),
    CYCLONE_SMASH("Cyclone Smash", "Spins a circular energy attack around the wielder.", 15.0, 6.0, 4.0, 7, 28),
    DIMENSIONAL_RIFT("Dimensional Rift", "Opens a temporary rift that redirects nearby targets.", 20.0, 8.0, 4.0, 8, 30),
    OVERCHARGE("Overcharge", "Temporarily empowers the hammer's model, sound and attacks.", 35.0, 0.0, 0.0, 9, 20),
    WORLD_BREAKER("Worldbreaker", "The ultimate charged strike with a dramatic final impact.", 60.0, 20.0, 7.0, 10, 50),
    STORM("Storm Hammer", "Summons the segmented storm model and a non-destructive lightning impact.", 16.0, 10.0, 4.5, 9, 28);

    private final String displayName;
    private final String description;
    private final double defaultCooldownSeconds;
    private final double defaultDamage;
    private final double defaultRadius;
    private final int defaultUnlockLevel;
    private final int defaultDurationTicks;

    AbilityId(String displayName, String description, double defaultCooldownSeconds, double defaultDamage,
              double defaultRadius, int defaultUnlockLevel, int defaultDurationTicks) {
        this.displayName = displayName;
        this.description = description;
        this.defaultCooldownSeconds = defaultCooldownSeconds;
        this.defaultDamage = defaultDamage;
        this.defaultRadius = defaultRadius;
        this.defaultUnlockLevel = defaultUnlockLevel;
        this.defaultDurationTicks = defaultDurationTicks;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }

    public String configKey() {
        return this == WORLD_BREAKER ? "worldbreaker" : name().toLowerCase(Locale.ROOT);
    }

    public String permission() {
        return "universalhammer.ability." + configKey();
    }

    public double defaultCooldownSeconds() {
        return defaultCooldownSeconds;
    }

    public double defaultDamage() {
        return defaultDamage;
    }

    public double defaultRadius() {
        return defaultRadius;
    }

    public int defaultUnlockLevel() {
        return defaultUnlockLevel;
    }

    public int defaultDurationTicks() {
        return defaultDurationTicks;
    }

    public boolean isUltimate() {
        return this == WORLD_BREAKER;
    }

    /** Accepts enum names, hyphenated names and display-name-like input. */
    public static AbilityId fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        for (AbilityId id : values()) {
            if (id.configKey().equals(normalized)) {
                return id;
            }
        }
        // Worldbreaker is the public name; WORLD_BREAKER is the Java enum name.
        if ("worldbreaker".equals(normalized) || "world_breaker".equals(normalized)) {
            return WORLD_BREAKER;
        }
        if ("storm_hammer".equals(normalized) || "stormhammer".equals(normalized)) {
            return STORM;
        }
        return null;
    }
}
