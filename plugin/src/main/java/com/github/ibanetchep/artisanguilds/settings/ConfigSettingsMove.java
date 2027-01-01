package com.github.ibanetchep.artisanguilds.settings;

import com.github.ibanetchep.artisanguilds.menu.GuildsModule;
import net.artisanmc.modules.api.project.ProjectContentApi;
import net.artisanmc.modules.api.project.ProjectEdit;
import net.artisanmc.modules.api.project.SettingsFiles;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Moves any remaining {@code plugins/ArtisanGuilds/config.yml} ({@code language}, {@code chest.enabled},
 * and {@code levels}) into the module's settings, retaining a backup on conflicts.
 */
public final class ConfigSettingsMove {

    static final String MODULE_FILE = """
            schema: module/v1
            default_lang: en
            languages:
              - en
              - fr
              - es
              - pt
              - de
              - ru
              - pl
              - zh
            """;

    private final File configFile;
    private final Function<String, @Nullable InputStream> resource;
    private final Logger logger;
    private @Nullable YamlConfiguration legacy;
    private @Nullable String original;

    public ConfigSettingsMove(JavaPlugin plugin) {
        this(plugin.getDataFolder(), plugin::getResource, plugin.getLogger());
    }

    ConfigSettingsMove(File dataFolder, Function<String, @Nullable InputStream> resource, Logger logger) {
        this.configFile = new File(dataFolder, "config.yml");
        this.resource = resource;
        this.logger = logger;
    }

    public String register(ProjectContentApi projects) {
        File legacyDir = new File(configFile.getParentFile(), GuildsModule.LEGACY_DIR);
        String id = projects.registerModuleProject(GuildsModule.FOLDER, GuildsModule.ID,
                Map.of("artisan-module.yml", MODULE_FILE.getBytes(StandardCharsets.UTF_8)), legacyDir, this::migrate);
        // Never retire the local config until the project transaction has committed.
        if (legacy != null) retire(SettingsFiles.read(projects, id, GuildSettings.ID), legacy);
        return id;
    }

    private List<ProjectEdit> migrate(Map<String, String> files) throws IOException {
        legacy = null;
        if (!configFile.isFile()) return GuildSettings.migrate(files, null, resource, logger);
        try {
            original = Files.readString(configFile.toPath(), StandardCharsets.UTF_8);
            var incoming = new YamlConfiguration();
            incoming.loadFromString(original);
            validate(incoming);
            var edits = GuildSettings.migrate(files, incoming, resource, logger);
            legacy = incoming;
            return edits;
        } catch (IOException | InvalidConfigurationException e) {
            logger.log(Level.WARNING, "Could not move " + configFile + " to " + GuildSettings.PATH
                    + ". The original config.yml was kept.", e);
            // Do not install defaults over a broken config. A later startup can retry after repair.
            return List.of();
        }
    }

    private void retire(@Nullable String saved, YamlConfiguration incoming) {
        File dataFolder = configFile.getParentFile();
        try {
            if (saved == null || !Files.readString(configFile.toPath()).equals(original)) {
                logger.warning("Cannot verify the guild settings migration. Keeping " + configFile);
                return;
            }
            if (!GuildSettings.containsLegacy(saved, incoming)) {
                File backup = new File(dataFolder, "config.yml.bak");
                Files.move(configFile.toPath(), backup.toPath());
                logger.warning("Existing guild settings took precedence. Review conflicting values in " + backup);
                return;
            }
            Files.deleteIfExists(configFile.toPath());
            logger.info("Moved " + configFile + " to " + GuildSettings.PATH + " in the guilds project.");
            String[] remaining = dataFolder.list();
            if (remaining != null && remaining.length == 0) Files.deleteIfExists(dataFolder.toPath());
        } catch (IOException e) {
            logger.log(Level.WARNING, "Could not finish moving " + configFile, e);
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
