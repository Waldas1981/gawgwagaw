package io.github.waldas1981.universalhammer.overcharge;

import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Temporary, online-only Overcharge state with deterministic expiry. */
public final class OverchargeService {
    private final JavaPlugin plugin;
    private final HammerConfig config;
    private final WeaponService weapons;
    private final TaskRegistry tasks;
    private StateListener stateListener = (player, active) -> { };
    private final Map<UUID, Long> activeUntil = new HashMap<>();
    private final Map<UUID, TaskRegistry.Scheduled> expiryTasks = new HashMap<>();

    public OverchargeService(JavaPlugin plugin, HammerConfig config, WeaponService weapons, TaskRegistry tasks) {
        this.plugin = plugin;
        this.config = config;
        this.weapons = weapons;
        this.tasks = tasks;
    }

    public void setStateListener(StateListener listener) {
        if (listener == null) {
            throw new IllegalArgumentException("State listener cannot be null");
        }
        this.stateListener = listener;
    }

    public boolean activate(Player player) {
        if (!config.overchargeEnabled()) {
            return false;
        }
        long now = System.currentTimeMillis();
        long durationMillis = (long) (config.overchargeDurationSeconds() * 1000.0);
        long expiry = now + durationMillis;
        activeUntil.put(player.getUniqueId(), expiry);
        TaskRegistry.Scheduled previous = expiryTasks.remove(player.getUniqueId());
        if (previous != null) {
            previous.cancel();
        }
        weapons.setOvercharged(player, true);
        stateListener.onState(player, true);
        TaskRegistry.Scheduled expiryTask = tasks.later(player.getUniqueId(), () -> expire(player.getUniqueId(), expiry),
                Math.max(1L, (long) (config.overchargeDurationSeconds() * 20.0)));
        expiryTasks.put(player.getUniqueId(), expiryTask);
        return true;
    }

    public boolean isActive(Player player) {
        Long expiry = activeUntil.get(player.getUniqueId());
        if (expiry == null) {
            return false;
        }
        if (expiry <= System.currentTimeMillis()) {
            expire(player.getUniqueId(), expiry);
            return false;
        }
        return true;
    }

    public long remainingMillis(Player player) {
        Long expiry = activeUntil.get(player.getUniqueId());
        return expiry == null ? 0L : Math.max(0L, expiry - System.currentTimeMillis());
    }

    public void clear(Player player) {
        UUID id = player.getUniqueId();
        activeUntil.remove(id);
        TaskRegistry.Scheduled task = expiryTasks.remove(id);
        if (task != null) {
            task.cancel();
        }
        weapons.setOvercharged(player, false);
        stateListener.onState(player, false);
    }

    public void unload(Player player) {
        clear(player);
    }

    public void close() {
        stateListener = (player, active) -> { };
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            clear(player);
        }
        activeUntil.clear();
        expiryTasks.clear();
    }

    private void expire(UUID playerId, long expectedExpiry) {
        Long current = activeUntil.get(playerId);
        if (current == null || current != expectedExpiry) {
            return;
        }
        activeUntil.remove(playerId);
        expiryTasks.remove(playerId);
        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null && player.isOnline()) {
            weapons.setOvercharged(player, false);
            stateListener.onState(player, false);
        }
    }

    @FunctionalInterface
    public interface StateListener {
        void onState(Player player, boolean overcharged);
    }
}
