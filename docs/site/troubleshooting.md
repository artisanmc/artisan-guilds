---
title: Troubleshooting
description: What a message means and how to fix it.
sidebar:
  order: 5
---

| Symptom | Cause | Fix |
|---|---|---|
| `/g bank` says the bank is unavailable | Vault or an economy plugin is missing. | Install both. |
| `/g` prints help instead of a menu | Players without a guild see help. | Join or create a guild first. |
| A member cannot kick or invite | Their rank lacks the permission. | Give it in the ranks menu. |
| "The guild chest unlocks at level 2." | The guild's level has no chest page. | Raise the guild's level or change the [levels](../configuration/settings/#levels). |
| "The guild chest is not available on this server." | **Guild chest → Enabled** is off. | Use the server that hosts the chest, or [move the chest](../recipes/chest-one-server/). |
| "Steve has this chest page open." | On Folia, a chest page opens for one member at a time. | Wait until that member closes it, or open another page. |
| Items duplicated or lost in the guild chest | Multiple servers may be writing to the same chest. | Keep it on one server ([recipe](../recipes/chest-one-server/)). |
