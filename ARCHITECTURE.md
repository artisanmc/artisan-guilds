# Architecture — the map

ArtisanGuilds: Guilds for Paper servers: ranks, bank, home, chest, alliances, chat, levels. One page: the parts, the patterns, where new code goes.
The developer's detail is in `README.md`; size rules are in `CLAUDE.md`.

## The parts

```
plugin/       the Paper plugin ArtisanGuilds
guildquests/  ArtisanGuildQuests: guilds as an ArtisanQuests actor type
src/          the former MSGuilds, not built, kept for reference
```

## Patterns, and what enforces them

| Pattern | What it means here | Enforced by |
|---|---|---|
| Add-on of Artisan | From Artisan, the plugin imports `net.artisanmc.modules.api.*` only. Artisan provides the database, the menus, the translations and the editor. | The `compileOnly` dependency on `artisan-core-api` |
| Composition root | `ArtisanGuildsPlugin` builds every object at start and hands each its dependencies. No global state elsewhere. | Review |
| Public API | Other plugins use `api/` (`ArtisanGuildsApi`, `Guild`, events) and nothing else. | Review |
| Services over a store | Rules live in `service/`, SQL in `storage/`. A service never writes SQL. | Review |

## Packages

Packages of `plugin/` (`com.github.ibanetchep.artisanguilds`):

| Package | Holds |
|---|---|
| (root) | `ArtisanGuildsPlugin` (start, wiring), `GuildsApiImpl`, the platform port (`GuildPlatform`, `PaperPlatform`) |
| `api`, `api.event` | What other plugins may call: `ArtisanGuildsApi`, `Guild`, `GuildMember`, `GuildRank`, the Bukkit events |
| `model` | The guilds in memory: `GuildRegistry`, `GuildData`, `MemberData`, `RankData` |
| `service` | The rules: `GuildService`, `RankService`, `BankService`, `AllianceService`, levels, messages |
| `storage` | SQL: schema, repositories, the import from MSGuilds (`LegacyImport`) |
| `sync` | Changes sent to the other servers of the network |
| `command` | `/guild` and its suggestions |
| `menu` | The Artisan module (`GuildsModule`): data sources and actions the menus use |
| `chat`, `chest`, `placeholder`, `settings` | Guild chat, the shared chest, placeholders, the settings model |

## Where does new code go?

| You are adding… | Put it in |
|---|---|
| A rule (who may do what, a limit) | `service` |
| A column or a query | `storage` |
| Something a menu shows or a button does | `menu` (`GuildMenuData`, `GuildMenuActions`) |
| Something another plugin must call | `api`, implemented in `GuildsApiImpl` |
| A command | `command` |

## Tests

`src/test/`, in the same package as the class tested. `./gradlew build` runs them.
