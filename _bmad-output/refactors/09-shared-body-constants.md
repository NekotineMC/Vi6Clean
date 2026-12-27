# 09. One source for the body's size and the heading formula

- **Status:** Done 2026-12-27, Story 9.14
- **Scope:** bot branch, NekotineCore `core` and Vi6Clean's `bot` package
- **Effort:** small. **Risk:** low
- **Depends on:** nothing in the code. It comes last because it edits a line in the walker and in both brains
- **Evidence:** confirmed

## Context

The take-off distance now has one source (`ParkourReach.GAP_TAKEOFF`). What is left:

- **Half the body's width, 0.3:** `BlockModel.BODY_HALF_WIDTH` (`NekotineCore/core/src/main/java/fr/nekotine/core/navigation/physics/BlockModel.java` line 95), and written again in `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathLine.java` (39), `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java` (371, minus a tiny margin) and `src/main/java/fr/nekotine/vi6clean/bot/GuardBrain.java` (104).
- **The yaw toward a point:** the same `atan2` line in `PathWalker` (2155), `NekotineCore/core/src/main/java/fr/nekotine/core/combat/MeleeController.java` (276), `GuardBrain` (257) and `src/main/java/fr/nekotine/vi6clean/bot/RoamingBrain.java` (518). The first three add `0f` to avoid `-0.0`; `RoamingBrain` does not.

## What needs to change

- The three other places use `BlockModel.BODY_HALF_WIDTH`. The walker keeps its margin, written as "half width minus a margin".
- One public helper gives the yaw and the pitch from one point to another. The four places use it.

## Why

A body's size and the way Minecraft counts angles are facts. Written four times, they can drift apart.

## How to check it

Unit tests unchanged and green. The walker's margin must stay exactly the same, or the sweep's traces will change.
