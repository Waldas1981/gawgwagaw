package io.github.waldas1981.universalhammer.fabric;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AbilityPayloadTest {
    @Test
    void decodesThePaperPluginMessageFixture() {
        // Generated independently from ClientVisualPacket's DataOutputStream layout.
        byte[] paperBytes = HexFormat.of().parseHex(
                "010203040506070801ffffffff0f00112233445566778899"
                + "aabbccddeeff3ff40000000000004050000000000000c00c"
                + "00000000000040100000000000004050400000000000c000"
                + "00000000000042b40000c1700000180340900000");
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(paperBytes));
        try {
            AbilityPayload payload = AbilityPayload.CODEC.decode(buffer);
            assertEquals(0x0102030405060708L, payload.eventId());
            assertEquals(AbilityPayload.EVENT_ABILITY, payload.eventType());
            assertEquals(-1, payload.abilityId());
            assertEquals(UUID.fromString("00112233-4455-6677-8899-aabbccddeeff"), payload.playerId());
            assertEquals(1.25, payload.x());
            assertEquals(64.0, payload.y());
            assertEquals(-3.5, payload.z());
            assertEquals(4.0, payload.targetX());
            assertEquals(65.0, payload.targetY());
            assertEquals(-2.0, payload.targetZ());
            assertEquals(90.0f, payload.yaw());
            assertEquals(-15.0f, payload.pitch());
            assertEquals(24, payload.durationTicks());
            assertEquals(3, payload.flags());
            assertEquals(4.5f, payload.radius());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
