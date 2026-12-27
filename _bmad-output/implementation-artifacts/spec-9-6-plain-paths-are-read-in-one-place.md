---
title: 'Plain paths are read in one place'
type: 'refactor'
created: '2026-12-27'
status: 'in-progress'
context: []
---

## Intent

**Problem:** item [03](../refactors/03-plain-paths-read-in-one-place.md): the guessing for paths without hints was spread through the walker.

**What Stories 9.4 and 9.5 left:** outside `readTrack` nothing in `PathWalker` knows which kind of path it follows. Inside it, a hint is read for three things: the parkour hops, the sneaks and the climbs. Leaf plates, posts and seams are read from the blocks for every path.

**Approach:** no new class. What a plain path does not say, and how `readTrack` finds it, is said in one labelled place, where the points are made.

## Settled

- No behaviour changes and no test is edited.
- The promise of AD-6 is held by `PathWalkerIT.aVanillaZombiePathIsWalked`, on a path of Paper's own mob pathfinder, and by the plain rows of the `PathWalker` unit tests. Both stay green, unchanged.
