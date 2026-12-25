# 79. Split the largest test files

- **Status:** Ready. **Best done just before 01**, as a move with no other change
- **Scope:** bot branch, NekotineCore, tests
- **Effort:** medium. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

- `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/PathWalkerTest.java` has over 8,000 lines. Its fake world and body come first (36 to 530), then every subject one after the other.
- `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/astar/AStarSearchTest.java` has over 6,000 lines, with its grids and helpers inside.
- `HopInATurnIT`, `OneBlockLandingIT` and `LandingCeilingIT` in `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it` each hold a copy of the same runner.

## What needs to change

- The fake world, the fake body and the grids become shared test classes.
- `PathWalkerTest`: hops (4034 to 5980) and water (5981 to 7440) become classes of their own.
- `AStarSearchTest`: hops (3175 to 5255) the same way.
- One runner for the three hop tests on a server.

A pure move: not one expectation changes, and the number of tests stays the same.

## Why

01 then edits one file of about 2,000 lines. Its reviewer sees what changed instead of 8,000 lines.

## How to check it

Same number of tests, all green, and a diff that only shows moved lines.

## Where things went

Done in Story 9.2. The notes written before it give lines of the two old files: read them with `git show a7d6b97:<path>` in NekotineCore.

| Old lines of `PathWalkerTest` | Class now |
|---|---|
| 1 to 531, and the helpers several subjects use | `PathWalkerFixture` |
| 532 to 2255, 7709 to 8208: cursor, paces, gap jumps, lines, partial floors, sneaking, drops and rewalks | `PathWalkerTest` |
| 2256 to 2623, 3105 to 3466: ladders, vines, scaffolding | `PathWalkerClimbTest` |
| 2624 to 3104, 3467 to 4033: posts, leaf edges | `PathWalkerPostTest` |
| 4034 to 5980, 7441 to 7708, 8209 to 8317: hops, missed leaps, the last tick of a leap | `PathWalkerHopTest` |
| 5981 to 7440: water, strays, breath | `PathWalkerWaterTest` |

| Old lines of `AStarSearchTest` | Class now |
|---|---|
| 47 to 330, and the helpers several subjects use | `AStarSearchFixture` |
| 341 to 1743, 6116 to 6629: walks, steps, drops, gap jumps, blocks by shape, sneaking, the search's bounds, deep drops | `AStarSearchTest` |
| 1744 to 2292: posts | `AStarSearchPostTest` |
| 2293 to 3172: ladders, vines, scaffolding | `AStarSearchClimbTest` |
| 3173 to 5305, 6036 to 6115, 6630 to 6843: hops, plates, what a body can do | `AStarSearchHopTest` |
| 5306 to 6035: water | `AStarSearchWaterTest` |

Four tests on hops left their old neighbours for the hop classes: 3999, 6145 and 7213 of `PathWalkerTest`, 2743 of `AStarSearchTest`.
