package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** A temporary vertical-looking rift that redirects targets sideways. */
public final class DimensionalRift implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location center = context.target();
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = context.timer(() -> {
            tick[0]++;
            double progress = Math.min(1.0, tick[0] / 10.0);
            context.particles().column(center.clone().add(0, -1.5, 0), Particle.PORTAL, 3.0, 12);
            context.particles().column(center.clone().add(0.35, -1.5, 0), Particle.REVERSE_PORTAL, 3.0, 12);
            context.particles().ring(center, Particle.REVERSE_PORTAL, 0.5 + progress * 1.5, 24);
            context.particles().spiral(center, Particle.PORTAL, 0.5 + progress * 1.5, 2.0, 16, tick[0] * 0.5);
            for (var target : context.targets(center, context.settings().radius())) {
                context.pull(target, center, 0.22, 0.03);
            }
            if (tick[0] >= 10) {
                if (reference[0] != null) reference[0].cancel();
                context.particles().shockwave(center, Particle.PORTAL, Particle.REVERSE_PORTAL,
                        context.settings().radius());
                context.particles().beam(center.clone().add(-context.settings().radius(), 0, 0),
                        center.clone().add(context.settings().radius(), 0, 0), Particle.PORTAL, 16);
                for (var target : context.targets(center, context.settings().radius())) {
                    context.damage(target, context.settings().damage());
                    context.launchSideways(target, 1.35, 0.4);
                }
                context.sound(center, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.8f);
            }
        }, 1, 2);
        if (reference[0] == null) {
            context.damageInRadius(center, context.settings().radius(), context.settings().damage(), 0.5, 0.2);
        }
    }
}
