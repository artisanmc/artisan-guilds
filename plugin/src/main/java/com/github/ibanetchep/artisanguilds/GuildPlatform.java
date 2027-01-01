package com.github.ibanetchep.artisanguilds;

import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** What the services need from the server, apart from Artisan's API: a seam for the tests. */
public interface GuildPlatform {

    /** The player when online on this server. */
    @Nullable Player player(UUID id);

    /** Online anywhere on the network. */
    boolean isOnline(UUID id);

    /** MiniMessage to a player on another server. */
    void sendRemote(UUID id, String miniMessage);

    /** On the global thread. */
    void callEvent(Event event);

    /** At once when already on the global thread. */
    void global(Runnable task);

    /** On the thread that owns {@code player}, at once when already there. */
    void onThreadOf(HumanEntity player, Runnable task);

    /** Whether several players may have one inventory open: on Folia each may be on their own thread. */
    boolean sharesInventories();

    void later(long ticks, Runnable task);
}
