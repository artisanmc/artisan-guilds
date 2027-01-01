package com.github.ibanetchep.artisanguilds.api;

/** What a rank allows. The owner holds them all; {@code guilds.bypass} too. Same constants as MSGuilds. */
public enum GuildPermission {

    // Moderator
    KICK_MEMBER("Kick a member"),
    INVITE_MEMBER("Invite a member"),

    // Administrator
    MANAGE_LANDS("Manage lands"),
    PROMOTE_MEMBER("Promote a member"),
    DEMOTE_MEMBER("Demote a member"),
    MANAGE_HOME("Manage the home"),
    BANK_WITHDRAW("Withdraw money from the bank"),
    MANAGE_ALLIANCES("Manage alliances"),
    MANAGE_RANKS("Manage ranks"),

    // Guild chest
    CHEST_DEPOSIT("Deposit in the guild chest"),
    CHEST_WITHDRAW("Withdraw from the guild chest");

    private final String name;

    GuildPermission(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
