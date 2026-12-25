package com.github.ibanetchep.artisanguilds.settings;

import net.artisanmc.modules.api.project.ProjectContentApi;
import net.artisanmc.modules.api.project.ProjectMigration;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises registration against a fixture, checking the expected value of every edit before applying it. */
record TestProject(Path root) implements ProjectContentApi {
    static final String ID = "network-guilds";

    @Override
    public String registerModuleProject(String slug, String moduleId, Map<String, byte[]> defaults,
                                        File legacyDir, ProjectMigration migration) {
        assertEquals("guilds", slug);
        assertEquals(slug, moduleId);
        assertEquals("artisan_module", legacyDir.getName());
        try {
            apply(migration);
            for (var entry : defaults.entrySet()) {
                if (read(ID, entry.getKey()) != null) continue;
                Path file = root.resolve(entry.getKey());
                Files.createDirectories(file.getParent());
                Files.write(file, entry.getValue());
            }
            return ID;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    int apply(ProjectMigration migration) throws IOException {
        var files = new LinkedHashMap<String, String>();
        if (Files.isDirectory(root)) {
            try (var stream = Files.walk(root)) {
                for (Path path : stream.filter(Files::isRegularFile).toList()) {
                    files.put(root.relativize(path).toString().replace('\\', '/'), Files.readString(path));
                }
            }
        }
        var edits = migration.migrate(Map.copyOf(files));
        for (var edit : edits) {
            Path file = root.resolve(edit.getPath());
            assertArrayEquals(edit.getPrevious(), Files.exists(file) ? Files.readAllBytes(file) : null);
        }
        for (var edit : edits) {
            Path file = root.resolve(edit.getPath());
            if (edit.getReplacement() == null) Files.delete(file);
            else {
                Files.createDirectories(file.getParent());
                Files.write(file, edit.getReplacement());
            }
        }
        return edits.size();
    }

    @Override
    public String read(String id, String path) {
        assertEquals(ID, id);
        var names = path.equals("artisan-module.yml")
                ? List.of(path, "manifest.yml", "manifest.yaml") : List.of(path, path.replace(".yml", ".yaml"));
        try {
            for (String name : names) {
                if (Files.isRegularFile(root.resolve(name))) return Files.readString(root.resolve(name));
            }
            return null;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<String> list(String id, String dir) {
        assertEquals(ID, id);
        if (!Files.isDirectory(root.resolve(dir))) return List.of();
        try (var stream = Files.list(root.resolve(dir))) {
            return stream.map(path -> path.getFileName().toString()).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override public List<String> projectIds() { return List.of(ID); }
    @Override public boolean hasContent(String dir) { return !list(ID, dir).isEmpty(); }
}
