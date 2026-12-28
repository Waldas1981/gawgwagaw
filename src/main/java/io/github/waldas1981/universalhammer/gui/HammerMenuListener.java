package io.github.waldas1981.universalhammer.gui;

import io.github.waldas1981.universalhammer.UniversalHammerPlugin;
import io.github.waldas1981.universalhammer.ability.AbilityAccess;
import io.github.waldas1981.universalhammer.ability.AbilityId;
import io.github.waldas1981.universalhammer.progression.ProgressionService;
import io.github.waldas1981.universalhammer.util.Messages;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

import java.util.Map;

/** Validates every menu action on the main thread. */
public final class HammerMenuListener implements Listener {
    private final UniversalHammerPlugin plugin;
    private final HammerMenu menu;
    private final ProgressionService progression;
    private final WeaponService weapons;

    public HammerMenuListener(UniversalHammerPlugin plugin, HammerMenu menu, ProgressionService progression,
                              WeaponService weapons) {
        this.plugin = plugin;
        this.menu = menu;
        this.progression = progression;
        this.weapons = weapons;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof HammerMenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !holder.owner().equals(player.getUniqueId())) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) {
            return;
        }
        if (slot < AbilityId.values().length) {
            select(player, AbilityId.values()[slot]);
            return;
        }
        int bottom = (plugin.config().guiRows() - 1) * 9;
        if (slot == bottom) {
            upgrade(player);
        } else if (slot == bottom + 1) {
            give(player);
        } else if (slot == bottom + 2) {
            showStats(player);
        } else if (slot == bottom + 8) {
            player.closeInventory();
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof HammerMenuHolder) {
            event.setCancelled(true);
        }
    }

    private void select(Player player, AbilityId id) {
        if (!AbilityAccess.canSelect(player.isOp(), player.hasPermission(id.permission()))
                || !plugin.abilities().isEnabled(id)) {
            messages().send(player, "no-permission");
            player.closeInventory();
            return;
        }
        if (!plugin.abilities().isUnlocked(player, id)) {
            messages().send(player, "locked", Map.of("ability", messages().abilityName(id),
                    "level", plugin.config().ability(id).unlockLevel()));
            player.closeInventory();
            return;
        }
        progression.selectAbility(player, id);
        messages().send(player, "ability-selected", Map.of("ability", messages().abilityName(id)));
        player.closeInventory();
    }

    private void upgrade(Player player) {
        ProgressionService.UpgradeResult result = progression.upgrade(player);
        switch (result) {
            case UPGRADED -> messages().send(player, "upgraded", Map.of("tier", progression.tier(player)));
            case MAX_TIER -> messages().send(player, "upgrade-max");
            case NOT_ENOUGH_ESSENCE -> messages().send(player, "upgrade-cost", Map.of(
                    "cost", progression.upgradeCost(player), "essence", progression.essence(player)));
        }
        player.closeInventory();
    }

    private void give(Player player) {
        if (!player.hasPermission("universalhammer.give")) {
            messages().send(player, "no-permission");
        } else {
            weapons.give(player);
            messages().send(player, "given", Map.of("player", player.getName()));
        }
        player.closeInventory();
    }

    private void showStats(Player player) {
        messages().send(player, "stats", Map.of("level", progression.level(player), "xp", progression.experience(player),
                "essence", progression.essence(player), "tier", progression.tier(player)));
        player.closeInventory();
    }

    private Messages messages() {
        return plugin.messages();
    }
}
