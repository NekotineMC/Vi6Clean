# 29. `ShadowHandler` removes tools while looping, and compares the wrong range

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** first part confirmed by reading and by reproducing the same loop alone, not in the game. Second part confirmed by reading

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/shadow/ShadowHandler.java`:

1. **Removing while looping.** `onPlayerMove` (line 134) and the damage handler (170) loop over the live list of tools and call `remove(tool)`, which changes that list. If another shadow comes after it in the loop, Java throws `ConcurrentModificationException`. The damage handler returns right after removing, so only the first one can fail. A player may buy two shadows.
2. **Wrong range.** Line 142 compares a *squared* distance with `kill_range` as it is. With the shipped value of 1, both are the same. With 2, the shadow would kill at 1.41 blocks while its circle of particles shows 2.

## What needs to change

- Loop over a copy, as `WarnerHandler` does. Better, `ToolHandler.getTools()` gives a copy or a read-only view, so no tool can make this mistake.
- Compare with the range squared, computed once, as the other tools do.

## Why

The first one breaks the shadow's kill in the middle of a match. The second waits for whoever changes the setting.

## How to check it

An integration test with two placed shadows, where a guard walks on one. It must fail before the fix.
