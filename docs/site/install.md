---
title: Install
description: Install Artisan Guilds and test your first guild.
sidebar:
  order: 1
---

1. Install [Artisan](../../artisan/getting-started/install-admin/) 2.0.0 or newer (API 2.0.0) on
   Paper 1.21+ with Java 21 or newer. Guilds does not support Folia.
2. Stop the server and put `ArtisanGuilds-<version>.jar` in `plugins/`.
   For the bank, also install Vault and a compatible economy plugin.
3. Start the server. Look for `[ArtisanGuilds] 0 guilds loaded.` on a fresh database.
4. Run `/g create Smiths`, then `/g invite Alex`. Alex can join with `/g join Smiths`.
   Both players can now open the menu with `/g`.

On a network, [enable the chest on only one server](../recipes/chest-one-server/) before players join.

## Updates

Stop the server and back up the database. When upgrading from Artisan 1.x, also back up
`plugins/Artisan/modules/installed/guilds/` and any legacy `plugins/ArtisanGuilds/artisan_module/`.
Upgrade Artisan and Guilds together and restart. Artisan adopts the old content into the
`guilds` project. Make future edits in the Artisan editor. Check the guild count and open `/g` as a member.

New projects use the standard menus for Java and Bedrock. Upgrades keep existing variants and their
assets. If a player still sees the old layout, check the project's `variants.yml` and the server's
variant rules.

**Moving from MSGuilds?** This build does not import MSGuilds data, configuration or translations.
The [placeholders](../placeholders/) retain their `msguilds` prefix.
