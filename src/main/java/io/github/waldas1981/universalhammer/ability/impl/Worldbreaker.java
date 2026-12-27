package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** The ultimate charged sequence with a large but non-terrain-destructive impact. */
public final class Worldbreaker implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location impact = context.groundTarget();
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        context.actionBar("§5§lWORLDBREAKER §7— charging");
        context.sound(impact, Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.55f);
        reference[0] = context.timer(() -> {
            tick[0]++;
            double progress = Math.min(1.0, tick[0] / 20.0);
            context.particles().ring(impact, Particle.PORTAL, 1.0 + progress * context.settings().radius(), 40);
            context.particles().spiral(impact, Particle.SOUL,
                    1.0 + progress * context.settings().radius(), 8.0 * progress, 20, tick[0] * 0.3);
            context.particles().column(impact, Particle.SOUL, 8.0 * progress, 20);
            context.particles().sphere(impact.clone().add(0, 2, 0), Particle.REVERSE_PORTAL, 5, 1.0 + progress * 2.0);
            context.actionBar("§5§lWORLDBREAKER §7— " + (int) (progress * 100) + "%");
            if (tick[0] >= 20) {
                if (reference[0] != null) reference[0].cancel();
                context.actionBar("");
                context.particles().shockwave(impact, Particle.EXPLOSION, Particle.SOUL,
                        context.settings().radius());
                context.particles().ring(impact.clone().add(0, 1, 0), Particle.SOUL,
                        context.settings().radius() * 0.75, 48);
                context.particles().cracks(impact, Particle.LAVA, context.settings().radius(), 16);
                context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 1.8, 0.8);
                context.sound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.45f);
                context.animations().playImpact(context.player());
            }
        }, 1, 2);
        if (reference[0] == null) {
            context.actionBar("");
            context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 0.8, 0.4);
        }
    }
}
