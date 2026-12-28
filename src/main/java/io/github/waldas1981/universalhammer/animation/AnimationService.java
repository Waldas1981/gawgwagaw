package io.github.waldas1981.universalhammer.animation;

import io.github.waldas1981.universalhammer.config.HammerConfig;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import io.github.waldas1981.universalhammer.weapon.WeaponService;
import io.github.waldas1981.universalhammer.world.Crater;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Smooth, bounded display-entity animation and lightweight idle feedback. */
public final class AnimationService {
    private enum AnimationKind {
        SWING, EQUIP, CHARGE, IMPACT
    }

    private final JavaPlugin plugin;
    private final HammerConfig config;
    private final WeaponService weapons;
    private final ParticleService particles;
    private final TaskRegistry tasks;
    private final Map<UUID, ItemDisplay> displays = new HashMap<>();
    private final Map<UUID, ItemDisplay> stormDisplays = new HashMap<>();
    private final Map<UUID, TaskRegistry.Scheduled> animationTasks = new HashMap<>();
    private final Map<UUID, TaskRegistry.Scheduled> stormTasks = new HashMap<>();
    private final Map<UUID, TaskRegistry.Scheduled> idleTasks = new HashMap<>();
    private final Map<UUID, ItemDisplay> craterDisplays = new HashMap<>();
    private final Map<UUID, TaskRegistry.Scheduled> craterTasks = new HashMap<>();

    public AnimationService(JavaPlugin plugin, HammerConfig config, WeaponService weapons,
                            ParticleService particles, TaskRegistry tasks) {
        this.plugin = plugin;
        this.config = config;
        this.weapons = weapons;
        this.particles = particles;
        this.tasks = tasks;
    }

    public void playSwing(Player player) {
        play(player, weapons.createHammer(player), AnimationKind.SWING, config.swingDurationTicks());
    }

    public void playEquip(Player player) {
        play(player, weapons.createHammer(player), AnimationKind.EQUIP, 12);
    }

    public void playCharge(Player player, int durationTicks) {
        play(player, weapons.createHammer(player), AnimationKind.CHARGE, Math.max(4, durationTicks));
    }

    public void playImpact(Player player) {
        play(player, weapons.createHammer(player), AnimationKind.IMPACT, 8);
    }

    /**
     * Shows the storm item model at a fixed target for a bounded sequence.
     * This display is separate from the normal swing/charge display so starting
     * a storm does not leave an untracked entity or cancel unrelated visuals.
     */
    public void playStorm(Player player, Location location, int durationTicks) {
        if (!config.displayEntities() || config.maxAnimationEntities() <= 0 || !player.isOnline()) {
            return;
        }
        UUID id = player.getUniqueId();
        if (!stormDisplays.containsKey(id)
                && displays.size() + stormDisplays.size() >= config.maxAnimationEntities()) {
            return;
        }
        cancelStorm(player);
        double scale = config.stormDisplayScale() * opScale(player);
        Location initial = location.clone();
        if (initial.getWorld() == null) {
            return;
        }
        ItemDisplay display = initial.getWorld().spawn(initial, ItemDisplay.class, entity -> {
            entity.setItemStack(weapons.createStormHammer(player));
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setInterpolationDelay(0);
            entity.setInterpolationDuration(2);
            entity.setTeleportDuration(2);
            entity.setTransformationMatrix(stormTransformation(0.0, scale));
        });
        stormDisplays.put(id, display);
        int[] tick = {0};
        int duration = Math.max(4, durationTicks);
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = tasks.timer(id, () -> {
            if (!player.isOnline() || !display.isValid() || !initial.getWorld().equals(player.getWorld())) {
                finishStorm(id, display, reference[0]);
                return;
            }
            tick[0] += 2;
            double progress = Math.min(1.0, (double) tick[0] / duration);
            display.teleport(initial.clone().add(0, Math.sin(progress * Math.PI) * 0.15, 0));
            display.setTransformationMatrix(stormTransformation(progress, scale));
            if (progress >= 1.0) {
                finishStorm(id, display, reference[0]);
            }
        }, 1, 2);
        if (reference[0] == null) {
            finishStorm(id, display, null);
        } else {
            stormTasks.put(id, reference[0]);
        }
    }

    /**
     * Plays a keyframed {@link TransformTrack} on a temporary display anchored
     * to the player. Sampling follows Blockbench datapoint semantics; sends go
     * through {@link DisplaySpring} (native interpolation, unchanged transforms
     * skipped). {@code track} times are seconds and are clamped to
     * {@code durationTicks} (20 ticks/sec), after which the display is removed.
     */
    public void playTransformTrack(Player player, ItemStack item, TransformTrack track, int durationTicks) {
        playTransformTrack(player, item, track, durationTicks, false);
    }

    /**
     * As {@link #playTransformTrack(Player, ItemStack, TransformTrack, int)}.
     * With {@code ownerOnly}, the display is visible only to {@code player}:
     * hidden by default at spawn, then shown to the owner — Paper's
     * per-player visibility pattern for personal decorations.
     */
    public void playTransformTrack(Player player, ItemStack item, TransformTrack track, int durationTicks,
                                   boolean ownerOnly) {
        if (!config.displayEntities() || config.maxAnimationEntities() <= 0 || !player.isOnline()
                || track == null || track.isEmpty()) {
            return;
        }
        UUID id = player.getUniqueId();
        if (!displays.containsKey(id) && displays.size() >= config.maxAnimationEntities()) {
            return;
        }
        cancel(player);
        Location initial = animationLocation(player);
        if (initial.getWorld() == null) {
            return;
        }
        DisplaySpring spring = new DisplaySpring();
        ItemDisplay display = initial.getWorld().spawn(initial, ItemDisplay.class, entity -> {
            entity.setItemStack(item.clone());
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            if (ownerOnly) {
                entity.setVisibleByDefault(false);
            }
            entity.setInterpolationDelay(0);
            entity.setInterpolationDuration(spring.interpolationTicks());
            entity.setTeleportDuration(2);
            entity.setTransformation(DisplaySpring.toTransformation(track.sample(0.0)));
        });
        displays.put(id, display);
        if (ownerOnly) {
            player.showEntity(plugin, display);
        }
        double durationSeconds = Math.max(4, durationTicks) / 20.0;
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = tasks.timer(id, () -> {
            if (!player.isOnline() || !display.isValid()) {
                finish(id, display, reference[0]);
                return;
            }
            tick[0] += 2;
            double seconds = Math.min(durationSeconds, tick[0] / 20.0);
            display.teleport(animationLocation(player));
            spring.apply(display, track.sample(seconds));
            if (seconds >= durationSeconds) {
                finish(id, display, reference[0]);
            }
        }, 1, 2);
        if (reference[0] == null) {
            finish(id, display, null);
        } else {
            animationTasks.put(id, reference[0]);
        }
    }

    private static final double SKY_FALL_HEIGHT = 55.0;
    private static final int STUCK_TICKS = 30 * 20;

    /**
     * Drops an item display from high above {@code target} (a point on the
     * ground top face), spinning as it accelerates down along a
     * {@link #fallTrack(double, double)}, then leaves it stuck at its final
     * tilt for {@link #STUCK_TICKS} ticks. {@code onLand} runs once, on the
     * main thread, at the moment of impact (before the stuck period).
     *
     * @return true if the fall started
     */
    public boolean playSkyFall(Player player, ItemStack item, Location target, Runnable onLand) {
        if (!config.displayEntities() || config.maxAnimationEntities() <= 0 || !player.isOnline()
                || item == null || target == null || target.getWorld() == null) {
            return false;
        }
        UUID id = player.getUniqueId();
        if (!displays.containsKey(id) && displays.size() >= config.maxAnimationEntities()) {
            return false;
        }
        cancel(player);
        cancelCrater(player);
        double startY = Math.min(target.getY() + SKY_FALL_HEIGHT, target.getWorld().getMaxHeight() - 1.0);
        double height = startY - target.getY();
        if (height < 4.0) {
            return false;
        }
        double durationSeconds = Math.max(0.7, Math.min(1.6, 0.45 + height * 0.018));
        TransformTrack track = fallTrack(height, durationSeconds);
        // The entity sits at the impact point for the whole fall; the
        // track's vertical offset carries the hammer overhead and brings
        // it down. (Spawning the entity at the top AND offsetting by the
        // track would double the altitude and hide most of the fall.)
        Location spawn = target.clone();
        DisplaySpring spring = new DisplaySpring(1);
        ItemDisplay display = spawn.getWorld().spawn(spawn, ItemDisplay.class, entity -> {
            entity.setItemStack(item.clone());
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setInterpolationDelay(0);
            entity.setInterpolationDuration(spring.interpolationTicks());
            entity.setTransformation(DisplaySpring.toTransformation(track.sample(0.0)));
        });
        displays.put(id, display);
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = tasks.timer(id, () -> {
            if (!player.isOnline() || !display.isValid()) {
                finish(id, display, reference[0]);
                return;
            }
            tick[0]++;
            double seconds = Math.min(durationSeconds, tick[0] / 20.0);
            TransformTrack.Value value = track.sample(seconds);
            spring.apply(display, value);
            // Spark trail behind the hammer (plus one big custom dust
            // particle riding the hammer so the trail reads at distance),
            // and an expanding ground ring telegraphing the impact point
            // as it closes in — it settles exactly on the crater's dug
            // radius (Crater.RADIUS), matching the damage footprint.
            Location hammer = target.clone().add(value.px(), value.py(), value.pz());
            particles.spawn(hammer, Particle.ELECTRIC_SPARK, 2);
            particles.spawn(hammer.clone().add(0, -0.35, 0), Particle.ELECTRIC_SPARK, 1);
            particles.dust(hammer, Color.fromRGB(125, 240, 255), 2.4f);
            if (tick[0] % 2 == 0) {
                double progress = seconds / durationSeconds;
                particles.ring(target.clone().add(0, 0.15, 0), Particle.ELECTRIC_SPARK,
                        Math.max(0.3, Crater.RADIUS * progress), 20);
            }
            if (seconds >= durationSeconds) {
                landSkyFall(id, display, spring, track, onLand, reference);
            }
        }, 1, 1);
        if (reference[0] == null) {
            finish(id, display, null);
            return false;
        }
        animationTasks.put(id, reference[0]);
        return true;
    }

    private void landSkyFall(UUID id, ItemDisplay display, DisplaySpring spring, TransformTrack track,
                             Runnable onLand, TaskRegistry.Scheduled[] fallReference) {
        // Snap to the stuck tilt, run the impact effects (crater, quake,
        // sounds — the caller's job), then keep the display lodged in the
        // ground for a bounded time via the normal finish cleanup.
        spring.reset();
        spring.apply(display, track.sample(track.duration()));
        if (onLand != null) {
            onLand.run();
        }
        TaskRegistry.Scheduled[] stuck = new TaskRegistry.Scheduled[1];
        stuck[0] = tasks.timer(id, () -> finish(id, display, stuck[0]), STUCK_TICKS, STUCK_TICKS);
        if (stuck[0] == null) {
            finish(id, display, fallReference[0]);
            return;
        }
        animationTasks.put(id, stuck[0]);
        if (fallReference[0] != null) {
            fallReference[0].cancel();
        }
    }

    /**
     * Shows the procedural crater model lodged at {@code surface} (a point on
     * the ground top face) for the same bounded {@link #STUCK_TICKS} period
     * as the stuck hammer. One crater per owner; a new summon replaces it.
     */
    public void showCrater(Player owner, ItemStack item, Location surface) {
        if (!config.displayEntities() || config.maxAnimationEntities() <= 0 || !owner.isOnline()
                || item == null || surface == null || surface.getWorld() == null) {
            return;
        }
        UUID id = owner.getUniqueId();
        if (!craterDisplays.containsKey(id) && craterDisplays.size() >= config.maxAnimationEntities()) {
            return;
        }
        cancelCrater(owner);
        Location spawn = surface.clone().add(0, -0.0625, 0);
        ItemDisplay display = spawn.getWorld().spawn(spawn, ItemDisplay.class, entity -> {
            entity.setItemStack(item.clone());
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setInterpolationDelay(0);
            entity.setInterpolationDuration(1);
        });
        craterDisplays.put(id, display);
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = tasks.timer(id, () -> finishCrater(id, display, reference[0]), STUCK_TICKS, STUCK_TICKS);
        if (reference[0] == null) {
            finishCrater(id, display, null);
            return;
        }
        craterTasks.put(id, reference[0]);
    }

    /**
     * The sky-fall track: starts {@code height} above the target and
     * accelerates down (quadratic ease-in), spinning twice about X before
     * settling into the stuck tilt (25 degrees about X with whole turns
     * discounted, -18 about Z) with a decaying yaw wobble mid-spin.
     * Package-private for tests.
     */
    static TransformTrack fallTrack(double height, double durationSeconds) {
        int steps = 8;
        ArrayList<TransformTrack.Keyframe> keyframes = new ArrayList<>();
        for (int i = 0; i <= steps; i++) {
            double u = (double) i / steps;
            double accelerated = u * u;
            TransformTrack.Value value = new TransformTrack.Value(
                    0.0, height * (1.0 - accelerated), 0.0,
                    720.0 * accelerated + 25.0 * u, 12.0 * Math.sin(u * Math.PI * 4.0), -18.0 * u,
                    1.0, 1.0, 1.0);
            keyframes.add(TransformTrack.Keyframe.of(durationSeconds * u, value, TransformTrack.Interpolation.LINEAR));
        }
        return new TransformTrack(keyframes);
    }

    private void play(Player player, ItemStack item, AnimationKind kind, int durationTicks) {
        if (!config.displayEntities() || config.maxAnimationEntities() <= 0 || !player.isOnline()) {
            return;
        }
        UUID id = player.getUniqueId();
        if (!displays.containsKey(id) && displays.size() >= config.maxAnimationEntities()) {
            return;
        }
        cancel(player);
        double scale = config.displayScale() * opScale(player);
        Location initial = animationLocation(player);
        if (initial.getWorld() == null) {
            return;
        }
        ItemDisplay display = initial.getWorld().spawn(initial, ItemDisplay.class, entity -> {
            entity.setItemStack(item.clone());
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setInterpolationDelay(0);
            entity.setInterpolationDuration(2);
            entity.setTeleportDuration(2);
            entity.setTransformationMatrix(transformation(0.0, 0.75 * scale, kind));
        });
        displays.put(id, display);
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = tasks.timer(id, () -> {
            if (!player.isOnline() || !display.isValid()) {
                finish(id, display, reference[0]);
                return;
            }
            tick[0] += 2;
            double progress = Math.min(1.0, (double) tick[0] / durationTicks);
            display.teleport(animationLocation(player));
            double pulse = 0.75 + 0.25 * Math.sin(progress * Math.PI);
            display.setTransformationMatrix(transformation(progress, pulse * scale, kind));
            if (progress >= 1.0) {
                finish(id, display, reference[0]);
            }
        }, 1, 2);
        if (reference[0] == null) {
            finish(id, display, null);
        } else {
            animationTasks.put(id, reference[0]);
        }
    }

    public void startIdle(Player player) {
        UUID id = player.getUniqueId();
        if (idleTasks.containsKey(id) || !weapons.isHammer(player.getInventory().getItemInMainHand())) {
            return;
        }
        TaskRegistry.Scheduled task = tasks.timer(id, () -> {
            if (!player.isOnline() || !weapons.isHammer(player.getInventory().getItemInMainHand())) {
                stopIdle(player);
                return;
            }
            Location center = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(0.65));
            if (player.isOp()) {
                particles.sphere(center, Particle.PORTAL, 4, 0.35);
                particles.ring(player.getLocation().clone().add(0, 0.1, 0), Particle.FLAME, 0.9, 16);
            } else {
                particles.sphere(center, Particle.END_ROD, 2, 0.22);
            }
        }, config.idleParticleIntervalTicks(), config.idleParticleIntervalTicks());
        if (task != null) {
            idleTasks.put(id, task);
        }
    }

    public void stopIdle(Player player) {
        TaskRegistry.Scheduled task = idleTasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    public void cancel(Player player) {
        UUID id = player.getUniqueId();
        TaskRegistry.Scheduled task = animationTasks.remove(id);
        if (task != null) {
            task.cancel();
        }
        ItemDisplay display = displays.remove(id);
        if (display != null) {
            display.remove();
        }
        cancelStorm(player);
    }

    private void cancelCrater(Player player) {
        UUID id = player.getUniqueId();
        TaskRegistry.Scheduled task = craterTasks.remove(id);
        if (task != null) {
            task.cancel();
        }
        ItemDisplay display = craterDisplays.remove(id);
        if (display != null) {
            display.remove();
        }
    }

    private void cancelStorm(Player player) {
        UUID id = player.getUniqueId();
        TaskRegistry.Scheduled task = stormTasks.remove(id);
        if (task != null) {
            task.cancel();
        }
        ItemDisplay display = stormDisplays.remove(id);
        if (display != null) {
            display.remove();
        }
    }

    public void unload(Player player) {
        cancel(player);
        cancelCrater(player);
        stopIdle(player);
    }

    public void close() {
        for (UUID id : new ArrayList<>(displays.keySet())) {
            TaskRegistry.Scheduled task = animationTasks.remove(id);
            if (task != null) {
                task.cancel();
            }
            ItemDisplay display = displays.get(id);
            if (display != null) {
                display.remove();
            }
        }
        for (TaskRegistry.Scheduled task : new ArrayList<>(stormTasks.values())) {
            if (task != null) {
                task.cancel();
            }
        }
        for (ItemDisplay display : stormDisplays.values()) {
            if (display != null) {
                display.remove();
            }
        }
        for (TaskRegistry.Scheduled task : new ArrayList<>(idleTasks.values())) {
            if (task != null) {
                task.cancel();
            }
        }
        for (TaskRegistry.Scheduled task : new ArrayList<>(craterTasks.values())) {
            if (task != null) {
                task.cancel();
            }
        }
        for (ItemDisplay display : craterDisplays.values()) {
            if (display != null) {
                display.remove();
            }
        }
        displays.clear();
        stormDisplays.clear();
        animationTasks.clear();
        stormTasks.clear();
        idleTasks.clear();
        craterDisplays.clear();
        craterTasks.clear();
    }

    private void finish(UUID id, ItemDisplay display, TaskRegistry.Scheduled task) {
        if (task != null) {
            task.cancel();
        }
        animationTasks.remove(id);
        displays.remove(id);
        display.remove();
    }

    private void finishStorm(UUID id, ItemDisplay display, TaskRegistry.Scheduled task) {
        if (task != null) {
            task.cancel();
        }
        if (stormDisplays.get(id) != display) {
            return;
        }
        stormDisplays.remove(id);
        stormTasks.remove(id);
        display.remove();
    }

    private void finishCrater(UUID id, ItemDisplay display, TaskRegistry.Scheduled task) {
        if (task != null) {
            task.cancel();
        }
        if (craterDisplays.get(id) != display) {
            return;
        }
        craterDisplays.remove(id);
        craterTasks.remove(id);
        display.remove();
    }

    private Matrix4f stormTransformation(double progress, double scale) {
        double eased = Easing.easeInOutCubic(progress);
        float angle = (float) (eased * Math.PI * 4.0);
        float tilt = (float) (Easing.pulse(progress) * 0.25);
        float finalScale = (float) ((1.0 + Easing.pulse(progress) * 0.2) * scale);
        return new Matrix4f().rotateY(angle).rotateX(tilt).scale(finalScale);
    }

    private double opScale(Player player) {
        return player.isOp() ? config.adminDisplayScale() : 1.0;
    }

    private Location animationLocation(Player player) {
        Location eye = player.getEyeLocation();
        return eye.add(eye.getDirection().normalize().multiply(0.65)).add(0, -0.22, 0);
    }

    private Matrix4f transformation(double progress, double scale, AnimationKind kind) {
        float turns = switch (kind) {
            case SWING -> 1.0f;
            case EQUIP -> 0.5f;
            case CHARGE -> 2.0f;
            case IMPACT -> 0.25f;
        };
        double eased = Easing.easeInOutCubic(progress);
        float angle = (float) (eased * Math.PI * 2.0 * turns);
        float tilt = (float) (Easing.pulse(progress) * (kind == AnimationKind.IMPACT ? 0.8 : 0.35));
        return new Matrix4f().rotateY(angle).rotateX(tilt).scale((float) scale);
    }
}
