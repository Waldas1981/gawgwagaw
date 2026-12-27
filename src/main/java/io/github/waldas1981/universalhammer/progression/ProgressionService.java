package io.github.waldas1981.universalhammer.progression;

import io.github.waldas1981.universalhammer.ability.AbilityId;
import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.core.ProgressionMath;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Persistent XP, essence, tier and selected-ability state. */
public final class ProgressionService {
    public enum UpgradeResult {
        UPGRADED, MAX_TIER, NOT_ENOUGH_ESSENCE
    }

    private final JavaPlugin plugin;
    private final HammerConfig config;
    private final Map<UUID, PlayerProgress> states = new HashMap<>();
    private final NamespacedKey experienceKey;
    private final NamespacedKey essenceKey;
    private final NamespacedKey tierKey;
    private final NamespacedKey selectedAbilityKey;

    public ProgressionService(JavaPlugin plugin, HammerConfig config) {
        this.plugin = plugin;
        this.config = config;
        this.experienceKey = new NamespacedKey(plugin, "progress_experience");
        this.essenceKey = new NamespacedKey(plugin, "progress_essence");
        this.tierKey = new NamespacedKey(plugin, "progress_tier");
        this.selectedAbilityKey = new NamespacedKey(plugin, "selected_ability");
    }

    public void load(Player player) {
        PlayerProgress progress = new PlayerProgress();
        progress.experience(player.getPersistentDataContainer().getOrDefault(experienceKey, PersistentDataType.LONG, 0L));
        progress.essence(player.getPersistentDataContainer().getOrDefault(essenceKey, PersistentDataType.LONG, 0L));
        progress.tier(player.getPersistentDataContainer().getOrDefault(tierKey, PersistentDataType.INTEGER, 1));
        String selected = player.getPersistentDataContainer().get(selectedAbilityKey, PersistentDataType.STRING);
        progress.selectedAbility(AbilityId.fromString(selected));
        states.put(player.getUniqueId(), progress);
    }

    public int level(Player player) {
        return ProgressionMath.levelForExperience(progress(player).experience(), config.experiencePerLevel(), config.maxLevel());
    }

    public long experience(Player player) {
        return progress(player).experience();
    }

    public long essence(Player player) {
        return progress(player).essence();
    }

    public int tier(Player player) {
        return Math.min(config.maxTier(), progress(player).tier());
    }

    public AbilityId selectedAbility(Player player) {
        return progress(player).selectedAbility();
    }

    public void addExperience(Player player, int amount) {
        if (amount <= 0) {
            return;
        }
        PlayerProgress progress = progress(player);
        long before = progress.experience();
        progress.experience(saturatingAdd(before, amount));
        save(player);
        int oldLevel = ProgressionMath.levelForExperience(before, config.experiencePerLevel(), config.maxLevel());
        int newLevel = level(player);
        if (newLevel > oldLevel) {
            player.sendMessage(plugin.getConfig().getString("messages.prefix", "") + "§aWeapon level increased to §e" + newLevel + "§a!");
        }
    }

    public void addEssence(Player player, int amount) {
        if (amount <= 0) {
            return;
        }
        PlayerProgress progress = progress(player);
        progress.essence(saturatingAdd(progress.essence(), amount));
        save(player);
    }

    public void selectAbility(Player player, AbilityId id) {
        PlayerProgress progress = progress(player);
        progress.selectedAbility(id);
        player.getPersistentDataContainer().set(selectedAbilityKey, PersistentDataType.STRING, id.configKey());
        save(player);
    }

    public long upgradeCost(Player player) {
        return ProgressionMath.upgradeCost(config.upgradeBaseCost(), tier(player) - 1);
    }

    public UpgradeResult upgrade(Player player) {
        PlayerProgress progress = progress(player);
        if (tier(player) >= config.maxTier()) {
            return UpgradeResult.MAX_TIER;
        }
        long cost = upgradeCost(player);
        if (progress.essence() < cost) {
            return UpgradeResult.NOT_ENOUGH_ESSENCE;
        }
        progress.essence(progress.essence() - cost);
        progress.tier(tier(player) + 1);
        save(player);
        return UpgradeResult.UPGRADED;
    }

    public void save(Player player) {
        PlayerProgress progress = states.get(player.getUniqueId());
        if (progress == null) {
            return;
        }
        player.getPersistentDataContainer().set(experienceKey, PersistentDataType.LONG, progress.experience());
        player.getPersistentDataContainer().set(essenceKey, PersistentDataType.LONG, progress.essence());
        player.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, progress.tier());
        player.getPersistentDataContainer().set(selectedAbilityKey, PersistentDataType.STRING, progress.selectedAbility().configKey());
    }

    public void unload(Player player) {
        save(player);
        states.remove(player.getUniqueId());
    }

    public void saveAll() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            save(player);
        }
    }

    public void clearCache() {
        states.clear();
    }

    private PlayerProgress progress(Player player) {
        return states.computeIfAbsent(player.getUniqueId(), ignored -> {
            PlayerProgress progress = new PlayerProgress();
            loadInto(player, progress);
            return progress;
        });
    }

    private void loadInto(Player player, PlayerProgress progress) {
        progress.experience(player.getPersistentDataContainer().getOrDefault(experienceKey, PersistentDataType.LONG, 0L));
        progress.essence(player.getPersistentDataContainer().getOrDefault(essenceKey, PersistentDataType.LONG, 0L));
        progress.tier(player.getPersistentDataContainer().getOrDefault(tierKey, PersistentDataType.INTEGER, 1));
        progress.selectedAbility(AbilityId.fromString(player.getPersistentDataContainer()
                .get(selectedAbilityKey, PersistentDataType.STRING)));
    }

    private static long saturatingAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }
}
