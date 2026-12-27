package io.github.waldas1981.universalhammer.animation;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;

/** Binary contract shared with the Fabric client's AbilityPayload codec. */
public final class ClientVisualPacket {
    private ClientVisualPacket() {
    }

    public static byte[] encode(EventData data) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(128);
            DataOutputStream output = new DataOutputStream(bytes);
            output.writeLong(data.eventId());
            writeVarInt(output, data.eventType());
            writeVarInt(output, data.abilityId());
            output.writeLong(data.playerId().getMostSignificantBits());
            output.writeLong(data.playerId().getLeastSignificantBits());
            output.writeDouble(data.x());
            output.writeDouble(data.y());
            output.writeDouble(data.z());
            output.writeDouble(data.targetX());
            output.writeDouble(data.targetY());
            output.writeDouble(data.targetZ());
            output.writeFloat(data.yaw());
            output.writeFloat(data.pitch());
            writeVarInt(output, data.durationTicks());
            writeVarInt(output, data.flags());
            output.writeFloat(data.radius());
            output.flush();
            return bytes.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to encode in-memory visual event", exception);
        }
    }

    private static void writeVarInt(DataOutputStream output, int value) throws IOException {
        while ((value & 0xFFFFFF80) != 0) {
            output.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        output.writeByte(value);
    }

    public record EventData(long eventId, int eventType, int abilityId, UUID playerId,
                            double x, double y, double z,
                            double targetX, double targetY, double targetZ,
                            float yaw, float pitch, int durationTicks, int flags, float radius) {
    }
}
