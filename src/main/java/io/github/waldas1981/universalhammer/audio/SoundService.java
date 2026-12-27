package io.github.waldas1981.universalhammer.audio;

import io.github.waldas1981.universalhammer.config.HammerConfig;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Plays authored resource-pack cues at a world position, with a bounded
 * vanilla layer underneath. Custom events are sent as namespaced strings;
 * the client resolves them through {@code assets/universalhammer/sounds.json}
 * when the pack is present, and ignores the unknown event when it is not.
 */
public final class SoundService {
    private final HammerConfig config;

    public SoundService(HammerConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    /** Positional cue heard by nearby players in the location's world. */
    public void playAt(Location location, WeaponSound sound, float volumeScale, float pitch) {
        if (!config.audioEnabled() || location == null || location.getWorld() == null || sound == null) {
            return;
        }
        float volume = clampVolume(volumeScale * config.soundVolume());
        float safePitch = clampPitch(pitch);
        if (config.customSoundsEnabled()) {
            location.getWorld().playSound(location, sound.key().asString(), sound.category(), volume, safePitch);
            float fallbackLayer = config.fallbackSoundLayer();
            if (fallbackLayer > 0.0f) {
                location.getWorld().playSound(location, sound.fallbackKey().asString(), sound.category(),
                        clampVolume(volume * fallbackLayer), safePitch);
            }
        } else {
            location.getWorld().playSound(location, sound.fallbackKey().asString(), sound.category(), volume, safePitch);
        }
    }

    /** Player-local cue (for example a cooldown-ready listener), not broadcast. */
    public void play(Player player, WeaponSound sound, float volumeScale, float pitch) {
        if (!config.audioEnabled() || player == null || !player.isOnline() || sound == null) {
            return;
        }
        Location location = player.getLocation();
        float volume = clampVolume(volumeScale * config.soundVolume());
        float safePitch = clampPitch(pitch);
        if (config.customSoundsEnabled()) {
            player.playSound(location, sound.key().asString(), sound.category(), volume, safePitch);
            float fallbackLayer = config.fallbackSoundLayer();
            if (fallbackLayer > 0.0f) {
                player.playSound(location, sound.fallbackKey().asString(), sound.category(),
                        clampVolume(volume * fallbackLayer), safePitch);
            }
        } else {
            player.playSound(location, sound.fallbackKey().asString(), sound.category(), volume, safePitch);
        }
    }

    public static float clampVolume(double volume) {
        if (!Double.isFinite(volume)) {
            return 0.0f;
        }
        return (float) Math.max(0.0, Math.min(2.0, volume));
    }

    public static float clampPitch(double pitch) {
        if (!Double.isFinite(pitch)) {
            return 1.0f;
        }
        return (float) Math.max(0.1, Math.min(2.0, pitch));
    }
}
