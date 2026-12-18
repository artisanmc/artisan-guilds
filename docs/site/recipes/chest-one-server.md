---
title: The guild chest on one server of a network
description: Keep the chest on the survival server only, so items are never duplicated.
sidebar:
  order: 3
---

On a network where several servers share the guild database, only one server may hold the chest.
Set **Guild chest → Enabled** in the editor under that server's **guilds → Settings**, or in
`plugins/Artisan/modules/installed/guilds/settings/settings.yml`:

```yaml
# On the survival server
chest:
  enabled: true
```

```yaml
# On every other server
chest:
  enabled: false
```

`/g chest` on the other servers answers "The guild chest is not available on this server."
Changes apply on **Deploy** or `/guild reload`; on a network, disable it on the old server before enabling it on another.
