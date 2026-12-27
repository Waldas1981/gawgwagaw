package io.github.waldas1981.universalhammer.ability;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AbilityIdTest {
    @Test
    void allTenAbilitiesHaveStableIdentifiers() {
        assertEquals(10, AbilityId.values().length);
        assertEquals(AbilityId.WORLD_BREAKER, AbilityId.fromString("worldbreaker"));
        assertEquals(AbilityId.WORLD_BREAKER, AbilityId.fromString("world_breaker"));
        assertEquals("worldbreaker", AbilityId.WORLD_BREAKER.configKey());
        assertEquals(AbilityId.GRAVITY_CRUSH, AbilityId.fromString("gravity-crush"));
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
