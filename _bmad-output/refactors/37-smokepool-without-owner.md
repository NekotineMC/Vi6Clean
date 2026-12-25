# 37. A smoke pool without its owner fails on every tick

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading. Not reproduced in the game

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/smokepool/SmokePoolHandler.java`. When the owner drops the item while a pool is active, `ToolHandler` sets the tool's owner to nothing. Death does not do it today, although it was meant to: see [55](55-tools-of-a-player-who-left.md). When the owner disconnects, line 95 fails instead. `onDetachFromPlayer` (line 156) is empty, so the pool keeps its position. On the next tick, line 67 asks the missing owner for its cooldown and throws.

It happens again on every tick until someone picks the item up or the round ends. The error leaves the loop, so the pools after it in the list stop working too.

The pool also uses the owner's item cooldown as its own clock. That is why it cannot live without an owner.

## What needs to change

- The pool counts its own remaining ticks.
- When it loses its owner, the pool ends and the players inside become visible. If the pool should instead survive its owner's death, that is a game decision; the counter makes both possible.

## Why

An error 20 times a second floods the log, and other players' pools break with it.

## How to check it

An integration test places a pool, drops the item, and checks that no error is logged and that a second player's pool still works.
