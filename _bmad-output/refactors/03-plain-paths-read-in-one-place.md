# 03. Plain paths are read in one place

- **Status:** Reworked. Ready once 01 and 02 are merged
- **Scope:** bot branch, NekotineCore `core`
- **Effort:** small to medium. **Risk:** low
- **Depends on:** [01](01-path-carries-move-geometry.md), [02](02-track-as-a-list-of-points.md)
- **Evidence:** confirmed

## Context

The first version of this idea was to stop supporting paths without hints, because Vi6Clean never sends one. **That version is rejected.** NekotineCore is a library: architecture decision AD-6 promises that a walker follows any Paper `PathResult`, a vanilla mob's included, and another project may rely on it.

The real problem is where the guessing sits. `PathWalker.readTrack` (`NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java`, line 2552) mixes two jobs: reading what the path says, and working out what a plain path does not say (climbs, sneaks, plates, posts, straight gaps).

## What needs to change

- After 01 and 02, what is left of the guessing serves plain paths, plus the few facts a search cannot know.
- Put it in one place that turns a plain `PathResult` into the same points a hinted path gives.
- The rest of the walker no longer knows which kind of path it follows.

If little is left after 01 and 02, a labelled section of `readTrack` is enough. Do not add a class for its own sake.

## Why

- The library promise stays, and its cost is visible in one place.
- A fix for plain paths cannot break hinted ones, and the reverse.

## How to check it

- The `PathWalkerTest` rows on plain points stay green, unchanged.
- `aVanillaZombiePathIsWalked` in `PathWalkerIT` (line 506) follows a path made by Paper's own mob pathfinder. It proves the AD-6 promise and must stay green, unchanged.
- Same route sweep traces as before.
