package io.github.waldas1981.universalhammer.ability;

/** Server-independent permission and progression rules for hammer abilities. */
public final class AbilityAccess {
    private AbilityAccess() {
    }

    /** OPs may use every enabled ability; other players need both permissions. */
    public static boolean canUse(boolean operator, boolean usePermission, boolean abilityPermission) {
        return operator || (usePermission && abilityPermission);
    }

    /** Menu and command selection historically checked the individual permission. */
    public static boolean canSelect(boolean operator, boolean abilityPermission) {
        return operator || abilityPermission;
    }

    /** OPs bypass progression locks without changing the configured unlock levels. */
    public static boolean isUnlocked(boolean operator, int level, int unlockLevel) {
        return operator || level >= unlockLevel;
    }
}
