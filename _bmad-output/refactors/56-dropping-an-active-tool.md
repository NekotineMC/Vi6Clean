# 56. Dropping a tool that is placed or active breaks it

- **Status:** Ready. Bug, same family as [37](37-smokepool-without-owner.md)
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** best done with [55](55-tools-of-a-player-who-left.md)
- **Evidence:** confirmed by reading

## Context

Dropping the item sets the tool's owner to nothing. These loops then ask the missing owner something and throw:

| Tool | Line | How often |
|---|---|---|
| `src/main/java/fr/nekotine/vi6clean/tool/personal/beartrap/BearTrapHandler.java` | 140 | each time anyone moves |
| `src/main/java/fr/nekotine/vi6clean/tool/personal/recall/RecallHandler.java` | 87 | every tick |
| `src/main/java/fr/nekotine/vi6clean/tool/personal/tracker/TrackerHandler.java` | 66 | every second |
| `src/main/java/fr/nekotine/vi6clean/tool/personal/shadow/ShadowHandler.java` | 154 | every 6 ticks |

For the bear trap, the loop stops there, so the traps after it no longer trigger. A dropped Shadow also keeps a link to its removed body: whoever picks it up can still teleport there.

## What needs to change

- Decide per tool whether it survives without an owner. A bear trap should: it remembers the *team* that placed it.
- The others stop when dropped: reset `activated`, `tracked` and `shadow` in `onDetachFromPlayer`.

## Why

One dropped item disables other players' tools.

## How to check it

For each of the four: use it, drop it, and check that nothing is logged and that another copy still works.
