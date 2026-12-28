package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** Imploding void rings followed by a dark-energy release. */
public final class VoidCollapse implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location center = context.target();
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = context.timer(() -> {
            tick[0]++;
            double progress = Math.min(1.0, tick[0] / 10.0);
            for (var target : context.targets(center, context.settings().radius())) {
                context.pull(target, center, 0.28, 0.0);
            }
            double radius = Math.max(0.3, context.settings().radius() * (1.0 - progress));
            context.particles().ring(center, Particle.SQUID_INK, radius, 32);
            context.particles().spiral(center, Particle.REVERSE_PORTAL,
                    Math.max(0.3, context.settings().radius() * (1.0 - progress * 0.65)), 1.2, 14, -tick[0] * 0.4);
            context.particles().sphere(center, Particle.REVERSE_PORTAL, 4, 0.4 + progress);
            if (tick[0] >= 10) {
                if (reference[0] != null) reference[0].cancel();
                context.particles().shockwave(center, Particle.PORTAL, Particle.SQUID_INK,
                        context.settings().radius());
                context.particles().column(center, Particle.REVERSE_PORTAL, 3.0, 16);
                context.damageInRadius(center, context.settings().radius(), context.settings().damage(), 0.9, 0.25);
                context.sound(center, Sound.ENTITY_WITHER_SPAWN, 0.8f, 1.4f);
            }
        }, 1, 2);
        if (reference[0] == null) {
            context.damageInRadius(center, context.settings().radius(), context.settings().damage(), 0.5, 0.2);
        }
    }
}
