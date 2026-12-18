package com.github.ibanetchep.artisanguilds;

import com.github.ibanetchep.artisanguilds.api.ArtisanGuildsApi;
import com.github.ibanetchep.artisanguilds.api.GuildLevelInfo;
import com.github.ibanetchep.artisanguilds.chat.ChatListener;
import com.github.ibanetchep.artisanguilds.chat.GuildChat;
import com.github.ibanetchep.artisanguilds.chest.GuildChestService;
import com.github.ibanetchep.artisanguilds.command.GuildCommands;
import com.github.ibanetchep.artisanguilds.command.GuildSuggestions;
import com.github.ibanetchep.artisanguilds.command.PlayerLookup;
import com.github.ibanetchep.artisanguilds.menu.GuildsModule;
import com.github.ibanetchep.artisanguilds.model.GuildData;
import com.github.ibanetchep.artisanguilds.model.GuildRegistry;
import com.github.ibanetchep.artisanguilds.placeholder.GuildPlaceholders;
import com.github.ibanetchep.artisanguilds.service.AllianceService;
import com.github.ibanetchep.artisanguilds.service.BankService;
import com.github.ibanetchep.artisanguilds.service.GuildEconomy;
import com.github.ibanetchep.artisanguilds.service.GuildLeveling;
import com.github.ibanetchep.artisanguilds.service.GuildMessages;
import com.github.ibanetchep.artisanguilds.service.GuildService;
import com.github.ibanetchep.artisanguilds.service.RankService;
import com.github.ibanetchep.artisanguilds.service.VaultEconomy;
import com.github.ibanetchep.artisanguilds.settings.ConfigSettingsMove;
import com.github.ibanetchep.artisanguilds.settings.GuildSettings;
import com.github.ibanetchep.artisanguilds.storage.GuildChestRepository;
import com.github.ibanetchep.artisanguilds.storage.GuildRepository;
import com.github.ibanetchep.artisanguilds.storage.GuildSchema;
import com.github.ibanetchep.artisanguilds.storage.GuildStore;
import com.github.ibanetchep.artisanguilds.storage.GuildTables;
import com.github.ibanetchep.artisanguilds.sync.GuildSync;
import net.artisanmc.modules.api.ArtisanAPI;
import net.artisanmc.modules.api.network.NetworkApi;
import net.artisanmc.modules.api.playercommand.PlayerCommandDeclaration;
import net.artisanmc.modules.api.translation.MessageBundleDeclaration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import javax.sql.DataSource;
import java.io.File;
import java.sql.SQLException;
import java.util.NavigableMap;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/** Builds every object of ArtisanGuilds at start, hands each its dependencies, and stops them. */
final class GuildsLifecycle {

    private final JavaPlugin plugin;
    private final ArtisanAPI api;
    private final Logger logger;
    private final ExecutorService databaseWriter =
            Executors.newSingleThreadExecutor(r -> new Thread(r, "ArtisanGuilds-database"));
    private @Nullable GuildChestService chest;

    GuildsLifecycle(JavaPlugin plugin, ArtisanAPI api) {
        this.plugin = plugin;
        this.api = api;
        this.logger = plugin.getLogger();
    }

    Guilds start() throws SQLException {
        DataSource dataSource = api.getDatabase().dataSource(plugin);
        GuildTables tables = migratedTables(dataSource);
        File legacyDir = new File(plugin.getDataFolder(), GuildsModule.LEGACY_DIR);
        File moduleFolder = api.getProjectRoots().moduleFolder(GuildsModule.FOLDER, GuildsModule.ID, legacyDir);
        new ConfigSettingsMove(plugin).into(moduleFolder);
        ConfigurationSection settings = settings(moduleFolder);

        NetworkApi network = api.getNetwork();
        PaperPlatform platform = new PaperPlatform(api.getScheduler().forPlugin(plugin), network);
        GuildData.online = platform::isOnline;

        GuildRepository repository = new GuildRepository(dataSource, tables);
        GuildStore store = new GuildStore(repository, databaseWriter, network, logger);
        GuildRegistry registry = loadedRegistry(repository);
        GuildMessages messages = new GuildMessages(api.getTranslations().register(
                MessageBundleDeclaration.files(plugin, ArtisanGuildsPlugin.TABLES, "en", "fr", "es", "pt", "de", "ru", "pl")
                        .withDefaultLang(settings.getString("language")).inFolder(moduleFolder)),
                api.getText(), platform);
        GuildEconomy economy = plugin.getServer().getPluginManager().getPlugin("Vault") != null
                ? new VaultEconomy(api.getText()) : VaultEconomy.NONE;
        GuildLeveling leveling = new GuildLeveling(
                GuildLeveling.read(settings.getConfigurationSection("levels"), logger), store);
        GuildSync sync = new GuildSync(registry, repository, databaseWriter, platform, logger);
        sync.subscribe(plugin, network);

        BankService bank = new BankService(registry, store, economy, messages);
        GuildChestService chest = new GuildChestService(registry, leveling, messages, store,
                new GuildChestRepository(dataSource, tables), settings.getBoolean("chest.enabled", true), logger);
        this.chest = chest;
        Guilds guilds = new Guilds(registry, store, leveling, sync,
                new GuildService(registry, store, leveling, messages, platform, network, sync, chest::isEmpty), bank,
                new RankService(registry, store, messages, api.getText()),
                new AllianceService(registry, store, messages, network, sync), chest);

        plugin.getServer().getPluginManager().registerEvents(chest, plugin);
        plugin.getServer().getPluginManager().registerEvents(new ChatListener(registry, store,
                new GuildChat(registry, messages, logger), messages), plugin);
        plugin.getServer().getServicesManager().register(ArtisanGuildsApi.class,
                new GuildsApiImpl(registry, store, bank, leveling), plugin, ServicePriority.Normal);
        registerPlaceholders(registry, messages);
        api.getModules().register(new GuildsModule(guilds, messages, commands(guilds, messages),
                () -> reloadSettings(moduleFolder, messages, leveling, chest), logger, legacyDir));
        return guilds;
    }

    void stop() {
        plugin.getServer().getServicesManager().unregisterAll(plugin);
        if (api.getModules().has(GuildsModule.ID)) api.getModules().unregister(GuildsModule.ID);
        if (chest != null) chest.shutdown();
        databaseWriter.shutdown();
        try {
            // Artisan closes the pool after 5 seconds: the queued writes get 4.
            if (!databaseWriter.awaitTermination(4, TimeUnit.SECONDS)) {
                logger.warning("Some guild changes were still being saved at shutdown.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private GuildTables migratedTables(DataSource dataSource) throws SQLException {
        GuildTables tables = new GuildTables(api.getDatabase().tablePrefix(ArtisanGuildsPlugin.TABLES));
        GuildSchema.Result schema = new GuildSchema(dataSource, api.getDatabase().getDialect(), tables).migrate();
        if (schema.created()) logger.info("Guild tables created (" + tables.prefix() + "*).");
        if (schema.upgraded()) logger.info("Guild tables upgraded from version " + schema.fromVersion()
                + " to " + schema.toVersion() + ".");
        return tables;
    }

    private GuildRegistry loadedRegistry(GuildRepository repository) throws SQLException {
        GuildRegistry registry = new GuildRegistry();
        for (GuildData guild : registry.load(repository.loadAll())) {
            logger.warning("Guild " + guild.getName() + " had no rank: the default ranks were given to it.");
            repository.saveGuild(guild);
            for (UUID id : guild.getMembers().keySet()) repository.saveMember(guild.getMember(id));
        }
        return registry;
    }

    private PlayerCommandDeclaration commands(Guilds guilds, GuildMessages messages) {
        NetworkApi network = api.getNetwork();
        return new GuildCommands(guilds, messages, api.getText(),
                PlayerLookup.of(network.getPresence(), plugin.getServer()),
                new GuildSuggestions(guilds.registry(), () -> network.getPresence().getOnline(),
                        id -> plugin.getServer().getOfflinePlayer(id).getName()),
                this::reload, player -> player.performCommand("lands guild"),
                player -> api.getMenus().open(player, GuildCommands.MAIN_MENU), logger)
                .declaration(true);
    }

    private void registerPlaceholders(GuildRegistry registry, GuildMessages messages) {
        try {
            api.getPlaceholders().register(GuildPlaceholders.NAMESPACE, new GuildPlaceholders(registry, messages), true);
        } catch (IllegalStateException e) {
            logger.warning("%" + GuildPlaceholders.NAMESPACE + "_…% not registered: " + e.getMessage()
                    + " (is MSGuilds still installed?)");
        }
    }

    /** {@code /guild reload}: the module's folder as a Deploy reads it. */
    private void reload() {
        api.getProject().reload(GuildsModule.ID);
    }

    private void reloadSettings(File moduleFolder, GuildMessages messages, GuildLeveling leveling,
                                GuildChestService chest) {
        ConfigurationSection settings = settings(moduleFolder);
        String language = settings.getString("language");
        if (language != null && !language.equalsIgnoreCase(messages.defaultLang())) {
            logger.warning(GuildSettings.PATH + ": language '" + language + "' applies at the next restart (now '"
                    + messages.defaultLang() + "').");
        }
        boolean chestEnabled = settings.getBoolean("chest.enabled", true);
        if (chestEnabled != chest.isEnabled()) {
            logger.warning(GuildSettings.PATH + ": chest.enabled '" + chestEnabled + "' applies at the next restart (now '"
                    + chest.isEnabled() + "').");
        }
        NavigableMap<Integer, GuildLevelInfo> levels =
                GuildLeveling.read(settings.getConfigurationSection("levels"), logger);
        if (levels.isEmpty()) {
            logger.warning(GuildSettings.PATH + " defines no level: the previous levels stay.");
            return;
        }
        leveling.replace(levels);
    }

    private ConfigurationSection settings(File moduleFolder) {
        return GuildSettings.load(moduleFolder, plugin::getResource, logger);
    }
}
