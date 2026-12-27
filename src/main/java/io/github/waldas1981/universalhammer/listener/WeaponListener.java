package io.github.waldas1981.universalhammer.listener;

import io.github.waldas1981.universalhammer.animation.AnimationService;
import io.github.waldas1981.universalhammer.animation.ClientVisualService;
import io.github.waldas1981.universalhammer.ability.AbilityManager;
import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.overcharge.OverchargeService;
import io.github.waldas1981.universalhammer.progression.ProgressionService;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Weapon interaction, custom attack damage, progression rewards and animation hooks. */
public final class WeaponListener implements Listener {
    private final HammerConfig config;
    private final WeaponService weapons;
    private final AbilityManager abilities;
    private final AnimationService animations;
    private final OverchargeService overcharge;
    private final ProgressionService progression;
    private final ClientVisualService clientVisuals;
    private final HammerMenuOpener menuOpener;

    public WeaponListener(HammerConfig config, WeaponService weapons, AbilityManager abilities,
                          AnimationService animations, OverchargeService overcharge, ProgressionService progression,
                          ClientVisualService clientVisuals, HammerMenuOpener menuOpener) {
        this.config = config;
        this.weapons = weapons;
        this.abilities = abilities;
        this.animations = animations;
        this.overcharge = overcharge;
        this.progression = progression;
        this.clientVisuals = clientVisuals;
        this.menuOpener = menuOpener;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!weapons.isHammer(player.getInventory().getItemInMainHand())) {
            return;
        }
        Action action = event.getAction();
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
            if (player.isSneaking()) {
                menuOpener.open(player);
            } else {
                abilities.activate(player);
            }
        } else if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            animations.playSwing(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || !(event.getDamager() instanceof Player player)
                || !weapons.isHammer(player.getInventory().getItemInMainHand())) {
            return;
        }
        if (!weapons.tryAttack(player)) {
            event.setCancelled(true);
            return;
        }
        double damage = weapons.damage(player);
        if (overcharge.isActive(player)) {
            damage *= config.overchargeDamageMultiplier();
        }
        event.setDamage(damage);
        progression.addExperience(player, Math.max(1, config.experiencePerKill() / 10));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer != null && weapons.isHammer(killer.getInventory().getItemInMainHand())) {
            progression.addExperience(killer, config.experiencePerKill());
            progression.addEssence(killer, config.essencePerKill());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemHeld(PlayerItemHeldEvent event) {
        if (weapons.isHammer(event.getPlayer().getInventory().getItem(event.getNewSlot()))) {
            weapons.refreshAppearance(event.getPlayer(), overcharge.isActive(event.getPlayer()));
            animations.playEquip(event.getPlayer());
            animations.startIdle(event.getPlayer());
            clientVisuals.sendState(event.getPlayer(), overcharge.isActive(event.getPlayer()));
        } else {
            animations.stopIdle(event.getPlayer());
            animations.cancel(event.getPlayer());
            clientVisuals.remove(event.getPlayer());
        }
    }

    /** Functional interface avoids a GUI/service dependency cycle in the weapon listener. */
    @FunctionalInterface
    public interface HammerMenuOpener {
        void open(Player player);
    }
}
