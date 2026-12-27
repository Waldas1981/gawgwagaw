package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** Heavy delayed ground impact with an expanding shockwave. */
public final class TitanImpact implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location impact = context.groundTarget();
        context.particles().ring(impact, Particle.CRIT, 0.6, 16);
        context.particles().spiral(impact, Particle.CRIT, 1.4, 1.8, 24, 0.0);
        context.sound(impact, Sound.BLOCK_ANVIL_LAND, 1.0f, 0.7f);
        context.later(() -> {
            if (!context.player().isOnline()) {
                return;
            }
            context.particles().shockwave(impact, Particle.EXPLOSION, Particle.LAVA, context.settings().radius());
            context.particles().column(impact, Particle.SMOKE, 2.4, 12);
            context.particles().cracks(impact, Particle.CRIT, context.settings().radius() * 0.85, 12);
            context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 1.1, 0.35);
            context.sound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.65f);
            context.animations().playImpact(context.player());
        }, 8);
    }
}
