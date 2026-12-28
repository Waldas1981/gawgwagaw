package io.github.waldas1981.universalhammer.util;

import io.github.waldas1981.universalhammer.ability.AbilityId;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/** Small YAML-backed message catalog with English fallback and safe locale names. */
public final class Messages {
    private final JavaPlugin plugin;
    private FileConfiguration english = new YamlConfiguration();
    private FileConfiguration selected = english;

    public Messages(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public final void reload() {
        english = load("messages_en.yml");
        String locale = plugin.getConfig().getString("locale", "en");
        if (locale == null || !locale.matches("[A-Za-z0-9_-]{1,32}")) {
            locale = "en";
        }
        selected = "en".equalsIgnoreCase(locale) ? english : load("messages_" + locale.toLowerCase(Locale.ROOT) + ".yml");
        if (selected == null) {
            selected = english;
        }
    }

    public String get(String key) {
        return get(key, Collections.emptyMap());
    }

    public String get(String key, Map<String, ?> placeholders) {
        String value = selected.getString(key);
        if (value == null) {
            value = english.getString(key, key);
        }
        for (Map.Entry<String, ?> entry : placeholders.entrySet()) {
            value = value.replace("{" + entry.getKey() + "}", String.valueOf(entry.getValue()));
        }
        return color(value);
    }

    public String abilityName(AbilityId id) {
        String key = "ability." + id.configKey();
        if (!selected.isSet(key) && !english.isSet(key)) {
            return color(id.displayName());
        }
        return get(key, Map.of("name", id.displayName()));
    }

    public String abilityDescription(AbilityId id) {
        String key = "ability-description." + id.configKey();
        if (!selected.isSet(key) && !english.isSet(key)) {
            return color(id.description());
        }
        return get(key);
    }

    public void send(CommandSender receiver, String key) {
        send(receiver, key, Collections.emptyMap());
    }

    public void send(CommandSender receiver, String key, Map<String, ?> placeholders) {
        receiver.sendMessage(prefix() + get(key, placeholders));
    }

    public void sendRaw(CommandSender receiver, String message) {
        receiver.sendMessage(color(message));
    }

    public String usage() {
        return get("usage");
    }

    public String prefix() {
        String configured = plugin.getConfig().getString("messages.prefix");
        return color(configured == null ? get("prefix") : configured);
    }

    public String color(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('&', '§');
    }

    private FileConfiguration load(String filename) {
        File file = new File(plugin.getDataFolder(), filename);
        try {
            if (!file.exists()) {
                plugin.saveResource(filename, false);
            }
            FileConfiguration configuration = YamlConfiguration.loadConfiguration(file);
            if (configuration.getKeys(false).isEmpty() && !"messages_en.yml".equals(filename)) {
                plugin.getLogger().warning("Message file " + filename + " is empty; using English fallback");
                return null;
            }
            return configuration;
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not load " + filename + "; using English fallback", exception);
            return english.getKeys(false).isEmpty() ? new YamlConfiguration() : english;
        }
    }
}
