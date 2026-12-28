package io.github.waldas1981.universalhammer.animation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyFallTest {

    @Test
    void fallTrackStartsHighAcceleratesAndLandsTilted() {
        TransformTrack track = AnimationService.fallTrack(40.0, 1.2);
        assertEquals(40.0, track.sample(0.0).py(), 1.0e-9);
        assertEquals(0.0, track.sample(1.2).py(), 1.0e-9);
        // Accelerating fall: at half-time less than half the distance is covered.
        double halfwayHeight = track.sample(0.6).py();
        assertTrue(halfwayHeight > 20.0, "py=" + halfwayHeight);
        TransformTrack.Value landed = track.sample(1.2);
        // Two full spins settle back to the 25-degree stuck tilt.
        assertEquals(25.0, landed.rx() % 360.0, 1.0e-9);
        assertEquals(-18.0, landed.rz(), 0.0);
        assertEquals(1.2, track.duration(), 1.0e-9);
        // Mid-spin yaw wobble peaks at u=1/8 and returns to zero for landing.
        assertEquals(12.0, track.sample(0.15).ry(), 1.0e-9);
        assertEquals(0.0, landed.ry(), 1.0e-9);
    }

    @Test
    void fallTrackScalesWithHeightAndClampsAfterLanding() {
        TransformTrack track = AnimationService.fallTrack(10.0, 0.8);
        assertEquals(10.0, track.sample(0.0).py(), 1.0e-9);
        assertEquals(0.0, track.sample(99.0).py(), 1.0e-9);
        assertEquals(0.8, track.duration(), 1.0e-9);
    }
}
