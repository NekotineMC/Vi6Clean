# 07. Move the movement physics into its own package

- **Status:** Ready after 01. Update the adopter guide in the same pull request
- **Scope:** bot branch, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** [01](01-path-carries-move-geometry.md), to avoid conflicts
- **Evidence:** confirmed

## Context

`navigation` and `navigation.astar` import each other. The walker (`NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java`) and `PathLine` use `BlockModel`, `ParkourReach` and `SwimReach`, which live in `astar`, and `astar` uses `PathMove`, `PathRule` and the other shared types.

Those three classes are not about A*. They say what a block is to a body, how far it jumps and how it swims. Any walker or pathfinder needs them.

## What needs to change

- Move `BlockModel`, `ParkourReach` and `SwimReach` to a package of their own, for example `fr.nekotine.core.navigation.physics`.
- `navigation` no longer imports `astar`. `AStarSearch` imports `PathWalker` today; replace that link.
- `ParkourReach` and `BlockModel` have package-private methods that `AStarSearch` and the tests call. Make public only what is needed.

## Why

- Dependencies go one way, so a second pathfinder can reuse the physics without touching A*.
- A newcomer finds "what a body can do" where they look for it.

## How to check it

- No file in `navigation` imports `navigation.astar`.
- Both repositories build. A package move breaks callers at compile time only.
- No behaviour changes, so no route sweep beyond what `AGENTS.md` asks for.
