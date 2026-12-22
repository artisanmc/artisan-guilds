package com.github.ibanetchep.artisanguilds.settings;

import com.github.ibanetchep.artisanguilds.api.GuildLevelInfo;
import com.github.ibanetchep.artisanguilds.service.GuildLeveling;
import net.artisanmc.modules.api.model.ModelDeclaration;
import net.artisanmc.modules.api.model.ModelField;
import net.artisanmc.modules.api.model.ModelFieldType;
import net.artisanmc.modules.api.project.ProjectContentApi;
import net.artisanmc.modules.api.project.ProjectEdit;
import net.artisanmc.modules.api.project.SettingsFiles;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * The guild settings in {@code settings/settings.yml} of the guilds project (Artisan's settings
 * folder, API 1.20.0), typed by the model {@code guilds:settings} and edited in the editor's
 * Settings screen. Holds the default language, the guild chest switch ({@code chest.enabled}), and
 * the guild levels. Moves {@code data/settings.yml} or a former {@code config.yml} there once.
 */
public final class GuildSettings {

    /** The settings file's id in Artisan's settings folder. */
    public static final String ID = "settings";
    public static final String PATH = SettingsFiles.DIR + "/" + ID + ".yml";
    /** Where the settings were before Artisan API 1.20.0, still read until {@link #migrate} moves them. */
    public static final String FORMER_PATH = SettingsFiles.LEGACY_DIR + "/" + ID + ".yml";
    /**
     * The one-line {@code model: guilds:settings} that typed {@link #PATH} before Artisan API
     * 1.27.0. The screen names the model now ({@link #SCREEN}); {@link #migrate} deletes this file.
     */
    public static final String MODEL_PATH = "models/settings.yml";
    public static final String MODEL = "guilds:settings";
    public static final String SCREEN = "guilds:settings";
    /** The table the screen edits: {@link #PATH} without its extension. */
    public static final String TABLE = SettingsFiles.DIR + "/" + ID;

    private GuildSettings() {}

    /** Prepare the whole upgrade before Artisan publishes any of it. */
    static List<ProjectEdit> migrate(Map<String, String> files, @Nullable ConfigurationSection legacy,
                                     Function<String, @Nullable InputStream> resource, Logger logger) throws IOException {
        List<ProjectEdit> edits = new ArrayList<>();
        String model = path(files, MODEL_PATH);
        if (model != null && files.get(model).strip().equals("model: " + MODEL)) {
            edits.add(ProjectEdit.text(model, files.get(model), null));
        }
        String target = path(files, PATH);
        String former = path(files, FORMER_PATH);
        if (target == null && former == null) {
            edits.add(ProjectEdit.text(PATH, null, initialSettings(legacy, resource, logger)));
        } else if (legacy == null) {
            edits.addAll(SettingsFiles.migrate(files, ID));
        } else if (target != null) {
            String before = files.get(target);
            String after = mergeMissing(before, legacy, logger);
            if (!before.equals(after)) edits.add(ProjectEdit.text(target, before, after));
        } else {
            String before = files.get(former);
            String after = mergeMissing(before, legacy, logger);
            edits.add(ProjectEdit.text(former, before, null));
            edits.add(ProjectEdit.text(TABLE + former.substring(former.lastIndexOf('.')), null, after));
        }
        return edits;
    }

    private static @Nullable String path(Map<String, String> files, String path) {
        if (files.containsKey(path)) return path;
        String alias = path.replace(".yml", ".yaml");
        return files.containsKey(alias) ? alias : null;
    }

    private static String initialSettings(@Nullable ConfigurationSection legacy,
                                          Function<String, @Nullable InputStream> resource, Logger logger) throws IOException {
        if (legacy != null && legacy.isConfigurationSection("levels")) return fromLegacy(legacy, logger);
        String text = read(resource, "module/" + PATH);
        if (legacy == null) return text;
        YamlConfiguration defaults = parseSettings(text);
        for (String key : List.of("language", "chest.enabled")) {
            if (legacy.contains(key)) defaults.set(key, legacy.get(key));
        }
        return defaults.saveToString();
    }

    private static YamlConfiguration parseSettings(String text) throws IOException {
        try {
            return parse(text);
        } catch (InvalidConfigurationException e) {
            throw new IOException("Cannot parse " + PATH, e);
        }
    }

    private static String mergeMissing(String text, ConfigurationSection legacy, Logger logger) throws IOException {
        YamlConfiguration settings = parseSettings(text);
        for (String key : List.of("chest", "levels")) {
            if (settings.contains(key) && !settings.isConfigurationSection(key)) {
                throw new IOException("Expected a section at " + key + " in " + PATH);
            }
        }
        boolean changed = false;
        for (String key : List.of("language", "chest.enabled")) {
            if (legacy.contains(key) && !settings.contains(key)) {
                settings.set(key, legacy.get(key));
                changed = true;
            }
        }
        return mergeLevels(settings, legacy, logger) || changed ? settings.saveToString() : text;
    }

    private static boolean mergeLevels(YamlConfiguration settings, ConfigurationSection legacy, Logger logger)
            throws IOException {
        var existing = GuildLeveling.read(settings.getConfigurationSection("levels"), logger);
        var incoming = GuildLeveling.read(legacy.getConfigurationSection("levels"), logger);
        boolean changed = false;
        for (var entry : incoming.entrySet()) {
            String path = "levels." + entry.getKey();
            if (!settings.contains(path)) {
                writeLevel(settings, path, entry.getValue());
                changed = true;
            } else if (!settings.isConfigurationSection(path)) {
                throw new IOException("Expected a section at " + path);
            } else {
                for (String field : List.of("xp", "max-members", "chest-rows", "chest-pages")) {
                    String key = path + "." + field;
                    if (legacy.contains(key) && !settings.contains(key)) {
                        settings.set(key, legacy.get(key));
                        changed = true;
                    }
                }
            }
        }
        if (!changed) return false;
        // An inserted level can otherwise resize a later chest that inherited its dimensions.
        var merged = GuildLeveling.read(settings.getConfigurationSection("levels"), logger);
        for (var level : existing.values()) {
            String path = "levels." + level.level();
            var updated = merged.get(level.level());
            if (updated.chestRows() != level.chestRows() && !settings.contains(path + ".chest-rows")) {
                settings.set(path + ".chest-rows", level.chestRows());
            }
            if (updated.chestPages() != level.chestPages() && !settings.contains(path + ".chest-pages")) {
                settings.set(path + ".chest-pages", level.chestPages());
            }
        }
        return true;
    }

    static boolean containsLegacy(String text, ConfigurationSection legacy) throws IOException {
        YamlConfiguration saved = parseSettings(text);
        for (String key : legacy.getKeys(true)) {
            if (legacy.isConfigurationSection(key)) continue;
            if (key.equals("language") || key.equals("chest.enabled") || key.startsWith("levels.")) {
                if (!Objects.equals(legacy.get(key), saved.get(key))) return false;
            }
        }
        return true;
    }

    /** Reload the published revision. Invalid or missing settings fall back to the jar. */
    public static YamlConfiguration load(ProjectContentApi projects, String projectId,
                                         Function<String, @Nullable InputStream> resource, Logger logger) {
        String text = SettingsFiles.read(projects, projectId, ID);
        if (text != null) {
            try {
                return parse(text);
            } catch (InvalidConfigurationException e) {
                logger.warning(PATH + " cannot be read, the default guild settings apply: " + e.getMessage());
            }
        }
        try {
            return parse(read(resource, "module/" + PATH));
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalStateException("The jar's guild settings cannot be read", e);
        }
    }

    private static YamlConfiguration parse(String yaml) throws InvalidConfigurationException {
        YamlConfiguration settings = new YamlConfiguration();
        settings.loadFromString(yaml);
        return settings;
    }

    /** The YAML of the settings a config.yml held: its language, chest switch and levels, each one spelled out. */
    static String fromLegacy(ConfigurationSection legacy, Logger logger) {
        YamlConfiguration settings = new YamlConfiguration();
        settings.set("language", legacy.getString("language", "en"));
        settings.set("chest.enabled", legacy.getBoolean("chest.enabled", true));
        NavigableMap<Integer, GuildLevelInfo> levels = GuildLeveling.read(legacy.getConfigurationSection("levels"), logger);
        for (Map.Entry<Integer, GuildLevelInfo> e : levels.entrySet()) {
            writeLevel(settings, "levels." + e.getKey(), e.getValue());
        }
        return "# Moved from plugins/ArtisanGuilds/config.yml. Edited in the Artisan editor (the guilds\n"
                + "# folder, Settings).\n" + settings.saveToString();
    }

    private static void writeLevel(YamlConfiguration settings, String key, GuildLevelInfo level) {
        settings.set(key + ".xp", level.requiredXp());
        settings.set(key + ".max-members", level.maxMembers());
        settings.set(key + ".chest-rows", level.chestRows());
        settings.set(key + ".chest-pages", level.chestPages());
    }

    /** The shape of {@link #PATH}, declared to the editor so the Settings screen renders a form. */
    public static ModelDeclaration declaration() {
        ModelField level = new ModelField("levels", ModelFieldType.map(ModelFieldType.object(List.of(
                field("xp", "XP needed", "The level is the highest one whose XP the guild has reached.", 0),
                field("max-members", "Members at most", null, 5),
                field("chest-rows", "Chest rows", "1 to 6.", 0).withRange(0d, 6d),
                field("chest-pages", "Chest pages", "0: no guild chest at this level.", 0)))))
                .withLabel("Levels")
                .withHelp("Keyed by level number, from 0. Set with /guild admin setlevel, or as the reward of "
                        + "an ArtisanQuests quest (with ArtisanGuildQuests).");
        ModelField chest = new ModelField("chest", ModelFieldType.object(List.of(
                new ModelField("enabled", ModelFieldType.bool())
                        .withLabel("Enabled")
                        .withHelp("False on secondary servers sharing the database: the chest lives in one server's "
                                + "memory. Disable it on the previous server before enabling it on another.")
                        .withDefault(true))))
                .withLabel("Guild chest");
        ModelField language = new ModelField("language", ModelFieldType.string())
                .withLabel("Language")
                .withHelp("The messages' language when a player's is not offered (en, fr, es, pt, de, ru, pl, zh). Applies at the next start.")
                .withDefault("en");
        return new ModelDeclaration(MODEL, "id", List.of(language, chest, level)).withName("Guild settings");
    }

    private static ModelField field(String name, String label, @Nullable String help, int defaultValue) {
        return new ModelField(name, ModelFieldType.integer()).withLabel(label).withHelp(help)
                .withDefault(defaultValue).withRange(0d, null);
    }

    private static String read(Function<String, @Nullable InputStream> resource, String path) throws IOException {
        try (InputStream in = resource.apply(path)) {
            if (in == null) throw new IOException(path + " is missing from the jar");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
