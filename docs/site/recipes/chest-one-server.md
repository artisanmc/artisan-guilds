---
title: The guild chest on one server of a network
description: Keep the chest on the survival server only, so items are never duplicated.
sidebar:
  order: 3
---

Only one server can host a guild chest. Multiple servers writing to the same chest
can lose or duplicate items.

In `plugins/Artisan/modules/installed/guilds/settings/settings.yml`:

1. Set `chest.enabled` to `false` on all other servers, including the previous host.
2. Deploy or run `/guild reload` on those servers **before** enabling the new host.
3. Enable the chest on the survival server and reload it.

```yaml
# Survival server only
chest:
  enabled: true
```

Test with `/g chest` in a guild with storage unlocked (level 2 by default). Only the survival server should open the chest.
