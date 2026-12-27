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
        context.sound(impact, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 1.2f);
        context.later(() -> {
            if (!context.player().isOnline() || impact.getWorld() == null) {
                return;
            }
            impact.getWorld().strikeLightningEffect(impact);
            context.burst(impact, Particle.ELECTRIC_SPARK, context.settings().radius());
            context.particles().ring(impact, Particle.END_ROD, context.settings().radius(), 32);
            context.damageInRadius(impact, context.settings().radius(), context.settings().damage(), 0.8, 0.55);
            context.sound(impact, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.35f);
        }, 12);
    }
}
