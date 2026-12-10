package com.github.ibanetchep.artisanguilds.settings;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.logging.Level;

/**
 * Moves the language and the levels a config.yml still holds to the module's settings/settings.yml,
 * then writes config.yml again with what stays on this server.
 */
public final class ConfigSettingsMove {

    private final JavaPlugin plugin;

    public ConfigSettingsMove(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void into(File moduleFolder) {
        boolean holdsLevels = plugin.getConfig().isConfigurationSection("levels");
        File settingsFile = new File(moduleFolder, GuildSettings.PATH);
        boolean moved = GuildSettings.ensure(moduleFolder, holdsLevels ? plugin.getConfig() : null,
                plugin::getResource, plugin.getLogger());
        if (!moved) {
            if (holdsLevels) plugin.getLogger().warning("config.yml still holds levels, but "
                    + settingsFile.getPath() + " is the one read: remove them from config.yml.");
            return;
        }
        boolean chest = plugin.getConfig().getBoolean("chest.enabled", true);
        try (InputStream in = plugin.getResource("config.yml")) {
            if (in == null) return;
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            if (!chest) text = text.replace("  enabled: true", "  enabled: false");
            Files.writeString(new File(plugin.getDataFolder(), "config.yml").toPath(), text, StandardCharsets.UTF_8);
            plugin.reloadConfig();
            plugin.getLogger().info("The language and the levels of config.yml moved to "
                    + settingsFile.getPath() + ", edited in the Artisan editor.");
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not write config.yml again: its levels are no longer read", e);
        }
    }
}
