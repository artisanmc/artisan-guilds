package com.github.ibanetchep.artisanguilds.chest;

import com.github.ibanetchep.artisanguilds.GuildPlatform;
import com.github.ibanetchep.artisanguilds.api.GuildLevelInfo;
import com.github.ibanetchep.artisanguilds.api.GuildPermission;
import com.github.ibanetchep.artisanguilds.api.event.GuildPostDisbandEvent;
import com.github.ibanetchep.artisanguilds.model.GuildData;
import com.github.ibanetchep.artisanguilds.model.GuildRegistry;
import com.github.ibanetchep.artisanguilds.model.MemberData;
import com.github.ibanetchep.artisanguilds.service.GuildLeveling;
import com.github.ibanetchep.artisanguilds.service.GuildMessages;
import com.github.ibanetchep.artisanguilds.service.Msg;
import com.github.ibanetchep.artisanguilds.storage.GuildChestRepository;
import com.github.ibanetchep.artisanguilds.storage.GuildStore;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * The guild chest ({@code /guild chest [page]}): pages of items shared by the members, sized by
 * the guild's level ({@code chest-rows}, {@code chest-pages}).
 *
 * <p>A page someone has open is one Bukkit inventory shared by all its viewers, so two members
 * never hold diverging copies. It is written when its last viewer closes it, and on shutdown.
 * On Folia, where each viewer may be on a thread of their own, a page opens for one member at a time.
 * Pages beyond what the level allows (an admin lowered it) stay readable: items come out, none
 * go in.
 *
 * <p>One server holds the chest: {@code chest.enabled: false} in {@code settings/settings.yml} on
 * every other server sharing the database. There it is neither loaded nor written, and the disband
 * check asks the database. Every method that touches the pages or the sessions holds this monitor.
 */
public final class GuildChestService implements Listener {

    private static final int MAX_SIZE = 54;

    private final GuildRegistry registry;
    private final GuildLeveling leveling;
    private final GuildMessages messages;
    private final GuildStore store;
    private final GuildChestRepository repository;
    private final GuildPlatform platform;
    private final Function<byte[], ItemStack[]> deserializer;
    private final Logger logger;
    private final AtomicInteger pendingSaves = new AtomicInteger();
    private volatile boolean enabled;
    /** Target state requested by startup or the latest reload (guards async enable). */
    private boolean desired;
    private long generation;
    /** Saved contents, by guild then page (from 1). */
    private final Map<UUID, Map<Integer, ItemStack[]>> pages = new HashMap<>();
    /** What a live page held when opened, and who opened it since: for the guild's log. */
    private final Map<GuildChestHolder, Session> sessions = new HashMap<>();

    private record Session(ItemStack[] before, Set<String> viewers) {}

    public GuildChestService(GuildRegistry registry, GuildLeveling leveling, GuildMessages messages, GuildStore store,
                             GuildChestRepository repository, GuildPlatform platform, boolean enabled, Logger logger)
            throws SQLException {
        this(registry, leveling, messages, store, repository, platform, enabled, logger,
                ItemStack::deserializeItemsFromBytes);
    }

    GuildChestService(GuildRegistry registry, GuildLeveling leveling, GuildMessages messages, GuildStore store,
                      GuildChestRepository repository, GuildPlatform platform, boolean enabled, Logger logger,
                      Function<byte[], ItemStack[]> deserializer) throws SQLException {
        this.registry = registry;
        this.leveling = leveling;
        this.messages = messages;
        this.store = store;
        this.repository = repository;
        this.platform = platform;
        this.deserializer = deserializer;
        this.enabled = enabled;
        this.desired = enabled;
        this.logger = logger;
        if (enabled) loadRaw(repository.loadAll(), false);
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Switches the chest on or off at reload: closes open pages immediately, loads from DB asynchronously. */
    public synchronized void setEnabled(boolean want) {
        if (want == desired) return;
        desired = want;
        long gen = ++generation;
        if (!want) {
            enabled = false;
            closeAllSessions();
            pages.clear();
            logger.info("Guild chest disabled.");
            return;
        }
        // Run on store.writer() (FIFO) so any DB write queued by a recent disable finishes before loadAll().
        store.writer().execute(() -> {
            Map<UUID, Map<Integer, byte[]>> raw;
            try {
                raw = repository.loadAll();
            } catch (SQLException | RuntimeException e) {
                logger.log(Level.SEVERE, "Could not load guild chests from the database; chest stays disabled.", e);
                platform.global(() -> loadFailed(gen));
                return;
            }
            platform.global(() -> applyLoaded(raw, gen));
        });
    }

    private synchronized void applyLoaded(Map<UUID, Map<Integer, byte[]>> raw, long gen) {
        if (gen != generation) return;
        pages.clear();
        loadRaw(raw, true);
        enabled = true;
        logger.info("Guild chest enabled (" + pages.size() + " guild(s) loaded).");
    }

    private synchronized void loadFailed(long gen) {
        if (gen == generation) desired = false;
    }

    public synchronized void open(Player player, @Nullable Integer requestedPage) {
        if (!enabled) {
            messages.send(player, Msg.CHEST_DISABLED);
            return;
        }
        MemberData member = registry.member(player.getUniqueId());
        if (member == null) {
            messages.send(player, Msg.ERROR_NOT_GUILD_MEMBER);
            return;
        }
        GuildData guild = member.getGuild();
        GuildLevelInfo info = leveling.info(guild);
        int page = requestedPage == null ? 1 : requestedPage;
        boolean saved = !isEmpty(stored(guild.getId(), page));

        if (info.chestPages() == 0 && !saved && page == 1) {
            messages.send(player, Msg.CHEST_LOCKED, "level", leveling.chestUnlockLevel());
            return;
        }
        if (page < 1 || (page > info.chestPages() && !saved)) {
            messages.send(player, Msg.CHEST_PAGE_UNAVAILABLE, "page", page, "pages", info.chestPages());
            return;
        }
        if (!member.isGranted(GuildPermission.CHEST_DEPOSIT) && !member.isGranted(GuildPermission.CHEST_WITHDRAW)) {
            messages.send(player, Msg.ERROR_INSUFFICIENT_RANK);
            return;
        }

        // Opening again the page they have open would end its session under them: what they then move is lost.
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof GuildChestHolder) player.closeInventory();

        Inventory inventory = liveInventory(player, guild, page, info);
        if (!platform.sharesInventories() && !inventory.getViewers().isEmpty()) {
            messages.send(player, Msg.CHEST_IN_USE, "player", inventory.getViewers().getFirst().getName());
            return;
        }
        sessions.get((GuildChestHolder) inventory.getHolder()).viewers().add(player.getName());
        player.openInventory(inventory);
    }

    /** Nothing is stored in the guild's chest: disbanding is refused otherwise. */
    public synchronized boolean isEmpty(UUID guildId) {
        for (GuildChestHolder holder : sessions.keySet()) {
            if (holder.guildId.equals(guildId) && holdsItems(holder)) return false;
        }
        if (!enabled) {
            if (pendingSaves.get() > 0) return false;
            try {
                return !repository.hasItems(guildId);
            } catch (SQLException e) {
                logger.log(Level.WARNING, "Could not read the chest of guild " + guildId, e);
                return false; // unknown: refuse the disband rather than lose items
            }
        }
        return pages.getOrDefault(guildId, Map.of()).values().stream().allMatch(GuildChestService::isEmpty);
    }

    /** On Folia an open page counts as holding items: its viewer may be putting some in right now. */
    private boolean holdsItems(GuildChestHolder holder) {
        return !isEmpty(holder.inventory.getContents())
                || !platform.sharesInventories() && !holder.inventory.getViewers().isEmpty();
    }

    /** Saves every open page and clears in-memory state, before the writer stops. No player moves items any more. */
    public synchronized void shutdown() {
        desired = false;
        generation++;
        enabled = false;
        for (GuildChestHolder holder : List.copyOf(sessions.keySet())) {
            close(holder);
            closeViewers(holder);
        }
        pages.clear();
    }

    /** {@link #onClose} saves a page once its viewers are out, on Folia a little later. */
    private void closeAllSessions() {
        for (GuildChestHolder holder : List.copyOf(sessions.keySet())) {
            if (holder.inventory.getViewers().isEmpty()) close(holder);
            else closeViewers(holder);
        }
    }

    private void closeViewers(GuildChestHolder holder) {
        List.copyOf(holder.inventory.getViewers())
                .forEach(viewer -> platform.onThreadOf(viewer, viewer::closeInventory));
    }

    private void loadRaw(Map<UUID, Map<Integer, byte[]>> raw, boolean skipDisbanded) {
        raw.forEach((guildId, guildPages) -> {
            if (skipDisbanded && registry.get(guildId) == null) return;
            Map<Integer, ItemStack[]> loaded = pages.computeIfAbsent(guildId, k -> new HashMap<>());
            guildPages.forEach((page, bytes) -> loaded.put(page, deserializer.apply(bytes)));
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof GuildChestHolder holder)) return;
        if (event.getClickedInventory() == null) return;
        boolean inChest = event.getClickedInventory() == event.getView().getTopInventory();
        Rights rights = rights(event.getWhoClicked(), holder);
        if (!ChestAccess.allows(event.getAction(), inChest, rights.deposit(), rights.withdraw())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof GuildChestHolder holder)) return;
        int chestSize = event.getView().getTopInventory().getSize();
        boolean intoChest = event.getRawSlots().stream().anyMatch(slot -> slot < chestSize);
        if (intoChest && !rights(event.getWhoClicked(), holder).deposit()) event.setCancelled(true);
    }

    @EventHandler
    public synchronized void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuildChestHolder holder)) return;
        // The closing player is still counted among the viewers.
        if (event.getInventory().getViewers().size() <= 1 && sessions.containsKey(holder)) close(holder);
    }

    /** Here or on another server: the rows went with the guild (ON DELETE CASCADE). */
    @EventHandler
    public synchronized void onDisband(GuildPostDisbandEvent event) {
        UUID guildId = event.getGuild().getId();
        for (GuildChestHolder holder : List.copyOf(sessions.keySet())) {
            if (!holder.guildId.equals(guildId)) continue;
            sessions.remove(holder);
            closeViewers(holder);
        }
        pages.remove(guildId);
    }

    // --- Internals -------------------------------------------------------------------------------

    private record Rights(boolean deposit, boolean withdraw) {}

    /** Read at each click: a rank change or a kick applies to a chest already open. */
    private Rights rights(HumanEntity who, GuildChestHolder holder) {
        MemberData member = registry.member(who.getUniqueId());
        if (member == null || !member.getGuild().getId().equals(holder.guildId)) return new Rights(false, false);
        int allowedPages = leveling.info(member.getGuild()).chestPages();
        return new Rights(holder.page <= allowedPages && member.isGranted(GuildPermission.CHEST_DEPOSIT),
                member.isGranted(GuildPermission.CHEST_WITHDRAW));
    }

    private Inventory liveInventory(Player viewer, GuildData guild, int page, GuildLevelInfo info) {
        for (GuildChestHolder holder : sessions.keySet()) {
            if (holder.guildId.equals(guild.getId()) && holder.page == page) return holder.inventory;
        }
        ItemStack[] contents = stored(guild.getId(), page);
        // Never hide saved items: a page is at least as big as what it holds.
        int size = Math.max(page <= info.chestPages() ? info.chestRows() * 9 : 0, lastUsedRowEnd(contents));
        size = Math.min(MAX_SIZE, Math.max(9, size));

        GuildChestHolder holder = new GuildChestHolder(guild.getId(), page);
        holder.inventory = Bukkit.createInventory(holder, size, messages.component(viewer, Msg.CHEST_TITLE,
                "page", page, "pages", Math.max(page, info.chestPages())));
        holder.inventory.setContents(Arrays.copyOf(contents, size));
        sessions.put(holder, new Session(copy(holder.inventory.getContents()), new LinkedHashSet<>()));
        return holder.inventory;
    }

    private void close(GuildChestHolder holder) {
        Session session = sessions.remove(holder);
        ItemStack[] after = copy(holder.inventory.getContents());
        pages.computeIfAbsent(holder.guildId, k -> new HashMap<>()).put(holder.page, after);
        byte[] bytes = isEmpty(after) ? null : ItemStack.serializeItemsAsBytes(Arrays.stream(after)
                .map(item -> item == null ? ItemStack.empty() : item).toArray(ItemStack[]::new));
        pendingSaves.incrementAndGet();
        try {
            store.writer().execute(() -> {
                try {
                    repository.save(holder.guildId, holder.page, bytes);
                } catch (SQLException | RuntimeException e) {
                    logger.log(Level.SEVERE, "[ArtisanGuilds] Could not save page " + holder.page + " of the chest of guild "
                            + holder.guildId, e);
                } finally {
                    pendingSaves.decrementAndGet();
                }
            });
        } catch (RuntimeException e) {
            pendingSaves.decrementAndGet();
            throw e;
        }
        log(holder, session, after);
    }

    private void log(GuildChestHolder holder, Session session, ItemStack[] after) {
        Map<Material, Integer> delta = new TreeMap<>();
        count(after).forEach((material, n) -> delta.merge(material, n, Integer::sum));
        count(session.before()).forEach((material, n) -> delta.merge(material, -n, Integer::sum));
        delta.values().removeIf(n -> n == 0);
        GuildData guild = registry.get(holder.guildId);
        if (delta.isEmpty() || guild == null) return;
        store.addLog(guild, messages.plain(Msg.LOG_CHEST, "players", String.join(", ", session.viewers()),
                "page", holder.page, "added", describe(delta, true), "removed", describe(delta, false)));
    }

    private static String describe(Map<Material, Integer> delta, boolean added) {
        String text = delta.entrySet().stream()
                .filter(e -> added == (e.getValue() > 0))
                .map(e -> Math.abs(e.getValue()) + " " + e.getKey().name().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(", "));
        return text.isEmpty() ? "-" : text;
    }

    private static Map<Material, Integer> count(ItemStack[] items) {
        Map<Material, Integer> counts = new HashMap<>();
        for (ItemStack item : items) {
            if (item != null && !item.isEmpty()) counts.merge(item.getType(), item.getAmount(), Integer::sum);
        }
        return counts;
    }

    private ItemStack[] stored(UUID guildId, int page) {
        return pages.getOrDefault(guildId, Map.of()).getOrDefault(page, new ItemStack[0]);
    }

    private static int lastUsedRowEnd(ItemStack[] contents) {
        for (int i = contents.length - 1; i >= 0; i--) {
            if (contents[i] != null && !contents[i].isEmpty()) return (i / 9 + 1) * 9;
        }
        return 0;
    }

    private static boolean isEmpty(ItemStack[] contents) {
        return Arrays.stream(contents).allMatch(item -> item == null || item.isEmpty());
    }

    private static ItemStack[] copy(ItemStack[] contents) {
        return Arrays.stream(contents).map(item -> item == null ? null : item.clone()).toArray(ItemStack[]::new);
    }
}
