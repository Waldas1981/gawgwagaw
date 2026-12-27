package io.github.waldas1981.universalhammer.listener;

import io.github.waldas1981.universalhammer.animation.AnimationService;
import io.github.waldas1981.universalhammer.animation.ClientVisualService;
import io.github.waldas1981.universalhammer.ability.AbilityManager;
import io.github.waldas1981.universalhammer.cooldown.CooldownService;
import io.github.waldas1981.universalhammer.overcharge.OverchargeService;
import io.github.waldas1981.universalhammer.progression.ProgressionService;
import io.github.waldas1981.universalhammer.resourcepack.ResourcePackService;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;

/** Loads persistent state on join and releases all online-only resources on exit. */
public final class PlayerConnectionListener implements Listener {
    private final CooldownService cooldowns;
    private final ProgressionService progression;
    private final AbilityManager abilities;
    private final AnimationService animations;
    private final OverchargeService overcharge;
    private final WeaponService weapons;
    private final ResourcePackService resourcePacks;
    private final ClientVisualService clientVisuals;

    public PlayerConnectionListener(CooldownService cooldowns, ProgressionService progression, AbilityManager abilities,
                                    AnimationService animations, OverchargeService overcharge, WeaponService weapons,
                                    ResourcePackService resourcePacks, ClientVisualService clientVisuals) {
        this.cooldowns = cooldowns;
        this.progression = progression;
        this.abilities = abilities;
        this.animations = animations;
        this.overcharge = overcharge;
        this.weapons = weapons;
        this.resourcePacks = resourcePacks;
        this.clientVisuals = clientVisuals;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        cooldowns.load(player);
        progression.load(player);
        if (weapons.isHammer(player.getInventory().getItemInMainHand())) {
            weapons.refreshAppearance(player, overcharge.isActive(player));
            animations.startIdle(player);
        }
        resourcePacks.send(player);
        clientVisuals.syncLater(player);
    }

    @EventHandler
    public void onChannelRegister(PlayerRegisterChannelEvent event) {
        if (ClientVisualService.CHANNEL.equals(event.getChannel())) {
            clientVisuals.syncLater(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        clientVisuals.remove(player);
        abilities.unload(player);
        animations.unload(player);
        overcharge.unload(player);
        cooldowns.unload(player);
        progression.unload(player);
        weapons.unload(player);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        abilities.cancel(event.getPlayer());
        animations.cancel(event.getPlayer());
        // Ability task ownership is shared; clear the temporary buff as well so
        // its expiry task cannot be left behind after a world transition.
        overcharge.clear(event.getPlayer());
        clientVisuals.sendState(event.getPlayer(), false);
    }
}
