---
title: 'The search has one entry point'
type: 'refactor'
created: '2026-12-27'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `AStarSearch` has eight static `search` methods that differ by what they leave out. Shipped code calls one, from `AStarPathFinder`.

**Approach:** item [10](../refactors/10-one-search-entry-point.md). `AStarSearch` keeps the one that is called. What only tests need moves to the tests.

## Settled

- The defaults the tests rely on live in one helper of `AStarSearchFixture`, merged with those it has.
- A test may still start at a block, with another weight or budget: if that needs a way in the shipped class, it is the smallest one, and this says why.
- If the argument list of the one method stays long, the two ends and the body's abilities (pace, step height, drop) become small records, only if the call reads better.
- No answer changes, and no expectation of a test does.

## Done

`AStarSearch.search` is one method:

`search(grid, view, rule, pace, stepHeight, maxDrop, weight, from, to, budget)`

- **No new record.** The two ends are Bukkit `Vector`s, so the finder's call ends with `AStarSearch.WEIGHT, from.toVector(), to.toVector(), nodeBudget`. With the six coordinates gone, no two neighbouring arguments of the call are of the same kind, except the two ends. A record for the pace, step height and drop would only add a name around three arguments that already have one.
- **The way in for tests is one parameter, `weight`.** The finder names `WEIGHT`. Nothing is needed to start at a block: a test starts at the middle of the block, which counts from that block, whatever is under it.
- **The defaults are in one place**, `AStarSearchFixture.Search`. The fixture's `search` helpers keep their shapes and use it, so the calls in the tests do not change. One helper with a single caller is gone (an exact goal).

| Proof | Result |
|---|---|
| Unit tests | Green, no expectation changed |
| Old search against new, on what the unit tests ask | 2,047 searches, the same points, moves, hops, cost and expanded nodes (a throwaway copy of the old class) |
| Bytecode of `AStarSearch` before Story 9.6 and after 9.8 | Every method but `search` is the same, so a search costs the same |
| The 45,320 pairs | See the checks of Story 9.8 |

## Found, not fixed

`AStarPathFinder.find` reads the coordinates of `from` and `to` on the search's thread, not when it is called. A caller that changes one of these `Location`s right after asking may get a path between other places. It was so before.
