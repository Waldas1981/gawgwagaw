package io.github.waldas1981.universalhammer.resourcepack;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Bounded, path-safe extraction for the resource-pack ZIP embedded in the plugin JAR. */
public final class ResourcePackArchive {
    private static final int MAX_ENTRIES = 256;
    private static final long MAX_UNCOMPRESSED_BYTES = 16L * 1024L * 1024L;
    private static final int BUFFER_SIZE = 8192;

    private ResourcePackArchive() {
    }

    /**
     * Extracts regular files and returns the number of files written.
     *
     * @throws IOException if the archive is invalid, too large, or contains an unsafe path
     */
    public static int extract(Path archive, Path destination) throws IOException {
        return extract(archive, destination, MAX_ENTRIES, MAX_UNCOMPRESSED_BYTES);
    }

    static int extract(Path archive, Path destination, int maximumEntries, long maximumBytes) throws IOException {
        if (maximumEntries < 1 || maximumBytes < 0) {
            throw new IllegalArgumentException("Archive limits must be positive");
        }
        Path root = destination.toAbsolutePath().normalize();
        Files.createDirectories(root);
        int fileCount = 0;
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            validateEntries(zip, root, maximumEntries, maximumBytes);
            long copiedBytes = 0;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                Path target = resolveEntry(root, entry.getName());
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                    continue;
                }
                Files.createDirectories(target.getParent());
                if (Files.isSymbolicLink(target)) {
                    throw new IOException("Refusing to overwrite a symbolic link: " + entry.getName());
                }
                try (InputStream input = zip.getInputStream(entry)) {
                    copiedBytes = copyBounded(input, target, copiedBytes, maximumBytes);
                }
                fileCount++;
            }
        }
        return fileCount;
    }

    private static void validateEntries(ZipFile zip, Path root, int maximumEntries, long maximumBytes) throws IOException {
        Set<Path> destinations = new HashSet<>();
        int entryCount = 0;
        long declaredBytes = 0;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            entryCount++;
            if (entryCount > maximumEntries) {
                throw new IOException("Resource pack has more than " + maximumEntries + " entries");
            }
            Path target = resolveEntry(root, entry.getName());
            if (!destinations.add(target)) {
                throw new IOException("Resource pack contains a duplicate path: " + entry.getName());
            }
            if (!entry.isDirectory() && entry.getSize() > 0) {
                long size = entry.getSize();
                if (size > maximumBytes - declaredBytes) {
                    throw new IOException("Resource pack exceeds the uncompressed size limit");
                }
                declaredBytes += size;
            }
        }
    }

    private static Path resolveEntry(Path root, String name) throws IOException {
        if (name.isEmpty() || name.indexOf('\0') >= 0 || name.startsWith("/") || name.startsWith("\\")
                || name.contains("\\")) {
            throw new IOException("Unsafe resource-pack entry: " + name);
        }
        final Path raw;
        try {
            raw = Path.of(name);
        } catch (InvalidPathException exception) {
            throw new IOException("Invalid resource-pack entry: " + name, exception);
        }
        if (raw.isAbsolute()) {
            throw new IOException("Absolute resource-pack entry: " + name);
        }
        for (Path part : raw) {
            if (part.toString().equals("..")) {
                throw new IOException("Resource-pack path traversal: " + name);
            }
        }
        Path relative = raw.normalize();
        if (relative.toString().isEmpty()) {
            throw new IOException("Empty resource-pack entry: " + name);
        }
        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root)) {
            throw new IOException("Resource-pack path escapes its destination: " + name);
        }
        return target;
    }

    private static long copyBounded(InputStream input, Path target, long alreadyCopied, long maximumBytes)
            throws IOException {
        long total = alreadyCopied;
        try (OutputStream output = Files.newOutputStream(target, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (read == 0) {
                    continue;
                }
                if (read > maximumBytes - total) {
                    throw new IOException("Resource pack exceeds the uncompressed size limit");
                }
                output.write(buffer, 0, read);
                total += read;
            }
        }
        return total;
    }
}
