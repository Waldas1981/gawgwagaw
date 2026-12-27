package io.github.waldas1981.universalhammer.animation;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientVisualPacketTest {
    @Test
    void encodingMatchesFabricPayloadLayout() throws IOException {
        UUID id = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff");
        ClientVisualPacket.EventData data = new ClientVisualPacket.EventData(
                0x0102030405060708L, 1, -1, id,
                1.25, 64.0, -3.5, 4.0, 65.0, -2.0,
                90.0f, -15.0f, 24, 3, 4.5f);

        byte[] encoded = ClientVisualPacket.encode(data);
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(encoded));
        assertEquals(data.eventId(), input.readLong());
        assertEquals(1, readVarInt(input));
        assertEquals(-1, readVarInt(input));
        assertEquals(id.getMostSignificantBits(), input.readLong());
        assertEquals(id.getLeastSignificantBits(), input.readLong());
        assertEquals(data.x(), input.readDouble());
        assertEquals(data.y(), input.readDouble());
        assertEquals(data.z(), input.readDouble());
        assertEquals(data.targetX(), input.readDouble());
        assertEquals(data.targetY(), input.readDouble());
        assertEquals(data.targetZ(), input.readDouble());
        assertEquals(data.yaw(), input.readFloat());
        assertEquals(data.pitch(), input.readFloat());
        assertEquals(24, readVarInt(input));
        assertEquals(3, readVarInt(input));
        assertEquals(data.radius(), input.readFloat());
        assertEquals(0, input.available());
    }

    private static int readVarInt(DataInputStream input) throws IOException {
        int value = 0;
        for (int shift = 0; shift <= 28; shift += 7) {
            int next = input.readUnsignedByte();
            value |= (next & 0x7F) << shift;
            if ((next & 0x80) == 0) {
                return value;
            }
        }
        throw new IOException("VarInt is too long");
    }
}
