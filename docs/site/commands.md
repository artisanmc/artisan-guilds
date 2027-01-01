---
title: Commands and permissions
description: /guild and its sub-commands, rank permissions and server permissions.
sidebar:
  order: 3
---

Use `/guild` or its alias `/g`. You can rename the command in the Artisan editor.

| Command | Effect | Example |
|---|---|---|
| `/guild` | Opens the menu for members or shows help for other players. | `/g` |
| `/guild help` | Lists the commands. | |
| `/guild create <name>` | Creates a guild (3–30 characters, no spaces). | `/g create Smiths` |
| `/guild rename <name>` | Only the owner can rename the guild. Use 3–30 characters without spaces. You can change capitalization, but another guild cannot share the name. | `/g rename Artisans` |
| `/guild disband [confirm]` | Empty the chest first. `confirm` skips the prompt. | |
| `/guild invite <player>`, `/guild revoke <player>` | Invite a player or cancel their invitation. | `/g invite Alex` |
| `/guild join <guild>`, `/guild leave` | Accept an invitation or leave your guild. | `/g join Smiths` |
| `/guild promote <member>`, `demote <member>`, `kick <member>`, `transfer <member>` | Ranks and ownership. | `/g promote Alex` |
| `/guild ranks`, `/guild members` | The ranks and members menus. | |
| `/guild chat [public\|guild\|ally]` | Switches your chat. Needs `guilds.chat`. | `/g chat guild` |
| `/guild bank balance\|deposit <amount>\|withdraw <amount>` | Check the balance or move money (Vault and an economy provider required). | `/g bank deposit 500` |
| `/guild chest [page]` | Opens the chest (level 2 by default). On Folia, one member at a time per page. | `/g chest 2` |
| `/guild home`, `sethome`, `delhome` | The guild home. | |
| `/guild lands` | Runs `/lands guild` if another plugin provides it. | |
| `/guild info [guild]`, `list [page]`, `logs [page] [guild]` | Information, online guilds, the guild log. | `/g info Smiths` |
| `/guild alliance` | View allies and incoming or outgoing offers. | |
| `/guild alliance invite\|accept\|remove <guild>` | Alliances. | `/g alliance invite Miners` |
| `/guild reload` | Reloads menus, messages, levels and chest settings. A deployment does it for you. | |
| `/guild admin setlevel <guild> <level>` | Set a guild’s level in game or from the console. | `guild admin setlevel Smiths 3` |

## Ranks

A new guild starts with four ranks, named in the [server's language](../configuration/settings/):

| Rank | What it can do |
|---|---|
| Member | Put items in the chest |
| Moderator | Also kick members |
| Administrator | Everything in the permissions list |
| Founder | The owner's rank, with every permission |

Use `/g ranks` to choose who can invite, kick, promote or demote members, manage ranks,
lands, the home and alliances, withdraw money or deposit and withdraw items.

Open a rank to rename it, change permissions, move it up or down, or delete it.
Only empty ranks can be deleted. Confirm the deletion to return to the rank list.

On Java, right-click a rank to open the deletion prompt. Shift-left-click moves it down
and Shift-right-click moves it up.

## Members

On Bedrock, open `/g members` and tap the dye to cycle through promote, demote and kick.
Tap a member to use the selected action. On Java, left-click to promote, right-click to demote
or Shift-right-click to kick. The menu asks for confirmation before kicking a member.

These controls work in the base menus without a resource pack. The Artisan theme changes the
layout for Java players who load the pack.

## Server permissions

| Permission | Default | Allows |
|---|---|---|
| `guilds.chat` | everyone | The guild and alliance chat |
| `guilds.reload` | op | `/guild reload` |
| `guilds.bypass` | op | Join without an invitation, past the member cap, and act as if every rank permission were granted |
| `guilds.admin` | op | Disband or transfer your guild without owning it |
| `guilds.admin.setlevel` | op | `/guild admin setlevel` |
