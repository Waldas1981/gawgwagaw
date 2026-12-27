package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** A descending particle meteor with a delayed radial impact. */
public final class MeteorDescent implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location impact = context.groundTarget();
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = context.timer(() -> {
            tick[0]++;
            double progress = Math.min(1.0, tick[0] / 12.0);
            Location meteor = impact.clone().add(0, 12.0 * (1.0 - progress), 0);
            context.particles().sphere(meteor, Particle.FLAME, 8, 0.65);
            context.particles().sphere(meteor, Particle.LAVA, 3, 0.35);
            context.particles().beam(meteor.clone().add(0, 2, 0), meteor, Particle.SMOKE, 8);
            context.particles().ring(impact, Particle.FLAME,
                    Math.max(0.4, context.settings().radius() * (0.2 + progress * 0.8)), 24);
            if (tick[0] >= 12) {
                if (reference[0] != null) reference[0].cancel();
                context.particles().shockwave(impact, Particle.EXPLOSION, Particle.FLAME,
                        context.settings().radius());
                context.particles().column(impact, Particle.SMOKE, 4.0, 16);
                context.particles().cracks(impact, Particle.LAVA, context.settings().radius() * 0.75, 12);
                context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 1.25, 0.5);
                context.sound(impact, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0f, 0.6f);
                context.sound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.7f);
            }
        }, 1, 2);
        if (reference[0] == null) {
            context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 0.5, 0.2);
        }
    }
}
