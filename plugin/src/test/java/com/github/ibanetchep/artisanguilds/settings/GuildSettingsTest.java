package com.github.ibanetchep.artisanguilds.settings;

import com.github.ibanetchep.artisanguilds.api.GuildLevelInfo;
import com.github.ibanetchep.artisanguilds.service.GuildLeveling;
import net.artisanmc.modules.api.model.ModelField;
import net.artisanmc.modules.api.project.ProjectContentApi;
import net.artisanmc.modules.api.project.ProjectMigration;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GuildSettingsTest {

    private final Logger logger = Logger.getLogger("GuildSettingsTest");

    @TempDir
    Path folder;

    private YamlConfiguration load(Path project) {
        return GuildSettings.load(new TestProject(project), TestProject.ID, jar(), logger);
    }

    private InputStreamSource jar() {
        return path -> getClass().getClassLoader().getResourceAsStream(path);
    }

    private interface InputStreamSource extends java.util.function.Function<String, java.io.InputStream> {}

    @Test
    void aNewServerGetsTheJarsSettingsAndModel() throws Exception {
        new TestProject(folder).apply(files -> GuildSettings.migrate(files, null, jar(), logger));

        assertFalse(Files.exists(folder.resolve(GuildSettings.MODEL_PATH)), "the screen names the model");
        YamlConfiguration settings = load(folder);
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
        new TestProject(folder).apply(files -> GuildSettings.migrate(files, null, jar(), logger));
        assertFalse(Files.exists(model));

        Files.writeString(model, "schema: model/v1\nfields: []\n");
        new TestProject(folder).apply(files -> GuildSettings.migrate(files, null, jar(), logger));
        assertTrue(Files.exists(model));
    }

    @Test
    void aConfigWithLevelsMovesItsLanguageChestAndLevelsEachSpelledOut() throws Exception {
        YamlConfiguration legacy = new YamlConfiguration();
        legacy.loadFromString("language: fr_FR\nchest:\n  enabled: false\nlevels:\n  0: {xp: 0, max-members: 4}\n"
                + "  1: {xp: 10, max-members: 8, chest-rows: 3, chest-pages: 1}\n  2: {xp: 20, max-members: 9}\n");

        new TestProject(folder).apply(files -> GuildSettings.migrate(files, legacy, jar(), logger));

        YamlConfiguration settings = load(folder);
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

        new ConfigSettingsMove(dataDir.toFile(), jar(), logger).register(new TestProject(moduleDir));

        assertFalse(Files.exists(dataDir), "empty plugin folder removed after moving config.yml");
        String written = Files.readString(moduleDir.resolve(GuildSettings.PATH));
        assertTrue(written.contains("# Custom comment"));
        YamlConfiguration settings = load(moduleDir);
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

        new ConfigSettingsMove(dataDir.toFile(), jar(), logger).register(new TestProject(moduleDir));

        assertFalse(Files.exists(dataDir));
        YamlConfiguration settings = load(moduleDir);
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

        new ConfigSettingsMove(dataDir.toFile(), jar(), logger).register(new TestProject(moduleDir));

        assertFalse(Files.exists(dataDir.resolve("config.yml")));
        assertTrue(Files.exists(dataDir.resolve("notes.txt")), "non-empty plugin folder stays");
        assertTrue(load(moduleDir).getBoolean("chest.enabled", false));
    }

    @Test
    void customLevelsFillMissingSettingsAndSurviveAnotherStart() throws Exception {
        Path data = Files.createDirectory(folder.resolve("ArtisanGuilds"));
        Path settings = Files.createDirectory(folder.resolve("settings")).resolve("settings.yaml");
        Files.writeString(settings, "# Keep my notes\nlanguage: fr\n");
        String original = "chest: {enabled: false}\nlevels:\n"
                + "  0: {xp: 0, max-members: 4, chest-rows: 2, chest-pages: 1}\n"
                + "  1: {xp: 5000000000, max-members: 8}\n";
        Files.writeString(data.resolve("config.yml"), original);

        new ConfigSettingsMove(data.toFile(), jar(), logger).register(new TestProject(folder));

        assertFalse(Files.exists(data));
        assertTrue(Files.readString(settings).contains("# Keep my notes"));
        YamlConfiguration saved = load(folder);
        assertEquals("fr", saved.getString("language"));
        assertFalse(saved.getBoolean("chest.enabled", true));
        assertEquals(5000000000L, saved.getLong("levels.1.xp"));
        assertEquals(2, saved.getInt("levels.1.chest-rows"));
        String first = Files.readString(settings);
        Files.writeString(Files.createDirectory(data).resolve("config.yml"), original);
        new ConfigSettingsMove(data.toFile(), jar(), logger).register(new TestProject(folder));
        assertFalse(Files.exists(data));
        assertEquals(first, Files.readString(settings));
    }

    @Test
    void conflictsKeepTheOriginalAndExistingLevelsKeepTheirInheritedChest() throws Exception {
        Path data = Files.createDirectory(folder.resolve("ArtisanGuilds"));
        Files.createDirectory(folder.resolve("settings"));
        Files.writeString(folder.resolve(GuildSettings.PATH), """
                chest: {enabled: true}
                levels:
                  0: {xp: 0, max-members: 7, chest-rows: 2, chest-pages: 1}
                  2: {xp: 30, max-members: 10}
                """);
        String original = """
                language: de
                chest: {enabled: false}
                levels:
                  1: {xp: 15, max-members: 8, chest-rows: 4, chest-pages: 2}
                  2: {xp: 22, max-members: 9}
                  3: {xp: 45}
                """;
        Files.writeString(data.resolve("config.yml"), original);
        new ConfigSettingsMove(data.toFile(), jar(), logger).register(new TestProject(folder));

        assertEquals(original, Files.readString(data.resolve("config.yml.bak")));
        YamlConfiguration saved = load(folder);
        assertEquals("de", saved.getString("language"));
        assertTrue(saved.getBoolean("chest.enabled"));
        var levels = GuildLeveling.read(saved.getConfigurationSection("levels"), logger);
        assertEquals(new GuildLevelInfo(1, 15, 8, 4, 2), levels.get(1));
        assertEquals(new GuildLevelInfo(2, 30, 10, 2, 1), levels.get(2));
        assertEquals(new GuildLevelInfo(3, 45, 0, 4, 2), levels.get(3));
    }

    @Test
    void missingLevelFieldsAreFilledAndAnOlderBackupIsNeverReplaced() throws Exception {
        Path data = Files.createDirectory(folder.resolve("ArtisanGuilds"));
        Files.createDirectory(folder.resolve("settings"));
        Files.writeString(folder.resolve(GuildSettings.PATH), "levels:\n  0: {xp: 0}\n");
        String original = "levels:\n  0: {xp: 1, max-members: 8}\n";
        Files.writeString(data.resolve("config.yml"), original);
        Files.writeString(data.resolve("config.yml.bak"), "older");
        new ConfigSettingsMove(data.toFile(), jar(), logger).register(new TestProject(folder));

        assertEquals(original, Files.readString(data.resolve("config.yml")));
        assertEquals("older", Files.readString(data.resolve("config.yml.bak")));
        YamlConfiguration saved = load(folder);
        assertEquals(0, saved.getInt("levels.0.xp", -1));
        assertEquals(8, saved.getInt("levels.0.max-members"));
    }

    @Test
    void malformedSettingsNeverConsumeCustomLevels() throws Exception {
        Path data = Files.createDirectory(folder.resolve("ArtisanGuilds"));
        Files.createDirectory(folder.resolve("settings"));
        Path settings = folder.resolve(GuildSettings.PATH);
        String original = "levels:\n  0: {xp: 0, max-members: 9}\n";
        Files.writeString(data.resolve("config.yml"), original);
        for (String invalid : java.util.List.of("levels: [broken", "levels: 42", "levels:\n  0: false")) {
            Files.writeString(settings, invalid);
            new ConfigSettingsMove(data.toFile(), jar(), logger).register(new TestProject(folder));
            assertEquals(original, Files.readString(data.resolve("config.yml")));
            assertEquals(invalid, Files.readString(settings));
        }
    }

    @Test
    void failedPublicationLeavesTheLegacyConfigIntact() throws Exception {
        Path config = folder.resolve("config.yml");
        String original = "language: fr\nchest: {enabled: false}\n";
        Files.writeString(config, original);
        var projects = mock(ProjectContentApi.class);
        when(projects.registerModuleProject(eq("guilds"), eq("guilds"), any(), any(), any())).thenAnswer(call -> {
            ProjectMigration migration = call.getArgument(4);
            var edits = migration.migrate(java.util.Map.of());
            assertEquals(GuildSettings.PATH, edits.getFirst().getPath());
            throw new IllegalStateException("Publication failed");
        });

        var move = new ConfigSettingsMove(folder.toFile(), jar(), logger);
        assertThrows(IllegalStateException.class, () -> move.register(projects));
        assertEquals(original, Files.readString(config));
        assertFalse(Files.exists(folder.resolve("config.yml.bak")));
    }

    @Test
    void aFreshInstallNeverCreatesThePluginDataFolder() throws Exception {
        Path moduleDir = folder.resolve("module");
        Path dataDir = folder.resolve("ArtisanGuilds");

        new ConfigSettingsMove(dataDir.toFile(), jar(), logger).register(new TestProject(moduleDir));

        assertFalse(Files.exists(dataDir));
        assertTrue(Files.isRegularFile(moduleDir.resolve(GuildSettings.PATH)));
        assertEquals(ConfigSettingsMove.MODULE_FILE, Files.readString(moduleDir.resolve("artisan-module.yml")));
    }

    @Test
    void keepsAnExistingManifestUnderItsOldName() throws Exception {
        Files.writeString(folder.resolve("manifest.yml"), "schema: module/v1\ndefault_lang: fr\n");
        var move = new ConfigSettingsMove(folder.resolve("plugin").toFile(), jar(), logger);
        assertEquals(TestProject.ID, move.register(new TestProject(folder)));
        assertFalse(Files.exists(folder.resolve("artisan-module.yml")));
        assertTrue(Files.readString(folder.resolve("manifest.yml")).contains("default_lang: fr"));
    }

    @Test
    void anInvalidConfigYmlStaysUntouchedAndDefaultsStillLoad() throws Exception {
        Path moduleDir = folder.resolve("module");
        Path dataDir = folder.resolve("ArtisanGuilds");
        Files.createDirectories(dataDir);
        Files.writeString(dataDir.resolve("config.yml"), "chest:\n  enabled: [unclosed");

        new ConfigSettingsMove(dataDir.toFile(), jar(), logger).register(new TestProject(moduleDir));

        assertTrue(Files.isRegularFile(dataDir.resolve("config.yml")), "broken config.yml is not deleted");
        assertTrue(load(moduleDir).getBoolean("chest.enabled", false));
    }

    @Test
    void repairingInvalidLegacyLevelsRetriesWithoutConflictingWithDefaults() throws Exception {
        Path data = Files.createDirectory(folder.resolve("ArtisanGuilds"));
        Path config = data.resolve("config.yml");
        for (String invalid : java.util.List.of("levels: 3", "levels: {oops: {xp: 3}}", "chest: {enabled: 2}")) {
            Files.writeString(config, invalid);
            new ConfigSettingsMove(data.toFile(), jar(), logger).register(new TestProject(folder));
            assertEquals(invalid, Files.readString(config));
            assertFalse(Files.exists(folder.resolve(GuildSettings.PATH)));
        }
        Files.writeString(config, "levels:\n  0: {xp: 0, max-members: 23}\n");
        new ConfigSettingsMove(data.toFile(), jar(), logger).register(new TestProject(folder));
        assertFalse(Files.exists(data));
        assertEquals(23, load(folder).getInt("levels.0.max-members"));
    }

    @Test
    void anExistingFileIsTheAdminsAndAMissingOneFallsBackToTheJar() throws Exception {
        File data = folder.resolve("data").toFile();
        data.mkdirs();
        Files.writeString(data.toPath().resolve("settings.yaml"), "language: fr\nlevels:\n  0: {xp: 0, max-members: 3}\n");
        YamlConfiguration legacy = new YamlConfiguration();
        legacy.loadFromString("levels:\n  0: {xp: 0, max-members: 9}\n");

        // Read where it was before it moves (Artisan below 1.20 never ran ensure).
        assertEquals(3, load(folder).getInt("levels.0.max-members"));
        new TestProject(folder).apply(files -> GuildSettings.migrate(files, legacy, jar(), logger));
        assertFalse(Files.exists(folder.resolve(GuildSettings.PATH)), "the .yaml twin is the file");
        assertTrue(Files.exists(folder.resolve("settings/settings.yaml")), "moved to settings/, its extension kept");
        assertFalse(Files.exists(folder.resolve("data/settings.yaml")));
        assertEquals(3, load(folder).getInt("levels.0.max-members"));
        assertEquals("en", load(folder.resolve("missing")).getString("language"));
    }

    @Test
    void theSettingsFolderWinsOverAFormerDataFileLeftBeside() throws Exception {
        Files.createDirectories(folder.resolve("settings"));
        Files.createDirectories(folder.resolve("data"));
        Files.writeString(folder.resolve(GuildSettings.PATH), "language: fr\nlevels:\n  0: {xp: 0, max-members: 3}\n");
        Files.writeString(folder.resolve(GuildSettings.FORMER_PATH), "language: en\nlevels:\n  0: {xp: 0, max-members: 9}\n");

        new TestProject(folder).apply(files -> GuildSettings.migrate(files, null, jar(), logger));
        assertTrue(Files.exists(folder.resolve(GuildSettings.FORMER_PATH)), "left as it is");
        assertEquals("fr", load(folder).getString("language"));
        assertEquals("settings/settings", GuildSettings.TABLE);
    }
}
