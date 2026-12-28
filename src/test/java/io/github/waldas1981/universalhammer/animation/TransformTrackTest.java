package io.github.waldas1981.universalhammer.animation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Covers the Blockbench-datapoint sampling borrowed from RadiantEngine's
 * {@code Channel} (see THIRD_PARTY.md) and the value composition adapted from
 * BetterModel's {@code KeyframeVector}.
 */
class TransformTrackTest {

    /** Value with only x-position set; everything else identity. */
    private static TransformTrack.Value v(double px) {
        return new TransformTrack.Value(px, 0, 0, 0, 0, 0, 1, 1, 1);
    }

    @Test
    void emptyTrackSamplesIdentity() {
        assertEquals(TransformTrack.IDENTITY, TransformTrack.EMPTY.sample(3.5));
        assertTrue(TransformTrack.EMPTY.isEmpty());
    }

    @Test
    void holdsFirstPreBeforeStartAndLastPostAfterEnd() {
        TransformTrack track = new TransformTrack(List.of(
                TransformTrack.Keyframe.stepped(1.0, v(7), v(8), TransformTrack.Interpolation.LINEAR),
                TransformTrack.Keyframe.of(2.0, v(18), TransformTrack.Interpolation.LINEAR)));
        assertEquals(7.0, track.sample(0.0).px(), 0.0);   // first keyframe's pre
        assertEquals(18.0, track.sample(2.0).px(), 0.0);  // last keyframe's post
        assertEquals(18.0, track.sample(9.0).px(), 0.0);
    }

    @Test
    void stepHoldsPreviousPostUntilNextKeyframe() {
        TransformTrack track = new TransformTrack(List.of(
                TransformTrack.Keyframe.stepped(0.0, v(1), v(2), TransformTrack.Interpolation.STEP),
                TransformTrack.Keyframe.stepped(1.0, v(3), v(4), TransformTrack.Interpolation.STEP)));
        assertEquals(2.0, track.sample(0.5).px(), 0.0);
        assertEquals(2.0, track.sample(0.999).px(), 0.0);
        assertEquals(4.0, track.sample(1.0).px(), 0.0);
    }

    @Test
    void linearEasesFromPostIntoNextPre() {
        TransformTrack track = new TransformTrack(List.of(
                TransformTrack.Keyframe.stepped(1.0, v(7), v(8), TransformTrack.Interpolation.LINEAR),
                TransformTrack.Keyframe.of(2.0, v(18), TransformTrack.Interpolation.LINEAR)));
        // Segment starts at first keyframe's post (8) and eases into the
        // second keyframe's pre (18): midpoint is 13.
        assertEquals(13.0, track.sample(1.5).px(), 1.0e-9);
    }

    @Test
    void smoothUsesCatmullRomOverNeighbours() {
        TransformTrack track = new TransformTrack(List.of(
                TransformTrack.Keyframe.of(0.0, v(0), TransformTrack.Interpolation.SMOOTH),
                TransformTrack.Keyframe.of(1.0, v(0), TransformTrack.Interpolation.SMOOTH),
                TransformTrack.Keyframe.of(2.0, v(10), TransformTrack.Interpolation.SMOOTH),
                TransformTrack.Keyframe.of(3.0, v(10), TransformTrack.Interpolation.SMOOTH)));
        // Segment 1->2 at u=0.5: p0=0, p1=0, p2=10, p3=10 gives exactly 5.
        assertEquals(5.0, track.sample(1.5).px(), 1.0e-9);
        // At the keyframe time itself the value is that keyframe's post.
        assertEquals(0.0, track.sample(1.0).px(), 1.0e-9);
        assertEquals(10.0, track.sample(2.0).px(), 1.0e-9);
    }

    @Test
    void bezierSolvesHandleTimesByBisection() {
        TransformTrack track = new TransformTrack(List.of(
                TransformTrack.Keyframe.bezier(0.0, v(0), v(0), 0.0, v(0), 0.5, v(0)),
                TransformTrack.Keyframe.bezier(1.0, v(10), v(10), 0.5, v(10), 1.0, v(10))));
        // Symmetric handles put s=0.5 at time=0.5; the cubic there is the
        // midpoint of 0 and 10.
        assertEquals(5.0, track.sample(0.5).px(), 1.0e-6);
        assertEquals(0.0, track.sample(0.0).px(), 0.0);
        assertEquals(10.0, track.sample(1.0).px(), 0.0);
        // Monotonic ramp: quarter point sits below the midpoint.
        double quarter = track.sample(0.25).px();
        assertTrue(quarter > 0.0 && quarter < 5.0, "quarter=" + quarter);
    }

    @Test
    void keyframesAreSortedByTime() {
        TransformTrack.Keyframe late = TransformTrack.Keyframe.of(2.0, v(20), TransformTrack.Interpolation.LINEAR);
        TransformTrack.Keyframe early = TransformTrack.Keyframe.of(0.0, v(0), TransformTrack.Interpolation.LINEAR);
        TransformTrack track = new TransformTrack(List.of(late, early));
        assertEquals(List.of(0.0, 2.0), track.keyframes().stream().map(TransformTrack.Keyframe::time).toList());
        assertEquals(10.0, track.sample(1.0).px(), 1.0e-9);
    }

    @Test
    void valueCompositionHelpers() {
        assertEquals(5.0, TransformTrack.Value.lerp(v(0), v(10), 0.5).px(), 0.0);
        assertEquals(2.0, v(8).weighted(0.25).px(), 0.0);
        assertEquals(0.25, v(8).weighted(0.25).sx(), 0.0);
        TransformTrack.Value combined = v(1).plus(v(2));
        assertEquals(3.0, combined.px(), 0.0);
        assertEquals(1.0, combined.sx(), 0.0); // scale composes multiplicatively
        assertTrue(TransformTrack.IDENTITY.closeTo(TransformTrack.IDENTITY, 0.0));
        assertTrue(v(0.001).closeTo(TransformTrack.IDENTITY, 0.01));
        assertFalse(v(0.001).closeTo(TransformTrack.IDENTITY, 0.0001));
    }

    @Test
    void loopModeWrapsPlaybackTimeIntoClip() {
        TransformTrack track = new TransformTrack(List.of(
                TransformTrack.Keyframe.of(0.0, v(0), TransformTrack.Interpolation.LINEAR),
                TransformTrack.Keyframe.of(1.0, v(10), TransformTrack.Interpolation.LINEAR)),
                TransformTrack.LoopMode.LOOP);
        assertEquals(1.0, track.duration(), 0.0);
        assertEquals(2.5, track.sample(1.25).px(), 1.0e-9);
        assertEquals(5.0, track.sample(2.5).px(), 1.0e-9);
        // Exact wrap boundaries restart the clip.
        assertEquals(0.0, track.sample(1.0).px(), 0.0);
        assertEquals(0.0, track.sample(3.0).px(), 0.0);
    }

    @Test
    void loopWithOffsetClipWrapsWithinClipTimes() {
        TransformTrack track = new TransformTrack(List.of(
                TransformTrack.Keyframe.of(1.0, v(0), TransformTrack.Interpolation.LINEAR),
                TransformTrack.Keyframe.of(2.0, v(10), TransformTrack.Interpolation.LINEAR)),
                TransformTrack.LoopMode.LOOP);
        assertEquals(1.0, track.startTime(), 0.0);
        assertEquals(1.0, track.duration(), 0.0);
        assertEquals(5.0, track.sample(2.5).px(), 1.0e-9); // wraps to 1.5
        assertEquals(0.0, track.sample(0.5).px(), 0.0);    // before start: first pre
    }

    @Test
    void onceAndHoldSampleIdenticallyAndParseFallsBack() {
        TransformTrack.Keyframe a = TransformTrack.Keyframe.of(0.0, v(0), TransformTrack.Interpolation.LINEAR);
        TransformTrack.Keyframe b = TransformTrack.Keyframe.of(1.0, v(10), TransformTrack.Interpolation.LINEAR);
        for (TransformTrack.LoopMode mode : List.of(TransformTrack.LoopMode.ONCE, TransformTrack.LoopMode.HOLD)) {
            TransformTrack track = new TransformTrack(List.of(a, b), mode);
            assertEquals(mode, track.loopMode());
            assertEquals(10.0, track.sample(5.0).px(), 0.0);
        }
        assertEquals(TransformTrack.LoopMode.LOOP, TransformTrack.LoopMode.parse("loop"));
        assertEquals(TransformTrack.LoopMode.LOOP, TransformTrack.LoopMode.parse(" LOOP "));
        assertEquals(TransformTrack.LoopMode.HOLD, TransformTrack.LoopMode.parse("hold"));
        assertEquals(TransformTrack.LoopMode.ONCE, TransformTrack.LoopMode.parse("once"));
        assertEquals(TransformTrack.LoopMode.ONCE, TransformTrack.LoopMode.parse("ping_pong"));
        assertEquals(TransformTrack.LoopMode.ONCE, TransformTrack.LoopMode.parse("bogus"));
        assertEquals(TransformTrack.LoopMode.ONCE, TransformTrack.LoopMode.parse(null));
        assertEquals(0.0, TransformTrack.EMPTY.duration(), 0.0);
    }
}
