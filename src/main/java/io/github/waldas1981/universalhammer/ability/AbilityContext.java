package io.github.waldas1981.universalhammer.ability;

import io.github.waldas1981.universalhammer.animation.AnimationService;
import io.github.waldas1981.universalhammer.animation.EffectSequenceEngine;
import io.github.waldas1981.universalhammer.animation.ParticleService;
import io.github.waldas1981.universalhammer.audio.SoundService;
import io.github.waldas1981.universalhammer.audio.WeaponSound;
import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.core.Geometry;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import io.github.waldas1981.universalhammer.util.Messages;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Services and safe combat operations exposed to an ability implementation. */
public final class AbilityContext {
    private final Player player;
    private final AbilityId id;
    private final AbilitySettings settings;
    private final HammerConfig config;
    private final Messages messages;
    private final ParticleService particles;
    private final AnimationService animations;
    private final SoundService sounds;
    private final EffectSequenceEngine effects;
    private final TaskRegistry tasks;

    public AbilityContext(Player player, AbilityId id, AbilitySettings settings, HammerConfig config,
                          Messages messages, ParticleService particles, AnimationService animations,
                          SoundService sounds, EffectSequenceEngine effects, TaskRegistry tasks) {
        this.player = player;
        this.id = id;
        this.settings = settings;
        this.config = config;
        this.messages = messages;
        this.particles = particles;
        this.animations = animations;
        this.sounds = sounds;
        this.effects = effects;
        this.tasks = tasks;
    }

    public Player player() {
        return player;
    }

    public AbilityId id() {
        return id;
    }

    public AbilitySettings settings() {
        return settings;
    }

    public ParticleService particles() {
        return particles;
    }

    public AnimationService animations() {
        return animations;
    }

    public SoundService sounds() {
        return sounds;
    }

    public EffectSequenceEngine effects() {
        return effects;
    }

    public Location target() {
        Location eye = player.getEyeLocation();
        Location target = eye.add(eye.getDirection().normalize().multiply(3.0));
        World world = target.getWorld();
        if (world != null) {
            target.setY(Geometry.clamp(target.getY(), world.getMinHeight() + 1.0, world.getMaxHeight() - 1.0));
        }
        return target;
    }

    public Location groundTarget() {
        Location target = target();
        target.setY(player.getLocation().getY());
        return target;
    }

    public List<LivingEntity> targets(Location center, double radius) {
        List<LivingEntity> result = new ArrayList<>();
        World world = center.getWorld();
        if (world == null || radius <= 0.0) {
            return result;
        }
        for (Entity entity : world.getNearbyEntities(center, radius, radius, radius)) {
            if (!(entity instanceof LivingEntity living) || living.equals(player) || living instanceof ArmorStand
                    || !living.isValid() || !living.getWorld().equals(world)) {
                continue;
            }
            if (Geometry.withinRadius(center.getX(), center.getY(), center.getZ(), living.getX(), living.getY(),
                    living.getZ(), radius)) {
                result.add(living);
            }
        }
        result.sort(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(center)));
        if (result.size() > config.maxTargets()) {
            return new ArrayList<>(result.subList(0, config.maxTargets()));
        }
        return result;
    }

    public void damage(LivingEntity target, double amount) {
        if (target.isValid() && amount > 0.0) {
            target.damage(amount, player);
        }
    }

    public void damageInRadius(Location center, double radius, double damage, double knockback, double upward) {
        for (LivingEntity target : targets(center, radius)) {
            damage(target, damage);
            if (knockback > 0.0 && target.isValid()) {
                knockback(target, center, knockback, upward);
            }
        }
    }

    public void knockback(LivingEntity target, Location center, double strength, double upward) {
        Vector direction = target.getLocation().toVector().subtract(center.toVector());
        direction.setY(0.0);
        if (direction.lengthSquared() < 0.0001) {
            direction = player.getLocation().getDirection().setY(0.0);
        }
        if (direction.lengthSquared() < 0.0001) {
            direction = new Vector(1, 0, 0);
        }
        direction.normalize().multiply(strength).setY(upward);
        target.setVelocity(direction);
    }

    public void pull(LivingEntity target, Location center, double strength, double upward) {
        Vector direction = center.toVector().subtract(target.getLocation().toVector());
        if (direction.lengthSquared() < 0.0001) {
            return;
        }
        double distance = direction.length();
        direction.normalize().multiply(Math.min(Math.max(0.0, strength), distance)).setY(upward);
        target.setVelocity(direction);
    }

    public void launchSideways(LivingEntity target, double strength, double upward) {
        Vector direction = player.getLocation().getDirection();
        Vector sideways = new Vector(-direction.getZ(), 0.0, direction.getX());
        if (sideways.lengthSquared() < 0.0001) {
            sideways = new Vector(1, 0, 0);
        }
        target.setVelocity(sideways.normalize().multiply(strength).setY(upward));
    }

    public TaskRegistry.Scheduled later(Runnable body, long delayTicks) {
        return tasks.later(player.getUniqueId(), body, delayTicks);
    }

    public TaskRegistry.Scheduled timer(Runnable body, long delayTicks, long periodTicks) {
        return tasks.timer(player.getUniqueId(), body, delayTicks, periodTicks);
    }

    public void cancelTasks() {
        tasks.cancelOwner(player.getUniqueId());
    }

    public void sound(Location location, Sound sound, float volume, float pitch) {
        particles.sound(location, sound, volume, pitch);
    }

    /** Authored positional cue (resource-pack OGG plus a quiet vanilla layer). */
    public void cue(Location location, WeaponSound sound, float volume, float pitch) {
        sounds.playAt(location, sound, volume, pitch);
    }

    public void actionBar(String text) {
        player.sendActionBar(messages.color(text));
    }

    public void burst(Location center, Particle particle, double radius) {
        particles.sphere(center, particle, 18, radius);
        particles.ring(center, particle, radius, 32);
    }
}
