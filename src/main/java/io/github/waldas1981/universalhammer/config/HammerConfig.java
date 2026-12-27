package io.github.waldas1981.universalhammer.config;

import io.github.waldas1981.universalhammer.ability.AbilityId;
import io.github.waldas1981.universalhammer.ability.AbilitySettings;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.util.Locale;

/** Centralized configuration access with defensive parsing and safe defaults. */
public final class HammerConfig {
    private final JavaPlugin plugin;

    public HammerConfig(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        plugin.reloadConfig();
    }

    public FileConfiguration raw() {
        return plugin.getConfig();
    }

    public String locale() {
        return string("locale", "en", 32).toLowerCase(Locale.ROOT);
    }

    public Material weaponMaterial() {
        String requested = string("weapon.material", "NETHERITE_PICKAXE", 64);
        Material material = Material.matchMaterial(requested);
        if (material == null || !material.isItem()) {
            warn("weapon.material", requested + " is not a valid item; using NETHERITE_PICKAXE");
            return Material.NETHERITE_PICKAXE;
        }
        return material;
    }

    public double weaponDamage() {
        return number("weapon.damage", 8.0, 0.0, 1000.0);
    }

    public double attackSpeed() {
        return number("weapon.attack-speed", 1.6, 0.1, 10.0);
    }

    public String weaponModel() {
        return string("weapon.model", "universal_hammer", 64);
    }

    public String overchargedModel() {
        return string("weapon.overcharged-model", "universal_hammer_overcharged", 64);
    }

    public String adminModel() {
        return string("weapon.admin-model", "universal_hammer_admin", 64);
    }

    public String stormModel() {
        return string("weapon.storm-model", "storm_hammer", 64);
    }

    public boolean weaponUnbreakable() {
        return bool("weapon.unbreakable", true);
    }

    public AbilitySettings ability(AbilityId id) {
        String path = "abilities." + id.configKey();
        try {
            return new AbilitySettings(
                    bool(path + ".enabled", true),
                    number(path + ".cooldown", id.defaultCooldownSeconds(), 0.0, 3600.0),
                    number(path + ".damage", id.defaultDamage(), 0.0, 1000.0),
                    number(path + ".radius", id.defaultRadius(), 0.0, 32.0),
                    integer(path + ".unlock-level", id.defaultUnlockLevel(), 1, 100),
                    integer(path + ".duration-ticks", id.defaultDurationTicks(), 1, 400));
        } catch (IllegalArgumentException exception) {
            warn(path, exception.getMessage() + "; using defaults for " + id.displayName());
            return defaults(id);
        }
    }

    public AbilitySettings defaults(AbilityId id) {
        return new AbilitySettings(true, id.defaultCooldownSeconds(), id.defaultDamage(), id.defaultRadius(),
                id.defaultUnlockLevel(), id.defaultDurationTicks());
    }

    public boolean overchargeEnabled() {
        return bool("overcharge.enabled", true);
    }

    public double overchargeDurationSeconds() {
        return number("overcharge.duration-seconds", 10.0, 1.0, 120.0);
    }

    public double overchargeDamageMultiplier() {
        return number("overcharge.damage-multiplier", 1.5, 1.0, 5.0);
    }

    public long experiencePerLevel() {
        return integer("progression.experience-per-level", 250, 1, 1_000_000);
    }

    public int maxLevel() {
        return integer("progression.max-level", 20, 1, 100);
    }

    public int maxTier() {
        return integer("progression.max-tier", 5, 1, 20);
    }

    public int experiencePerKill() {
        return integer("progression.experience-per-kill", 40, 0, 10_000);
    }

    public int essencePerKill() {
        return integer("progression.essence-per-kill", 8, 0, 10_000);
    }

    public long upgradeBaseCost() {
        return integer("progression.upgrade-base-cost", 100, 0, 1_000_000);
    }

    public String particleQuality() {
        String quality = string("performance.particle-quality", "medium", 16).toLowerCase(Locale.ROOT);
        if (!quality.equals("low") && !quality.equals("medium") && !quality.equals("high")) {
            warn("performance.particle-quality", quality + " is invalid; using medium");
            return "medium";
        }
        return quality;
    }

    public int maxActiveTasks() {
        return integer("performance.max-active-tasks", 96, 8, 512);
    }

    public int maxAnimationEntities() {
        return integer("performance.max-animation-entities", 8, 0, 32);
    }

    public int maxTargets() {
        return integer("performance.max-targets", 24, 1, 128);
    }

    public boolean displayEntities() {
        return bool("animations.display-entities", true);
    }

    public int swingDurationTicks() {
        return integer("animations.swing-duration-ticks", 10, 2, 100);
    }

    public int chargeDurationTicks() {
        return integer("animations.charge-duration-ticks", 20, 2, 200);
    }

    public int idleParticleIntervalTicks() {
        return integer("animations.idle-particle-interval-ticks", 40, 20, 400);
    }

    /** Global multiplier for ordinary temporary display-entity animations. */
    public double displayScale() {
        return number("animations.display-scale", 1.25, 0.25, 4.0);
    }

    /** Additional multiplier for the OP/insane presentation. */
    public double adminDisplayScale() {
        return number("animations.admin-display-scale", 1.5, 0.25, 4.0);
    }

    /** Independent multiplier for the large storm model display. */
    public double stormDisplayScale() {
        return number("animations.storm-display-scale", 1.25, 0.25, 4.0);
    }

    /** Master switch for authored cues and their vanilla fallback layer. */
    public boolean audioEnabled() {
        return bool("audio.enabled", true);
    }

    /** When false, WeaponSound cues use only their vanilla fallback sound. */
    public boolean customSoundsEnabled() {
        return bool("audio.custom-sounds", true);
    }

    /** Master authored-cue volume multiplier, clamped to the supported 0..2 range. */
    public float soundVolume() {
        return (float) number("audio.volume", 1.0, 0.0, 2.0);
    }

    /**
     * Relative volume of the quiet vanilla layer played under a custom cue.
     * This gives clients without the resource pack audible positional feedback.
     */
    public float fallbackSoundLayer() {
        return (float) number("audio.fallback-layer", 0.25, 0.0, 1.0);
    }

    public boolean resourcePackEnabled() {
        return bool("resource-pack.enabled", true);
    }

    public boolean autoExportResourcePack() {
        return bool("resource-pack.auto-export", true);
    }

    public boolean sendResourcePackOnJoin() {
        return bool("resource-pack.send-on-join", true);
    }

    public String resourcePackUrl() {
        Object value = raw().get("resource-pack.url");
        if (value == null || value.toString().isBlank()) {
            return "";
        }
        String url = value.toString().trim();
        try {
            URI uri = URI.create(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                throw new IllegalArgumentException("an absolute HTTPS URL is required");
            }
            return url;
        } catch (RuntimeException exception) {
            warn("resource-pack.url", url + " is invalid; automatic delivery is disabled");
            return "";
        }
    }

    public String resourcePackSha1() {
        Object value = raw().get("resource-pack.sha1");
        if (value == null || value.toString().isBlank()) {
            return "";
        }
        String hash = value.toString().trim().toLowerCase(Locale.ROOT);
        if (!hash.matches("[0-9a-f]{40}")) {
            warn("resource-pack.sha1", "expected 40 hexadecimal characters; using an unchecked pack request");
            return "";
        }
        return hash;
    }

    public boolean resourcePackRequired() {
        return bool("resource-pack.required", false);
    }

    /** Host the embedded pack from this server (built-in HTTP server) when no external URL is configured. */
    public boolean hostLocalResourcePack() {
        return bool("resource-pack.host-local-pack", true);
    }

    /** Port for the built-in pack host; 0 means the Minecraft server port + 1. */
    public int resourcePackHostPort() {
        return integer("resource-pack.host-port", 0, 0, 65535);
    }

    /** Public host/IP clients use to reach the built-in pack host; blank means auto-detect. */
    public String resourcePackPublicHost() {
        return string("resource-pack.public-host", "", 253);
    }

    public boolean terrainModificationEnabled() {
        if (bool("terrain-modification.enabled", false)) {
            warn("terrain-modification.enabled", "terrain mutation is not implemented in this safe release; leaving it disabled");
            return false;
        }
        return false;
    }

    public int terrainRadius() {
        return integer("terrain-modification.radius", 2, 1, 4);
    }

    public String guiTitle() {
        return string("gui.title", "§5§lUNIVERSAL HAMMER", 128);
    }

    public int guiRows() {
        return integer("gui.rows", 6, 3, 6);
    }

    public String configuredPrefix() {
        return string("messages.prefix", "§5§lUH§r §8› ", 128);
    }

    private double number(String path, double fallback, double minimum, double maximum) {
        Object value = raw().get(path);
        if (value == null) {
            return fallback;
        }
        try {
            double parsed = value instanceof Number number ? number.doubleValue() : Double.parseDouble(value.toString());
            if (!Double.isFinite(parsed) || parsed < minimum || parsed > maximum) {
                throw new IllegalArgumentException("outside " + minimum + ".." + maximum);
            }
            return parsed;
        } catch (RuntimeException exception) {
            warn(path, value + " is invalid; using " + fallback);
            return fallback;
        }
    }

    private int integer(String path, int fallback, int minimum, int maximum) {
        Object value = raw().get(path);
        if (value == null) {
            return fallback;
        }
        try {
            int parsed = value instanceof Number number ? number.intValue() : Integer.parseInt(value.toString());
            if (parsed < minimum || parsed > maximum) {
                throw new IllegalArgumentException("outside " + minimum + ".." + maximum);
            }
            return parsed;
        } catch (RuntimeException exception) {
            warn(path, value + " is invalid; using " + fallback);
            return fallback;
        }
    }

    private boolean bool(String path, boolean fallback) {
        Object value = raw().get(path);
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if ("true".equalsIgnoreCase(value.toString())) {
            return true;
        }
        if ("false".equalsIgnoreCase(value.toString())) {
            return false;
        }
        warn(path, value + " is invalid; using " + fallback);
        return fallback;
    }

    private String string(String path, String fallback, int maximumLength) {
        Object value = raw().get(path);
        if (value == null) {
            return fallback;
        }
        String parsed = value.toString();
        if (parsed.isBlank() || parsed.length() > maximumLength) {
            warn(path, "value is blank or too long; using default");
            return fallback;
        }
        return parsed;
    }

    private void warn(String path, String message) {
        plugin.getLogger().warning("[config] " + path + ": " + message);
    }
}
