package io.github.waldas1981.universalhammer.ability;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AbilityIdTest {
    @Test
    void allElevenAbilitiesHaveStableIdentifiers() {
        assertEquals(11, AbilityId.values().length);
        assertEquals(AbilityId.WORLD_BREAKER, AbilityId.fromString("worldbreaker"));
        assertEquals(AbilityId.WORLD_BREAKER, AbilityId.fromString("world_breaker"));
        assertEquals("worldbreaker", AbilityId.WORLD_BREAKER.configKey());
        assertEquals(AbilityId.GRAVITY_CRUSH, AbilityId.fromString("gravity-crush"));
        assertEquals(AbilityId.STORM, AbilityId.fromString("storm"));
        assertEquals(AbilityId.STORM, AbilityId.fromString("storm_hammer"));
        assertEquals("storm", AbilityId.STORM.configKey());
        assertNull(AbilityId.fromString("not-real"));
    }

    @Test
    void settingsRejectUnsafeValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new AbilitySettings(true, -1, 1, 1, 1, 20));
        assertThrows(IllegalArgumentException.class,
                () -> new AbilitySettings(true, 1, Double.NaN, 1, 1, 20));
        assertDoesNotThrow(() -> new AbilitySettings(true, 1, 1, 1, 1, 20));
    }
}
