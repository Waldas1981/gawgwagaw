package io.github.waldas1981.universalhammer.ability.impl;

import io.github.waldas1981.universalhammer.ability.Ability;
import io.github.waldas1981.universalhammer.ability.AbilityContext;
import io.github.waldas1981.universalhammer.core.TaskRegistry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** A spinning circular attack centered on the wielder. */
public final class CycloneSmash implements Ability {
    @Override
    public void execute(AbilityContext context) {
        Location center = context.player().getLocation();
        int[] tick = {0};
        TaskRegistry.Scheduled[] reference = new TaskRegistry.Scheduled[1];
        reference[0] = context.timer(() -> {
            tick[0]++;
            double progress = Math.min(1.0, tick[0] / 14.0);
            Location current = context.player().getLocation();
            context.particles().ring(current, tick[0] % 2 == 0 ? Particle.END_ROD : Particle.CLOUD,
                    context.settings().radius() * (0.65 + progress * 0.35), 36);
            for (var target : context.targets(current, context.settings().radius())) {
                context.knockback(target, current, 0.16, 0.08);
            }
            if (tick[0] >= 14) {
                if (reference[0] != null) reference[0].cancel();
                context.burst(current, Particle.SWEEP_ATTACK, context.settings().radius());
                context.damageInRadius(current, context.settings().radius(), context.settings().damage(), 1.35, 0.4);
                context.sound(current, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.7f);
            }
        }, 1, 2);
        if (reference[0] == null) {
            context.damageInRadius(center, context.settings().radius(), context.settings().damage(), 0.5, 0.2);
        }
    }
}
