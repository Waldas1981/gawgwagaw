package io.github.waldas1981.universalhammer.animation;

import io.github.waldas1981.universalhammer.audio.SoundService;
import io.github.waldas1981.universalhammer.audio.WeaponSound;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import io.github.waldas1981.universalhammer.world.Crater;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Random;

/**
 * The {@code /hammer summon} test spectacle: a hammer falls out of the sky
 * at the block the player is looking at, explodes on landing, punches a
 * crater, stays lodged in it briefly, and shakes the neighbourhood.
 *
 * <p>This is deliberately the one place terrain mutation exists: abilities
 * never change blocks, but this admin-gated test command exists to exercise
 * the full presentation stack end to end — {@link TransformTrack} fall,
 * {@link DisplaySpring} sends, layered sounds, particles, crater, and
 * earthquake.
 */
public final class SummonStrike {

    private static final double QUAKE_RADIUS = 18.0;
    private static final double QUAKE_STRENGTH = 0.14;
    private static final int QUAKE_TICKS = 36;

    private final AnimationService animations;
    private final ParticleService particles;
    private final SoundService sounds;
    private final TaskRegistry tasks;
    private final WeaponService weapons;
    private final Random random = new Random();

    public SummonStrike(AnimationService animations, ParticleService particles, SoundService sounds,
                        TaskRegistry tasks, WeaponService weapons) {
        this.animations = animations;
        this.particles = particles;
        this.sounds = sounds;
        this.tasks = tasks;
        this.weapons = weapons;
    }

    /**
     * Starts the fall at the player's target block (or the ground six blocks
     * ahead when aiming at sky).
     *
     * @return false when the fall could not start (display animations
     *         disabled/busy, or no headroom above the target)
     */
    public boolean summon(Player player) {
        Location impact = resolveImpact(player);
        if (impact == null) {
            return false;
        }
        ItemStack item = weapons.createHammer(player);
        boolean started = animations.playSkyFall(player, item, impact, () -> onLand(player, impact.clone()));
        if (started) {
            sounds.playAt(impact, WeaponSound.STORM, 1.0f, 1.4f);
        }
        return started;
    }

    private void onLand(Player owner, Location impact) {
        Crater.apply(impact);
        animations.showCrater(owner, weapons.createCrater(), impact);
        playCraterParticles(impact);
        sounds.playAt(impact, WeaponSound.IMPACT, 1.5f, 0.7f);
        sounds.playAt(impact, WeaponSound.STORM, 1.2f, 0.6f);
        playEarthquake(owner, impact);
    }

    /**
     * Landing particles sized to the ground damage itself: the outer ring
     * sits exactly on the crater's dug edge ({@link Crater#RADIUS}), the
     * inner rings on its depth-step boundaries, and the bursts fill the
     * bowl — all with large custom-coloured dust so the footprint reads
     * at a glance instead of as a few tiny sparks.
     */
    private void playCraterParticles(Location impact) {
        // Vanilla shockwave + big smoke, capped at the dug radius.
        particles.shockwave(impact.clone().add(0, 0.18, 0), Particle.EXPLOSION, Particle.LARGE_SMOKE, Crater.RADIUS);
        // Large custom dust footprint: edge ring, then one ring per depth step.
        particles.dustRing(impact.clone().add(0, 0.22, 0), Color.fromRGB(125, 240, 255), 3.4f, Crater.RADIUS, 44);
        particles.dustRing(impact.clone().add(0, 0.10, 0), Color.fromRGB(255, 176, 66), 2.6f, Crater.MID_RADIUS, 36);
        particles.dustRing(impact.clone().add(0, -0.45, 0), Color.fromRGB(255, 255, 255), 2.2f, Crater.DEEP_RADIUS, 28);
        // Big coloured debris bursts thrown up out of the bowl.
        particles.dustBurst(impact.clone().add(0, 0.35, 0), Color.fromRGB(125, 240, 255), 3.0f, 24, 1.1, 0.45, 0.28);
        particles.dustBurst(impact.clone().add(0, 0.30, 0), Color.fromRGB(255, 140, 40), 2.6f, 16, 1.6, 0.65, 0.34);
        // Dust cloud filling the bowl, then radial cracks reaching the crater edge.
        particles.sphere(impact.clone().add(0, 0.55, 0), Particle.LARGE_SMOKE, 20, Crater.RADIUS * 0.62);
        particles.cracks(impact.clone().add(0, 0.08, 0), Particle.CRIT, Crater.RADIUS, 12);
    }

    /**
     * Rattles nearby players for about 1.8 seconds: small random velocity
     * impulses every 2 ticks, fading with distance and time. Flyers,
     * spectators, and the dead are skipped.
     */
    private void playEarthquake(Player owner, Location impact) {
        World world = impact.getWorld();
        if (world == null) {
            return;
        }
        int[] elapsed = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = tasks.timer(owner.getUniqueId(), () -> {
            elapsed[0] += 2;
            double strength = QUAKE_STRENGTH * Math.max(0.0, 1.0 - (double) elapsed[0] / QUAKE_TICKS);
            if (strength <= 0.0) {
                if (reference[0] != null) {
                    reference[0].cancel();
                }
                return;
            }
            double radiusSquared = QUAKE_RADIUS * QUAKE_RADIUS;
            for (Player nearby : world.getPlayers()) {
                if (nearby.isDead() || nearby.isFlying() || nearby.getGameMode() == GameMode.SPECTATOR) {
                    continue;
                }
                double distanceSquared = nearby.getLocation().distanceSquared(impact);
                if (distanceSquared > radiusSquared) {
                    continue;
                }
                double falloff = Math.max(0.15, 1.0 - Math.sqrt(distanceSquared) / QUAKE_RADIUS);
                double amplitude = strength * falloff;
                Vector velocity = nearby.getVelocity();
                velocity.setX(velocity.getX() + (random.nextDouble() - 0.5) * 2.0 * amplitude);
                velocity.setZ(velocity.getZ() + (random.nextDouble() - 0.5) * 2.0 * amplitude);
                velocity.setY(Math.max(velocity.getY(), random.nextDouble() * amplitude * 0.35));
                nearby.setVelocity(velocity);
            }
        }, 1, 2);
        // A null reference means the task budget is exhausted; the quake is
        // a nicety on top of the crater, so it is simply skipped then.
    }

    private Location resolveImpact(Player player) {
        Block targeted = player.getTargetBlockExact(64, FluidCollisionMode.NEVER);
        if (targeted != null) {
            return targeted.getLocation().add(0.5, 1.0, 0.5);
        }
        World world = player.getWorld();
        Location ahead = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(6));
        Block ground = world.getHighestBlockAt(ahead.getBlockX(), ahead.getBlockZ());
        return ground.getLocation().add(0.5, 1.0, 0.5);
    }
}
