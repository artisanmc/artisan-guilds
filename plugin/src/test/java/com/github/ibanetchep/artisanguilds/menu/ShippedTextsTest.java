package com.github.ibanetchep.artisanguilds.menu;

import com.github.ibanetchep.artisanguilds.service.Msg;
import net.artisanmc.modules.api.template.TemplateDeclaration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The texts of the menus and dialogs the module ships, kept in its lang files under {@code guilds.}. */
class ShippedTextsTest {

    private static final List<String> LANGUAGES = List.of("en", "fr", "es", "pt", "de", "ru", "pl", "zh");
    private static final Pattern KEY = Pattern.compile("\\{i18n:([^}\"]+)}");

    @Test
    void everyShippedTextIsWrittenInEachLanguage() throws Exception {
        Set<String> keys = shippedKeys();
        assertFalse(keys.isEmpty());
        for (String lang : LANGUAGES) {
            YamlConfiguration file = langFile(lang);
            List<String> missing = new ArrayList<>();
            for (String key : keys) if (!file.isSet(key)) missing.add(key);
            assertEquals(List.of(), missing, lang);
        }
    }

    @Test
    void everyMessageKeepsItsPlaceholdersInEachLanguage() throws Exception {
        YamlConfiguration english = langFile("en");
        Pattern placeholder = Pattern.compile("%[a-zA-Z0-9_]+%");
        for (String lang : LANGUAGES) {
            YamlConfiguration file = langFile(lang);
            for (Msg message : Msg.values()) {
                String key = message.key();
                String value = file.getString(key);
                assertNotNull(value, lang + " " + key);
                assertFalse(value.isBlank(), lang + " " + key);
                assertEquals(placeholder.matcher(english.getString(key)).results().map(m -> m.group()).sorted().toList(),
                        placeholder.matcher(value).results().map(m -> m.group()).sorted().toList(), lang + " " + key);
            }
        }
    }

    @Test
    void theShippedTextsAreTheModulesOwnKeys() {
        for (String key : shippedKeys()) assertTrue(key.startsWith("guilds."), key);
    }

    private static Set<String> shippedKeys() {
        TemplateDeclaration files = TemplateDeclaration.fromResources(ShippedTextsTest.class.getClassLoader(),
                GuildsModule.SYSTEM_ROOT, GuildsModule.SYSTEM, GuildsModule.SYSTEM_VERSION, GuildsModule.SYSTEM_FILES).build();
        Set<String> keys = new TreeSet<>();
        for (String path : files.getPaths()) {
            Matcher m = KEY.matcher(new String(files.getFile(path), StandardCharsets.UTF_8));
            while (m.find()) keys.add(m.group(1).trim());
        }
        return keys;
    }

    private static YamlConfiguration langFile(String lang) throws Exception {
        try (var in = ShippedTextsTest.class.getResourceAsStream("/lang/" + lang + ".yml")) {
            assertNotNull(in, lang);
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }
}
