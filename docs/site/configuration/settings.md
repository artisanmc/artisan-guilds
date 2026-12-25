---
title: Settings
description: Choose a fallback language and set guild limits by level.
sidebar:
  order: 1
---

Open **Guilds → Settings** in the Artisan editor and publish your changes.
The `guilds` project stores these settings in `settings/settings.yml`.
Use `/g reload` to read the published version again. Changing `language` requires a restart.

## Language

`language` defaults to `en` and applies when a player's language is unavailable.
Guilds ships English (`en`), French (`fr`), Spanish (`es`), Portuguese (`pt`),
German (`de`), Russian (`ru`), Polish (`pl`) and Chinese (`zh`).
Customize messages in the module's `lang/<code>.yml`.

## Levels and storage

By default, guilds start with five member slots. Level 2 unlocks a three-row chest.
Level 10 allows 30 members and five full pages. Run `guild admin setlevel Smiths 2`
from the console to set the guild's XP to the level 2 threshold.

| Setting | Effect |
|---|---|
| `chest.enabled` | Defaults to `true`. [Use only one host per network](../../recipes/chest-one-server/). |
| `levels.<n>.xp` | XP threshold. The highest level reached applies. |
| `levels.<n>.max-members` | Member limit, including the owner. |
| `levels.<n>.chest-rows` | Rows per page, up to 6. |
| `levels.<n>.chest-pages` | Number of pages. Set to 0 to lock the chest. |

Omitted chest sizes carry over from the previous level. See the [three-level example](../../recipes/levels/).

## Upgrading from config.yml

At startup, Guilds imports missing settings, levels and level fields from
`plugins/ArtisanGuilds/config.yml`. Existing settings take precedence. Check
`plugins/ArtisanGuilds/config.yml.bak` for conflicting values before removing the backup.
If that backup already exists or migration fails, Guilds keeps the original `config.yml`.
