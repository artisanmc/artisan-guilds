---
title: Set up three guild levels
description: Raise the member limit and open the guild chest at each level.
topic: guilds
sidebar:
  hidden: true
---

Give guilds 5 members and no chest at first, then more of both at levels 1 and 2.

1. Open **Modules → Guilds → Settings** and go to **Levels**.
2. Remove levels 3 to 10 and fill in the first three rows:

   | Level | XP needed | Members at most | Chest rows | Chest pages |
   |---|---|---|---|---|
   | 0 | `0` | `5` | `0` | `0` |
   | 1 | `1` | `10` | `3` | `1` |
   | 2 | `2` | `20` | `6` | `2` |

3. Select **Deploy**, review the changes and confirm.

To test it, run `guild admin setlevel Smiths 2` from the console. A member of Smiths can then
open the second page with `/g chest 2`.
