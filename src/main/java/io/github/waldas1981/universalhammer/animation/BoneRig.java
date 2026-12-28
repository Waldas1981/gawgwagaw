package io.github.waldas1981.universalhammer.animation;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Composes parent/child bone transforms into global transforms, following
 * RadiantEngine's {@code model/bone/RigBone.computeTransform} (by Privalo21,
 * MIT — see {@code THIRD_PARTY.md}):
 *
 * <pre>
 * globalScale    = parentScale * localScale                    (component-wise)
 * globalPosition = parentPosition + parentRotation * (localPosition * parentScale)
 * globalRotation = parentRotation * localRotation              (quaternion product)
 * </pre>
 *
 * <p>This is the composition every hierarchy-based Minecraft animation
 * system converges on (RadiantEngine, BetterModel, AnimatedJava, and
 * ModelEngine all parent bones this way): a child's offset is scaled by its
 * parent, rotated by its parent, then translated by its parent, and
 * rotations accumulate as quaternions rather than Euler angles. It lets one
 * {@link TransformTrack} per bone drive a multi-part display rig: sample
 * each bone's track, fold the results down the parent chain with
 * {@link #compose}, and hand each {@link Global} to
 * {@link DisplaySpring#toTransformation(BoneRig.Global)}.
 *
 * <p>{@link Global} vectors are freshly allocated by every composition call
 * and owned by the returned record; treat them as read-only.
 */
public final class BoneRig {

    private BoneRig() {
    }

    /** A fully composed bone transform in parent (or world) space. */
    public record Global(Vector3f position, Quaternionf rotation, Vector3f scale) {

        /** The global transform of a root bone (no parent). */
        public static Global root(TransformTrack.Value local) {
            return compose(null, local);
        }
    }

    /**
     * Composes {@code local} under {@code parent} (or as a root when
     * {@code parent} is {@code null}) using the RadiantEngine/RigBone rules
     * described above.
     */
    public static Global compose(Global parent, TransformTrack.Value local) {
        Vector3f localPosition = new Vector3f(
                (float) local.px(), (float) local.py(), (float) local.pz());
        Vector3f localScale = new Vector3f(
                (float) local.sx(), (float) local.sy(), (float) local.sz());
        Quaternionf localRotation = toQuaternion(local);
        if (parent == null) {
            return new Global(localPosition, localRotation, localScale);
        }
        Vector3f scale = new Vector3f(parent.scale()).mul(localScale);
        Vector3f offset = new Vector3f(localPosition).mul(parent.scale());
        parent.rotation().transform(offset);
        Vector3f position = new Vector3f(parent.position()).add(offset);
        Quaternionf rotation = new Quaternionf(parent.rotation()).mul(localRotation);
        return new Global(position, rotation, scale);
    }

    /** XYZ-Euler degrees to a left-rotation quaternion (shared with {@link DisplaySpring}). */
    public static Quaternionf toQuaternion(TransformTrack.Value value) {
        return new Quaternionf()
                .rotateX((float) Math.toRadians(value.rx()))
                .rotateY((float) Math.toRadians(value.ry()))
                .rotateZ((float) Math.toRadians(value.rz()));
    }
}
