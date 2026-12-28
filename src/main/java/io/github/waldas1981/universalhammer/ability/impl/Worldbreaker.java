package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.animation.Easing;
import io.github.waldas1981.universalhammer.animation.EffectSequence;
import io.github.waldas1981.universalhammer.audio.WeaponSound;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;

/**
 * Ultimate charged strike.
 *
 * <p>Design contract: a visible, audible telegraph charges at a fixed ground
 * point. Eligible nearby targets are drawn slightly inward while the charge
 * builds, so positioning matters but movement remains possible. Release deals
 * radial damage that falls off with distance, with stronger knockback near the
 * center. The sequence is one bounded EffectSequence task; if the global task
 * budget is exhausted the ability falls back to an immediate reduced impact.</p>
 */
public final class Worldbreaker implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location impact = context.groundTarget().clone();
        long configuredDuration = Math.max(1L, context.settings().durationTicks());
        // Keep the whole sequence inside AbilityManager's cast lock
        // (configured duration + 10 ticks), even for unusually short settings.
        long releaseTick = configuredDuration > 12L
                ? Math.max(6L, configuredDuration - 8L)
                : Math.max(1L, configuredDuration - 2L);

        EffectSequence sequence = EffectSequence.builder()
                .at(0L, () -> {
                    context.actionBar("§5§lWORLDBREAKER §7— charging");
                    context.cue(impact, WeaponSound.ULTIMATE, 1.0f, 0.8f);
                    context.particles().ring(impact, Particle.PORTAL, 1.0, 24);
                })
                .every(4L, releaseTick, (tick, progress) -> chargeFrame(context, impact, releaseTick, tick, progress))
                .at(releaseTick, () -> release(context, impact))
                .at(releaseTick + 4L, () -> {
                    if (!sameWorld(context, impact)) {
                        return;
                    }
                    context.particles().ring(impact.clone().add(0, 0.35, 0), Particle.SOUL,
                            context.settings().radius() * 0.45, 32);
                })
                .at(releaseTick + 10L, () -> {
                    if (!sameWorld(context, impact)) {
                        return;
                    }
                    context.cue(impact, WeaponSound.TRANSFORM, 0.45f, 0.75f);
                    context.animations().playImpact(context.player());
                    context.actionBar("");
                })
                .build();

        if (context.effects().play(context.player().getUniqueId(), sequence) == null) {
            fallbackRelease(context, impact);
        }
    }

    private void chargeFrame(AbilityContext context, Location impact, long releaseTick, long tick, double progress) {
        if (!sameWorld(context, impact)) {
            return;
        }
        double eased = Easing.easeInOutCubic(progress);
        double radius = context.settings().radius();
        double currentRadius = 1.0 + eased * radius;
        context.particles().ring(impact, Particle.PORTAL, currentRadius, 40);
        context.particles().spiral(impact, Particle.SOUL, currentRadius, 8.0 * eased, 20, tick * 0.3);
        context.particles().column(impact, Particle.SOUL, 8.0 * eased, 20);
        context.particles().sphere(impact.clone().add(0, 2.0, 0), Particle.REVERSE_PORTAL, 5,
                1.0 + eased * 2.0);
        if (tick > 0L && tick % 12L == 0L) {
            pullDuringCharge(context, impact, progress);
        }
        context.actionBar("§5§lWORLDBREAKER §7— " + (int) Math.round(progress * 100.0) + "%");
        if (tick >= releaseTick) {
            context.actionBar("§5§lWORLDBREAKER §c— IMPACT");
        }
    }

    private void pullDuringCharge(AbilityContext context, Location impact, double progress) {
        double radius = context.settings().radius();
        double strength = Easing.lerp(0.25, 0.6, progress);
        for (LivingEntity target : context.targets(impact, radius + 1.5)) {
            context.pull(target, impact, strength, 0.12);
        }
    }

    private void release(AbilityContext context, Location impact) {
        if (!sameWorld(context, impact)) {
            return;
        }
        double radius = context.settings().radius();
        context.cue(impact, WeaponSound.IMPACT, 1.0f, 0.55f);
        context.particles().shockwave(impact, Particle.EXPLOSION, Particle.SOUL, radius);
        context.particles().ring(impact.clone().add(0, 1.0, 0), Particle.SOUL, radius * 0.75, 48);
        context.particles().cracks(impact, Particle.LAVA, radius, 16);
        damageWithFalloff(context, impact, radius, 1.0);
        context.animations().playImpact(context.player());
    }

    private void damageWithFalloff(AbilityContext context, Location impact, double radius, double damageScale) {
        if (radius <= 0.0) {
            return;
        }
        for (LivingEntity target : context.targets(impact, radius)) {
            double distance = Math.sqrt(Math.max(0.0, target.getLocation().distanceSquared(impact)));
            double fraction = Easing.clamp01(1.0 - distance / radius);
            double damage = context.settings().damage() * damageScale * Easing.lerp(0.35, 1.0, fraction);
            double knockback = Easing.lerp(0.55, 1.8, fraction);
            double upward = Easing.lerp(0.25, 0.8, fraction);
            context.damage(target, damage);
            if (target.isValid()) {
                context.knockback(target, impact, knockback, upward);
            }
        }
    }

    private void fallbackRelease(AbilityContext context, Location impact) {
        context.actionBar("");
        context.cue(impact, WeaponSound.IMPACT, 0.8f, 0.55f);
        context.particles().shockwave(impact, Particle.EXPLOSION, Particle.SOUL, context.settings().radius());
        damageWithFalloff(context, impact, context.settings().radius(), 0.65);
    }

    private boolean sameWorld(AbilityContext context, Location impact) {
        return context.player().isOnline()
                && impact.getWorld() != null
                && impact.getWorld().equals(context.player().getWorld());
    }
}
