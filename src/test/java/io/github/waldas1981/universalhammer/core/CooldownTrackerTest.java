package io.github.waldas1981.universalhammer.core;

import io.github.waldas1981.universalhammer.ability.AbilityId;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CooldownTrackerTest {
    @Test
    void cooldownIsIndependentPerAbilityAndExpires() {
        long[] now = {1_000L};
        CooldownTracker tracker = new CooldownTracker(() -> now[0]);
        assertTrue(tracker.tryStart(AbilityId.TITAN_IMPACT, 2.0));
        assertFalse(tracker.tryStart(AbilityId.TITAN_IMPACT, 2.0));
        assertTrue(tracker.tryStart(AbilityId.THUNDERFALL, 2.0));
        assertEquals(2_000L, tracker.remainingMillis(AbilityId.TITAN_IMPACT));
        now[0] += 2_000L;
        assertEquals(0L, tracker.remainingMillis(AbilityId.TITAN_IMPACT));
        assertTrue(tracker.tryStart(AbilityId.TITAN_IMPACT, 2.0));
    }

    @Test
    void snapshotsRestoreOnlyUnexpiredValues() {
        long[] now = {5_000L};
        CooldownTracker original = new CooldownTracker(() -> now[0]);
        original.tryStart(AbilityId.VOID_COLLAPSE, 10.0);
        Map<AbilityId, Long> saved = original.snapshot();
        CooldownTracker restored = new CooldownTracker(() -> now[0]);
        restored.restore(saved);
        assertEquals(10_000L, restored.remainingMillis(AbilityId.VOID_COLLAPSE));
        now[0] += 10_000L;
        restored.restore(saved);
        assertEquals(0L, restored.remainingMillis(AbilityId.VOID_COLLAPSE));
    }

    @Test
    void invalidDurationsAreRejected() {
        CooldownTracker tracker = new CooldownTracker(() -> 0L);
        assertThrows(IllegalArgumentException.class, () -> tracker.tryStart(AbilityId.OVERCHARGE, -1));
        assertThrows(IllegalArgumentException.class, () -> tracker.tryStart(AbilityId.OVERCHARGE, Double.NaN));
    }
}
