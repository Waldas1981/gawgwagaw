package io.github.waldas1981.universalhammer.gui;

import io.github.waldas1981.universalhammer.UniversalHammerPlugin;
import io.github.waldas1981.universalhammer.ability.AbilityId;
import io.github.waldas1981.universalhammer.ability.AbilityManager;
import io.github.waldas1981.universalhammer.ability.AbilitySettings;
import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.cooldown.CooldownService;
import io.github.waldas1981.universalhammer.progression.ProgressionService;
import io.github.waldas1981.universalhammer.util.Messages;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds the premium, configurable ability/progression inventory. */
public final class HammerMenu {
    private final UniversalHammerPlugin plugin;
    private final HammerConfig config;
    private final Messages messages;
    private final WeaponService weapons;
    private final ProgressionService progression;
    private final CooldownService cooldowns;
    private final AbilityManager abilities;

    public HammerMenu(UniversalHammerPlugin plugin, HammerConfig config, Messages messages, WeaponService weapons,
                      ProgressionService progression, CooldownService cooldowns, AbilityManager abilities) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.weapons = weapons;
        this.progression = progression;
        this.cooldowns = cooldowns;
        this.abilities = abilities;
    }

    public void open(Player player) {
        if (!player.isOnline()) {
            return;
        }
        HammerMenuHolder holder = new HammerMenuHolder(player.getUniqueId());
        Inventory inventory = Bukkit.createInventory(holder, config.guiRows() * 9, messages.color(config.guiTitle()));
        holder.setInventory(inventory);
        int slot = 0;
        for (AbilityId id : AbilityId.values()) {
            AbilitySettings settings = config.ability(id);
            boolean unlocked = abilities.isUnlocked(player, id);
            boolean enabled = abilities.isEnabled(id);
            Material material = !enabled || !unlocked ? Material.BARRIER
                    : progression.selectedAbility(player) == id ? Material.EMERALD : Material.PAPER;
            List<String> lore = new ArrayList<>();
            lore.add(messages.color("§7" + messages.abilityDescription(id)));
            lore.add(messages.color("§8Cooldown §7" + settings.cooldownSeconds() + "s §8| §7Damage §e"
                    + settings.damage() + " §8| §7Radius §e" + settings.radius()));
            if (!enabled) {
                lore.add(messages.color("§cDisabled by server"));
            } else if (!unlocked) {
                lore.add(messages.get("menu-locked", Map.of("level", settings.unlockLevel())));
            } else {
                double remaining = cooldowns.remainingSeconds(player, id);
                lore.add(remaining <= 0.0 ? messages.get("menu-ready") : messages.color("§7Recharging §e"
                        + String.format(Locale.ROOT, "%.1f", remaining) + "s"));
            }
            if (progression.selectedAbility(player) == id) {
                lore.add(messages.get("menu-selected"));
            }
            inventory.setItem(slot++, item(material, messages.abilityName(id), lore));
        }
        int bottom = (config.guiRows() - 1) * 9;
        inventory.setItem(bottom, item(Material.ANVIL, messages.color("§eUpgrade Hammer"),
                List.of(messages.get("menu-upgrade"), messages.color("§7Tier §f" + progression.tier(player)
                        + " §8| §7Cost §e" + progression.upgradeCost(player) + " essence"))));
        inventory.setItem(bottom + 1, item(Material.NETHERITE_PICKAXE, messages.color("§aGet Hammer"),
                List.of(messages.get("menu-give"))));
        inventory.setItem(bottom + 2, item(Material.BOOK, messages.color("§fWeapon Statistics"),
                List.of(messages.get("menu-stats", Map.of("level", progression.level(player),
                        "tier", progression.tier(player), "essence", progression.essence(player))))));
        inventory.setItem(bottom + 8, item(Material.BARRIER, messages.color("§cClose"), List.of()));
        player.openInventory(inventory);
    }

    private ItemStack item(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
}
