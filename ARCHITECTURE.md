# Architecture — the map

ArtisanGuilds: Guilds for Paper and Folia servers: ranks, bank, home, chest, alliances, chat, levels. One page: the parts, the patterns, where new code goes.
The developer's detail is in `README.md`; size rules are in `AGENTS.md`.

## The parts

```
plugin/                                           the Paper plugin ArtisanGuilds
plugin/src/main/resources/artisan-system/guilds/   standalone menus and dialogs in GuildsModule.SYSTEM_FILES
plugin/src/test/resources/legacy/                  Bedrock and textured variants, components and icons for upgrade tests only
```

## Patterns, and what enforces them

| Pattern | What it means here | Enforced by |
|---|---|---|
| Add-on of Artisan | From Artisan, the plugin imports `net.artisanmc.modules.api.*` only. Artisan provides the database, the menus, the translations and the editor. | The `compileOnly` dependency on `artisan-core-api` |
| Composition root | `ArtisanGuildsPlugin` only finds a compatible Artisan. `GuildsLifecycle` builds every object at start, hands each its dependencies, and stops them. No global state elsewhere. | Review |
| Public API | Other plugins use `api/` (`ArtisanGuildsApi`, `Guild`, events) and nothing else. | Review |
| One change at a time | On Folia, players act from different threads. Whatever changes a guild (a command, a menu action, the API, another server) runs inside `GuildRegistry.change`, its checks included. Inside the chest, never call it: the registry locks first. | Review |
| Services over a store | Rules live in `service/`, SQL in `storage/`. A service never writes SQL. | Review |

## Packages

Packages of `plugin/` (`com.github.ibanetchep.artisanguilds`):

| Package | Holds |
|---|---|
| (root) | `ArtisanGuildsPlugin` (entry point), `GuildsLifecycle` (wiring, start and stop), `GuildsApiImpl`, the platform port (`GuildPlatform`, `PaperPlatform`) |
| `api`, `api.event` | What other plugins may call: `ArtisanGuildsApi`, `Guild`, `GuildMember`, `GuildRank`, the Bukkit events |
| `model` | The guilds in memory: `GuildRegistry`, `GuildData`, `MemberData`, `RankData` |
| `service` | The rules: `GuildService`, `RankService`, `BankService`, `AllianceService`, levels, messages |
| `storage` | SQL: schema, repositories |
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
