package com.github.ibanetchep.artisanguilds.settings;

import com.github.ibanetchep.artisanguilds.api.GuildLevelInfo;
import com.github.ibanetchep.artisanguilds.service.GuildLeveling;
import net.artisanmc.modules.api.model.ModelField;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.NavigableMap;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildSettingsTest {

    private final Logger logger = Logger.getLogger("GuildSettingsTest");

    @TempDir
    Path folder;

    private InputStreamSource jar() {
        return path -> getClass().getClassLoader().getResourceAsStream(path);
    }

    private interface InputStreamSource extends java.util.function.Function<String, java.io.InputStream> {}

    @Test
    void aNewServerGetsTheJarsSettingsAndModel() throws Exception {
        assertFalse(GuildSettings.ensure(folder.toFile(), null, jar(), logger));

        assertFalse(Files.exists(folder.resolve(GuildSettings.MODEL_PATH)), "the screen names the model");
        YamlConfiguration settings = GuildSettings.load(folder.toFile(), jar(), logger);
        assertEquals("en", settings.getString("language"));
        assertTrue(settings.getBoolean("chest.enabled", false));
        NavigableMap<Integer, GuildLevelInfo> levels = GuildLeveling.read(settings.getConfigurationSection("levels"), logger);
        assertEquals(11, levels.size());
        assertEquals(new GuildLevelInfo(2, 2, 7, 3, 1), levels.get(2));
        assertEquals(new GuildLevelInfo(10, 10, 30, 6, 5), levels.get(10));

        ModelField chest = GuildSettings.declaration().getFields().stream()
                .filter(f -> "chest".equals(f.getName()))
                .findFirst().orElse(null);
        assertNotNull(chest);
        ModelField enabled = chest.getType().getFields().stream()
                .filter(f -> "enabled".equals(f.getName()))
                .findFirst().orElse(null);
        assertNotNull(enabled);
        assertEquals(true, enabled.getDefault());
    }

    @Test
    void theFormerModelRefIsDeletedAndAHandWrittenSchemaKept() throws Exception {
        Path model = folder.resolve(GuildSettings.MODEL_PATH);
        Files.createDirectories(model.getParent());
        Files.writeString(model, "model: guilds:settings\n");
        GuildSettings.ensure(folder.toFile(), null, jar(), logger);
        assertFalse(Files.exists(model));

        Files.writeString(model, "schema: model/v1\nfields: []\n");
        GuildSettings.ensure(folder.toFile(), null, jar(), logger);
        assertTrue(Files.exists(model));
    }

    @Test
    void aConfigWithLevelsMovesItsLanguageChestAndLevelsEachSpelledOut() throws Exception {
        YamlConfiguration legacy = new YamlConfiguration();
        legacy.loadFromString("language: fr_FR\nchest:\n  enabled: false\nlevels:\n  0: {xp: 0, max-members: 4}\n"
                + "  1: {xp: 10, max-members: 8, chest-rows: 3, chest-pages: 1}\n  2: {xp: 20, max-members: 9}\n");

        assertTrue(GuildSettings.ensure(folder.toFile(), legacy, jar(), logger));

        YamlConfiguration settings = GuildSettings.load(folder.toFile(), jar(), logger);
        assertEquals("fr_FR", settings.getString("language"));
        assertFalse(settings.getBoolean("chest.enabled", true));
        assertEquals(3, settings.getInt("levels.2.chest-rows"), "the inherited chest is written out");
        assertEquals(GuildLeveling.read(legacy.getConfigurationSection("levels"), logger),
                GuildLeveling.read(settings.getConfigurationSection("levels"), logger));
    }

    @Test
    void aSlimConfigMovesChestEnabledIntoAnExistingSettingsFileWithoutLosingComments() throws Exception {
        Path moduleDir = folder.resolve("module");
        Files.createDirectories(moduleDir.resolve("settings"));
        Files.writeString(moduleDir.resolve(GuildSettings.PATH),
                "# Custom comment\nlanguage: fr\nlevels:\n  0: {xp: 0, max-members: 3}\n");

        Path dataDir = folder.resolve("ArtisanGuilds");
        Files.createDirectories(dataDir);
        Files.writeString(dataDir.resolve("config.yml"), "config-version: 2\nchest:\n  enabled: false\n");

        ConfigSettingsMove.move(dataDir.toFile(), moduleDir.toFile(), jar(), logger);

        assertFalse(Files.exists(dataDir), "empty plugin folder removed after moving config.yml");
        String written = Files.readString(moduleDir.resolve(GuildSettings.PATH));
        assertTrue(written.contains("# Custom comment"));
        YamlConfiguration settings = GuildSettings.load(moduleDir.toFile(), jar(), logger);
        assertEquals("fr", settings.getString("language"));
        assertFalse(settings.getBoolean("chest.enabled", true));
        assertEquals(3, settings.getInt("levels.0.max-members"));
    }

    @Test
    void aSlimConfigMovesChestEnabledWhenSettingsAreAbsentYet() throws Exception {
        Path moduleDir = folder.resolve("module");
        Path dataDir = folder.resolve("ArtisanGuilds");
        Files.createDirectories(dataDir);
        Files.writeString(dataDir.resolve("config.yml"), "config-version: 2\nchest:\n  enabled: false\n");

        ConfigSettingsMove.move(dataDir.toFile(), moduleDir.toFile(), jar(), logger);

        assertFalse(Files.exists(dataDir));
        YamlConfiguration settings = GuildSettings.load(moduleDir.toFile(), jar(), logger);
        assertFalse(settings.getBoolean("chest.enabled", true));
        assertEquals(11, GuildLeveling.read(settings.getConfigurationSection("levels"), logger).size());
    }

    @Test
    void existingChestEnabledInSettingsIsNeverOverwrittenAndExtraFilesKeepPluginDir() throws Exception {
        Path moduleDir = folder.resolve("module");
        Files.createDirectories(moduleDir.resolve("settings"));
        Files.writeString(moduleDir.resolve(GuildSettings.PATH),
                "language: en\nchest:\n  enabled: true\nlevels:\n  0: {xp: 0, max-members: 3}\n");

        Path dataDir = folder.resolve("ArtisanGuilds");
        Files.createDirectories(dataDir);
        Files.writeString(dataDir.resolve("config.yml"), "chest:\n  enabled: false\n");
        Files.writeString(dataDir.resolve("notes.txt"), "keep me");

        ConfigSettingsMove.move(dataDir.toFile(), moduleDir.toFile(), jar(), logger);

        assertFalse(Files.exists(dataDir.resolve("config.yml")));
        assertTrue(Files.exists(dataDir.resolve("notes.txt")), "non-empty plugin folder stays");
        assertTrue(GuildSettings.load(moduleDir.toFile(), jar(), logger).getBoolean("chest.enabled", false));
    }

    @Test
    void aFreshInstallNeverCreatesThePluginDataFolder() throws Exception {
        Path moduleDir = folder.resolve("module");
        Path dataDir = folder.resolve("ArtisanGuilds");

        ConfigSettingsMove.move(dataDir.toFile(), moduleDir.toFile(), jar(), logger);

        assertFalse(Files.exists(dataDir));
        assertTrue(Files.isRegularFile(moduleDir.resolve(GuildSettings.PATH)));
    }

    @Test
    void anInvalidConfigYmlStaysUntouchedAndDefaultsStillLoad() throws Exception {
        Path moduleDir = folder.resolve("module");
        Path dataDir = folder.resolve("ArtisanGuilds");
        Files.createDirectories(dataDir);
        Files.writeString(dataDir.resolve("config.yml"), "chest:\n  enabled: [unclosed");

        ConfigSettingsMove.move(dataDir.toFile(), moduleDir.toFile(), jar(), logger);

        assertTrue(Files.isRegularFile(dataDir.resolve("config.yml")), "broken config.yml is not deleted");
        assertTrue(GuildSettings.load(moduleDir.toFile(), jar(), logger).getBoolean("chest.enabled", false));
    }

    @Test
    void anExistingFileIsTheAdminsAndAMissingOneFallsBackToTheJar() throws Exception {
        File data = folder.resolve("data").toFile();
        data.mkdirs();
        Files.writeString(data.toPath().resolve("settings.yaml"), "language: fr\nlevels:\n  0: {xp: 0, max-members: 3}\n");
        YamlConfiguration legacy = new YamlConfiguration();
        legacy.loadFromString("levels:\n  0: {xp: 0, max-members: 9}\n");

        // Read where it was before it moves (Artisan below 1.20 never ran ensure).
        assertEquals(3, GuildSettings.load(folder.toFile(), jar(), logger).getInt("levels.0.max-members"));
        assertFalse(GuildSettings.ensure(folder.toFile(), legacy, jar(), logger));
        assertFalse(Files.exists(folder.resolve(GuildSettings.PATH)), "the .yaml twin is the file");
        assertTrue(Files.exists(folder.resolve("settings/settings.yaml")), "moved to settings/, its extension kept");
        assertFalse(Files.exists(folder.resolve("data/settings.yaml")));
        assertEquals(3, GuildSettings.load(folder.toFile(), jar(), logger).getInt("levels.0.max-members"));
        assertEquals("en", GuildSettings.load(null, jar(), logger).getString("language"));
    }

    @Test
    void theSettingsFolderWinsOverAFormerDataFileLeftBeside() throws Exception {
        Files.createDirectories(folder.resolve("settings"));
        Files.createDirectories(folder.resolve("data"));
        Files.writeString(folder.resolve(GuildSettings.PATH), "language: fr\nlevels:\n  0: {xp: 0, max-members: 3}\n");
        Files.writeString(folder.resolve(GuildSettings.FORMER_PATH), "language: en\nlevels:\n  0: {xp: 0, max-members: 9}\n");

        assertFalse(GuildSettings.ensure(folder.toFile(), null, jar(), logger));
        assertTrue(Files.exists(folder.resolve(GuildSettings.FORMER_PATH)), "left as it is");
        assertEquals("fr", GuildSettings.load(folder.toFile(), jar(), logger).getString("language"));
        assertEquals("settings/settings", GuildSettings.TABLE);
    }
}
