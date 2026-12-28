package io.github.waldas1981.universalhammer.command;

import io.github.waldas1981.universalhammer.UniversalHammerPlugin;
import io.github.waldas1981.universalhammer.ability.AbilityAccess;
import io.github.waldas1981.universalhammer.ability.AbilityId;
import io.github.waldas1981.universalhammer.ability.AbilityManager;
import io.github.waldas1981.universalhammer.animation.SummonStrike;
import io.github.waldas1981.universalhammer.cooldown.CooldownService;
import io.github.waldas1981.universalhammer.progression.ProgressionService;
import io.github.waldas1981.universalhammer.resourcepack.ResourcePackService;
import io.github.waldas1981.universalhammer.util.Messages;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Player-facing and administrative hammer commands. */
public final class HammerCommand implements CommandExecutor, TabCompleter {
    private final UniversalHammerPlugin plugin;
    private final Messages messages;
    private final WeaponService weapons;
    private final AbilityManager abilities;
    private final ProgressionService progression;
    private final CooldownService cooldowns;
    private final SummonStrike summon;
    private final ResourcePackService resourcePacks;

    public HammerCommand(UniversalHammerPlugin plugin, Messages messages, WeaponService weapons,
                         AbilityManager abilities, ProgressionService progression, CooldownService cooldowns, SummonStrike summon,
                         ResourcePackService resourcePacks) {
        this.plugin = plugin;
        this.messages = messages;
        this.weapons = weapons;
        this.abilities = abilities;
        this.progression = progression;
        this.cooldowns = cooldowns;
        this.summon = summon;
        this.resourcePacks = resourcePacks;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                plugin.menu().open(player);
            } else {
                messages.sendRaw(sender, messages.usage());
            }
            return true;
        }
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> give(sender, args);
            case "ability", "abilities" -> selectAbility(sender, args);
            case "cooldown" -> cooldown(sender);
            case "upgrade" -> upgrade(sender);
            case "stats" -> stats(sender);
            case "reload" -> reload(sender);
            case "summon" -> summon(sender);
            case "pack" -> pack(sender);
            default -> {
                messages.sendRaw(sender, messages.usage());
                yield true;
            }
        };
    }

    private boolean give(CommandSender sender, String[] args) {
        if (!sender.hasPermission("universalhammer.give")) {
            messages.send(sender, "no-permission");
            return true;
        }
        Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : sender instanceof Player player ? player : null;
        if (target == null) {
            messages.sendRaw(sender, messages.prefix() + "§cUsage: /hammer give [online-player]");
            return true;
        }
        weapons.give(target);
        messages.send(sender, "given", Map.of("player", target.getName()));
        return true;
    }

    private boolean selectAbility(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.sendRaw(sender, messages.prefix() + "§cAbilities can only be selected in game.");
            return true;
        }
        if (args.length < 2 || args[0].equalsIgnoreCase("abilities")) {
            messages.sendRaw(sender, messages.prefix() + "§5Available abilities:");
            for (AbilityId id : AbilityId.values()) {
                messages.sendRaw(sender, " §8• §f" + id.configKey() + " §7— " + messages.abilityName(id)
                        + (abilities.isUnlocked(player, id) ? "" : " §8(level " + configUnlock(id) + ")"));
            }
            return true;
        }
        AbilityId id = AbilityId.fromString(args[1]);
        if (id == null) {
            messages.send(sender, "invalid-ability");
            return true;
        }
        if (!AbilityAccess.canSelect(player.isOp(), player.hasPermission(id.permission())) || !abilities.isEnabled(id)) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (!abilities.isUnlocked(player, id)) {
            messages.send(sender, "locked", Map.of("ability", messages.abilityName(id),
                    "level", plugin.config().ability(id).unlockLevel()));
            return true;
        }
        progression.selectAbility(player, id);
        messages.send(player, "ability-selected", Map.of("ability", messages.abilityName(id)));
        return true;
    }

    private int configUnlock(AbilityId id) {
        return plugin.config().ability(id).unlockLevel();
    }

    private boolean cooldown(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            messages.sendRaw(sender, messages.prefix() + "§cOnly players have cooldowns.");
            return true;
        }
        messages.sendRaw(sender, messages.prefix() + "§5Ability cooldowns:");
        for (AbilityId id : AbilityId.values()) {
            double remaining = cooldowns.remainingSeconds(player, id);
            messages.sendRaw(sender, " §8• §f" + messages.abilityName(id) + " §7— "
                    + (remaining <= 0.0 ? "§aReady" : "§e" + String.format(Locale.ROOT, "%.1f", remaining) + "s"));
        }
        return true;
    }

    private boolean upgrade(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            messages.sendRaw(sender, messages.prefix() + "§cOnly players can upgrade.");
            return true;
        }
        ProgressionService.UpgradeResult result = progression.upgrade(player);
        switch (result) {
            case UPGRADED -> messages.send(player, "upgraded", Map.of("tier", progression.tier(player)));
            case MAX_TIER -> messages.send(player, "upgrade-max");
            case NOT_ENOUGH_ESSENCE -> messages.send(player, "upgrade-cost", Map.of(
                    "cost", progression.upgradeCost(player), "essence", progression.essence(player)));
        }
        return true;
    }

    private boolean stats(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            messages.sendRaw(sender, messages.prefix() + "§cOnly players have progression.");
            return true;
        }
        messages.send(player, "stats", Map.of("level", progression.level(player), "xp", progression.experience(player),
                "essence", progression.essence(player), "tier", progression.tier(player)));
        return true;
    }

    private boolean summon(CommandSender sender) {
        if (!sender.hasPermission("universalhammer.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (!(sender instanceof Player player)) {
            messages.sendRaw(sender, messages.prefix() + "§cOnly players can summon the hammer.");
            return true;
        }
        if (!summon.summon(player)) {
            messages.sendRaw(sender, messages.prefix() + "§cThe hammer could not be summoned (display animations unavailable, busy, or no sky above the target).");
            return true;
        }
        messages.sendRaw(sender, messages.prefix() + "§5The hammer falls... §7Stand clear of where you were aiming.");
        return true;
    }

    /** Re-sends the resource pack prompt to the sender (e.g. after declining it once). */
    private boolean pack(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            messages.sendRaw(sender, messages.prefix() + "§cOnly players can receive the resource pack.");
            return true;
        }
        resourcePacks.send(player);
        messages.send(player, "pack-sent");
        return true;
    }

    private boolean reload(CommandSender sender) {
        if (!sender.hasPermission("universalhammer.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        plugin.reloadPlugin();
        messages.send(sender, "reloaded");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            for (String option : List.of("give", "ability", "abilities", "cooldown", "upgrade", "stats", "reload", "summon", "pack")) {
                if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    options.add(option);
                }
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("ability") || args[0].equalsIgnoreCase("abilities"))) {
            for (AbilityId id : AbilityId.values()) {
                if (id.configKey().startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    options.add(id.configKey());
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    options.add(player.getName());
                }
            }
        }
        return options;
    }
}
