package io.github.waldas1981.universalhammer.animation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A keyframed TRS channel sampled in the same style as Blockbench's animation
 * format, which is the format RadiantEngine (by Privalo21) samples with
 * {@code blueprint/animation/Channel.java} — see {@code THIRD_PARTY.md}.
 *
 * <p>Each {@link Keyframe} carries separate {@code pre}/{@code post} value
 * triples: {@code post} is the value keyframe {@code i} holds after its time
 * (used by STEP and to ease <em>into</em> the next keyframe), {@code pre} is
 * what eases <em>out of</em> the previous keyframe. Before the first keyframe
 * the first keyframe's {@code pre} is held; after the last, the last
 * keyframe's {@code post} is held — exactly Blockbench's datapoint semantics,
 * so loops and holds behave like the source format.
 *
 * <p>Interpolation modes: {@code STEP} (hold previous {@code post}),
 * {@code LINEAR}, {@code SMOOTH} (uniform Catmull-Rom over the neighbouring
 * keyframes' values), and {@code BEZIER} (cubic Bezier with per-keyframe
 * control handles whose times are clamped to the segment, solved by
 * bisection just as RadiantEngine does). Unlike RadiantEngine the value here
 * is a full {@code (position, rotationDegreesXYZ, scale)} triple, so one
 * track drives an entire display transform.
 *
 * <p>Times are in seconds, positions/scales are plain units.
 */
public final class TransformTrack {

    public static final TransformTrack EMPTY = new TransformTrack(List.of());

    /** Shared identity value: no offset, no rotation, unit scale. */
    public static final Value IDENTITY = new Value(0, 0, 0, 0, 0, 0, 1, 1, 1);

    private final List<Keyframe> keyframes; // sorted by time, unmodifiable
    private final LoopMode loopMode;

    public TransformTrack(List<Keyframe> keyframes) {
        this(keyframes, LoopMode.ONCE);
    }

    public TransformTrack(List<Keyframe> keyframes, LoopMode loopMode) {
        List<Keyframe> copy = new ArrayList<>(keyframes);
        copy.sort(Comparator.comparingDouble(Keyframe::time));
        this.keyframes = List.copyOf(copy);
        this.loopMode = loopMode == null ? LoopMode.ONCE : loopMode;
    }

    public boolean isEmpty() {
        return keyframes.isEmpty();
    }

    public List<Keyframe> keyframes() {
        return keyframes;
    }

    public LoopMode loopMode() {
        return loopMode;
    }

    /** Time of the first keyframe (0 for an empty track). */
    public double startTime() {
        return keyframes.isEmpty() ? 0.0 : keyframes.get(0).time();
    }

    /** Clip length in seconds: last keyframe time minus first (0 when empty). */
    public double duration() {
        return keyframes.isEmpty() ? 0.0
                : keyframes.get(keyframes.size() - 1).time() - keyframes.get(0).time();
    }

    /**
     * Maps an arbitrary playback time into the clip according to the loop
     * mode, following the semantics RadiantEngine's {@code AnimationProperty}
     * and Blockbench itself use: {@code ONCE}/{@code HOLD} leave the time
     * untouched (the sampler already clamps to the first {@code pre} / last
     * {@code post}); {@code LOOP} wraps into {@code [start, start+duration)}.
     * Times before the first keyframe are never wrapped.
     */
    private double resolveTime(double time) {
        if (loopMode != LoopMode.LOOP || keyframes.isEmpty()) {
            return time;
        }
        double start = startTime();
        double length = duration();
        if (length <= 0 || time < start) {
            return time;
        }
        return start + (time - start) % length;
    }

    /** Samples the track at {@code time} (seconds), applying the loop mode first. */
    public Value sample(double time) {
        time = resolveTime(time);
        if (keyframes.isEmpty()) {
            return IDENTITY;
        }
        if (time <= keyframes.get(0).time()) {
            return keyframes.get(0).pre();
        }
        if (time >= keyframes.get(keyframes.size() - 1).time()) {
            return keyframes.get(keyframes.size() - 1).post();
        }
        int i = findLower(time);
        Keyframe a = keyframes.get(i);
        Keyframe b = keyframes.get(i + 1);
        double span = b.time() - a.time();
        if (span <= 0) {
            return b.pre();
        }
        double u = (time - a.time()) / span;
        return switch (a.interpolation()) {
            case STEP -> a.post();
            case LINEAR -> Value.lerp(a.post(), b.pre(), u);
            case SMOOTH -> smooth(i, u);
            case BEZIER -> bezier(a, b, time, u);
        };
    }

    /** Index of the last keyframe at or before {@code time} (segment start). */
    private int findLower(double time) {
        int lo = 0;
        int hi = keyframes.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (keyframes.get(mid).time() <= time) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    /** Value on an in-between frame for SMOOTH: the {@code pre} of that keyframe. */
    private Value atPre(int index, Value fallback) {
        if (index < 0 || index >= keyframes.size()) {
            return fallback;
        }
        return keyframes.get(index).pre();
    }

    private Value smooth(int i, double u) {
        Value p0 = atPre(i - 1, keyframes.get(i).post());
        Value p1 = keyframes.get(i).post();
        Value p2 = keyframes.get(i + 1).pre();
        Value p3 = atPre(i + 2, p2);
        double u2 = u * u;
        double u3 = u2 * u;
        return Value.of(
                catmullRom(p0.px(), p1.px(), p2.px(), p3.px(), u, u2, u3),
                catmullRom(p0.py(), p1.py(), p2.py(), p3.py(), u, u2, u3),
                catmullRom(p0.pz(), p1.pz(), p2.pz(), p3.pz(), u, u2, u3),
                catmullRom(p0.rx(), p1.rx(), p2.rx(), p3.rx(), u, u2, u3),
                catmullRom(p0.ry(), p1.ry(), p2.ry(), p3.ry(), u, u2, u3),
                catmullRom(p0.rz(), p1.rz(), p2.rz(), p3.rz(), u, u2, u3),
                catmullRom(p0.sx(), p1.sx(), p2.sx(), p3.sx(), u, u2, u3),
                catmullRom(p0.sy(), p1.sy(), p2.sy(), p3.sy(), u, u2, u3),
                catmullRom(p0.sz(), p1.sz(), p2.sz(), p3.sz(), u, u2, u3));
    }

    private static double catmullRom(double p0, double p1, double p2, double p3,
                                     double t, double t2, double t3) {
        return 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2
                + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    private Value bezier(Keyframe a, Keyframe b, double time, double u) {
        // Control handles: a.postHandle eases out of a, b.preHandle eases into b.
        // Times are clamped into the segment so a handle can never overshoot it.
        double t0 = a.time();
        double t1 = b.time();
        double x0 = a.time();
        double y0x = a.post().px(), y0y = a.post().py(), y0z = a.post().pz();
        double y0rx = a.post().rx(), y0ry = a.post().ry(), y0rz = a.post().rz();
        double y0sx = a.post().sx(), y0sy = a.post().sy(), y0sz = a.post().sz();
        double x1 = clamp(a.postHandleTime(), t0, t1);
        double x2 = clamp(b.preHandleTime(), t0, t1);
        double x3 = b.time();
        double y1x = a.postHandle().px(), y1y = a.postHandle().py(), y1z = a.postHandle().pz();
        double y1rx = a.postHandle().rx(), y1ry = a.postHandle().ry(), y1rz = a.postHandle().rz();
        double y1sx = a.postHandle().sx(), y1sy = a.postHandle().sy(), y1sz = a.postHandle().sz();
        double y2x = b.preHandle().px(), y2y = b.preHandle().py(), y2z = b.preHandle().pz();
        double y2rx = b.preHandle().rx(), y2ry = b.preHandle().ry(), y2rz = b.preHandle().rz();
        double y2sx = b.preHandle().sx(), y2sy = b.preHandle().sy(), y2sz = b.preHandle().sz();
        double y3x = b.pre().px(), y3y = b.pre().py(), y3z = b.pre().pz();
        double y3rx = b.pre().rx(), y3ry = b.pre().ry(), y3rz = b.pre().rz();
        double y3sx = b.pre().sx(), y3sy = b.pre().sy(), y3sz = b.pre().sz();

        // Solve x(s) = time by bisection (monotonic once times are clamped).
        double lo = 0.0;
        double hi = 1.0;
        double s = u;
        for (int iter = 0; iter < 24; iter++) {
            s = 0.5 * (lo + hi);
            double x = cubic(x0, x1, x2, x3, s);
            if (x < time) {
                lo = s;
            } else {
                hi = s;
            }
        }
        s = 0.5 * (lo + hi);
        return Value.of(
                cubic(y0x, y1x, y2x, y3x, s),
                cubic(y0y, y1y, y2y, y3y, s),
                cubic(y0z, y1z, y2z, y3z, s),
                cubic(y0rx, y1rx, y2rx, y3rx, s),
                cubic(y0ry, y1ry, y2ry, y3ry, s),
                cubic(y0rz, y1rz, y2rz, y3rz, s),
                cubic(y0sx, y1sx, y2sx, y3sx, s),
                cubic(y0sy, y1sy, y2sy, y3sy, s),
                cubic(y0sz, y1sz, y2sz, y3sz, s));
    }

    private static double cubic(double p0, double p1, double p2, double p3, double s) {
        double inv = 1.0 - s;
        return inv * inv * inv * p0 + 3 * inv * inv * s * p1 + 3 * inv * s * s * p2 + s * s * s * p3;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /**
     * One sampled keyframe value across all channels: position
     * {@code (px, py, pz)}, rotation in XYZ Euler degrees
     * {@code (rx, ry, rz)}, and uniform-friendly scale {@code (sx, sy, sz)}.
     * Following BetterModel's {@code KeyframeVector.operate/map/weight}
     * composition style (adapted — see {@code THIRD_PARTY.md}).
     */
    public record Value(double px, double py, double pz,
                        double rx, double ry, double rz,
                        double sx, double sy, double sz) {

        public static Value of(double px, double py, double pz,
                               double rx, double ry, double rz,
                               double sx, double sy, double sz) {
            return new Value(px, py, pz, rx, ry, rz, sx, sy, sz);
        }

        /** Component-wise linear interpolation. */
        public static Value lerp(Value a, Value b, double t) {
            return new Value(
                    a.px + (b.px - a.px) * t,
                    a.py + (b.py - a.py) * t,
                    a.pz + (b.pz - a.pz) * t,
                    a.rx + (b.rx - a.rx) * t,
                    a.ry + (b.ry - a.ry) * t,
                    a.rz + (b.rz - a.rz) * t,
                    a.sx + (b.sx - a.sx) * t,
                    a.sy + (b.sy - a.sy) * t,
                    a.sz + (b.sz - a.sz) * t);
        }

        /** Scales every component (BetterModel-style: weight a sampled value). */
        public Value weighted(double w) {
            return new Value(px * w, py * w, pz * w,
                             rx * w, ry * w, rz * w,
                             sx * w, sy * w, sz * w);
        }

        /** Adds another value on top of this one (position/rotation additive, scale multiplicative). */
        public Value plus(Value other) {
            return new Value(px + other.px, py + other.py, pz + other.pz,
                             rx + other.rx, ry + other.ry, rz + other.rz,
                             sx * other.sx, sy * other.sy, sz * other.sz);
        }

        /** True when every component is within {@code eps} of {@code other}. */
        public boolean closeTo(Value other, double eps) {
            return Math.abs(px - other.px) <= eps
                    && Math.abs(py - other.py) <= eps
                    && Math.abs(pz - other.pz) <= eps
                    && Math.abs(rx - other.rx) <= eps
                    && Math.abs(ry - other.ry) <= eps
                    && Math.abs(rz - other.rz) <= eps
                    && Math.abs(sx - other.sx) <= eps
                    && Math.abs(sy - other.sy) <= eps
                    && Math.abs(sz - other.sz) <= eps;
        }
    }

    /**
     * Clip loop modes, mirroring the {@code loop} field of Blockbench
     * animations ("once"/"loop"/"hold") as implemented by both RadiantEngine
     * ({@code blueprint/animation/LoopMode}) and BetterModel
     * ({@code AnimationIterator.Type}). {@code ONCE} and {@code HOLD} sample
     * identically here — both clamp outside the clip — and differ only in
     * intent for clip players; {@code LOOP} wraps time into the clip.
     */
    public enum LoopMode {
        ONCE,
        LOOP,
        HOLD;

        /** Parses a Blockbench-style name; {@code null}/unknown falls back to {@link #ONCE}. */
        public static LoopMode parse(String mode) {
            if (mode == null) {
                return ONCE;
            }
            try {
                return valueOf(mode.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return ONCE;
            }
        }
    }

    /** Blockbench interpolation modes. */
    public enum Interpolation {
        STEP,
        LINEAR,
        SMOOTH,
        BEZIER
    }

    /**
     * One keyframe: at {@code time} the preceding segment eases into
     * {@code pre}; from {@code time} onward {@code post} is the starting
     * value. For BEZIER, {@code preHandle}/{@code postHandle} are the incoming
     * and outgoing control values with their handle times clamped into the
     * neighbouring segments when sampled.
     */
    public record Keyframe(double time, Value pre, Value post,
                           Interpolation interpolation,
                           double preHandleTime, Value preHandle,
                           double postHandleTime, Value postHandle) {

        /** A keyframe whose pre and post are the same value (continuous pass-through). */
        public static Keyframe of(double time, Value value, Interpolation interpolation) {
            return new Keyframe(time, value, value, interpolation,
                    time, value, time, value);
        }

        /** A keyframe with distinct pre/post datapoints. */
        public static Keyframe stepped(double time, Value pre, Value post, Interpolation interpolation) {
            return new Keyframe(time, pre, post, interpolation,
                    time, pre, time, post);
        }

        /** A BEZIER keyframe with explicit incoming/outgoing handles. */
        public static Keyframe bezier(double time, Value pre, Value post,
                                      double preHandleTime, Value preHandle,
                                      double postHandleTime, Value postHandle) {
            return new Keyframe(time, pre, post, Interpolation.BEZIER,
                    preHandleTime, preHandle, postHandleTime, postHandle);
        }
    }
}
