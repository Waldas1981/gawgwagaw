package io.github.waldas1981.universalhammer.cooldown;

import io.github.waldas1981.universalhammer.ability.AbilityId;
import io.github.waldas1981.universalhammer.core.CooldownTracker;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Online cache backed by player PDC so cooldowns survive restarts. */
public final class CooldownService {
    private final JavaPlugin plugin;
    private final Map<UUID, CooldownTracker> trackers = new HashMap<>();
    private final Map<AbilityId, NamespacedKey> keys = new EnumMap<>(AbilityId.class);

    public CooldownService(JavaPlugin plugin) {
        this.plugin = plugin;
        for (AbilityId id : AbilityId.values()) {
            keys.put(id, new NamespacedKey(plugin, "cooldown_" + id.configKey()));
        }
    }

    public void load(Player player) {
        CooldownTracker tracker = new CooldownTracker(System::currentTimeMillis);
        Map<AbilityId, Long> saved = new EnumMap<>(AbilityId.class);
        for (Map.Entry<AbilityId, NamespacedKey> entry : keys.entrySet()) {
            Long expiry = player.getPersistentDataContainer().get(entry.getValue(), PersistentDataType.LONG);
            if (expiry != null) {
                saved.put(entry.getKey(), expiry);
            }
        }
        tracker.restore(saved);
        trackers.put(player.getUniqueId(), tracker);
    }

    public boolean tryStart(Player player, AbilityId id, double cooldownSeconds) {
        CooldownTracker tracker = tracker(player);
        if (!tracker.tryStart(id, cooldownSeconds)) {
            return false;
        }
        saveExpiry(player, id);
        return true;
    }

    public long remainingMillis(Player player, AbilityId id) {
        return tracker(player).remainingMillis(id);
    }

    public double remainingSeconds(Player player, AbilityId id) {
        return remainingMillis(player, id) / 1000.0;
    }

    public void cancel(Player player, AbilityId id) {
        tracker(player).clear(id);
        player.getPersistentDataContainer().remove(keys.get(id));
    }

    public void save(Player player) {
        CooldownTracker tracker = trackers.get(player.getUniqueId());
        if (tracker == null) {
            return;
        }
        tracker.snapshot().forEach((id, expiry) -> player.getPersistentDataContainer()
                .set(keys.get(id), PersistentDataType.LONG, expiry));
    }

    public void unload(Player player) {
        save(player);
        trackers.remove(player.getUniqueId());
    }

    public void saveAll() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            save(player);
        }
    }

    public void clearCache() {
        trackers.clear();
    }

    private CooldownTracker tracker(Player player) {
        return trackers.computeIfAbsent(player.getUniqueId(), ignored -> {
            CooldownTracker tracker = new CooldownTracker(System::currentTimeMillis);
            Map<AbilityId, Long> saved = new EnumMap<>(AbilityId.class);
            for (Map.Entry<AbilityId, NamespacedKey> entry : keys.entrySet()) {
                Long expiry = player.getPersistentDataContainer().get(entry.getValue(), PersistentDataType.LONG);
                if (expiry != null) {
                    saved.put(entry.getKey(), expiry);
                }
            }
            tracker.restore(saved);
            return tracker;
        });
    }

    private void saveExpiry(Player player, AbilityId id) {
        Long expiry = tracker(player).snapshot().get(id);
        if (expiry == null) {
            player.getPersistentDataContainer().remove(keys.get(id));
        } else {
            player.getPersistentDataContainer().set(keys.get(id), PersistentDataType.LONG, expiry);
        }
    }
}
