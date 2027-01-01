---
title: Install
description: Install Artisan Guilds, create a guild and find the module in the Artisan editor.
sidebar:
  order: 1
---

1. Install [Artisan](../../artisan/getting-started/install-admin/) 2.0.0 or later.
2. With the server stopped, put the [Guilds JAR](/modules/guilds/versions/) in `plugins/`.
   For the bank, also install Vault and an economy plugin.
3. Start the server. The console shows `[ArtisanGuilds] 0 guilds loaded.`
4. Join and run `/g create Smiths`, then `/g invite Alex`. Alex joins with `/g join Smiths`.
   Both players open the menu with `/g`.

On a network, [enable the chest on only one server](../recipes/chest-one-server/) before players join.

## Where to make changes

Run `/artisan editor` and open **Modules → Guilds**. Choose [Settings](../configuration/settings/)
for the chest and levels, or a menu to edit its layout. Choose **Deploy**, review the changes
and confirm.

Artisan stores the `guilds` project in its database. Guilds also stores the guilds, members,
bank balances and chests there. Artisan uses H2 by default. To change the database connection,
edit [environment.yml](../../artisan/configuration/environment/) on the server.

To change the look of every menu, open [Themes](../../artisan/editor/themes/) in the editor.

## Coming from an older version

Before upgrading from a build for Artisan 1.x, stop the server and back up the database,
plugin folders and JARs together. Update Artisan and Guilds in the same shutdown. Artisan
imports the existing project into the database on startup. Check the number of guilds in the
console and open `/g` as a member.

Guilds imports missing settings from `plugins/ArtisanGuilds/config.yml` and keeps the old
file as `config.yml.bak`. A setting that already exists in the editor takes precedence. If the
backup already exists or the import fails, `config.yml` stays in place.

Guilds does not import MSGuilds data. Its [placeholders](../placeholders/) keep the `msguilds` prefix.
