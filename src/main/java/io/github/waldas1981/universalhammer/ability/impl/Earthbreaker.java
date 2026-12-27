package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** Expanding visual fractures; blocks are never changed. */
public final class Earthbreaker implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location impact = context.groundTarget();
        context.sound(impact, Sound.BLOCK_ANVIL_HIT, 1.0f, 0.55f);
        context.particles().cracks(impact, Particle.CRIT, 1.0, 8);
        context.later(() -> context.particles().ring(impact, Particle.LAVA, 1.0, 20), 3);
        context.later(() -> context.particles().ring(impact, Particle.SMOKE, 2.5, 28), 6);
        context.later(() -> {
            if (!context.player().isOnline()) {
                return;
            }
            context.particles().shockwave(impact, Particle.LAVA, Particle.SMOKE, context.settings().radius());
            context.particles().cracks(impact, Particle.CRIT, context.settings().radius(), 16);
            context.particles().column(impact, Particle.SMOKE, 2.0, 12);
            context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 1.0, 0.65);
            context.sound(impact, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.55f);
        }, 10);
    }
}
