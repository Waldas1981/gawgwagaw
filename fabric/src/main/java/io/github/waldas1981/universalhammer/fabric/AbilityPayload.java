package io.github.waldas1981.universalhammer.fabric;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/**
 * Server-to-client visual event for the Paper plugin bridge.
 *
 * <p>The binary layout is deliberately shared with the small encoder in the
 * Paper plugin. It contains no model data and no executable content. Keep the
 * event and flag values in sync with ClientVisualService.</p>
 */
public record AbilityPayload(
        long eventId,
        int eventType,
        int abilityId,
        UUID playerId,
        double x, double y, double z,
        double targetX, double targetY, double targetZ,
        float yaw, float pitch,
        int durationTicks,
        int flags,
        float radius
) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<AbilityPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("universalhammer", "ability"));

    public static final int EVENT_STATE = 0;
    public static final int EVENT_ABILITY = 1;
    public static final int EVENT_SWING = 2;
    public static final int EVENT_EQUIP = 3;
    public static final int EVENT_CHARGE = 4;
    public static final int EVENT_IMPACT = 5;
    public static final int EVENT_REMOVE = 6;

    public static final int FLAG_OPERATOR = 1;
    public static final int FLAG_OVERCHARGED = 2;
    public static final int FLAG_HIDDEN = 4;

    public static final StreamCodec<FriendlyByteBuf, AbilityPayload> CODEC =
            StreamCodec.ofMember(AbilityPayload::write, AbilityPayload::read);

    private static AbilityPayload read(FriendlyByteBuf buf) {
        long eventId = buf.readLong();
        int eventType = buf.readVarInt();
        int abilityId = buf.readVarInt();
        UUID playerId = new UUID(buf.readLong(), buf.readLong());
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        double targetX = buf.readDouble();
        double targetY = buf.readDouble();
        double targetZ = buf.readDouble();
        float yaw = buf.readFloat();
        float pitch = buf.readFloat();
        int durationTicks = buf.readVarInt();
        int flags = buf.readVarInt();
        float radius = buf.readFloat();
        return new AbilityPayload(eventId, eventType, abilityId, playerId,
                x, y, z, targetX, targetY, targetZ, yaw, pitch,
                durationTicks, flags, radius);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeLong(eventId);
        buf.writeVarInt(eventType);
        buf.writeVarInt(abilityId);
        buf.writeLong(playerId.getMostSignificantBits());
        buf.writeLong(playerId.getLeastSignificantBits());
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeDouble(targetX);
        buf.writeDouble(targetY);
        buf.writeDouble(targetZ);
        buf.writeFloat(yaw);
        buf.writeFloat(pitch);
        buf.writeVarInt(durationTicks);
        buf.writeVarInt(flags);
        buf.writeFloat(radius);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
