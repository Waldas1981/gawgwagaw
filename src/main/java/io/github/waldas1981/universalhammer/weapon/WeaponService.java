package io.github.waldas1981.universalhammer.weapon;

import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.progression.ProgressionService;
import io.github.waldas1981.universalhammer.util.Messages;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/** Creates and recognizes the persistent Universal Hammer item. */
public final class WeaponService {
    private final JavaPlugin plugin;
    private final HammerConfig config;
    private final Messages messages;
    private final ProgressionService progression;
    private final NamespacedKey marker;
    private final Map<UUID, Long> lastAttacks = new HashMap<>();

    public WeaponService(JavaPlugin plugin, HammerConfig config, Messages messages, ProgressionService progression) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.progression = progression;
        this.marker = new NamespacedKey(plugin, "universal_hammer");
    }

    public ItemStack createHammer() {
        return createHammer(null);
    }

    /** Creates a hammer with the appearance appropriate for the current operator status. */
    public ItemStack createHammer(Player player) {
        ItemStack item = ItemStack.of(config.weaponMaterial());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setUnbreakable(config.weaponUnbreakable());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
        applyAppearance(meta, player, false);
        item.setItemMeta(meta);
        return item;
    }

    /** Creates the non-persistent item used by the storm ability's ItemDisplay. */
    public ItemStack createStormHammer(Player player) {
        ItemStack item = ItemStack.of(config.weaponMaterial());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setItemModel(modelKey(config.stormModel()));
        meta.setDisplayName(messages.color("§b§lSTORM HAMMER"));
        meta.setLore(List.of(
                messages.color("§7A temporary storm presentation"),
                messages.color("§8Requires the matching resource pack")));
        item.setItemMeta(meta);
        return item;
    }

    /** Creates the non-persistent item used by the summon crater ItemDisplay. */
    public ItemStack createCrater() {
        ItemStack item = ItemStack.of(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setItemModel(modelKey("universalhammer:item/crater"));
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isHammer(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        Byte value = item.getPersistentDataContainer().get(marker, PersistentDataType.BYTE);
        return value != null && value == 1;
    }

    public void give(Player player) {
        ItemStack hammer = createHammer(player);
        player.getInventory().addItem(hammer).values().forEach(leftOver ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftOver));
    }

    public double damage(Player player) {
        double tierBonus = 1.0 + (progression.tier(player) - 1) * 0.10;
        return config.weaponDamage() * tierBonus;
    }

    /** Enforces the configured minimum interval; vanilla attack cooldown still applies. */
    public boolean tryAttack(Player player) {
        long now = System.nanoTime();
        long interval = Math.max(1L, (long) (1_000_000_000.0 / config.attackSpeed()));
        Long previous = lastAttacks.get(player.getUniqueId());
        if (previous != null && now - previous < interval) {
            return false;
        }
        lastAttacks.put(player.getUniqueId(), now);
        return true;
    }

    public void unload(Player player) {
        lastAttacks.remove(player.getUniqueId());
    }

    public void clearCache() {
        lastAttacks.clear();
    }

    public void setOvercharged(Player player, boolean enabled) {
        refreshAppearance(player, enabled);
    }

    /**
     * Reapplies the plugin-owned appearance without replacing the item or its marker.
     * This also refreshes an existing hammer after an operator status change.
     */
    public void refreshAppearance(Player player, boolean overcharged) {
        if (player == null) {
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!isHammer(item)) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        applyAppearance(meta, player, overcharged);
        item.setItemMeta(meta);
        player.getInventory().setItemInMainHand(item);
    }

    private void applyAppearance(ItemMeta meta, Player player, boolean overcharged) {
        boolean admin = player != null && player.isOp();
        String model = admin ? config.adminModel()
                : overcharged ? config.overchargedModel() : config.weaponModel();
        meta.setItemModel(modelKey(model));
        if (admin) {
            meta.setDisplayName(messages.color("§4§lOP §c§lUNIVERSAL HAMMER"));
            meta.setLore(List.of(
                    messages.color("§4§lADMIN MODE §7— all eleven abilities unlocked"),
                    messages.color("§5§lINSANE EDITION §7— operator presentation"),
                    messages.color("§8Right-click: use selected ability"),
                    messages.color("§8Sneak + right-click: open menu"),
                    messages.color("§8Terrain modification remains disabled")));
            return;
        }
        meta.setDisplayName(messages.color("§5§lUNIVERSAL HAMMER"));
        List<String> lore = new ArrayList<>(List.of(
                messages.color("§7A legendary weapon forged for Paper servers."),
                messages.color("§8Right-click: use selected ability"),
                messages.color("§8Sneak + right-click: open menu"),
                messages.color("§8Tier §f" + 1 + " §8| §7Non-destructive effects")));
        if (overcharged) {
            lore.add(messages.color("§5§lOVERCHARGED §7— damage empowered"));
        }
        meta.setLore(lore);
    }

    private NamespacedKey modelKey(String requested) {
        String model = requested == null ? "universal_hammer" : requested;
        try {
            if (model.contains(":")) {
                NamespacedKey key = NamespacedKey.fromString(model);
                if (key != null) {
                    return key;
                }
            } else {
                String normalized = model.toLowerCase(Locale.ROOT);
                if (normalized.matches("[a-z0-9._-]+")) {
                    return new NamespacedKey(plugin, normalized);
                }
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Invalid item model " + model + "; using default", exception);
        }
        return new NamespacedKey(plugin, "universal_hammer");
    }
}
