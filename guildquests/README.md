# ArtisanGuildQuests

Bridge plugin exposing ArtisanGuilds guilds to ArtisanQuests as a `guild` quest actor type. A guild's
quests are shared by all its members, and any member's progress advances them. Formerly
MSGuildQuests (on MSGuilds).

Neither ArtisanQuests nor ArtisanGuilds depends on the other — this plugin depends on both.

## Building

Publish the matching ArtisanQuests checkout to Maven Local before building the bridge.
Run these commands from the parent directory of both repositories.

```bash
(cd artisan-quests && bash gradlew publishToMavenLocal)
(cd artisan-guilds && bash gradlew build)
```

The plugin jar lands in `guildquests/build/libs/ArtisanGuildQuests-<version>.jar`. Nothing is
shaded — ArtisanQuests and ArtisanGuilds are `compileOnly` and provided at runtime.

## Using it

Set `actor_type: "GUILD"` on a quest group:

```yaml
key: guild_weekly
name: "Quêtes de guilde"
actor_type: "GUILD"
max_active: 3
reset_cron: "0 0 * * 1"
distribution:
  strategy: RANDOM
  amount: 3
  triggers:
    - actor_load
    - period_reset
```

Placeholders available on a guild actor: `%actor_name%`, `%guild_name%`, `%guild_level%`,
`%guild_members%`.

## Guild rankup

A building block for a guild-level ladder (one quest per level, `strategy: SEQUENTIAL`); the
reward raising the level is a command action.

| Type | Kind | Params | Effect |
| --- | --- | --- | --- |
| `guild_bank` | objective | `amount` | Paid out of the guild bank **in one go**, once the balance covers it. Needs the `BANK_WITHDRAW` rank permission. Advanced by the `msquests:contribute <group:key>` menu command, like `deliver_item`. |

Its player messages live in ArtisanQuests' lang file, under `objective.contribute.guild_bank_*`.

## How it stays in sync

ArtisanQuests caches the profile↔actor link and only consults `QuestActor.isMember()` when an actor
or a player profile is loaded. Every membership change therefore has to be pushed back in:

| ArtisanGuilds event | Action |
| --- | --- |
| startup | `loadActor` for every guild |
| `GuildCreateEvent` | `loadActor` |
| `GuildPostDisbandEvent` | `unloadActor` |
| `GuildMemberJoinEvent` | `refreshActorMembership` |
| `GuildMemberLeaveEvent` | `refreshActorMembership` |

Promote/demote/transfer need no handling — they do not change who is a member.

ArtisanGuilds fires these events on every server, for a change made on another one too
(`isRemote()`), on the guild object each server already holds: the actors stay in step across
the network without any reconciliation.
