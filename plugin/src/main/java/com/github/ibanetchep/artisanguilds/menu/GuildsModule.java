package com.github.ibanetchep.artisanguilds.menu;

import com.github.ibanetchep.artisanguilds.Guilds;
import com.github.ibanetchep.artisanguilds.model.GuildRegistry;
import com.github.ibanetchep.artisanguilds.settings.GuildSettings;
import com.github.ibanetchep.artisanguilds.service.GuildMessages;
import net.artisanmc.modules.api.ArtisanAPI;
import net.artisanmc.modules.api.ArtisanModule;
import net.artisanmc.modules.api.action.ActionDeclaration;
import net.artisanmc.modules.api.action.ActionHandler;
import net.artisanmc.modules.api.datasource.DataSourceDeclaration;
import net.artisanmc.modules.api.datasource.DataSourceField;
import net.artisanmc.modules.api.model.ModelField;
import net.artisanmc.modules.api.model.ModelFieldType;
import net.artisanmc.modules.api.playercommand.PlayerCommandDeclaration;
import net.artisanmc.modules.api.template.TemplateDeclaration;
import net.artisanmc.modules.api.variable.ModuleVariableDeclaration;
import net.artisanmc.modules.api.variable.VariableScope;
import net.artisanmc.modules.api.variable.VariableType;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * ArtisanGuilds inside Artisan:
 * <ul>
 *   <li>the guilds project registered before settings, messages and commands are loaded;</li>
 *   <li>{@code /guild} and its sub-commands, owned by the module: Artisan writes them as
 *       {@code commands/guild.yaml} of that project, a system file the admin edits in the editor
 *       (name, aliases, permissions, cooldown, steps around the code) and resets to this jar's;</li>
 *   <li>its system menus and dialogs, kept there by Artisan and opened by id: {@code guilds:main}
 *       (from {@code /guild}), {@code guilds:members} ({@code /guild members}), {@code guilds:ranks}
 *       ({@code /guild ranks}), {@code guilds:rank_permissions}, {@code guilds:rank_delete_confirm},
 *       {@code guilds:disband_confirm} ({@code /guild disband}), the dialogs {@code guilds:rank_create},
 *       {@code guilds:rank_rename} and {@code guilds:kick}. Their buttons run the {@code /guild}
 *       sub-commands through {@code module_command};</li>
 *   <li>the data sources {@code guilds:viewer}, {@code guilds:guild}, {@code guilds:ranks},
 *       {@code guilds:rank_permissions} and {@code guilds:members} ({@link GuildMenuData});</li>
 *   <li>the actions {@code guilds:rank_*} of the ranks menus ({@link GuildMenuActions});</li>
 *   <li>the module Variable {@code guilds.has_guild}: {@code /guild}'s file
 *       reads it to choose between the menu and the help, and any Document may.</li>
 * </ul>
 */
public final class GuildsModule implements ArtisanModule {

    public static final String ID = "guilds";
    /** The module's project slug: the {@code guilds} of {@code guilds:ranks}. */
    public static final String FOLDER = "guilds";
    /** Former module directory under the plugin's data folder, adopted once by Artisan. */
    public static final String LEGACY_DIR = "artisan_module";

    public static final List<String> LANGUAGES = List.of("en", "fr", "es", "pt", "de", "ru", "pl", "zh");

    /** The shipped menus, dialogs and languages: raise {@link #SYSTEM_VERSION} whenever one of them changes. */
    static final String SYSTEM = "guilds_menus";
    static final int SYSTEM_VERSION = 22;
    static final String SYSTEM_ROOT = "artisan-system/guilds";
    static final List<String> SYSTEM_FILES = List.of(
            "menus/main.yml",
            "menus/members.yml",
            "menus/ranks.yml",
            "menus/rank_permissions.yml",
            "menus/rank_delete_confirm.yml",
            "menus/disband_confirm.yml",
            "menus/alliances.yml",
            "menus/alliance_end_confirm.yml",
            "dialogs/rank_create.yml",
            "dialogs/rank_rename.yml",
            "dialogs/kick.yml",
            "dialogs/alliance_offer.yml");

    public static final String VIEWER = "guilds:viewer";
    public static final String GUILD = "guilds:guild";
    public static final String RANKS = "guilds:ranks";
    public static final String RANK_PERMISSIONS = "guilds:rank_permissions";
    public static final String MEMBERS = "guilds:members";
    public static final String ALLIANCES = "guilds:alliances";

    public static final String RANK_MOVE = "guilds:rank_move";
    public static final String RANK_DELETE = "guilds:rank_delete";
    public static final String RANK_RENAME = "guilds:rank_rename";
    public static final String RANK_CREATE = "guilds:rank_create";
    public static final String RANK_PERMISSION = "guilds:rank_permission";

    private final PlayerCommandDeclaration commands;
    private final GuildMenuData data;
    private final GuildMenuActions actions;
    private final GuildRegistry registry;
    /** Reads settings/settings.yml again: a Deploy may have changed the levels. */
    private final Runnable reloadSettings;
    private final Logger logger;

    public GuildsModule(Guilds guilds, GuildMessages messages, PlayerCommandDeclaration commands,
                        Runnable reloadSettings, Logger logger) {
        this.commands = commands;
        this.data = new GuildMenuData(guilds.registry(), guilds.leveling(), messages);
        this.actions = new GuildMenuActions(guilds.registry(), guilds.ranks(), messages);
        this.registry = guilds.registry();
        this.reloadSettings = reloadSettings;
        this.logger = logger;
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getSchemaVersion() {
        return "guilds/v1";
    }

    @Override
    public int getCommandTemplateVersion() {
        return 4;
    }

    @Override
    public void onEnable(ArtisanAPI api) {
        // Registered from here, the commands belong to the module: their file goes in its folder.
        api.getPlayerCommands().register(commands);
        registerSystemFiles(api);
        registerSettings(api);
        registerDataSources(api);
        registerActions(api);
        registerVariables(api);
    }

    /** What a Document may read of a player's guild computed from memory at each read. */
    private void registerVariables(ArtisanAPI api) {
        try {
            api.getVariables().declare(new ModuleVariableDeclaration("has_guild", VariableType.BOOLEAN,
                    VariableScope.PLAYER, List.of(), null,
                    Map.of("en", "The player is in a guild", "fr", "Le joueur est dans une guilde"),
                    (player, key) -> registry.member(player.getUniqueId()) != null));
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "guilds.has_guild is not available: /guild cannot open the guild menu", e);
        }
    }

    /** A Deploy, {@code /artisan reload [guilds]}, {@code /guild reload}: settings/settings.yml read again (Artisan reads the lang files). */
    @Override
    public void onReload() {
        reloadSettings.run();
    }

    @Override
    public void onDisable() {
        // Artisan removes what this module registered.
    }

    private void registerSystemFiles(ArtisanAPI api) {
        try {
            api.getTemplates().register(systemFiles());
        } catch (IllegalArgumentException | IllegalStateException e) {
            logger.log(Level.WARNING, "The guild menus are not available", e);
        }
    }

    /** The menus name their texts by key: the project needs the language files beside them. */
    static TemplateDeclaration systemFiles() {
        ClassLoader jar = GuildsModule.class.getClassLoader();
        TemplateDeclaration.Builder files = TemplateDeclaration
                .fromResources(jar, SYSTEM_ROOT, SYSTEM, SYSTEM_VERSION, SYSTEM_FILES)
                .title("Guild menus")
                .system();
        for (String lang : LANGUAGES) files.file("lang/" + lang + ".yml", languageFile(jar, lang));
        return files.build();
    }

    private static byte[] languageFile(ClassLoader jar, String lang) {
        try (InputStream in = jar.getResourceAsStream("lang/" + lang + ".yml")) {
            if (in == null) throw new IllegalArgumentException("No lang/" + lang + ".yml in the jar");
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The form of settings/settings.yml (language, levels): the Settings screen of the guilds folder. */
    private void registerSettings(ArtisanAPI api) {
        try {
            api.getModels().declare(GuildSettings.declaration());
            api.getScreens().declare(GuildSettings.SCREEN, "Settings", GuildSettings.TABLE, FOLDER, null, GuildSettings.MODEL);
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "The guild settings screen is not available", e);
        }
    }

    private void registerDataSources(ArtisanAPI api) {
        api.getDataSources().register(new DataSourceDeclaration(VIEWER, (player, params) -> data.viewer(player), List.of(
                new DataSourceField("in_guild", ModelFieldType.bool(), "The viewer is in a guild"),
                new DataSourceField("guild_name", ModelFieldType.string(), "Their guild's name"),
                new DataSourceField("rank", ModelFieldType.minimessage(), "Their rank's name"),
                new DataSourceField("is_owner", ModelFieldType.bool(), "They own the guild"),
                new DataSourceField("can_manage_ranks", ModelFieldType.bool(), "Owner, MANAGE_RANKS, or guilds.bypass"))));

        api.getDataSources().register(new DataSourceDeclaration(GUILD, (player, params) -> data.guild(player), List.of(
                new DataSourceField("id", ModelFieldType.string(), null),
                new DataSourceField("name", ModelFieldType.string(), null),
                new DataSourceField("level", ModelFieldType.integer(), null),
                new DataSourceField("max_level", ModelFieldType.integer(), "The highest level of settings/settings.yml"),
                new DataSourceField("balance", ModelFieldType.integer(), "The bank, rounded"),
                new DataSourceField("members", ModelFieldType.integer(), null),
                new DataSourceField("max_members", ModelFieldType.integer(), "At this level"),
                new DataSourceField("online", ModelFieldType.integer(), "Members online on the network"),
                new DataSourceField("owner", ModelFieldType.string(), "The founder's name"),
                new DataSourceField("rank", ModelFieldType.minimessage(), "The viewer's rank"),
                new DataSourceField("chest_pages", ModelFieldType.integer(), "0: no chest at this level"),
                new DataSourceField("chest_rows", ModelFieldType.integer(), null),
                new DataSourceField("has_home", ModelFieldType.bool(), null),
                new DataSourceField("created", ModelFieldType.string(), "dd/MM/yyyy"),
                new DataSourceField("can_manage_ranks", ModelFieldType.bool(), "Owner, MANAGE_RANKS, or guilds.bypass"),
                new DataSourceField("chat", ModelFieldType.string(), "The viewer's chat mode: public, guild or ally"),
                new DataSourceField("allies", ModelFieldType.integer(), "Guilds allied with this one"),
                new DataSourceField("alliance_offers", ModelFieldType.integer(), "Alliances offered to this guild, not answered"),
                new DataSourceField("can_manage_alliances", ModelFieldType.bool(), "Owner, MANAGE_ALLIANCES, or guilds.bypass"))));

        api.getDataSources().register(new DataSourceDeclaration(RANKS, (player, params) -> data.ranks(player), List.of(
                new DataSourceField("id", ModelFieldType.string(), "What the guilds:rank_* actions take"),
                new DataSourceField("name", ModelFieldType.minimessage(), null),
                new DataSourceField("position", ModelFieldType.integer(), "1 for the highest rank"),
                new DataSourceField("members", ModelFieldType.integer(), "Members holding it"),
                new DataSourceField("permissions", ModelFieldType.integer(), "Permissions granted"),
                new DataSourceField("top", ModelFieldType.bool(), "The highest rank"),
                new DataSourceField("bottom", ModelFieldType.bool(), "The lowest rank, that of new members"),
                new DataSourceField("can_manage", ModelFieldType.bool(), "The viewer may change its permissions: from above only"))));

        api.getDataSources().register(new DataSourceDeclaration(RANK_PERMISSIONS, data::rankPermissions, List.of(
                new DataSourceField("key", ModelFieldType.string(), "What guilds:rank_permission takes"),
                new DataSourceField("name", ModelFieldType.string(), "In the viewer's language"),
                new DataSourceField("granted", ModelFieldType.bool(), "Granted to the rank of params.rank"))));

        api.getDataSources().register(new DataSourceDeclaration(MEMBERS, (player, params) -> data.members(player), List.of(
                new DataSourceField("id", ModelFieldType.string(), "The player's UUID"),
                new DataSourceField("name", ModelFieldType.string(), null),
                new DataSourceField("rank", ModelFieldType.minimessage(), "Their rank's name"),
                new DataSourceField("rank_order", ModelFieldType.integer(), "0 for the lowest rank"),
                new DataSourceField("owner", ModelFieldType.bool(), null),
                new DataSourceField("online", ModelFieldType.bool(), "On any server of the network"),
                new DataSourceField("self", ModelFieldType.bool(), "The viewer"),
                new DataSourceField("can_promote", ModelFieldType.bool(), "As /guild promote checks it"),
                new DataSourceField("can_demote", ModelFieldType.bool(), "As /guild demote checks it"),
                new DataSourceField("can_kick", ModelFieldType.bool(), "As /guild kick checks it"))));

        api.getDataSources().register(new DataSourceDeclaration(ALLIANCES, (player, params) -> data.alliances(player), List.of(
                new DataSourceField("id", ModelFieldType.string(), null),
                new DataSourceField("name", ModelFieldType.string(), "What /guild alliance takes"),
                new DataSourceField("state", ModelFieldType.string(),
                        "ally; offer: it offered an alliance to the viewer's guild; sent: the viewer's guild offered one"),
                new DataSourceField("members", ModelFieldType.integer(), null),
                new DataSourceField("online", ModelFieldType.integer(), "Members online on the network"),
                new DataSourceField("can_manage", ModelFieldType.bool(), "The viewer may accept or end alliances"))));
    }

    private void registerActions(ArtisanAPI api) {
        ModelField rank = new ModelField("rank", ModelFieldType.string(), true)
                .withHelp("Id of a rank of the player's guild. In the shipped menus: {r.id} or {rank}.");
        ModelField name = new ModelField("name", ModelFieldType.minimessage(), true)
                .withHelp("2 to 64 characters. In the shipped dialogs: {name}.");

        api.getActionRegistry().register(new ActionDeclaration(RANK_MOVE, List.of(rank,
                new ModelField("direction", ModelFieldType.enumOf(List.of("up", "down")), true)), null, change(actions::move)));
        api.getActionRegistry().register(new ActionDeclaration(RANK_DELETE,
                List.of(rank), change(actions::delete)));
        api.getActionRegistry().register(new ActionDeclaration(RANK_RENAME,
                List.of(rank, name), null, change(actions::rename)));
        api.getActionRegistry().register(new ActionDeclaration(RANK_CREATE,
                List.of(name), change(actions::create)));
        api.getActionRegistry().register(new ActionDeclaration(RANK_PERMISSION, List.of(rank,
                new ModelField("permission", ModelFieldType.enumOf(GuildMenuData.permissionKeys()), true),
                new ModelField("granted", ModelFieldType.string())
                        .withHelp("true, false, or empty to toggle")), null, change(actions::permission)));
    }

    private ActionHandler change(ActionHandler action) {
        return (ctx, args, runtime) -> registry.changeAndGet(() -> action.execute(ctx, args, runtime));
    }
}
