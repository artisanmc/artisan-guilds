package com.github.ibanetchep.artisanguilds.settings;

import com.github.ibanetchep.artisanguilds.api.GuildLevelInfo;
import com.github.ibanetchep.artisanguilds.service.GuildLeveling;
import net.artisanmc.modules.api.model.ModelDeclaration;
import net.artisanmc.modules.api.model.ModelField;
import net.artisanmc.modules.api.model.ModelFieldType;
import net.artisanmc.modules.api.project.SettingsFiles;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The guild settings in {@code settings/settings.yml} of the module's folder (Artisan's settings
 * folder, API 1.20.0), typed by the model {@code guilds:settings} and edited in the editor's
 * Settings screen. Holds the default language, the guild chest switch ({@code chest.enabled}), and
 * the guild levels. Moves {@code data/settings.yml} or a former {@code config.yml} there once.
 */
public final class GuildSettings {

    /** The settings file's id in Artisan's settings folder. */
    public static final String ID = "settings";
    public static final String PATH = SettingsFiles.DIR + "/" + ID + ".yml";
    /** Where the settings were before Artisan API 1.20.0, still read until {@link #ensure} moves them. */
    public static final String FORMER_PATH = SettingsFiles.LEGACY_DIR + "/" + ID + ".yml";
    /**
     * The one-line {@code model: guilds:settings} that typed {@link #PATH} before Artisan API
     * 1.27.0. The screen names the model now ({@link #SCREEN}); {@link #ensure} deletes this file.
     */
    public static final String MODEL_PATH = "models/settings.yml";
    public static final String MODEL = "guilds:settings";
    public static final String SCREEN = "guilds:settings";
    /** The table the screen edits: {@link #PATH} without its extension. */
    public static final String TABLE = SettingsFiles.DIR + "/" + ID;

    private GuildSettings() {}

    /**
     * Writes {@link #PATH} when missing, deletes {@link #MODEL_PATH}, moves {@link #FORMER_PATH}
     * once, and migrates {@code legacy} ({@code config.yml}) when provided. Returns true when the
     * settings were taken whole from {@code legacy} (which held {@code levels}).
     */
    public static boolean ensure(File folder, @Nullable ConfigurationSection legacy,
                                 Function<String, @Nullable InputStream> resource, Logger logger) {
        try {
            return ensureOrThrow(folder, legacy, resource, logger);
        } catch (IOException e) {
            logger.log(Level.WARNING, "Could not write the guild settings in " + folder.getPath(), e);
            return false;
        }
    }

    static boolean ensureOrThrow(File folder, @Nullable ConfigurationSection legacy,
                                 Function<String, @Nullable InputStream> resource, Logger logger) throws IOException {
        dropModelRef(folder, logger);
        if (SettingsFiles.migrate(folder, ID)) {
            logger.info("The guild settings moved from " + FORMER_PATH + " to " + PATH + " in " + folder.getPath() + ".");
        }
        if (!exists(folder, PATH)) {
            if (legacy != null && legacy.isConfigurationSection("levels")) {
                write(new File(folder, PATH), fromLegacy(legacy, logger));
                return true;
            }
            String text = read(resource, "module/" + PATH);
            if (legacy != null && legacy.contains("chest.enabled") && !legacy.getBoolean("chest.enabled", true)) {
                text = text.replaceFirst("(?m)^(\\s*enabled:\\s*)true\\b", "$1false");
            }
            write(new File(folder, PATH), text);
            return false;
        }
        if (legacy != null && legacy.contains("chest.enabled")) {
            ensureChestEnabled(folder, legacy.getBoolean("chest.enabled", true));
        }
        return false;
    }

    /** Adds {@code chest.enabled} to an existing {@link #PATH} (or {@code .yaml}) when missing, keeping comments and levels. */
    static boolean ensureChestEnabled(File folder, boolean enabled) throws IOException {
        File target = file(folder, PATH);
        String text = Files.readString(target.toPath(), StandardCharsets.UTF_8);
        YamlConfiguration parsed = new YamlConfiguration();
        try {
            parsed.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            throw new IOException("Cannot parse " + target.getPath(), e);
        }
        if (parsed.contains("chest.enabled")) return false;
        String updated;
        if (parsed.contains("chest")) {
            parsed.set("chest.enabled", enabled);
            updated = parsed.saveToString();
        } else {
            String nl = text.contains("\r\n") ? "\r\n" : "\n";
            String[] lines = text.split("\r?\n", -1);
            int insertAt = -1;
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].matches("^language\\s*:.*")) {
                    insertAt = i + 1;
                    break;
                }
            }
            if (insertAt >= 0) {
                var out = new ArrayList<>(Arrays.asList(lines));
                out.add(insertAt, "  enabled: " + enabled);
                out.add(insertAt, "chest:");
                updated = String.join(nl, out);
            } else {
                updated = "chest:" + nl + "  enabled: " + enabled + nl + text;
            }
        }
        write(target, updated);
        return true;
    }

    /** Deletes {@link #MODEL_PATH} when it holds only {@code model: guilds:settings}. */
    static void dropModelRef(File folder, Logger logger) throws IOException {
        File file = new File(folder, MODEL_PATH);
        if (!file.isFile()) return;
        String text = Files.readString(file.toPath(), StandardCharsets.UTF_8).strip();
        if (!text.equals("model: " + MODEL)) return;
        Files.delete(file.toPath());
        logger.info("Removed " + MODEL_PATH + " from " + folder.getPath() + ": the Settings screen names its model.");
    }

    /**
     * {@link #PATH} as read (else {@link #FORMER_PATH}, not moved yet); the jar's defaults without
     * the module's folder, or when the file is missing or broken (named in the log).
     */
    public static YamlConfiguration load(@Nullable File folder, Function<String, @Nullable InputStream> resource,
                                         Logger logger) {
        File file = folder != null ? SettingsFiles.find(folder, ID) : null;
        if (file != null && file.isFile()) {
            try {
                return parse(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            } catch (IOException | InvalidConfigurationException e) {
                logger.warning(file.getPath() + " cannot be read, the default guild settings apply: " + e.getMessage());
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
            String key = "levels." + e.getKey();
            settings.set(key + ".xp", e.getValue().requiredXp());
            settings.set(key + ".max-members", e.getValue().maxMembers());
            settings.set(key + ".chest-rows", e.getValue().chestRows());
            settings.set(key + ".chest-pages", e.getValue().chestPages());
        }
        return "# Moved from plugins/ArtisanGuilds/config.yml. Edited in the Artisan editor (the guilds\n"
                + "# folder, Settings).\n" + settings.saveToString();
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

    private static boolean exists(File folder, String path) {
        return file(folder, path).isFile();
    }

    /** The {@code .yml} file, or its {@code .yaml} twin when only that one exists. */
    private static File file(File folder, String path) {
        File yml = new File(folder, path);
        File yaml = new File(folder, path.replace(".yml", ".yaml"));
        return !yml.isFile() && yaml.isFile() ? yaml : yml;
    }

    private static String read(Function<String, @Nullable InputStream> resource, String path) throws IOException {
        try (InputStream in = resource.apply(path)) {
            if (in == null) throw new IOException(path + " is missing from the jar");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void write(File target, String content) throws IOException {
        Files.createDirectories(target.getParentFile().toPath());
        File tmp = new File(target.getParentFile(), "." + target.getName() + ".tmp");
        try {
            Files.writeString(tmp.toPath(), content, StandardCharsets.UTF_8);
            try {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp.toPath());
        }
    }
}
