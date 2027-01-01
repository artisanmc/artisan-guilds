package com.github.ibanetchep.artisanguilds.service;

import com.github.ibanetchep.artisanguilds.api.GuildPermission;

import com.github.ibanetchep.artisanguilds.model.RankData;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** The ranks a new guild starts with, the lowest first. */
public enum DefaultRank {

    MEMBER("member", "Member", "#27ae60", Set.of(GuildPermission.CHEST_DEPOSIT)),
    MODERATOR("moderator", "Moderator", "#2980b9", Set.of(GuildPermission.KICK_MEMBER, GuildPermission.CHEST_DEPOSIT)),
    ADMIN("administrator", "Administrator", "#e74c3c", Set.of(
            GuildPermission.KICK_MEMBER,
            GuildPermission.MANAGE_LANDS,
            GuildPermission.PROMOTE_MEMBER,
            GuildPermission.DEMOTE_MEMBER,
            GuildPermission.MANAGE_HOME,
            GuildPermission.BANK_WITHDRAW,
            GuildPermission.MANAGE_ALLIANCES,
            GuildPermission.MANAGE_RANKS,
            GuildPermission.INVITE_MEMBER,
            GuildPermission.CHEST_DEPOSIT,
            GuildPermission.CHEST_WITHDRAW)),
    OWNER("founder", "Founder", "#c0392b", Set.of(GuildPermission.values()));

    private final String key;
    private final String englishName;
    private final String colour;
    private final Set<GuildPermission> permissions;

    DefaultRank(String key, String englishName, String colour, Set<GuildPermission> permissions) {
        this.key = key;
        this.englishName = englishName;
        this.colour = colour;
        this.permissions = permissions;
    }

    /** Fresh ranks with new ids and English names, the lowest first. */
    public static List<RankData> create() {
        return create(rank -> rank.englishName);
    }

    /** Fresh ranks with new ids, named in the server's language, the lowest first. */
    static List<RankData> create(GuildMessages messages) {
        return create(rank -> messages.text(null, "messages.default_ranks." + rank.key, rank.englishName));
    }

    private static List<RankData> create(Function<DefaultRank, String> name) {
        return Arrays.stream(values())
                .map(r -> new RankData(UUID.randomUUID(), "<color:" + r.colour + ">" + name.apply(r), 0, r.permissions))
                .toList();
    }
}
