package io.github.waldas1981.universalhammer.resourcepack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResourcePackServiceTest {
    @TempDir
    private Path tempDir;

    @Test
    void sha1HexMatchesKnownVectors() throws Exception {
        Path abc = tempDir.resolve("abc.bin");
        Files.write(abc, "abc".getBytes(StandardCharsets.UTF_8));
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", ResourcePackService.sha1Hex(abc));

        Path empty = tempDir.resolve("empty.bin");
        Files.write(empty, new byte[0]);
        assertEquals("da39a3ee5e6b4b0d3255bfef95601890afd80709", ResourcePackService.sha1Hex(empty));
    }

    @Test
    void hostPortDefaultsToServerPortPlusOne() {
        assertEquals(25566, ResourcePackService.resolveHostPort(0, 25565));
        assertEquals(8123, ResourcePackService.resolveHostPort(8123, 25565));
        assertEquals(65535, ResourcePackService.resolveHostPort(0, 65535));
    }

    @Test
    void packUrlBracketsIpv6Hosts() {
        assertEquals("http://play.example.com:25566/UniversalHammer-resource-pack.zip",
                ResourcePackService.packUrl("play.example.com", 25566));
        assertEquals("http://[2001:db8::1]:25566/UniversalHammer-resource-pack.zip",
                ResourcePackService.packUrl("2001:db8::1", 25566));
    }
}
