---
title: Keep the guild chest on one server
description: Choose the server of a network that opens the guild chest, so items are never duplicated.
topic: guilds
sidebar:
  hidden: true
---

Open the guild chest on one server of your network. Two servers writing to the same chest
can lose or duplicate items.

Servers that share a `guilds` project share its settings. Use a separate `guilds` project for
the server that hosts the chest.

1. In the project of the other servers, open **Modules → Guilds → Settings** and turn
   **Guild chest → Enabled** off. Include the server that hosted the chest before.
2. Select **Deploy** and confirm. Do this **before** you enable the new host.
3. In the project of the host, turn **Enabled** on and deploy.

To test it, run `/g chest` on each server as a member of a guild with a chest (level 2 by default).
Only the host opens it.
