package io.github.waldas1981.universalhammer.resourcepack;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.waldas1981.universalhammer.config.HammerConfig;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;

/**
 * Owns the resource pack embedded in the plugin JAR. The pack is exported to
 * the data folder on startup/reload, optionally hosted from a small built-in
 * HTTP server on this machine, and offered to players on join. Delivery
 * resolution order:
 *
 * <ol>
 *   <li>an explicitly configured {@code resource-pack.url};</li>
 *   <li>the built-in local host ({@code resource-pack.host-local-pack}).</li>
 * </ol>
 *
 * <p>The HTTP handler only reads the exported ZIP file; it never touches the
 * Bukkit API, so it is safe on its own worker threads.</p>
 */
public final class ResourcePackService {
    private static final String EMBEDDED_PACK = "UniversalHammer-resource-pack.zip";
    private static final String PACK_URL_PATH = "/" + EMBEDDED_PACK;
    private static final List<String> REQUIRED_FILES = List.of(
            "pack.mcmeta",
            "assets/universalhammer/items/universal_hammer.json",
            "assets/universalhammer/items/universal_hammer_overcharged.json",
            "assets/universalhammer/items/universal_hammer_admin.json",
            "assets/universalhammer/models/item/universal_hammer.json",
            "assets/universalhammer/models/item/universal_hammer_overcharged.json",
            "assets/universalhammer/models/item/universal_hammer_admin.json",
            "assets/universalhammer/textures/item/universal_hammer.png",
            "assets/universalhammer/textures/item/universal_hammer_overcharged.png",
            "assets/universalhammer/textures/item/universal_hammer_admin.png",
            "assets/universalhammer/sounds.json",
            "assets/universalhammer/sounds/swing.ogg",
            "assets/universalhammer/sounds/charge.ogg",
            "assets/universalhammer/sounds/impact.ogg",
            "assets/universalhammer/sounds/storm.ogg",
            "assets/universalhammer/sounds/ultimate.ogg",
            "assets/universalhammer/sounds/transform.ogg",
            "assets/universalhammer/sounds/cooldown.ogg");

    private final JavaPlugin plugin;
    private final HammerConfig config;
    private HttpServer httpServer;
    private ExecutorService httpExecutor;
    private String cachedSha1;
    private boolean warnedMissingArchive;
    private boolean warnedMissingHost;
    private boolean warnedNoDelivery;
    private boolean warnedBindFailed;

    public ResourcePackService(JavaPlugin plugin, HammerConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    /** Copies the embedded ZIP and unpacks it without relying on external pack files. */
    public void export() {
        if (!config.resourcePackEnabled() || !config.autoExportResourcePack()) {
            return;
        }
        Path dataFolder = plugin.getDataFolder().toPath();
        Path archive = dataFolder.resolve(EMBEDDED_PACK);
        Path root = dataFolder.resolve("resource-pack");
        try {
            Files.createDirectories(dataFolder);
            try (InputStream input = plugin.getResource(EMBEDDED_PACK)) {
                if (input == null) {
                    throw new IOException("Missing embedded resource: " + EMBEDDED_PACK);
                }
                Files.copy(input, archive, StandardCopyOption.REPLACE_EXISTING);
            }
            cachedSha1 = null;
            int fileCount = ResourcePackArchive.extract(archive, root);
            for (String relative : REQUIRED_FILES) {
                if (!Files.isRegularFile(root.resolve(relative))) {
                    throw new IOException("Embedded resource pack is missing " + relative);
                }
            }
            plugin.getLogger().info("Universal Hammer resource pack exported from " + EMBEDDED_PACK
                    + " (" + fileCount + " files) to " + root);
            prepareHost();
        } catch (IOException | RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not export embedded resource pack " + EMBEDDED_PACK, exception);
        }
    }

    /**
     * Offers the pack to a joining player. An external {@code resource-pack.url}
     * wins; otherwise the built-in local host is used. When no SHA-1 is
     * configured it is computed from the exact embedded ZIP being served.
     */
    public void send(Player player) {
        if (player == null || !config.resourcePackEnabled() || !config.sendResourcePackOnJoin()) {
            return;
        }
        String url = config.resourcePackUrl();
        String hash = config.resourcePackSha1();
        if (url.isEmpty()) {
            if (!config.hostLocalResourcePack()) {
                warnNoDeliveryOnce();
                return;
            }
            if (!prepareHost()) {
                return;
            }
            url = packUrl(resolvePublicHost(player), httpServer.getAddress().getPort());
            if (hash.isEmpty()) {
                hash = packSha1();
            }
        } else if (hash.isEmpty()) {
            // An external URL is assumed to serve this exact embedded pack.
            hash = packSha1();
        }
        try {
            player.setResourcePack(url, hash, config.resourcePackRequired());
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not request resource pack for " + player.getName(), exception);
        }
    }

    /** Re-offers the pack to everyone already online (plugin enable/reload). */
    public void sendToOnlinePlayers() {
        for (Player online : Bukkit.getOnlinePlayers()) {
            send(online);
        }
    }

    /** Stops the built-in HTTP host. Called during plugin shutdown. */
    public void close() {
        if (httpServer != null) {
            httpServer.stop(0);
            httpServer = null;
        }
        if (httpExecutor != null) {
            httpExecutor.shutdownNow();
            httpExecutor = null;
        }
    }

    public File archive() {
        return archivePath().toFile();
    }

    public File directory() {
        return new File(plugin.getDataFolder(), "resource-pack");
    }

    private Path archivePath() {
        return plugin.getDataFolder().toPath().resolve(EMBEDDED_PACK);
    }

    private boolean ensureArchive() {
        if (Files.isRegularFile(archivePath())) {
            return true;
        }
        export();
        return Files.isRegularFile(archivePath());
    }

    /**
     * Starts the built-in HTTP host when local delivery applies. Idempotent:
     * safe to call from export (startup/reload) and from the join path.
     */
    private boolean prepareHost() {
        if (httpServer != null) {
            return true;
        }
        if (!config.resourcePackEnabled() || !config.sendResourcePackOnJoin()
                || !config.hostLocalResourcePack() || !config.resourcePackUrl().isEmpty()) {
            return false;
        }
        if (!ensureArchive()) {
            warnMissingArchiveOnce();
            return false;
        }
        return startHost();
    }

    private boolean startHost() {
        int port = resolveHostPort(config.resourcePackHostPort(), Bukkit.getServer().getPort());
        try {
            httpServer = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        } catch (IOException exception) {
            httpServer = null;
            if (!warnedBindFailed) {
                warnedBindFailed = true;
                plugin.getLogger().warning("Could not start the built-in resource-pack host on port " + port
                        + ": " + exception.getMessage()
                        + ". Choose a free resource-pack.host-port or set resource-pack.url.");
            }
            return false;
        }
        httpExecutor = Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "UniversalHammer-PackHost");
            thread.setDaemon(true);
            return thread;
        });
        httpServer.setExecutor(httpExecutor);
        httpServer.createContext(PACK_URL_PATH, this::servePack);
        httpServer.createContext("/", exchange -> respondText(exchange, 404,
                "Universal Hammer resource pack host. The pack is available at " + PACK_URL_PATH + ".\n"));
        httpServer.start();
        int actualPort = httpServer.getAddress().getPort();
        plugin.getLogger().info("Hosting Universal Hammer resource pack at "
                + packUrl(resolvePublicHost(), actualPort) + " (SHA-1 " + packSha1() + ")");
        return true;
    }

    private void servePack(HttpExchange exchange) throws IOException {
        Path archive = archivePath();
        if (!Files.isRegularFile(archive)) {
            respondText(exchange, 404, "Resource pack not available.\n");
            return;
        }
        // Read per request so /hammer reload (which re-exports the ZIP) takes
        // effect without restarting the host. The file is small (~90 KiB).
        byte[] bytes = Files.readAllBytes(archive);
        exchange.getResponseHeaders().set("Content-Type", "application/zip");
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void respondText(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private String resolvePublicHost() {
        return resolvePublicHost(null);
    }

    /**
     * Host name/IP clients should use to reach the built-in pack host:
     * configured {@code public-host}, then {@code server-ip}, then — for
     * same-machine and LAN players — an address derived from the player's
     * own connection (loopback stays 127.0.0.1; a private/LAN address is
     * matched against this machine's network interfaces so another device
     * on the LAN is handed the server's LAN IP instead of 127.0.0.1).
     * Internet players cannot be auto-detected this way; they fall back to
     * 127.0.0.1 with a warning unless {@code public-host} is set.
     */
    private String resolvePublicHost(Player player) {
        String configured = config.resourcePackPublicHost().trim();
        if (!configured.isEmpty()) {
            return configured;
        }
        String serverIp = Bukkit.getServer().getIp();
        if (serverIp != null && !serverIp.isBlank()) {
            return serverIp.trim();
        }
        InetAddress remote = player == null ? null : player.getAddress() == null ? null : player.getAddress().getAddress();
        if (remote != null && remote.isLoopbackAddress()) {
            return "127.0.0.1";
        }
        if (remote instanceof Inet4Address && remote.isSiteLocalAddress()) {
            String lanHost = pickLanHost(remote.getAddress(), localIpv4Addresses());
            if (!lanHost.isEmpty()) {
                return lanHost;
            }
        }
        if (!warnedMissingHost) {
            warnedMissingHost = true;
            plugin.getLogger().warning("Could not auto-detect a reachable host for the resource pack "
                    + "(resource-pack.public-host and server-ip are unset and no LAN address matched); "
                    + "clients will be given 127.0.0.1. Set resource-pack.public-host to your server's "
                    + "public IP/domain if players connect remotely.");
        }
        return "127.0.0.1";
    }

    /** This machine's non-loopback IPv4 interface addresses, as raw 4-byte arrays. */
    private static List<byte[]> localIpv4Addresses() {
        List<byte[]> addresses = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface network = interfaces.nextElement();
                if (!network.isUp() || network.isLoopback()) {
                    continue;
                }
                Enumeration<InetAddress> interfaceAddresses = network.getInetAddresses();
                while (interfaceAddresses.hasMoreElements()) {
                    InetAddress address = interfaceAddresses.nextElement();
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                        addresses.add(address.getAddress());
                    }
                }
            }
        } catch (SocketException exception) {
            // Auto-detection is a nicety; the caller falls back to 127.0.0.1.
        }
        return addresses;
    }

    /**
     * Picks the local IPv4 address sharing the longest subnet prefix with
     * {@code remote} (at least the first two octets). Returns "" when no
     * local address is on the same network. Pure and unit-testable.
     */
    static String pickLanHost(byte[] remote, List<byte[]> locals) {
        if (remote == null || remote.length != 4 || locals == null) {
            return "";
        }
        byte[] best = null;
        int bestMatch = 1;
        for (byte[] local : locals) {
            if (local == null || local.length != 4) {
                continue;
            }
            int match = 0;
            while (match < 4 && local[match] == remote[match]) {
                match++;
            }
            if (match > bestMatch) {
                bestMatch = match;
                best = local;
            }
        }
        return best == null ? "" : ipv4String(best);
    }

    private static String ipv4String(byte[] address) {
        return (address[0] & 0xFF) + "." + (address[1] & 0xFF) + "." + (address[2] & 0xFF) + "." + (address[3] & 0xFF);
    }

    private String packSha1() {
        if (cachedSha1 != null) {
            return cachedSha1;
        }
        Path archive = archivePath();
        if (Files.isRegularFile(archive)) {
            try {
                cachedSha1 = sha1Hex(archive);
            } catch (IOException exception) {
                plugin.getLogger().log(Level.WARNING, "Could not hash the embedded resource pack", exception);
            }
        }
        return cachedSha1 == null ? "" : cachedSha1;
    }

    private void warnMissingArchiveOnce() {
        if (!warnedMissingArchive) {
            warnedMissingArchive = true;
            plugin.getLogger().warning("The embedded resource pack ZIP is missing and could not be re-exported; "
                    + "enable resource-pack.auto-export so the pack can be hosted and sent on join.");
        }
    }

    private void warnNoDeliveryOnce() {
        if (!warnedNoDelivery) {
            warnedNoDelivery = true;
            plugin.getLogger().warning("resource-pack.send-on-join is enabled but neither resource-pack.url "
                    + "nor resource-pack.host-local-pack is configured; set one of them or install the pack manually.");
        }
    }

    /** Lowercase hex SHA-1 of a file, streamed. */
    static String sha1Hex(Path file) throws IOException {
        MessageDigest digest = newSha1();
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /** Configured port wins; otherwise the Minecraft port + 1 (clamped). */
    static int resolveHostPort(int configuredPort, int serverPort) {
        if (configuredPort > 0) {
            return configuredPort;
        }
        return Math.min(65535, Math.max(1, serverPort + 1));
    }

    /** Builds the client download URL, bracketing IPv6 literals. */
    static String packUrl(String host, int port) {
        String safeHost = host.contains(":") && !host.startsWith("[") ? "[" + host + "]" : host;
        return "http://" + safeHost + ":" + port + PACK_URL_PATH;
    }

    private static MessageDigest newSha1() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-1 digest is unavailable", exception);
        }
    }
}
