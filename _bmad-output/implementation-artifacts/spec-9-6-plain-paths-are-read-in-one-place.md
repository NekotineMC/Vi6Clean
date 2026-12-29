---
title: 'Plain paths are read in one place'
type: 'refactor'
created: '2026-12-27'
status: 'review'
context: []
---

## Intent

**Problem:** item [03](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/03-plain-paths-read-in-one-place.md): the guessing for paths without hints was spread through the walker.

**What Stories 9.4 and 9.5 left:** outside `readTrack` nothing in `PathWalker` knows which kind of path it follows. Inside it, a hint is read for three things: the parkour hops, the sneaks and the climbs. Leaf plates, posts and seams are read from the blocks for every path.

**Approach:** no new class. What a plain path does not say, and how `readTrack` finds it, is said in one labelled place, where the points are made.

## Settled

- No behaviour changes and no test is edited.
- The promise of AD-6 is held by `PathWalkerIT.aVanillaZombiePathIsWalked`, on a path of Paper's own mob pathfinder, and by the plain rows of the `PathWalker` unit tests. Both stay green, unchanged.

## Done

`readTrack` has one section, `THE MOVES`, the only code that asks a path for hints. It fills the hops, leaps, sneaks and climbs of every point, and its comment says what a plain path does not say. The points are then made from these. No type and no method is added.

| Proof | Result |
|---|---|
| Unit tests of `PathWalker*` | Green, unchanged |
| `PathWalkerIT` (with `aVanillaZombiePathIsWalked`), route sweep | See the checks of Story 9.8, run on the final code |

## Departures

- The place is before the blocks are read, not where the points are made: the plates and the posts need the hops and leaps first. So the sneaks and climbs moved up. Their conditions are the same.
- The section still looks for sneaks and climbs on a hinted path too, as before.

## Review

An independent review of Stories 9.6 to 9.8 found no change of behaviour. It had no point on this story.

## Full checks, once, on the final code

Stories 9.6, 9.7 and 9.8 together, 2026-12-27, on freshly staged servers. NekotineCore: `gradlew build` green, 662 unit tests; whole integration suite with `-Pnekotine.measurePhysics` green, 309 tests, none skipped. Vi6Clean: `gradlew build` green, 122 unit tests; whole integration suite with the full sweep green, 228 tests, none skipped. All ten reports of the sweep are the same as Story 9.5's, byte for byte, and so are the search's answers for the 45,320 pairs (md5 `24665f41...`).
