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
        context.sound(impact, Sound.BLOCK_ANVIL_LAND, 1.0f, 0.7f);
        context.later(() -> {
            if (!context.player().isOnline()) {
                return;
            }
            context.burst(impact, Particle.EXPLOSION, context.settings().radius());
            context.particles().ring(impact, Particle.LAVA, context.settings().radius(), 48);
            context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 1.1, 0.35);
            context.sound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.65f);
            context.animations().playImpact(context.player());
        }, 8);
    }
}
