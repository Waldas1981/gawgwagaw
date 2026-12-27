package io.github.waldas1981.universalhammer.resourcepack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResourcePackArchiveTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void extractsFilesAndReturnsFileCount() throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("pack.mcmeta", bytes("{\"pack\":{}}"));
        entries.put("assets/universalhammer/items/universal_hammer.json", bytes("{\"model\":{}}"));
        Path archive = writeZip("pack.zip", entries);
        Path output = temporaryDirectory.resolve("output");

        int count = ResourcePackArchive.extract(archive, output);

        assertEquals(2, count);
        assertArrayEquals(entries.get("pack.mcmeta"), Files.readAllBytes(output.resolve("pack.mcmeta")));
        assertArrayEquals(entries.get("assets/universalhammer/items/universal_hammer.json"),
                Files.readAllBytes(output.resolve("assets/universalhammer/items/universal_hammer.json")));
    }

    @Test
    void rejectsPathTraversal() throws IOException {
        Path archive = writeZip("traversal.zip", Map.of("../outside.txt", bytes("bad")));
        Path output = temporaryDirectory.resolve("output");

        assertThrows(IOException.class, () -> ResourcePackArchive.extract(archive, output));
        assertFalse(Files.exists(temporaryDirectory.resolve("outside.txt")));
    }

    @Test
    void rejectsArchivesOverTheEntryLimit() throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("one.txt", bytes("1"));
        entries.put("two.txt", bytes("2"));
        entries.put("three.txt", bytes("3"));
        Path archive = writeZip("entries.zip", entries);

        assertThrows(IOException.class,
                () -> ResourcePackArchive.extract(archive, temporaryDirectory.resolve("output"), 2, 1024));
    }

    @Test
    void rejectsArchivesOverTheUncompressedSizeLimit() throws IOException {
        Path archive = writeZip("size.zip", Map.of("large.txt", bytes("12345")));

        assertThrows(IOException.class,
                () -> ResourcePackArchive.extract(archive, temporaryDirectory.resolve("output"), 10, 4));
    }

    private Path writeZip(String name, Map<String, byte[]> entries) throws IOException {
        Path archive = temporaryDirectory.resolve(name);
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(archive))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                output.putNextEntry(new ZipEntry(entry.getKey()));
                output.write(entry.getValue());
                output.closeEntry();
            }
        }
        return archive;
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
