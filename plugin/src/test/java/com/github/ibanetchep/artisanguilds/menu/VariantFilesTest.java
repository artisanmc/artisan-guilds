package com.github.ibanetchep.artisanguilds.menu;

import net.artisanmc.modules.api.template.TemplateDeclaration;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Bedrock and textured versions of the menus the module ships. */
class VariantFilesTest {

    private static final Pattern OTHER_CLICK =
            Pattern.compile("^\\s*(right|shift_left|shift_right|middle|drop)\\s*:", Pattern.MULTILINE);
    /** An image a menu names: a button's {@code asset:} or a title layer's {@code asset_id:}. */
    private static final Pattern NAMED = Pattern.compile("\\basset(?:_id)?:\\s*\"?([a-z0-9_.:/]+)");
    /** An image a menu gives a component: its {@code icon} or {@code image}. */
    private static final Pattern ICON = Pattern.compile("\\b(?:icon|image):\\s*([a-z0-9_.:/]+)");
    /** The base's 16 x 16 icons the menus give the base's {@code card}. */
    private static final Set<String> BASE_ICONS = Set.of("icons/people", "icons/medal", "icons/chest", "icons/home");
    private static TemplateDeclaration files() {
        return TemplateDeclaration.fromResources(VariantFilesTest.class.getClassLoader(), GuildsModule.SYSTEM_ROOT,
                GuildsModule.SYSTEM, GuildsModule.SYSTEM_VERSION, GuildsModule.SYSTEM_FILES).build();
    }

    /**
     * A variant's menu takes the inputs of the module's menu (Artisan leaves it out otherwise, and
     * its players silently get the module's), and the Bedrock versions only use the left click,
     * the only one Bedrock sends.
     */
    @Test
    void variantsKeepTheInputsAndBedrockOnlyTaps() {
        TemplateDeclaration files = files();
        int bedrock = 0, textured = 0;
        for (String path : files.getPaths()) {
            if (!path.startsWith("variants/")) continue;
            String[] parts = path.split("/", 3);
            String text = new String(files.getFile(path), StandardCharsets.UTF_8);
            Map<String, Object> variant = new Yaml().load(text);
            assertNotNull(files.getFile(parts[2]), parts[2]);
            Map<String, Object> module = new Yaml().load(new String(files.getFile(parts[2]), StandardCharsets.UTF_8));
            assertEquals(module.get("inputs"), variant.get("inputs"), path);
            if (parts[1].equals("bedrock")) {
                bedrock++;
                assertFalse(OTHER_CLICK.matcher(text).find(), path);
            } else {
                textured++;
            }
        }
        assertEquals(4, bedrock);
        // Every menu of the module.
        assertEquals(files.getPaths().stream().filter(p -> p.startsWith("menus/")).count(), textured);
    }

    /**
     * The textured menus draw with Artisan's base library: a name they write is the base's
     * ({@code artisan:<path>}, or an {@code icons/}, {@code buttons/} path a component takes from
     * the base), one of the module's two icons, or one of its components named as an image. Each
     * shipped PNG's descriptor gives its real size (the pack places it by that size).
     */
    @Test
    void texturedMenusNameTheBaseOrWhatTheModuleShips() throws IOException {
        TemplateDeclaration files = files();
        Set<String> own = new TreeSet<>();
        for (String path : files.getPaths()) {
            if (path.startsWith("components/")) own.add(path.substring("components/".length(), path.length() - ".yml".length()));
            if (!path.startsWith("assets/") || !path.endsWith(".png")) continue;
            String name = path.substring("assets/textures/".length(), path.length() - ".png".length());
            own.add(name);
            byte[] descriptor = files.getFile(path.substring(0, path.length() - ".png".length()) + ".yml");
            assertNotNull(descriptor, name + ".yml");
            Map<String, Object> size = new Yaml().load(new String(descriptor, StandardCharsets.UTF_8));
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(files.getFile(path)));
            assertEquals(image.getWidth(), size.get("width"), name);
            assertEquals(image.getHeight(), size.get("height"), name);
        }
        for (String path : files.getPaths()) {
            if (!path.startsWith("variants/textured/")) continue;
            String text = new String(files.getFile(path), StandardCharsets.UTF_8);
            for (Pattern p : List.of(NAMED, ICON)) {
                Matcher m = p.matcher(text);
                while (m.find()) {
                    String name = m.group(1);
                    if (name.startsWith("artisan:") || name.startsWith("icons/small/") || name.startsWith("buttons/")) continue;
                    if (BASE_ICONS.contains(name)) continue;
                    assertTrue(own.contains(name), path + " names " + name);
                }
            }
        }
    }

    /**
     * Every component the module ships is named by one of its textured menus: the base draws the
     * rest (version 11 dropped the former image names nothing named any more).
     */
    @Test
    void everyShippedComponentIsUsed() {
        TemplateDeclaration files = files();
        StringBuilder menus = new StringBuilder();
        for (String path : files.getPaths())
            if (path.startsWith("variants/textured/")) menus.append(new String(files.getFile(path), StandardCharsets.UTF_8));
        for (String path : files.getPaths()) {
            if (!path.startsWith("components/")) continue;
            String name = path.substring("components/".length(), path.length() - ".yml".length());
            assertTrue(Pattern.compile("\\b" + name + "\\b").matcher(menus).find(), name + " is named by no menu");
            Map<String, Object> doc = new Yaml().load(new String(files.getFile(path), StandardCharsets.UTF_8));
            assertTrue(doc.get("as").equals("texture") || doc.get("as").equals("glyph"), name);
            assertNotNull(doc.get("width"), name);
            assertNotNull(doc.get("height"), name);
            assertTrue(((List<?>) doc.get("parts")).size() > 0, name);
            // A part is stretched only with both sides: one alone leaves it at its own size.
            for (Object part : (List<?>) doc.get("parts")) {
                Map<?, ?> p = (Map<?, ?>) part;
                assertEquals(p.containsKey("width"), p.containsKey("height"), name + ": width and height together");
            }
        }
    }
}
