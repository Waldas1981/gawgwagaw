package io.github.waldas1981.universalhammer.animation;

import io.github.waldas1981.universalhammer.ability.AbilityId;
import io.github.waldas1981.universalhammer.ability.AbilitySettings;
import io.github.waldas1981.universalhammer.overcharge.OverchargeService;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

/**
 * Sends small visual events to clients which have registered the Fabric mod's
 * plugin channel. It never sends models or changes ability/permission state.
 */
public final class ClientVisualService {
    public static final String CHANNEL = "universalhammer:ability";

    public static final int EVENT_STATE = 0;
    public static final int EVENT_ABILITY = 1;
    public static final int EVENT_SWING = 2;
    public static final int EVENT_EQUIP = 3;
    public static final int EVENT_CHARGE = 4;
    public static final int EVENT_IMPACT = 5;
    public static final int EVENT_REMOVE = 6;

    private static final int FLAG_OPERATOR = 1;
    private static final int FLAG_OVERCHARGED = 2;
    private static final int FLAG_HIDDEN = 4;

    private final JavaPlugin plugin;
    private final WeaponService weapons;
    private final OverchargeService overcharge;
    private final AtomicLong eventIds = new AtomicLong(System.nanoTime());

    public ClientVisualService(JavaPlugin plugin, WeaponService weapons, OverchargeService overcharge) {
        this.plugin = plugin;
        this.weapons = weapons;
        this.overcharge = overcharge;
    }

    public void register() {
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
    }

    public void close() {
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin, CHANNEL);
    }

    /** Broadcasts an ability activation to modded clients only. */
    public void sendAbility(Player source, AbilityId id, AbilitySettings settings, boolean overcharged) {
        Location origin = source.getLocation();
        Location eye = source.getEyeLocation();
        Location target = eye.clone().add(eye.getDirection().normalize().multiply(3.0));
        broadcast(event(EVENT_ABILITY, id.ordinal(), source, origin, target,
                settings.durationTicks(), (float) settings.radius(), flags(source, overcharged, false)));
    }

    /** Sends a swing, equip, charge, or impact animation event. */
    public void sendAnimation(Player source, int eventType, int durationTicks, boolean overcharged) {
        if (eventType != EVENT_SWING && eventType != EVENT_EQUIP
                && eventType != EVENT_CHARGE && eventType != EVENT_IMPACT) {
            throw new IllegalArgumentException("Unknown visual event " + eventType);
        }
        Location origin = source.getLocation();
        Location target = origin.clone().add(0.0, 1.2, 0.0);
        broadcast(event(eventType, -1, source, origin, target, durationTicks, 0.0f,
                flags(source, overcharged, false)));
    }

    /** Publishes or hides the persistent hammer state for one player. */
    public void sendState(Player source, boolean overcharged) {
        boolean hidden = !weapons.isHammer(source.getInventory().getItemInMainHand());
        Location origin = source.getLocation();
        Location target = origin.clone().add(0.0, 1.2, 0.0);
        broadcast(event(EVENT_STATE, -1, source, origin, target, 0, 0.0f,
                flags(source, overcharged, hidden)));
    }

    /** Sends existing hammer states to a joining client and announces that client. */
    public void syncLater(Player recipient) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!recipient.isOnline()) {
                return;
            }
            for (Player source : plugin.getServer().getOnlinePlayers()) {
                if (!weapons.isHammer(source.getInventory().getItemInMainHand())) {
                    continue;
                }
                ClientVisualPacket.EventData data = stateData(source, false);
                if (source.getUniqueId().equals(recipient.getUniqueId())) {
                    broadcast(data);
                } else {
                    send(recipient, data);
                }
            }
        }, 20L);
    }

    /** Removes a player's persistent visual when they leave or stop holding it. */
    public void remove(Player source) {
        Location origin = source.getLocation();
        broadcast(event(EVENT_REMOVE, -1, source, origin, origin, 0, 0.0f, 0));
    }

    private ClientVisualPacket.EventData stateData(Player source, boolean overcharged) {
        Location origin = source.getLocation();
        boolean active = overcharged || overcharge.isActive(source);
        return event(EVENT_STATE, -1, source, origin, origin.clone().add(0.0, 1.2, 0.0),
                0, 0.0f, flags(source, active, false));
    }

    private ClientVisualPacket.EventData event(int eventType, int abilityId, Player source, Location origin, Location target,
                            int durationTicks, float radius, int flags) {
        return new ClientVisualPacket.EventData(eventIds.incrementAndGet(), eventType, abilityId, source.getUniqueId(),
                origin.getX(), origin.getY(), origin.getZ(),
                target.getX(), target.getY(), target.getZ(),
                source.getLocation().getYaw(), source.getLocation().getPitch(),
                Math.max(0, Math.min(200, durationTicks)), flags, Math.max(0.0f, Math.min(32.0f, radius)));
    }

    private static int flags(Player source, boolean overcharged, boolean hidden) {
        int flags = hidden ? FLAG_HIDDEN : 0;
        if (source.isOp()) {
            flags |= FLAG_OPERATOR;
        }
        if (overcharged) {
            flags |= FLAG_OVERCHARGED;
        }
        return flags;
    }

    private void broadcast(ClientVisualPacket.EventData data) {
        for (Player recipient : plugin.getServer().getOnlinePlayers()) {
            send(recipient, data);
        }
    }

    private void send(Player recipient, ClientVisualPacket.EventData data) {
        if (!recipient.isOnline() || !recipient.getListeningPluginChannels().contains(CHANNEL)) {
            return;
        }
        try {
            recipient.sendPluginMessage(plugin, CHANNEL, ClientVisualPacket.encode(data));
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.FINE, "Unable to send Universal Hammer visual event", exception);
        }
    }
}
