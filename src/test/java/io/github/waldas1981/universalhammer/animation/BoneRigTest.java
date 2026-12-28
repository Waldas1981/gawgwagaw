package io.github.waldas1981.universalhammer.animation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Covers the parent/child composition adapted from RadiantEngine's
 * {@code RigBone.computeTransform} (see THIRD_PARTY.md): child offsets are
 * scaled then rotated by the parent, scales multiply, and rotations
 * accumulate as quaternions.
 */
class BoneRigTest {

    private static TransformTrack.Value v(double px, double py, double pz,
                                          double rx, double ry, double rz, double s) {
        return new TransformTrack.Value(px, py, pz, rx, ry, rz, s, s, s);
    }

    private static TransformTrack.Value at(double px) {
        return v(px, 0, 0, 0, 0, 0, 1);
    }

    @Test
    void rootIsTheLocalValueAsQuaternion() {
        BoneRig.Global root = BoneRig.Global.root(TransformTrack.IDENTITY);
        assertEquals(0.0, root.position().x(), 1.0e-6);
        assertEquals(1.0, root.scale().x(), 1.0e-6);
        assertEquals(1.0, Math.abs(root.rotation().w()), 1.0e-6);
    }

    @Test
    void parentRotationRotatesChildOffset() {
        // +90 degrees about Y maps +X to -Z (right-handed, as in JOML).
        BoneRig.Global parent = BoneRig.compose(null, v(0, 0, 0, 0, 90, 0, 1));
        BoneRig.Global child = BoneRig.compose(parent, at(1));
        assertEquals(0.0, child.position().x(), 1.0e-5);
        assertEquals(0.0, child.position().y(), 1.0e-5);
        assertEquals(-1.0, child.position().z(), 1.0e-5);
    }

    @Test
    void parentScaleScalesOffsetAndMultipliesScale() {
        BoneRig.Global parent = BoneRig.compose(null, v(0, 0, 0, 0, 0, 0, 2));
        BoneRig.Global child = BoneRig.compose(parent, v(1, 0, 0, 0, 0, 0, 0.5));
        assertEquals(2.0, child.position().x(), 1.0e-6);
        assertEquals(1.0, child.scale().x(), 1.0e-6); // 2 * 0.5
    }

    @Test
    void rotationsAccumulateAsQuaternions() {
        BoneRig.Global parent = BoneRig.compose(null, v(0, 0, 0, 90, 0, 0, 1));
        BoneRig.Global child = BoneRig.compose(parent, v(0, 0, 0, 90, 0, 0, 1));
        // 90 + 90 degrees about X is a half-turn: quaternion (1,0,0,0).
        assertEquals(1.0, Math.abs(child.rotation().x()), 1.0e-5);
        assertEquals(0.0, Math.abs(child.rotation().w()), 1.0e-5);
    }

    @Test
    void threeLevelChainFoldsOffsetsDownTheHierarchy() {
        BoneRig.Global root = BoneRig.compose(null, v(0, 0, 0, 0, 90, 0, 1));
        BoneRig.Global mid = BoneRig.compose(root, v(1, 0, 0, 0, 90, 0, 1));
        BoneRig.Global leaf = BoneRig.compose(mid, at(1));
        // mid: offset (1,0,0) rotated +90Y -> (0,0,-1), rotation now 180Y.
        assertEquals(0.0, mid.position().x(), 1.0e-5);
        assertEquals(-1.0, mid.position().z(), 1.0e-5);
        // leaf: offset (1,0,0) rotated 180Y -> (-1,0,0); total (-1,0,-1).
        assertEquals(-1.0, leaf.position().x(), 1.0e-5);
        assertEquals(-1.0, leaf.position().z(), 1.0e-5);
    }

    @Test
    void compositionDoesNotMutateParent() {
        BoneRig.Global parent = BoneRig.compose(null, v(1, 2, 3, 0, 90, 0, 2));
        BoneRig.compose(parent, at(1));
        assertEquals(1.0, parent.position().x(), 1.0e-6);
        assertEquals(2.0, parent.scale().x(), 1.0e-6);
    }
}
