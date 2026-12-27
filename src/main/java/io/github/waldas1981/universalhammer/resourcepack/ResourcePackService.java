package io.github.waldas1981.universalhammer.resourcepack;

import io.github.waldas1981.universalhammer.config.HammerConfig;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.logging.Level;

/** Exports the bundled, versioned resource pack for manual client installation. */
public final class ResourcePackService {
    private static final List<String> FILES = List.of(
            "pack.mcmeta",
            "assets/universalhammer/items/universal_hammer.json",
            "assets/universalhammer/items/universal_hammer_overcharged.json",
            "assets/universalhammer/models/item/universal_hammer.json",
            "assets/universalhammer/models/item/universal_hammer_overcharged.json",
            "assets/universalhammer/textures/item/universal_hammer.png",
            "assets/universalhammer/textures/item/universal_hammer_overcharged.png");

    private final JavaPlugin plugin;
    private final HammerConfig config;

    public ResourcePackService(JavaPlugin plugin, HammerConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void export() {
        if (!config.resourcePackEnabled() || !config.autoExportResourcePack()) {
            return;
        }
        Path root = plugin.getDataFolder().toPath().resolve("resource-pack");
        for (String relative : FILES) {
            String resource = "resource-pack/" + relative;
            try (InputStream input = plugin.getResource(resource)) {
                if (input == null) {
                    plugin.getLogger().warning("Missing bundled resource-pack file: " + resource);
                    continue;
                }
                Path destination = root.resolve(relative);
                Files.createDirectories(destination.getParent());
                Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException | RuntimeException exception) {
                plugin.getLogger().log(Level.WARNING, "Could not export " + resource, exception);
            }
        }
        plugin.getLogger().info("Universal Hammer resource pack exported to " + root);
    }

    public File directory() {
        return new File(plugin.getDataFolder(), "resource-pack");
    }
}
