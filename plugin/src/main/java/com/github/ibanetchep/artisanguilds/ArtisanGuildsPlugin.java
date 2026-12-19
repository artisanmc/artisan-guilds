package com.github.ibanetchep.artisanguilds;

import com.github.ibanetchep.artisanguilds.api.ArtisanGuildsApi;
import net.artisanmc.modules.api.Artisan;
import net.artisanmc.modules.api.ArtisanAPI;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.util.logging.Level;

/** Entry point: finds a compatible Artisan, then starts the guilds on it. Without one, it disables itself and says why. */
public final class ArtisanGuildsPlugin extends JavaPlugin {

    /** The oldest Artisan API this plugin runs on. */
    public static final String MIN_API_VERSION = "1.28.0";
    /** First Artisan release providing the required API. */
    public static final String MIN_ARTISAN_VERSION = "1.1.0";

    /** The namespace of the tables: {@code artisan_guilds_*} by default. */
    public static final String TABLES = "guilds";

    private @Nullable GuildsLifecycle lifecycle;

    @Override
    public void onEnable() {
        ArtisanAPI api = Artisan.require(this, MIN_API_VERSION);
        if (api == null) {
            getLogger().severe(getName() + " needs Artisan " + MIN_ARTISAN_VERSION + " or later.");
            return;
        }
        lifecycle = new GuildsLifecycle(this, api);
        try {
            Guilds guilds = lifecycle.start();
            getLogger().info(guilds.registry().all().size() + " guilds loaded.");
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
}
