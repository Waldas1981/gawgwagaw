package io.github.waldas1981.universalhammer.audio;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponSoundTest {
    @Test
    void everyCueHasAStableNamespacedKeyAndFallback() {
        assertEquals(7, WeaponSound.values().length);
        Set<String> keys = EnumSet.allOf(WeaponSound.class).stream()
                .map(sound -> sound.key().asString())
                .collect(Collectors.toSet());
        assertEquals(Set.of(
                "universalhammer:swing",
                "universalhammer:charge",
                "universalhammer:impact",
                "universalhammer:storm",
                "universalhammer:ultimate",
                "universalhammer:transform",
                "universalhammer:cooldown"), keys);
        for (WeaponSound sound : WeaponSound.values()) {
            assertNotNull(sound.category());
            assertNotNull(sound.fallbackKey());
            assertEquals("minecraft", sound.fallbackKey().namespace());
            assertTrue(sound.key().value().matches("[a-z0-9_./-]+"));
            assertTrue(sound.fallbackKey().value().matches("[a-z0-9_./-]+"));
        }
    }

    @Test
    void volumeAndPitchAreClampedToClientSafeRanges() {
        assertEquals(0.0f, SoundService.clampVolume(-1.0), 0.0f);
        assertEquals(2.0f, SoundService.clampVolume(99.0), 0.0f);
        assertEquals(0.0f, SoundService.clampVolume(Double.NaN), 0.0f);
        assertEquals(0.1f, SoundService.clampPitch(0.0), 0.0f);
        assertEquals(2.0f, SoundService.clampPitch(99.0), 0.0f);
        assertEquals(1.0f, SoundService.clampPitch(Double.POSITIVE_INFINITY), 0.0f);
    }
}
