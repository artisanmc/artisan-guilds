package com.github.ibanetchep.artisanguilds.chest;

import com.github.ibanetchep.artisanguilds.Fixture;
import com.github.ibanetchep.artisanguilds.api.GuildLevelInfo;
import com.github.ibanetchep.artisanguilds.model.GuildData;
import com.github.ibanetchep.artisanguilds.service.GuildLeveling;
import com.github.ibanetchep.artisanguilds.service.Msg;
import com.github.ibanetchep.artisanguilds.storage.GuildChestRepository;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Who has a page open, with inventories that open and close as the server's do. */
class OpenChestTest {

    private Fixture f;
    private GuildChestService chest;
    private GuildData guild;
    private Player owner;
    private Player member;
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() throws Exception {
        f = new Fixture();
        owner = viewer("Iban");
        f.guilds.createGuild(owner, "Alpha");
        guild = f.registry.byName("Alpha");
        member = viewer("Member");
        guild.invites().add(member.getUniqueId());
        f.guilds.joinGuild(member, guild);
        guild.getMember(member.getUniqueId()).setRank(guild.getRanks().getLast());

        TreeMap<Integer, GuildLevelInfo> levels = new TreeMap<>(Map.of(0, new GuildLevelInfo(0, 0, 5, 1, 1)));
        chest = new GuildChestService(f.registry, new GuildLeveling(levels, f.store), f.messages, f.store,
                new GuildChestRepository(f.dataSource, Fixture.TABLES), f.platform, true, Logger.getLogger("OpenChestTest"));
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.createInventory(any(), anyInt(), any(Component.class)))
                .thenAnswer(call -> inventory(call.getArgument(0)));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    void onPaperTwoMembersShareTheSamePage() {
        chest.open(owner, 1);
        chest.open(member, 1);
        assertSame(top(owner), top(member));
    }

    @Test
    void onFoliaAPageOpensForOneMemberAtATime() {
        f.platform.sharesInventories = false;
        chest.open(owner, 1);
        chest.open(member, 1);
        assertTrue(f.bundle.got(member, Msg.CHEST_IN_USE));
        assertFalse(top(owner).getViewers().contains(member));

        owner.closeInventory();
        chest.open(member, 1);
        assertEquals(List.of(member), top(member).getViewers());
    }

    @Test
    void openingAPageAgainSavesItFirstAndStartsAnew() {
        chest.open(owner, 1);
        Inventory first = top(owner);
        chest.open(owner, 1);
        assertNotSame(first, top(owner), "the first one is saved and gone: nothing moved in it later would be kept");
        chest.open(member, 1);
        assertSame(top(owner), top(member), "the page is still known as open");
    }

    @Test
    void onFoliaAnOpenPageCountsAsHoldingItems() {
        f.platform.sharesInventories = false;
        chest.open(owner, 1);
        assertFalse(chest.isEmpty(guild.getId()));
        owner.closeInventory();
        assertTrue(chest.isEmpty(guild.getId()));
    }

    @Test
    void turningTheChestOffClosesItsPages() {
        chest.open(owner, 1);
        chest.open(member, 1);
        Inventory page = top(owner);
        chest.setEnabled(false);
        assertTrue(page.getViewers().isEmpty());
        assertTrue(chest.isEmpty(guild.getId()));
    }

    private static Inventory top(Player player) {
        return player.getOpenInventory().getTopInventory();
    }

    private static Inventory inventory(InventoryHolder holder) {
        Inventory inventory = mock(Inventory.class);
        when(inventory.getHolder()).thenReturn(holder);
        when(inventory.getContents()).thenReturn(new ItemStack[9]);
        when(inventory.getViewers()).thenReturn(new ArrayList<>());
        return inventory;
    }

    /** Opening an inventory closes the one they had, whose event comes before they leave its viewers. */
    private Player viewer(String name) {
        Player player = f.player(name);
        Inventory none = inventory(null);
        Inventory[] open = {none};
        when(player.getOpenInventory()).thenAnswer(call -> view(open[0]));
        doAnswer(call -> {
            InventoryView view = view(open[0]);
            if (open[0] != none) chest.onClose(new InventoryCloseEvent(view));
            open[0].getViewers().remove(player);
            open[0] = none;
            return null;
        }).when(player).closeInventory();
        when(player.openInventory(any(Inventory.class))).thenAnswer(call -> {
            player.closeInventory();
            open[0] = call.getArgument(0);
            open[0].getViewers().add(player);
            return view(open[0]);
        });
        return player;
    }

    private static InventoryView view(Inventory top) {
        InventoryView view = mock(InventoryView.class);
        when(view.getTopInventory()).thenReturn(top);
        return view;
    }
}
