package io.github.waldas1981.universalhammer.audio;

import net.kyori.adventure.key.Key;
import org.bukkit.SoundCategory;

/**
 * Original resource-pack sound cues and their closest vanilla fallbacks.
 * The fallback layer is deliberately quieter: clients without the pack still
 * receive positional feedback, while packed clients hear the authored cue first.
 *
 * <p>Fallbacks are stored as vanilla sound-event keys rather than
 * {@code org.bukkit.Sound} constants. Referencing those constants is fine on a
 * live server, but it makes this enum impossible to load in a plain unit-test
 * JVM (Bukkit's Sound enum initialization requires a bootstrapped registry),
 * and the string overload used for playback accepts event keys directly.</p>
 */
public enum WeaponSound {
    SWING("swing", SoundCategory.PLAYERS, "entity.player.attack.sweep"),
    CHARGE("charge", SoundCategory.PLAYERS, "block.respawn_anchor.charge"),
    IMPACT("impact", SoundCategory.PLAYERS, "entity.generic.explode"),
    STORM("storm", SoundCategory.PLAYERS, "entity.lightning_bolt.thunder"),
    ULTIMATE("ultimate", SoundCategory.AMBIENT, "entity.wither.spawn"),
    TRANSFORM("transform", SoundCategory.PLAYERS, "block.enchantment_table.use"),
    COOLDOWN_READY("cooldown", SoundCategory.PLAYERS, "ui.button.click");

    private final Key key;
    private final SoundCategory category;
    private final Key fallbackKey;

    WeaponSound(String id, SoundCategory category, String fallbackId) {
        this.key = Key.key("universalhammer", id);
        this.category = category;
        this.fallbackKey = Key.key("minecraft", fallbackId);
    }

    public Key key() {
        return key;
    }

    public SoundCategory category() {
        return category;
    }

    /** Vanilla sound event played underneath (or instead of) the authored cue. */
    public Key fallbackKey() {
        return fallbackKey;
    }
}
