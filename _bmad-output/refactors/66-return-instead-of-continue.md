# 66. Three tools stop at the first owner, and the Scout draws in the wrong place

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

Three loops over all the copies of a tool use `return` where they mean `continue`:

- `src/main/java/fr/nekotine/vi6clean/tool/personal/invisneak/InviSneakHandler.java`, 111
- `src/main/java/fr/nekotine/vi6clean/tool/personal/scout/ScoutHandler.java`, 111
- `src/main/java/fr/nekotine/vi6clean/tool/personal/watcher/WatcherHandler.java`, 137

If the first owner is not using the effect, the owners after him get nothing on that tick: no circle, no "revealed" sound. For the Watcher, their detection is skipped too.

`ScoutHandler` line 115 also reads the height from `getZ()`, so its circle is drawn far above or below the player. The same mistake was once fixed in InviSneak. Its "revealed" branch (118 to 124) can never run.

## What needs to change

`continue` in the three places, `getY()` in the Scout, and delete the dead branch or make it reachable.

## Why

These tools work for one player and not for two, which is hard to notice when testing alone.

## How to check it

A test with two owners, where only the second one uses the tool.
