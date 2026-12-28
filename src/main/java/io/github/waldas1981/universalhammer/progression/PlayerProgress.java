package io.github.waldas1981.universalhammer.progression;

import io.github.waldas1981.universalhammer.ability.AbilityId;

/** Mutable online state; the service is solely responsible for persistence. */
public final class PlayerProgress {
    private long experience;
    private long essence;
    private int tier = 1;
    private AbilityId selectedAbility = AbilityId.TITAN_IMPACT;

    public long experience() {
        return experience;
    }

    public void experience(long value) {
        this.experience = Math.max(0L, value);
    }

    public long essence() {
        return essence;
    }

    public void essence(long value) {
        this.essence = Math.max(0L, value);
    }

    public int tier() {
        return tier;
    }

    public void tier(int value) {
        this.tier = Math.max(1, value);
    }

    public AbilityId selectedAbility() {
        return selectedAbility;
    }

    public void selectedAbility(AbilityId value) {
        this.selectedAbility = value == null ? AbilityId.TITAN_IMPACT : value;
    }
}
