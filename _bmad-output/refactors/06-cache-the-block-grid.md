# 06. Cache a map's block grid between searches

- **Status:** Parked. Needs a measurement first
- **Scope:** bot branch, NekotineCore `core`
- **Effort:** medium. **Risk:** medium: a stale cache sends bots through closed walls
- **Depends on:** nothing. Do it after 01 to avoid conflicts
- **Evidence:** suspected cost, not measured

## Context

Each search copies the blocks around its two ends on the main thread before it searches on another one (`SnapshotView.take`, called in `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/astar/AStarPathFinder.java` line 213). Neighbouring searches copy mostly the same blocks. The box is also kept small, 16 blocks around the ends, to limit that cost, and `deferred-work.md` records 138 pairs of Solar Industries with no path because of it.

## What needs to change

1. **Measure first:** how long the copy takes on the main thread, with 1 and 6 bots, at the normal 20 ticks per second.
2. If it matters: keep the block readings by chunk section, share them between searches, and drop a section when one of its blocks changes.
3. The library must stay correct in a world that changes. A host may say its map never changes, but that cannot be the default.

## Why

Cheaper searches, and room to widen the box.

## How to check it

- The measurement, before and after, in the story's spec.
- A test that changes a block between two searches and sees the second path take it into account.
- Same sweep answers as before.
