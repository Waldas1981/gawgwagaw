package io.github.waldas1981.universalhammer.ability;

import io.github.waldas1981.universalhammer.animation.AnimationService;
import io.github.waldas1981.universalhammer.animation.EffectSequenceEngine;
import io.github.waldas1981.universalhammer.animation.ParticleService;
import io.github.waldas1981.universalhammer.ability.impl.*;
import io.github.waldas1981.universalhammer.audio.SoundService;
import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.cooldown.CooldownService;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import io.github.waldas1981.universalhammer.overcharge.OverchargeService;
import io.github.waldas1981.universalhammer.progression.ProgressionService;
import io.github.waldas1981.universalhammer.util.Messages;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/** Validates activation, serializes casts, and dispatches to individual handlers. */
public final class AbilityManager {
    private final JavaPlugin plugin;
    private final HammerConfig config;
    private final Messages messages;
    private final CooldownService cooldowns;
    private final ProgressionService progression;
    private final WeaponService weapons;
    private final ParticleService particles;
    private final AnimationService animations;
    private final SoundService sounds;
    private final EffectSequenceEngine effects;
    private final TaskRegistry tasks;
    private final OverchargeService overcharge;
    private final Map<AbilityId, Ability> handlers = new EnumMap<>(AbilityId.class);
    private final Map<UUID, Long> activeUntil = new HashMap<>();

    public AbilityManager(JavaPlugin plugin, HammerConfig config, Messages messages, CooldownService cooldowns,
                          ProgressionService progression, WeaponService weapons, ParticleService particles,
                          AnimationService animations, SoundService sounds, EffectSequenceEngine effects,
                          TaskRegistry tasks, OverchargeService overcharge) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.cooldowns = cooldowns;
        this.progression = progression;
        this.weapons = weapons;
        this.particles = particles;
        this.animations = animations;
        this.sounds = sounds;
        this.effects = effects;
        this.tasks = tasks;
        this.overcharge = overcharge;
        register(AbilityId.TITAN_IMPACT, new TitanImpact());
        register(AbilityId.GRAVITY_CRUSH, new GravityCrush());
        register(AbilityId.THUNDERFALL, new Thunderfall());
        register(AbilityId.EARTHBREAKER, new Earthbreaker());
        register(AbilityId.VOID_COLLAPSE, new VoidCollapse());
        register(AbilityId.METEOR_DESCENT, new MeteorDescent());
        register(AbilityId.CYCLONE_SMASH, new CycloneSmash());
        register(AbilityId.DIMENSIONAL_RIFT, new DimensionalRift());
        register(AbilityId.OVERCHARGE, new Overcharge(overcharge));
        register(AbilityId.WORLD_BREAKER, new Worldbreaker());
        register(AbilityId.STORM, new Storm());
    }

    public boolean activate(Player player) {
        return activate(player, progression.selectedAbility(player));
    }

    public boolean activate(Player player, AbilityId id) {
        if (id == null) {
            messages.send(player, "invalid-ability");
            return false;
        }
        boolean operator = player.isOp();
        weapons.refreshAppearance(player, overcharge.isActive(player));
        if (!AbilityAccess.canUse(operator, player.hasPermission("universalhammer.use"),
                player.hasPermission(id.permission()))) {
            messages.send(player, "no-permission");
            return false;
        }
        if (!weapons.isHammer(player.getInventory().getItemInMainHand())) {
            messages.send(player, "no-hammer");
            return false;
        }
        AbilitySettings settings = config.ability(id);
        if (!settings.enabled() || (id == AbilityId.OVERCHARGE && !config.overchargeEnabled())) {
            messages.send(player, "disabled", Map.of("ability", messages.abilityName(id)));
            return false;
        }
        if (!AbilityAccess.isUnlocked(operator, progression.level(player), settings.unlockLevel())) {
            messages.send(player, "locked", Map.of("ability", messages.abilityName(id), "level", settings.unlockLevel()));
            return false;
        }
        Long lock = activeUntil.get(player.getUniqueId());
        if (lock != null && lock > System.currentTimeMillis()) {
            messages.send(player, "cast-busy");
            return false;
        }
        long remaining = cooldowns.remainingMillis(player, id);
        if (remaining > 0L) {
            messages.send(player, "cooldown", Map.of("ability", messages.abilityName(id),
                    "seconds", String.format(Locale.ROOT, "%.1f", remaining / 1000.0)));
            return false;
        }
        if (!cooldowns.tryStart(player, id, settings.cooldownSeconds())) {
            return false;
        }
        activeUntil.put(player.getUniqueId(), System.currentTimeMillis() + (settings.durationTicks() + 10L) * 50L);
        try {
            animations.playCharge(player, settings.durationTicks());
            AbilityContext context = new AbilityContext(player, id, settings, config, messages, particles, animations,
                    sounds, effects, tasks);
            handlers.get(id).execute(context);
            messages.send(player, "ability-activated", Map.of("ability", messages.abilityName(id)));
            return true;
        } catch (RuntimeException exception) {
            activeUntil.remove(player.getUniqueId());
            cooldowns.cancel(player, id);
            plugin.getLogger().log(Level.SEVERE, "Unable to execute ability " + id.configKey(), exception);
            messages.sendRaw(player, messages.prefix() + "§cThe ability failed safely; please try again.");
            return false;
        }
    }

    public boolean isUnlocked(Player player, AbilityId id) {
        return AbilityAccess.isUnlocked(player.isOp(), progression.level(player), config.ability(id).unlockLevel());
    }

    public boolean isEnabled(AbilityId id) {
        return config.ability(id).enabled() && (id != AbilityId.OVERCHARGE || config.overchargeEnabled());
    }

    public void cancel(Player player) {
        activeUntil.remove(player.getUniqueId());
        effects.cancelOwner(player.getUniqueId());
        tasks.cancelOwner(player.getUniqueId());
        animations.cancel(player);
        cooldowns.save(player);
    }

    public void unload(Player player) {
        cancel(player);
        activeUntil.remove(player.getUniqueId());
    }

    public void close() {
        effects.close();
        activeUntil.clear();
    }

    private void register(AbilityId id, Ability ability) {
        handlers.put(id, ability);
    }
}
