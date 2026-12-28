package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** A non-firing lightning effect followed by a focused hammer strike. */
public final class Thunderfall implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location impact = context.groundTarget();
        context.particles().column(impact.clone().add(0, 10, 0), Particle.ELECTRIC_SPARK, -10, 24);
        context.particles().column(impact.clone().add(0.35, 10, 0), Particle.END_ROD, -10, 18);
        context.particles().spiral(impact, Particle.ELECTRIC_SPARK, 1.2, 2.0, 24, 0.0);
        context.sound(impact, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 1.2f);
        context.later(() -> {
            if (!context.player().isOnline() || impact.getWorld() == null) {
                return;
            }
            // Effect-only lightning: no fire-causing real strike and no block mutation.
            impact.getWorld().strikeLightningEffect(impact);
            context.particles().shockwave(impact, Particle.ELECTRIC_SPARK, Particle.END_ROD,
                    context.settings().radius());
            context.particles().cracks(impact, Particle.ELECTRIC_SPARK, context.settings().radius() * 0.8, 10);
            context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 0.8, 0.55);
            context.sound(impact, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.35f);
        }, 12);
    }
}
