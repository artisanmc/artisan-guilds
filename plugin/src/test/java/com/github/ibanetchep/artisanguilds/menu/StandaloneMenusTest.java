package com.github.ibanetchep.artisanguilds.menu;

import net.artisanmc.modules.api.template.TemplateDeclaration;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StandaloneMenusTest {
    private static final TemplateDeclaration FILES = GuildsModule.systemFiles();
    private static final Map<String, String> BEDROCK = Map.of("client_is", "bedrock");
    private static final Map<String, String> RANK = Map.of("source", "info", "alias", "r");

    @Test
    void thePluginJarContainsOnlyStandaloneGuildMenusAndDialogsInTheSystemFolder() throws IOException {
        assertEquals(Set.of("dialogs/rank_create.yml", "dialogs/rank_rename.yml", "dialogs/kick.yml", "dialogs/alliance_offer.yml"),
                Set.copyOf(FILES.getPaths().stream().filter(path -> path.startsWith("dialogs/")).toList()));
        String root = GuildsModule.SYSTEM_ROOT + "/";
        try (JarFile jar = new JarFile(System.getProperty("pluginJar"))) {
            var files = jar.stream().filter(e -> !e.isDirectory()).map(JarEntry::getName).toList();
            assertFalse(files.stream().anyMatch(path -> path.startsWith("legacy/")));
            assertEquals(GuildsModule.SYSTEM_FILES.stream().map(path -> root + path).sorted().toList(),
                    files.stream().filter(path -> path.startsWith(root)).sorted().toList());
            assertTrue(files.contains("module/settings/settings.yml"));
            for (String lang : List.of("de", "en", "es", "fr", "pl", "pt", "ru", "zh"))
                assertTrue(files.contains("lang/" + lang + ".yml"), lang);
        }
    }

    @Test
    void aNewServersProjectReceivesTheTextsItsMenusName() {
        var key = Pattern.compile("\\{i18n:([^}\"]+)}");
        for (String lang : GuildsModule.LANGUAGES) {
            Map<String, Object> texts = read("lang/" + lang + ".yml");
            for (String menu : GuildsModule.SYSTEM_FILES) {
                key.matcher(new String(FILES.getFile(menu), StandardCharsets.UTF_8)).results()
                        .forEach(m -> assertNotNull(text(texts, m.group(1)), lang + " " + menu + " " + m.group(1)));
            }
        }
    }

    private static Object text(Map<String, Object> texts, String key) {
        Object value = texts;
        for (String part : key.split("\\.")) {
            value = value instanceof Map<?, ?> map ? map.get(part) : null;
        }
        return value;
    }

    @Test
    void everyMenuHasUniqueTargetsAndWorksWithoutImages() {
        int count = 0;
        for (String path : FILES.getPaths()) {
            if (!path.startsWith("menus/")) continue;
            count++;
            Map<String, Object> menu = read(path);
            assertFalse(menu.containsKey("vanilla_texture"), path);
            assertEquals("plain", rows(menu, "title").getFirst().get("kind"), path);
            var elements = rows(menu, "elements");
            assertUniqueIds(elements, path);
            for (var element : elements) {
                String key = path + "/" + element.get("id");
                assertEquals(!Boolean.TRUE.equals(element.get("optional")), element.containsKey("positions"), key);
                assertVanillaItem(element, key);
                var states = rows(element, "states");
                assertUniqueIds(states, key);
                for (var state : states) assertVanillaItem(state, key + "/" + state.get("id"));
            }
        }
        assertEquals(8, count);
    }

    private static void assertUniqueIds(List<Map<String, Object>> rows, String path) {
        Set<String> seen = new HashSet<>();
        for (var row : rows) {
            String id = (String) row.get("id");
            assertNotNull(id, path);
            assertTrue(id.matches("[a-z][a-z0-9_]{0,63}"), path + "/" + id);
            assertTrue(seen.add(id), path + "/" + id);
        }
    }

    private static void assertVanillaItem(Map<String, Object> item, String path) {
        assertTrue(item.get("material") instanceof String material && !material.equals("AIR"), path);
        for (String field : List.of("image", "component", "parts", "looks"))
            assertFalse(item.containsKey(field), path + "/" + field);
    }

    @Test
    void extraCloseButtonsAndTheCountWaitForAThemeToPlaceThem() {
        for (String menu : List.of("members", "alliances", "ranks", "rank_permissions")) {
            var close = element(menu, "close");
            assertEquals(true, close.get("optional"), menu);
            assertEquals(Map.of("left", List.of("close_menu")), close.get("click"), menu);
        }
        var count = element("main", "member_count");
        assertEquals(true, count.get("optional"));
        assertFalse(count.containsKey("click"));
    }

    @Test
    void theMainMenuClosesUnlessThereIsAPreviousScreenToReturnTo() {
        var close = element("main", "close");
        assertEquals("49", close.get("positions"));
        assertEquals("BARRIER", close.get("material"));
        assertEquals("{i18n:guilds.common.close}", close.get("title"));
        assertEquals(Map.of("left", List.of("close_menu")), close.get("click"));

        var states = rows(close, "states");
        assertEquals(List.of("back"), ids(states));
        var back = states.getFirst();
        assertEquals(List.of(Map.of("expression", "has_previous_menu")), back.get("if"));
        assertEquals("ARROW", back.get("material"));
        assertEquals("{i18n:guilds.common.back}", back.get("title"));
        assertEquals(Map.of("left", List.of("open_previous_menu")), back.get("click"));
    }

    @Test
    void onlyManagersCanCreateRanksOrOfferAlliances() {
        var add = element("ranks", "add_rank");
        assertEquals(Map.of("source", "viewer", "alias", "v"), add.get("iterates"));
        assertEquals("53", add.get("positions"));
        assertEquals(Map.of("left", List.of(Map.of("open_dialog", "rank_create"))), add.get("click"));
        var denied = rows(add, "states").getFirst();
        assertEquals("denied", denied.get("id"));
        assertEquals(List.of(Map.of("expression", "v.can_manage_ranks == \"false\"")), denied.get("if"));
        assertFalse(denied.containsKey("click"));

        var offer = element("alliances", "offer");
        assertEquals(add.get("iterates"), offer.get("iterates"));
        assertFalse(offer.containsKey("click"));
        var allowed = rows(offer, "states").getFirst();
        assertEquals("allowed", allowed.get("id"));
        assertEquals(List.of(Map.of("expression", "v.can_manage_alliances == \"true\"")), allowed.get("if"));
        assertEquals(Map.of("left", List.of(Map.of("open_dialog", "alliance_offer"))), allowed.get("click"));
    }

    @Test
    void aTapOpensTheRankAndJavaKeepsItsShortcuts() {
        var ranks = element("ranks", "ranks");
        assertEquals(Map.of("source", "ranks", "alias", "r"), ranks.get("iterates"));
        var shortcuts = (Map<?, ?>) ranks.get("click");
        assertEquals(Set.of("left", "right", "shift_left", "shift_right"), shortcuts.keySet());
        var touch = rows(ranks, "states").getFirst();
        assertEquals(List.of(BEDROCK), touch.get("if"));
        assertEquals("{i18n:guilds.ranks.ranks.lore_gray}", touch.get("lore"));
        assertEquals(Map.of("left", shortcuts.get("left")), touch.get("click"));
        assertEquals(List.of(Map.of("open_menu", Map.of(
                "menu_id", "rank_permissions", "context", Map.of("rank", "{r.id}")))), shortcuts.get("left"));

        for (String direction : List.of("up", "down")) {
            var move = element("rank_permissions", "move_" + direction);
            assertEquals(RANK, move.get("iterates"));
            var action = Map.of("guilds:rank_move", Map.of("rank", "{r.id}", "direction", direction));
            var shortcut = (List<?>) shortcuts.get(direction.equals("up") ? "shift_right" : "shift_left");
            assertEquals(action, shortcut.getFirst());
            var refresh = Map.of("set_arg", Map.of("arg", "refresh", "value", direction + "{r.id}"));
            assertEquals(Map.of("left", List.of(action, refresh)), move.get("click"));
        }
        var delete = element("rank_permissions", "delete");
        assertEquals(RANK, delete.get("iterates"));
        assertEquals(Map.of("left", shortcuts.get("right")), delete.get("click"));
        assertEquals(List.of(Map.of("open_menu", Map.of(
                "menu_id", "rank_delete_confirm", "context", Map.of("rank", "{r.id}")))), shortcuts.get("right"));
    }

    @Test
    void confirmingDeletionReturnsToTheRanksListAndCancellingGoesBack() {
        var confirm = element("rank_delete_confirm", "confirm");
        assertEquals(RANK, confirm.get("iterates"));
        var fromPermissions = Map.of("expression", "has_previous_menu && previous_menu.id == \"rank_permissions\"");
        var leavePermissions = Map.of("if", List.of(fromPermissions), "do", List.of("open_previous_menu"));
        var fromList = Map.of("expression", "has_previous_menu && previous_menu.id == \"ranks\"");
        var returnToList = Map.of("if", List.of(fromList), "do", List.of("open_previous_menu"),
                "else", List.of(Map.of("open_menu", "ranks")));
        assertEquals(Map.of("left", List.of(leavePermissions, Map.of("guilds:rank_delete", "{r.id}"),
                returnToList)), confirm.get("click"));
        assertEquals(Map.of("left", List.of("open_previous_menu")), element("rank_delete_confirm", "cancel").get("click"));
    }

    @Test
    void aTapRevokesAnExistingPermissionBeforeFallingBackToGrant() {
        var permission = element("rank_permissions", "permissions");
        assertEquals(Map.of("source", "permissions", "alias", "p"), permission.get("iterates"));
        var states = rows(permission, "states");
        assertEquals(List.of("touch_granted", "touch_ungranted", "granted"), ids(states));
        var granted = Map.of("expression", "p.granted == \"true\"");
        assertEquals(List.of(BEDROCK, granted), states.getFirst().get("if"));
        assertEquals(List.of(BEDROCK), states.get(1).get("if"));
        assertEquals(List.of(granted), states.getLast().get("if"));
        assertEquals(states.getLast().get("click"), states.getFirst().get("click"));
        assertEquals(permission.get("click"), states.get(1).get("click"));
        for (int i = 0; i < 2; i++) {
            var toggle = Map.of("guilds:rank_permission", Map.of(
                    "rank", "{rank}", "permission", "{p.key}", "granted", Boolean.toString(i == 1)));
            var refresh = Map.of("set_arg", Map.of("arg", "refresh", "value", "{p.key}"));
            assertEquals(Map.of("left", List.of(toggle, refresh)), states.get(i).get("click"));
        }
    }

    @Test
    void bedrockCyclesTheSameGuardedMemberActionsAsJavaAndStartsWithPromote() {
        var mode = element("members", "mode");
        assertEquals("47", mode.get("positions"));
        assertEquals(element("members", "frame").get("material"), mode.get("material"));
        assertFalse(mode.containsKey("click"));
        var list = element("members", "list");
        assertEquals(Map.of("source", "members", "alias", "m"), list.get("iterates"));
        var clicks = (Map<?, ?>) list.get("click");
        var modes = rows(mode, "states");
        var members = rows(list, "states");
        var actions = List.of("demote", "kick", "promote");
        var shortcuts = Map.of("demote", "right", "kick", "shift_right", "promote", "left");
        assertEquals(actions.stream().map(action -> "touch_" + action).toList(), ids(modes));
        assertEquals(ids(modes), ids(members));
        var cycle = Map.of("set_arg_cycle_next", Map.of("arg", "mode", "list", "demote,kick,promote"));
        for (int i = 0; i < modes.size(); i++) {
            var member = members.get(i);
            String action = actions.get(i);
            var guard = action.equals("promote") ? List.of(BEDROCK)
                    : List.of(BEDROCK, Map.of("expression", "mode == \"" + action + "\""));
            assertEquals(guard, modes.get(i).get("if"));
            assertEquals(guard, member.get("if"));
            assertEquals(Map.of("left", List.of(cycle)), modes.get(i).get("click"));
            assertEquals("playerhead:{m.name}", member.get("head"));
            var steps = (List<?>) clicks.get(shortcuts.get(action));
            assertEquals(Map.of("left", steps), member.get("click"));
            var check = (Map<?, ?>) steps.getFirst();
            assertEquals(List.of(Map.of("expression", "m.can_" + action)), check.get("if"));
            assertEquals(memberActions(action), check.get("do"));
        }
    }

    private static List<?> memberActions(String action) {
        if (action.equals("kick")) return List.of(
                Map.of("open_dialog", Map.of("dialog_id", "kick", "context", Map.of("target", "{m.name}"))));
        return List.of(
                Map.of("module_command", Map.of("command", "guilds:guild." + action, "args", Map.of("member", "{m.name}"))),
                Map.of("set_arg", Map.of("arg", "refresh", "value", "1")));
    }

    private static Map<String, Object> element(String menu, String id) {
        return rows(read("menus/" + menu + ".yml"), "elements").stream()
                .filter(row -> id.equals(row.get("id"))).findFirst().orElseThrow();
    }

    private static Map<String, Object> read(String path) {
        return new Yaml().load(new String(FILES.getFile(path), StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(Map<String, Object> parent, String key) {
        return (List<Map<String, Object>>) parent.getOrDefault(key, List.of());
    }

    private static List<String> ids(List<Map<String, Object>> rows) {
        return rows.stream().map(row -> (String) row.get("id")).toList();
    }
}
