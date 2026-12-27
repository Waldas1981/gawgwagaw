package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** A short gravity well that pulls eligible targets before one impact. */
public final class GravityCrush implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location center = context.target();
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = context.timer(() -> {
            if (!context.player().isOnline()) {
                if (reference[0] != null) reference[0].cancel();
                return;
            }
            tick[0]++;
            double progress = Math.min(1.0, tick[0] / 12.0);
            for (var target : context.targets(center, context.settings().radius())) {
                context.pull(target, center, 0.42, 0.04);
            }
            double radius = Math.max(0.4, context.settings().radius() * (1.0 - progress));
            context.particles().ring(center, Particle.PORTAL, radius, 28);
            context.particles().spiral(center, Particle.REVERSE_PORTAL,
                    Math.max(0.4, context.settings().radius() * (1.0 - progress * 0.55)), 1.4, 12, tick[0] * 0.35);
            context.particles().sphere(center, Particle.REVERSE_PORTAL, 3, 0.5 + progress);
            if (tick[0] >= 12) {
                if (reference[0] != null) reference[0].cancel();
                impact(context, center);
            }
        }, 1, 2);
        if (reference[0] == null) {
            impact(context, center);
        }
    }

    private void impact(AbilityContext context, Location center) {
        context.particles().shockwave(center, Particle.PORTAL, Particle.REVERSE_PORTAL, context.settings().radius());
        context.particles().column(center, Particle.PORTAL, 2.0, 12);
        context.damageInRadius(center, context.settings().radius(), context.settings().damage(), 0.65, 0.45);
        context.sound(center, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.55f);
    }
}
