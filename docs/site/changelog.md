---
title: Changelog
description: The versions of Artisan Guilds, newest first.
sidebar:
  order: 6
---

## 2.0.0 (unreleased)

- MSGuilds becomes Artisan Guilds, a module of Artisan: requires Artisan 1.1.0 or later, no longer Core.
- Menus and dialogs are Artisan menus (guild, members, ranks, rank permissions, confirmations). A rank created from the menu goes below the lowest and becomes the rank of new members.
- Textured menus: Java players who loaded the resource pack see every guild menu drawn with images, same clicks. The bank box shortens the balance with Artisan's `compact()` (18.4K, 1.8M, up to T), the exact sum on hover.
- Alliances menu (`/g alliance`): allies, offers to accept, offers sent, ending an alliance; the guild menu also switches the chat mode.
- Language and levels in the module settings, edited in the editor; levels add a member cap and a chest size.
- The menus' and dialogs' texts are keys of the lang files (`guilds.<menu>.<button>.<field>`, shared ones under `guilds.common.`), the same for every version of a menu.
- Guild chest (`/g chest`), one server per network.
- MSGuildQuests becomes ArtisanGuildQuests, built in this repository.
