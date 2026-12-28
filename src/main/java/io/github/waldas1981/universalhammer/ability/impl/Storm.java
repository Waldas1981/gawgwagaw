package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** A segmented storm-model presentation followed by a non-destructive strike. */
public final class Storm implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location impact = context.groundTarget();
        int duration = context.settings().durationTicks();
        context.animations().playStorm(context.player(), impact, duration);
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = context.timer(() -> {
            if (!context.player().isOnline() || impact.getWorld() == null) {
                if (reference[0] != null) {
                    reference[0].cancel();
                }
                return;
            }
            tick[0] += 2;
            double progress = Math.min(1.0, (double) tick[0] / duration);
            context.particles().spiral(impact, Particle.ELECTRIC_SPARK,
                    0.8 + progress * 1.4, 4.0 * progress, 18, tick[0] * 0.4);
            context.particles().column(impact, Particle.END_ROD, 5.0 * progress, 12);
            if (tick[0] % 4 == 0) {
                context.particles().ring(impact, Particle.REVERSE_PORTAL,
                        0.6 + progress * context.settings().radius() * 0.5, 20);
            }
            if (progress >= 1.0) {
                if (reference[0] != null) {
                    reference[0].cancel();
                }
                impact(context, impact);
            }
        }, 1, 2);
        if (reference[0] == null) {
            impact(context, impact);
        }
    }

    private void impact(AbilityContext context, Location impact) {
        if (impact.getWorld() != null) {
            // Effect-only lightning: it does not create fire or mutate blocks.
            impact.getWorld().strikeLightningEffect(impact);
        }
        context.particles().shockwave(impact, Particle.ELECTRIC_SPARK, Particle.END_ROD,
                context.settings().radius());
        context.particles().cracks(impact, Particle.ELECTRIC_SPARK,
                context.settings().radius() * 0.75, 12);
        context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 0.9, 0.6);
        context.sound(impact, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 1.1f);
        context.animations().playImpact(context.player());
    }
}
