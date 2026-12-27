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
            context.particles().ring(center, Particle.SQUID_INK, Math.max(0.3, context.settings().radius() * (1.0 - progress)), 32);
            context.particles().sphere(center, Particle.REVERSE_PORTAL, 4, 0.4 + progress);
            if (tick[0] >= 10) {
                if (reference[0] != null) reference[0].cancel();
                context.burst(center, Particle.PORTAL, context.settings().radius());
                context.particles().sphere(center, Particle.SQUID_INK, 24, context.settings().radius() * 0.65);
                context.damageInRadius(center, context.settings().radius(), context.settings().damage(), 0.9, 0.25);
                context.sound(center, Sound.ENTITY_WITHER_SPAWN, 0.8f, 1.4f);
            }
        }, 1, 2);
        if (reference[0] == null) {
            context.damageInRadius(center, context.settings().radius(), context.settings().damage(), 0.5, 0.2);
        }
    }
}
