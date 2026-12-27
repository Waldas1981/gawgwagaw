package io.github.waldas1981.universalhammer.core;

/** Pure progression calculations; persistence lives in the Bukkit adapter. */
public final class ProgressionMath {
    private ProgressionMath() {
    }

    public static int levelForExperience(long experience, long experiencePerLevel, int maxLevel) {
        if (experience < 0L) {
            experience = 0L;
        }
        if (experiencePerLevel <= 0L || maxLevel < 1) {
            throw new IllegalArgumentException("experiencePerLevel and maxLevel must be positive");
        }
        long levels = experience / experiencePerLevel;
        if (levels >= maxLevel - 1L) {
            return maxLevel;
        }
        return (int) levels + 1;
    }

    public static long experienceForLevel(int level, long experiencePerLevel) {
        if (level < 1 || experiencePerLevel <= 0L) {
            throw new IllegalArgumentException("level and experiencePerLevel must be positive");
        }
        try {
            return Math.multiplyExact((long) level - 1L, experiencePerLevel);
        } catch (ArithmeticException overflow) {
            return Long.MAX_VALUE;
        }
    }

    public static long upgradeCost(long baseCost, int currentTier) {
        if (baseCost < 0L || currentTier < 0) {
            throw new IllegalArgumentException("baseCost and currentTier must not be negative");
        }
        try {
            return Math.multiplyExact(baseCost, (long) currentTier + 1L);
        } catch (ArithmeticException overflow) {
            return Long.MAX_VALUE;
        }
    }

    public static boolean canUpgrade(long essence, long baseCost, int currentTier, int maxTier) {
        if (maxTier < 1 || currentTier >= maxTier) {
            return false;
        }
        return essence >= upgradeCost(baseCost, currentTier);
    }
}
