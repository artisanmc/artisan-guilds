---
title: Install
description: Put the jar next to Artisan, start the server, and create a guild.
sidebar:
  order: 1
---

1. Install [Artisan](../../artisan/getting-started/install-admin/) 1.0.0 or newer, and Vault with an
   economy plugin for the bank.
2. Drop `ArtisanGuilds-<version>.jar` into `plugins/`.
3. Start the server. The console shows:

   ```text
   [ArtisanGuilds] Guild tables created (artisan_guilds_*).
   [ArtisanGuilds] 0 guilds loaded (Artisan API 1.0.0).
   ```

4. In game, `/guild create Smiths`, then `/g`: the guild menu opens.

## What the first start writes

| Path | Contents |
|---|---|
| `plugins/Artisan/modules/installed/guilds/settings/settings.yml` | [Settings](../configuration/settings/): language, guild chest switch (`chest.enabled`), levels |
| `plugins/Artisan/modules/installed/guilds/menus/`, `dialogs/` | The guild, members, ranks and confirmation menus, rank dialogs |
| `plugins/Artisan/modules/installed/guilds/variants/` | Bedrock and textured [menu variants](../../artisan/editor/variants/) |
| `assets/`, `components/` in the same module | Guild icons, windows and list tiles |
| Tables `artisan_guilds_*` | Guilds, ranks, members, logs, alliances, chest |

## Coming from MSGuilds

ArtisanGuilds no longer imports MSGuilds' guilds, `config.yml` or lang files: the servers that ran
MSGuilds were moved by an earlier build.

`/guild`, `/g`, `guilds.chat` and `guilds.reload` keep their names. The PlaceholderAPI placeholders keep
the `msguilds` prefix.
