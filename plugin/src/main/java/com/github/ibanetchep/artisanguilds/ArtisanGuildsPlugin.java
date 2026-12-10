package com.github.ibanetchep.artisanguilds;

import com.github.ibanetchep.artisanguilds.api.ArtisanGuildsApi;
import net.artisanmc.modules.api.ArtisanAPI;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.util.logging.Level;

/** Entry point: finds a compatible Artisan, then starts the guilds on it. Without one, it disables itself and says why. */
public final class ArtisanGuildsPlugin extends JavaPlugin {

    /** The oldest Artisan API this plugin runs on. */
    public static final String MIN_API_VERSION = "1.27.0";

    /** The namespace of the tables: {@code artisan_guilds_*} by default. */
    public static final String TABLES = "guilds";

    private @Nullable GuildsLifecycle lifecycle;

    @Override
    public void onEnable() {
        ArtisanAPI api = resolveArtisan();
        if (api == null) {
            disable();
            return;
        }
        lifecycle = new GuildsLifecycle(this, api);
        try {
            Guilds guilds = lifecycle.start();
            getLogger().info(guilds.registry().all().size() + " guilds loaded (Artisan API " + api.getApiVersion() + ").");
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "The database is not available, ArtisanGuilds is disabled. "
                    + "Check plugins/Artisan/environment.yml.", e);
            disable();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "ArtisanGuilds could not start and is disabled.", e);
            disable();
        }
    }

    @Override
    public void onDisable() {
        if (lifecycle != null) lifecycle.stop();
        lifecycle = null;
    }

    /** The API other plugins use; null while ArtisanGuilds is disabled. Same as {@link ArtisanGuildsApi#get()}. */
    public static @Nullable ArtisanGuildsApi api() {
        return ArtisanGuildsApi.get();
    }

    private void disable() {
        getServer().getPluginManager().disablePlugin(this);
    }

    private @Nullable ArtisanAPI resolveArtisan() {
        try {
            ArtisanAPI found = getServer().getServicesManager().load(ArtisanAPI.class);
            if (found == null) {
                getLogger().severe("Artisan is required but its API is not available. "
                        + "Install Artisan (API " + MIN_API_VERSION + "+) next to ArtisanGuilds.");
                return null;
            }
            if (!found.isCompatibleWith(MIN_API_VERSION)) {
                getLogger().severe("Artisan API " + found.getApiVersion() + " is too old: ArtisanGuilds needs "
                        + MIN_API_VERSION + "+ (same major). Update Artisan.");
                return null;
            }
            return found;
        } catch (LinkageError e) {
            getLogger().log(Level.SEVERE, "Installed Artisan is incompatible: ArtisanGuilds needs API "
                    + MIN_API_VERSION + "+.", e);
            return null;
        }
    }
}
