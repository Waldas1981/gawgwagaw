package io.github.waldas1981.universalhammer.fabric.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.waldas1981.universalhammer.fabric.UniversalHammerMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Submits the generated GLB triangles using Minecraft 26.3's render pipeline. */
public final class HammerRenderer {
    private static final int FULL_BRIGHT = 0x00F000F0;
    private static final float MODEL_HEIGHT = 1.35f;

    private final HammerMesh mesh;

    public HammerRenderer(HammerMesh mesh) {
        this.mesh = mesh;
    }

    public void render(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera, Vec3 position,
                       float yaw, float pitch, float scale, int appearance, float spin, float tilt) {
        float normalization = MODEL_HEIGHT / mesh.bounds().height();
        float finalScale = normalization * Math.max(0.01f, scale);
        poseStack.pushPose();
        poseStack.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
        poseStack.rotate(Axis.YP, (float) Math.toRadians(yaw + spin));
        poseStack.rotate(Axis.XP, (float) Math.toRadians(-pitch + tilt));
        poseStack.scale(finalScale, finalScale, finalScale);
        poseStack.translate(-mesh.bounds().centerX(), -mesh.bounds().min()[1], -mesh.bounds().centerZ());

        for (HammerMesh.Primitive primitive : mesh.primitives()) {
            if (primitive.material() < 0 || primitive.material() >= mesh.materials().size()) {
                continue;
            }
            HammerMesh.Material material = mesh.materials().get(primitive.material());
            String textureName = HammerMesh.textureName(material.texture(), appearance);
            Identifier texture = UniversalHammerMod.id("textures/entity/" + textureName);
            RenderType renderType = RenderTypes.entityCutout(texture);
            collector.submitCustomGeometry(poseStack, renderType,
                    (pose, consumer) -> drawPrimitive(primitive, material, pose, consumer));
        }
        poseStack.popPose();
    }

    private static void drawPrimitive(HammerMesh.Primitive primitive, HammerMesh.Material material,
                                      PoseStack.Pose pose, VertexConsumer consumer) {
        int[] indices = primitive.indices();
        for (int offset = 0; offset + 2 < indices.length; offset += 3) {
            HammerMesh.Vertex a = primitive.vertices().get(indices[offset]);
            HammerMesh.Vertex b = primitive.vertices().get(indices[offset + 1]);
            HammerMesh.Vertex c = primitive.vertices().get(indices[offset + 2]);
            // entityCutout consumes quads. A repeated fourth vertex preserves the
            // original triangle while adding only a degenerate second triangle.
            quad(pose, consumer, a, b, c, c, material);
            if (material.doubleSided()) {
                quad(pose, consumer, a, c, b, b, material);
            }
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer,
                             HammerMesh.Vertex a, HammerMesh.Vertex b,
                             HammerMesh.Vertex c, HammerMesh.Vertex d,
                             HammerMesh.Material material) {
        vertex(pose, consumer, a, material);
        vertex(pose, consumer, b, material);
        vertex(pose, consumer, c, material);
        vertex(pose, consumer, d, material);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer,
                               HammerMesh.Vertex vertex, HammerMesh.Material material) {
        float[] color = material.color();
        consumer.addVertex(pose, vertex.x(), vertex.y(), vertex.z())
                .setColor(clamp(color[0]), clamp(color[1]), clamp(color[2]), clamp(color[3]))
                .setUv(vertex.u(), vertex.v())
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, vertex.nx(), vertex.ny(), vertex.nz());
    }

    private static float clamp(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }
}
