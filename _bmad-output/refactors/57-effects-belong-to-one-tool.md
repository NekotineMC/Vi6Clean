# 57. An effect given by a tool must end with that tool

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** small to medium. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

**The mark can stay until the player disconnects.** OmniCaptor and Watcher give an effect without end to enemies in range. Their cleanup removes the placed entities, not the effect (`src/main/java/fr/nekotine/vi6clean/tool/personal/omnicaptor/OmniCaptorHandler.java`, 233 to 242; `src/main/java/fr/nekotine/vi6clean/tool/personal/watcher/WatcherHandler.java`, 209 to 219).

- The round ends with a guard near a beacon: he stays marked. Teams swap, so he is a thief in the next round, still glowing, and no invisibility works on him (`src/main/java/fr/nekotine/vi6clean/status/flag/InvisibilityStatusFlag.java`, 58).
- Picking the captor up (96 to 100) removes the *flag* but not the *effect*. That thief cannot be shown again until he has gone through one full detection.

**Two copies cancel each other.** All the copies of a tool share one `StatusEffect`, and removing it removes every entry from that source. A thief inside two Abyssal Relics who leaves one stops suffocating in the other. OmniCaptor (64) and Watcher (54) do the same.

`WatcherHandler` line 54 uses a duration of 0, which lasts forever only by accident. The others use -1.

## What needs to change

- One `StatusEffect` per tool, not per handler.
- When a tool is detached, picked up or cleaned, it removes its effect from everyone in `enemiesInRange`. Effects only: never remove the flag directly.
- Watcher uses -1.

## Why

A player who glows for a whole round because of the round before has no way to understand it.

## How to check it

Tests: a round that ends with an enemy in range, a captor picked up and placed again, two relics that overlap.
