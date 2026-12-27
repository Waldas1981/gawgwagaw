package io.github.waldas1981.universalhammer.ability;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AbilityAccessTest {
    @Test
    void operatorsBypassUseAndIndividualPermissions() {
        assertTrue(AbilityAccess.canUse(true, false, false));
        assertTrue(AbilityAccess.canSelect(true, false));
        assertTrue(AbilityAccess.isUnlocked(true, 0, 10));
    }

    @Test
    void regularPlayersStillNeedPermissionsAndProgression() {
        assertFalse(AbilityAccess.canUse(false, false, true));
        assertFalse(AbilityAccess.canUse(false, true, false));
        assertTrue(AbilityAccess.canUse(false, true, true));
        assertFalse(AbilityAccess.canSelect(false, false));
        assertTrue(AbilityAccess.canSelect(false, true));
        assertFalse(AbilityAccess.isUnlocked(false, 3, 4));
        assertTrue(AbilityAccess.isUnlocked(false, 4, 4));
    }
}
