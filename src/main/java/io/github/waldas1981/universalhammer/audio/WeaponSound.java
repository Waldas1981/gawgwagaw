package io.github.waldas1981.universalhammer.audio;

import net.kyori.adventure.key.Key;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;

/**
 * Original resource-pack sound cues and their closest vanilla fallbacks.
 * The fallback layer is deliberately quieter: clients without the pack still
 * receive positional feedback, while packed clients hear the authored cue first.
 */
public enum WeaponSound {
    SWING("swing", SoundCategory.PLAYERS, Sound.ENTITY_PLAYER_ATTACK_SWEEP),
    CHARGE("charge", SoundCategory.PLAYERS, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE),
    IMPACT("impact", SoundCategory.PLAYERS, Sound.ENTITY_GENERIC_EXPLODE),
    STORM("storm", SoundCategory.PLAYERS, Sound.ENTITY_LIGHTNING_BOLT_THUNDER),
    ULTIMATE("ultimate", SoundCategory.AMBIENT, Sound.ENTITY_WITHER_SPAWN),
    TRANSFORM("transform", SoundCategory.PLAYERS, Sound.BLOCK_ENCHANTMENT_TABLE_USE),
    COOLDOWN_READY("cooldown", SoundCategory.PLAYERS, Sound.UI_BUTTON_CLICK);

    private final Key key;
    private final SoundCategory category;
    private final Sound fallback;

    WeaponSound(String id, SoundCategory category, Sound fallback) {
        this.key = Key.key("universalhammer", id);
        this.category = category;
        this.fallback = fallback;
    }

    public Key key() {
        return key;
    }

    public SoundCategory category() {
        return category;
    }

    public Sound fallback() {
        return fallback;
    }
}
