package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.overcharge.OverchargeService;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** Temporary model, sound and damage empowerment; no persistent buff. */
public final class Overcharge implements Ability {
    private final OverchargeService overcharge;

    public Overcharge(OverchargeService overcharge) {
        this.overcharge = overcharge;
    }

    @Override
    public void execute(AbilityContext context) {
        if (!overcharge.activate(context.player())) {
            context.actionBar("§cOvercharge is disabled.");
            return;
        }
        context.particles().sphere(context.player().getEyeLocation(), Particle.END_ROD, 24, 1.0);
        context.particles().ring(context.player().getLocation(), Particle.ELECTRIC_SPARK, 1.5, 32);
        context.particles().spiral(context.player().getLocation(), Particle.ELECTRIC_SPARK, 1.5, 2.2, 32, 0.0);
        context.particles().shockwave(context.player().getLocation(), Particle.END_ROD, Particle.ELECTRIC_SPARK, 1.5);
        context.sound(context.player().getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0f, 1.4f);
        context.actionBar("§5§lOVERCHARGED §7— attacks empowered");
    }
}
