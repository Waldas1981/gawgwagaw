package io.github.waldas1981.universalhammer.resourcepack;

import io.github.waldas1981.universalhammer.config.HammerConfig;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.logging.Level;

/** Exports the resource-pack ZIP embedded in the plugin JAR for manual client installation. */
public final class ResourcePackService {
    private static final String EMBEDDED_PACK = "UniversalHammer-resource-pack.zip";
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
    private boolean warnedMissingUrl;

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
            int fileCount = ResourcePackArchive.extract(archive, root);
            for (String relative : REQUIRED_FILES) {
                if (!Files.isRegularFile(root.resolve(relative))) {
                    throw new IOException("Embedded resource pack is missing " + relative);
                }
            }
            plugin.getLogger().info("Universal Hammer resource pack exported from " + EMBEDDED_PACK
                    + " (" + fileCount + " files) to " + root);
        } catch (IOException | RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not export embedded resource pack " + EMBEDDED_PACK, exception);
        }
    }

    /** Sends an explicitly configured HTTPS pack; an embedded local ZIP is not a client download URL. */
    public void send(Player player) {
        if (!config.resourcePackEnabled() || !config.sendResourcePackOnJoin()) {
            return;
        }
        String url = config.resourcePackUrl();
        if (url.isEmpty()) {
            if (!warnedMissingUrl) {
                plugin.getLogger().warning("resource-pack.send-on-join is enabled but resource-pack.url is empty or invalid");
                warnedMissingUrl = true;
            }
            return;
        }
        try {
            player.setResourcePack(url, config.resourcePackSha1(), config.resourcePackRequired());
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not request resource pack for " + player.getName(), exception);
        }
    }

    public File archive() {
        return new File(plugin.getDataFolder(), EMBEDDED_PACK);
    }

    public File directory() {
        return new File(plugin.getDataFolder(), "resource-pack");
    }
}
