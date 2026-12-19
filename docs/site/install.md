---
title: Install
description: Install Artisan Guilds and test your first guild.
sidebar:
  order: 1
---

1. Install [Artisan](../../artisan/getting-started/install-admin/) 1.1.0 or newer (API 1.28.0) on
   Paper 1.21+ with Java 21 or newer. Guilds does not support Folia.
2. Stop the server and put `ArtisanGuilds-<version>.jar` in `plugins/`.
   For the bank, also install Vault and a compatible economy plugin.
3. Start the server. Look for `[ArtisanGuilds] 0 guilds loaded.` on a fresh database.
4. Run `/g create Smiths`, then `/g invite Alex`. Alex can join with `/g join Smiths`.
   Both players can now open the menu with `/g`.

On a network, [enable the chest on only one server](../recipes/chest-one-server/) before players join.

## Updates

Back up the database and `plugins/Artisan/modules/installed/guilds/`. Stop the server,
replace the Guilds jar, then restart. Check the guild count and open `/g` as a member.

**Moving from MSGuilds?** This build does not import MSGuilds data, configuration or translations.
The [placeholders](../placeholders/) retain their `msguilds` prefix.
