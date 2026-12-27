package io.github.waldas1981.universalhammer.fabric.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.waldas1981.universalhammer.fabric.AbilityPayload;
import io.github.waldas1981.universalhammer.fabric.UniversalHammerMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.util.UUID;

/** Client entry point for payload reception and GLB-derived world visuals. */
public final class UniversalHammerClient implements ClientModInitializer {
    private static final double MAX_RENDER_DISTANCE_SQUARED = 96.0 * 96.0;

    private final VisualEffects effects = new VisualEffects();
    private HammerRenderer renderer;

    @Override
    public void onInitializeClient() {
        try {
            renderer = new HammerRenderer(HammerMesh.load());
        } catch (IOException | RuntimeException exception) {
            UniversalHammerMod.LOGGER.error("Universal Hammer mesh unavailable; using plugin/resource-pack visuals", exception);
        }

        ClientPlayNetworking.registerGlobalReceiver(AbilityPayload.TYPE,
                (payload, context) -> effects.onPayload(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> effects.clear());
        LevelRenderEvents.COLLECT_SUBMITS.register(this::render);
    }

    private void render(LevelRenderContext context) {
        if (renderer == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            effects.clear();
            return;
        }
        Vec3 camera = context.levelState().cameraRenderState.pos;
        PoseStack poseStack = context.poseStack();
        for (VisualEffects.VisualState state : effects.states()) {
            renderState(state, context, minecraft, camera, poseStack);
        }
        long now = System.nanoTime();
        for (VisualEffects.Effect effect : effects.effects()) {
            renderEffect(effect, context, minecraft, camera, poseStack, now);
        }
    }

    private void renderState(VisualEffects.VisualState state, LevelRenderContext context,
                             Minecraft minecraft, Vec3 camera, PoseStack poseStack) {
        AbilityPayload payload = state.payload();
        Player player = findPlayer(minecraft, payload.playerId());
        Vec3 position = player == null
                ? new Vec3(payload.x(), payload.y(), payload.z())
                : new Vec3(player.getX(), player.getY(), player.getZ());
        float yaw = player == null ? payload.yaw() : player.getYRot();
        float pitch = player == null ? payload.pitch() : player.getXRot();
        float scale = 1.0f;

        // In first person, place the model just in front of the camera instead
        // of at the player's feet. Third-person and other players use the feet.
        if (player == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) {
            position = camera.add(player.getLookAngle().scale(0.65)).add(0.0, -0.28, 0.0);
            scale = 0.62f;
        }
        if (!near(camera, position)) {
            return;
        }
        renderer.render(poseStack, context.submitNodeCollector(), camera, position, yaw, pitch, scale,
                HammerMesh.appearance(payload.flags()), 0.0f, 0.0f);
    }

    private void renderEffect(VisualEffects.Effect effect, LevelRenderContext context,
                              Minecraft minecraft, Vec3 camera, PoseStack poseStack, long now) {
        AbilityPayload payload = effect.payload();
        float progress = effect.progress(now);
        Vec3 origin = new Vec3(payload.x(), payload.y(), payload.z());
        Vec3 target = new Vec3(payload.targetX(), payload.targetY(), payload.targetZ());
        Player player = findPlayer(minecraft, payload.playerId());
        if (player != null) {
            origin = new Vec3(player.getX(), player.getY(), player.getZ());
        }
        Vec3 position = target;
        float yaw = payload.yaw();
        float pitch = payload.pitch();
        float scale = 1.0f;
        float spin = progress * 360.0f;
        float tilt = (float) Math.sin(progress * Math.PI) * 18.0f;

        switch (payload.eventType()) {
            case AbilityPayload.EVENT_SWING, AbilityPayload.EVENT_EQUIP, AbilityPayload.EVENT_CHARGE -> {
                position = origin.add(player == null ? new Vec3(0.0, 1.2, 0.0) : player.getLookAngle().scale(0.65));
                scale = 0.72f + 0.12f * (float) Math.sin(progress * Math.PI);
                spin = progress * (payload.eventType() == AbilityPayload.EVENT_CHARGE ? 720.0f : 360.0f);
            }
            case AbilityPayload.EVENT_IMPACT -> {
                position = target;
                scale = 1.0f + 0.45f * (float) Math.sin(progress * Math.PI);
                spin = 90.0f * progress;
            }
            case AbilityPayload.EVENT_ABILITY -> {
                position = abilityPosition(payload, origin, target, progress);
                scale = abilityScale(payload.abilityId(), progress);
                spin = abilitySpin(payload.abilityId(), progress);
                tilt = abilityTilt(payload.abilityId(), progress);
            }
            default -> {
                return;
            }
        }
        if (!near(camera, position)) {
            return;
        }
        renderer.render(poseStack, context.submitNodeCollector(), camera, position, yaw, pitch, scale,
                HammerMesh.appearance(payload.flags()), spin, tilt);
    }

    private static Vec3 abilityPosition(AbilityPayload payload, Vec3 origin, Vec3 target, float progress) {
        return switch (payload.abilityId()) {
            case 2 -> target.add(0.0, (1.0 - progress) * 6.0, 0.0); // Thunderfall
            case 5 -> target.add(0.0, (1.0 - progress) * 9.0, 0.0); // Meteor Descent
            case 6 -> { // Cyclone Smash
                double angle = progress * Math.PI * 4.0;
                double radius = Math.max(0.5, payload.radius() * 0.45);
                yield origin.add(Math.cos(angle) * radius, 0.8, Math.sin(angle) * radius);
            }
            case 8 -> origin.add(0.0, 1.0 + progress * 0.5, 0.0); // Overcharge
            default -> target;
        };
    }

    private static float abilityScale(int ability, float progress) {
        float pulse = (float) Math.sin(progress * Math.PI);
        return switch (ability) {
            case 4 -> 1.6f - progress * 1.1f; // Void Collapse
            case 9 -> 1.35f + pulse * 0.65f; // Worldbreaker
            case 7 -> 1.0f + pulse * 0.35f; // Dimensional Rift
            default -> 1.0f + pulse * 0.18f;
        };
    }

    private static float abilitySpin(int ability, float progress) {
        return switch (ability) {
            case 1, 4, 7 -> progress * 540.0f;
            case 6 -> progress * 1080.0f;
            case 9 -> progress * 720.0f;
            default -> progress * 240.0f;
        };
    }

    private static float abilityTilt(int ability, float progress) {
        float wave = (float) Math.sin(progress * Math.PI);
        return switch (ability) {
            case 3, 9 -> wave * 65.0f;
            case 4 -> -wave * 35.0f;
            default -> wave * 18.0f;
        };
    }

    private static Player findPlayer(Minecraft minecraft, UUID id) {
        for (Player player : minecraft.level.players()) {
            if (player.getUUID().equals(id)) {
                return player;
            }
        }
        return null;
    }

    private static boolean near(Vec3 camera, Vec3 position) {
        double x = position.x - camera.x;
        double y = position.y - camera.y;
        double z = position.z - camera.z;
        return x * x + y * y + z * z <= MAX_RENDER_DISTANCE_SQUARED;
    }
}
