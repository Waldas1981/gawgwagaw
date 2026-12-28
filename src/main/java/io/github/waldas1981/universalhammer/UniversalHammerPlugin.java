package io.github.waldas1981.universalhammer;

import io.github.waldas1981.universalhammer.animation.AnimationService;
import io.github.waldas1981.universalhammer.animation.SummonStrike;
import io.github.waldas1981.universalhammer.animation.EffectSequenceEngine;
import io.github.waldas1981.universalhammer.animation.ParticleService;
import io.github.waldas1981.universalhammer.ability.AbilityManager;
import io.github.waldas1981.universalhammer.audio.SoundService;
import io.github.waldas1981.universalhammer.command.HammerCommand;
import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.cooldown.CooldownService;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import io.github.waldas1981.universalhammer.gui.HammerMenu;
import io.github.waldas1981.universalhammer.gui.HammerMenuListener;
import io.github.waldas1981.universalhammer.listener.PlayerConnectionListener;
import io.github.waldas1981.universalhammer.listener.WeaponListener;
import io.github.waldas1981.universalhammer.overcharge.OverchargeService;
import io.github.waldas1981.universalhammer.progression.ProgressionService;
import io.github.waldas1981.universalhammer.resourcepack.ResourcePackService;
import io.github.waldas1981.universalhammer.util.Messages;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/** Plugin entry point and service wiring. */
public final class UniversalHammerPlugin extends JavaPlugin {
    private HammerConfig config;
    private Messages messages;
    private TaskRegistry tasks;
    private ProgressionService progression;
    private WeaponService weapons;
    private CooldownService cooldowns;
    private ParticleService particles;
    private AnimationService animations;
    private SoundService sounds;
    private EffectSequenceEngine effects;
    private OverchargeService overcharge;
    private AbilityManager abilities;
    private HammerMenu menu;
    private ResourcePackService resourcePacks;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        config = new HammerConfig(this);
        messages = new Messages(this);
        tasks = new TaskRegistry(this, config.maxActiveTasks());
        progression = new ProgressionService(this, config, messages);
        weapons = new WeaponService(this, config, messages, progression);
        cooldowns = new CooldownService(this);
        particles = new ParticleService(config);
        animations = new AnimationService(this, config, weapons, particles, tasks);
        sounds = new SoundService(config);
        SummonStrike summon = new SummonStrike(animations, particles, sounds, tasks, weapons);
        effects = new EffectSequenceEngine(tasks);
        overcharge = new OverchargeService(this, config, weapons, tasks);
        abilities = new AbilityManager(this, config, messages, cooldowns, progression, weapons, particles,
                animations, sounds, effects, tasks, overcharge);
        menu = new HammerMenu(this, config, messages, weapons, progression, cooldowns, abilities);
        resourcePacks = new ResourcePackService(this, config);

        getServer().getPluginManager().registerEvents(new WeaponListener(config, weapons, abilities, animations,
                overcharge, progression, menu::open), this);
        getServer().getPluginManager().registerEvents(new PlayerConnectionListener(cooldowns, progression, abilities,
                animations, overcharge, weapons, resourcePacks), this);
        getServer().getPluginManager().registerEvents(new HammerMenuListener(this, menu, progression, weapons), this);

        PluginCommand command = getCommand("hammer");
        if (command != null) {
            HammerCommand executor = new HammerCommand(this, messages, weapons, abilities, progression, cooldowns, summon, resourcePacks);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        resourcePacks.export();
        // Anyone already online (e.g. plugin loaded at runtime) gets the
        // pack immediately instead of waiting for their next join.
        resourcePacks.sendToOnlinePlayers();
        getLogger().info("Universal Hammer enabled for Paper 26.3; terrain mutation is disabled outside the admin /hammer summon test.");
    }

    @Override
    public void onDisable() {
        if (abilities != null) {
            abilities.close();
        }
        if (overcharge != null) {
            overcharge.close();
        }
        if (animations != null) {
            animations.close();
        }
        if (resourcePacks != null) {
            resourcePacks.close();
        }
        if (tasks != null) {
            tasks.close();
        }
        if (cooldowns != null) {
            cooldowns.saveAll();
            cooldowns.clearCache();
        }
        if (progression != null) {
            progression.saveAll();
            progression.clearCache();
        }
        if (weapons != null) {
            weapons.clearCache();
        }
        getLogger().info("Universal Hammer disabled; visual tasks and temporary state cleaned up.");
    }

    public void reloadPlugin() {
        if (config != null) {
            config.reload();
        }
        if (messages != null) {
            messages.reload();
        }
        if (resourcePacks != null) {
            resourcePacks.export();
            // Re-offer the (possibly re-exported) pack to everyone online.
            resourcePacks.sendToOnlinePlayers();
        }
    }

    public HammerConfig config() {
        return config;
    }

    public HammerMenu menu() {
        return menu;
    }

    public Messages messages() {
        return messages;
    }

    public AbilityManager abilities() {
        return abilities;
    }
}
