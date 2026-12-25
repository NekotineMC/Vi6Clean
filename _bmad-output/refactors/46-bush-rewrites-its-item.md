# 46. `BushHandler` works out its state once

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** small to medium. **Risk:** medium: invisibility matters in play
- **Depends on:** easier after [22](22-emp-code-in-every-tool.md)
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/bush/BushHandler.java`, `onTickCheckForStatusChange` (line 94), runs on every tick for every bush:

- during an EMP it rewrites the item's name and icon on every tick (110), although nothing changed;
- the rest is a tree of conditions where each branch sets the item, two kinds of invisibility, a cooldown and a delayed task. The "visible" look is written twice (149 and 172).

## What needs to change

- Work out one state: hidden, discovered, fading, visible or jammed.
- If it is the same as on the last tick, stop there.
- Otherwise apply that state: its icon, its text, its effect and its cooldown, side by side in one place.
- The fade counts its own ticks instead of using a delayed task.

## Why

Each state can be read and tuned alone. The item is no longer sent to the player 20 times a second.

## How to check it

An integration test walks a thief into a bush, brings a guard close, moves the guard away and walks the thief out, and checks the state at each step.
