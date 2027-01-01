package com.github.ibanetchep.artisanguilds.chest;

import com.github.ibanetchep.artisanguilds.Fixture;
import com.github.ibanetchep.artisanguilds.GuildPlatform;
import com.github.ibanetchep.artisanguilds.api.GuildLevelInfo;
import com.github.ibanetchep.artisanguilds.service.GuildLeveling;
import com.github.ibanetchep.artisanguilds.service.GuildMessages;
import com.github.ibanetchep.artisanguilds.service.GuildService;
import com.github.ibanetchep.artisanguilds.service.Msg;
import com.github.ibanetchep.artisanguilds.storage.GuildChestRepository;
import com.github.ibanetchep.artisanguilds.storage.GuildRepository;
import com.github.ibanetchep.artisanguilds.storage.GuildSchema;
import com.github.ibanetchep.artisanguilds.storage.GuildStore;
import com.github.ibanetchep.artisanguilds.sync.GuildSync;
import net.artisanmc.modules.api.database.DatabaseDialect;
import net.artisanmc.modules.api.text.TextApi;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GuildChestServiceTest {

    private static final class Harness {
        final AtomicBoolean failDb = new AtomicBoolean();
        final Queue<Runnable> writerQueue = new ArrayDeque<>();
        final Queue<Runnable> globalQueue = new ArrayDeque<>();
        final Fixture.RecordingBundle bundle = new Fixture.RecordingBundle();
        final com.github.ibanetchep.artisanguilds.model.GuildRegistry registry = new com.github.ibanetchep.artisanguilds.model.GuildRegistry();
        final GuildRepository repository;
        final GuildChestRepository chestRepo;
        final GuildService guilds;
        final GuildChestService chest;
        final GuildPlatform platform;

        Harness() throws SQLException {
            JdbcDataSource h2 = new JdbcDataSource();
            h2.setURL("jdbc:h2:mem:guilds-chest-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
            new GuildSchema(h2, DatabaseDialect.H2, Fixture.TABLES).migrate();
            DataSource flaky = new DelegatingDataSource(h2, failDb);

            Logger logger = Logger.getLogger("GuildChestServiceTest");
            Fixture.RecordingNetwork network = new Fixture.RecordingNetwork();
            platform = new GuildPlatform() {
                @Override public Player player(UUID id) { return null; }
                @Override public boolean isOnline(UUID id) { return false; }
                @Override public void sendRemote(UUID id, String miniMessage) { }
                @Override public void callEvent(Event event) { }
                @Override public void global(Runnable task) { globalQueue.add(task); }
                @Override public void onThreadOf(HumanEntity player, Runnable task) { task.run(); }
                @Override public boolean sharesInventories() { return true; }
                @Override public void later(long ticks, Runnable task) { }
            };
            repository = new GuildRepository(h2, Fixture.TABLES);
            chestRepo = new GuildChestRepository(flaky, Fixture.TABLES);
            GuildStore store = new GuildStore(repository, writerQueue::add, network, logger);
            GuildSync sync = new GuildSync(registry, repository, Runnable::run, platform, logger);
            TreeMap<Integer, GuildLevelInfo> levels = new TreeMap<>();
            levels.put(0, new GuildLevelInfo(0, 0, 0));
            GuildLeveling leveling = new GuildLeveling(levels, store);
            GuildMessages messages = new GuildMessages(bundle, TextApi.NOOP, platform);
            guilds = new GuildService(registry, store, leveling, messages, platform, network, sync, id -> true);
            ItemStack item = mock(ItemStack.class);
            when(item.isEmpty()).thenReturn(false);
            chest = new GuildChestService(registry, leveling, messages, store, chestRepo, platform, false, logger,
                    bytes -> new ItemStack[]{item});
        }

        UUID createGuild(String ownerName, String guildName) {
            Player owner = mock(Player.class);
            when(owner.getUniqueId()).thenReturn(UUID.randomUUID());
            when(owner.getName()).thenReturn(ownerName);
            guilds.createGuild(owner, guildName);
            drainWriter();
            return registry.byName(guildName).getId();
        }

        void drainWriter() {
            while (!writerQueue.isEmpty()) writerQueue.poll().run();
        }

        void drainGlobal() {
            while (!globalQueue.isEmpty()) globalQueue.poll().run();
        }
    }

    private record DelegatingDataSource(DataSource delegate, AtomicBoolean fail) implements DataSource {
        @Override public Connection getConnection() throws SQLException {
            if (fail.get()) throw new SQLException("database down");
            return delegate.getConnection();
        }
        @Override public Connection getConnection(String username, String password) throws SQLException {
            return getConnection();
        }
        @Override public PrintWriter getLogWriter() throws SQLException { return delegate.getLogWriter(); }
        @Override public void setLogWriter(PrintWriter out) throws SQLException { delegate.setLogWriter(out); }
        @Override public void setLoginTimeout(int seconds) throws SQLException { delegate.setLoginTimeout(seconds); }
        @Override public int getLoginTimeout() throws SQLException { return delegate.getLoginTimeout(); }
        @Override public Logger getParentLogger() throws SQLFeatureNotSupportedException { return delegate.getParentLogger(); }
        @Override public <T> T unwrap(Class<T> iface) throws SQLException { return delegate.unwrap(iface); }
        @Override public boolean isWrapperFor(Class<?> iface) throws SQLException { return delegate.isWrapperFor(iface); }
    }

    @Test
    void hotEnableLoadsStoredChestsAndHotDisableClearsThem() throws Exception {
        Harness h = new Harness();
        UUID guild = h.createGuild("Iban", "Alpha");
        h.chestRepo.save(guild, 1, new byte[]{1, 2, 3});
        assertFalse(h.chest.isEnabled());

        h.chest.setEnabled(true);
        assertFalse(h.chest.isEnabled(), "stays disabled until async DB load completes");
        h.drainWriter();
        assertFalse(h.chest.isEnabled(), "stays disabled until applied on global thread");
        h.drainGlobal();

        assertTrue(h.chest.isEnabled());
        assertFalse(h.chest.isEmpty(guild));

        h.chest.setEnabled(false);
        assertFalse(h.chest.isEnabled());

        Player player = mock(Player.class);
        h.chest.open(player, 1);
        assertTrue(h.bundle.got(player, Msg.CHEST_DISABLED));
    }

    @Test
    void rapidDisableBeforeAsyncLoadFinishesDropsStaleLoad() throws Exception {
        Harness h = new Harness();
        UUID guild = h.createGuild("Iban", "Alpha");
        h.chestRepo.save(guild, 1, new byte[]{1});

        h.chest.setEnabled(true);
        h.drainWriter();
        h.chest.setEnabled(false);
        h.drainGlobal();

        assertFalse(h.chest.isEnabled());
    }

    @Test
    void guildDisbandedWhileLoadIsInFlightIsSkipped() throws Exception {
        Harness h = new Harness();
        UUID guild = h.createGuild("Iban", "Alpha");
        h.chestRepo.save(guild, 1, new byte[]{1});

        h.chest.setEnabled(true);
        h.drainWriter();
        h.registry.remove(guild);
        h.drainGlobal();

        assertTrue(h.chest.isEnabled());
        assertTrue(h.chest.isEmpty(guild));
    }

    @Test
    void databaseErrorResetsDesiredSoNextReloadRetries() throws Exception {
        Harness h = new Harness();
        UUID guild = h.createGuild("Iban", "Alpha");
        h.chestRepo.save(guild, 1, new byte[]{1});
        h.failDb.set(true);

        h.chest.setEnabled(true);
        h.drainWriter();
        h.drainGlobal();
        assertFalse(h.chest.isEnabled());

        h.failDb.set(false);
        h.chest.setEnabled(true);
        h.drainWriter();
        h.drainGlobal();
        assertTrue(h.chest.isEnabled());
        assertFalse(h.chest.isEmpty(guild));
    }
}
