---
title: Settings
description: Choose the guild language, turn the chest on or off and set the limits of each level.
sidebar:
  order: 2
---

Open **Modules → Guilds → Settings** in the Artisan editor.
Changes stay in your draft until you select **Deploy** and confirm.

| Setting | Default | What it does |
|---|---|---|
| **Language** | `en` | Used when Guilds does not have the player's language, and to name the ranks of a new guild. Use `en`, `fr`, `es`, `pt`, `de`, `ru`, `pl` or `zh`. Restart the server to apply it. |
| **Guild chest → Enabled** | On | Lets members open the chest on this server. [Enable it on one server of a network](../../recipes/chest-one-server/). |

## Levels

A guild has the highest level whose **XP needed** it has reached. Each row of the **Levels**
table sets four values:

| Column | What it does |
|---|---|
| **XP needed** | XP that unlocks the level. By default, one point per level. |
| **Members at most** | Member limit, including the owner. |
| **Chest rows** | Rows on each chest page, from 1 to 6. |
| **Chest pages** | Number of pages. `0` locks the chest. |

The default levels are:

| Level | Members at most | Chest |
|---|---|---|
| 0 | 5 | Locked |
| 1 | 7 | Locked |
| 2–3 | 7 | 1 page of 3 rows |
| 4–5 | 10 | 1 page of 6 rows |
| 6 | 15 | 1 page of 6 rows |
| 7 | 15 | 2 pages of 6 rows |
| 8–9 | 30 | 2 pages of 6 rows |
| 10 | 30 | 5 pages of 6 rows |

Guilds do not earn XP by playing. Run `guild admin setlevel Smiths 2` from the console, or from
a plugin that runs console commands, to give a guild the XP of that level.
See how to [set up three levels](../../recipes/levels/) or
[raise levels with quests](../../recipes/guild-quests/).

## Messages

Open **Translations → Guilds**, choose a language and search for the message.
For example, `messages.default_ranks.member` names the lowest rank of a new guild.
Edit the text and deploy the translation.
