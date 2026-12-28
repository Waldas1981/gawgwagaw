package io.github.waldas1981.universalhammer.animation;

import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Hands a {@link Transformation} to a display entity the way RadiantEngine's
 * {@code model/bone/RenderBehavior} does (by Privalo21 — see
 * {@code THIRD_PARTY.md}): native client interpolation with delay {@code 0}
 * and a configurable duration of a tick or two, so the client eases between
 * server ticks; and the transform is only re-sent when it actually changed
 * beyond a small epsilon, which keeps packet traffic near zero for static
 * displays.
 *
 * <p>Rotation is sent as a left-rotation quaternion built from XYZ Euler
 * degrees, the standard composition for display transforms
 * ({@code T = translation * rotation * scale}). The epsilon compares
 * quaternion components directly, as RadiantEngine does.
 */
public final class DisplaySpring {

    /** Default client smoothing window, in ticks (RadiantEngine's feel is ~2). */
    public static final int DEFAULT_INTERPOLATION_TICKS = 2;

    private static final float EPSILON = 1.0e-4f;

    private final float[] last = new float[10];
    private boolean hasLast;
    private int interpolationTicks = DEFAULT_INTERPOLATION_TICKS;

    public DisplaySpring() {
    }

    public DisplaySpring(int interpolationTicks) {
        this.interpolationTicks = Math.max(0, interpolationTicks);
    }

    public int interpolationTicks() {
        return interpolationTicks;
    }

    /** Sets the client interpolation duration (ticks). {@code 0} = snap. */
    public void setInterpolationTicks(int ticks) {
        this.interpolationTicks = Math.max(0, ticks);
    }

    /**
     * Applies {@code value} (degrees XYZ) to {@code display}, sending a
     * packet only if it moved beyond the epsilon since the last send.
     *
     * @return {@code true} if a transform was sent
     */
    public boolean apply(Display display, TransformTrack.Value value) {
        Transformation transformation = toTransformation(value);
        return apply(display, transformation);
    }

    /** Applies a ready-made transformation with the same change-gating. */
    public boolean apply(Display display, Transformation transformation) {
        if (display == null || !display.isValid() || !changed(transformation)) {
            return false;
        }
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(interpolationTicks);
        display.setTransformation(transformation);
        remember(transformation);
        return true;
    }

    /** Applies a bone-rig global transform with the same change-gating. */
    public boolean apply(Display display, BoneRig.Global global) {
        return apply(display, toTransformation(global));
    }

    /** Forgets the last sent transform (next apply always sends). */
    public void reset() {
        hasLast = false;
    }

    /** Builds the Bukkit transformation for a sampled track value. */
    public static Transformation toTransformation(TransformTrack.Value value) {
        return new Transformation(
                new Vector3f((float) value.px(), (float) value.py(), (float) value.pz()),
                BoneRig.toQuaternion(value),
                new Vector3f((float) value.sx(), (float) value.sy(), (float) value.sz()),
                new Quaternionf());
    }

    /** Builds the Bukkit transformation for a composed bone-rig global transform. */
    public static Transformation toTransformation(BoneRig.Global global) {
        return new Transformation(
                new Vector3f(global.position()),
                new Quaternionf(global.rotation()),
                new Vector3f(global.scale()),
                new Quaternionf());
    }

    private boolean changed(Transformation t) {
        if (!hasLast) {
            return true;
        }
        Vector3f p = t.getTranslation();
        Quaternionf r = t.getLeftRotation();
        Vector3f s = t.getScale();
        return Math.abs(last[0] - p.x) > EPSILON || Math.abs(last[1] - p.y) > EPSILON
                || Math.abs(last[2] - p.z) > EPSILON
                || Math.abs(last[3] - r.x) > EPSILON || Math.abs(last[4] - r.y) > EPSILON
                || Math.abs(last[5] - r.z) > EPSILON || Math.abs(last[6] - r.w) > EPSILON
                || Math.abs(last[7] - s.x) > EPSILON || Math.abs(last[8] - s.y) > EPSILON
                || Math.abs(last[9] - s.z) > EPSILON;
    }

    private void remember(Transformation t) {
        Vector3f p = t.getTranslation();
        Quaternionf r = t.getLeftRotation();
        Vector3f s = t.getScale();
        last[0] = p.x;
        last[1] = p.y;
        last[2] = p.z;
        last[3] = r.x;
        last[4] = r.y;
        last[5] = r.z;
        last[6] = r.w;
        last[7] = s.x;
        last[8] = s.y;
        last[9] = s.z;
        hasLast = true;
    }
}
