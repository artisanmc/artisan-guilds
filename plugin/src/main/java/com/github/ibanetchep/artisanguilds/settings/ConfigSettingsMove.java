package com.github.ibanetchep.artisanguilds.settings;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Moves any remaining {@code plugins/ArtisanGuilds/config.yml} ({@code language}, {@code chest.enabled},
 * and {@code levels}) into the module's settings, retaining a backup on conflicts.
 */
public final class ConfigSettingsMove {

    private final JavaPlugin plugin;

    public ConfigSettingsMove(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void into(File moduleFolder) {
        move(plugin.getDataFolder(), moduleFolder, plugin::getResource, plugin.getLogger());
    }

    static void move(File dataFolder, File moduleFolder,
                     Function<String, @Nullable InputStream> resource, Logger logger) {
        File configFile = new File(dataFolder, "config.yml");
        if (!configFile.isFile()) {
            GuildSettings.ensure(moduleFolder, null, resource, logger);
            return;
        }
        try {
            YamlConfiguration legacy = new YamlConfiguration();
            legacy.loadFromString(Files.readString(configFile.toPath(), StandardCharsets.UTF_8));
            validate(legacy);
            GuildSettings.ensureOrThrow(moduleFolder, legacy, resource, logger);
            if (!GuildSettings.containsLegacy(moduleFolder, legacy)) {
                File backup = new File(dataFolder, "config.yml.bak");
                Files.move(configFile.toPath(), backup.toPath());
                logger.warning("Existing guild settings took precedence. Review conflicting values in " + backup);
                return;
            }
            Files.deleteIfExists(configFile.toPath());
            logger.info("Moved settings from " + configFile.getPath() + " to "
                    + new File(moduleFolder, GuildSettings.PATH).getPath() + " and removed config.yml.");
            if (dataFolder.isDirectory()) {
                String[] remaining = dataFolder.list();
                if (remaining != null && remaining.length == 0) {
                    Files.deleteIfExists(dataFolder.toPath());
                }
            }
        } catch (IOException | InvalidConfigurationException e) {
            logger.log(Level.WARNING, "Could not move " + configFile.getPath() + " to "
                    + GuildSettings.PATH + "; config.yml was kept untouched.", e);
            // GuildSettings.load falls back to the jar. Writing defaults would shadow a repaired config.
        }
    }

    private static void validate(YamlConfiguration legacy) throws InvalidConfigurationException {
        if (legacy.contains("chest") && !legacy.isConfigurationSection("chest")) {
            throw new InvalidConfigurationException("Expected a section for chest");
        }
        if (legacy.contains("chest.enabled") && !legacy.isBoolean("chest.enabled")) {
            throw new InvalidConfigurationException("Expected a boolean for chest.enabled");
        }
        if (!legacy.contains("levels")) return;
        var levels = legacy.getConfigurationSection("levels");
        if (levels == null || levels.getKeys(false).isEmpty()) {
            throw new InvalidConfigurationException("Expected guild levels keyed by number");
        }
        for (String key : levels.getKeys(false)) {
            try {
                int number = Integer.parseInt(key);
                if (number < 0 || !Integer.toString(number).equals(key) || !levels.isConfigurationSection(key)) {
                    throw new InvalidConfigurationException("Invalid guild level " + key);
                }
            } catch (NumberFormatException e) {
                throw new InvalidConfigurationException("Invalid guild level " + key);
            }
        }
    }
}
