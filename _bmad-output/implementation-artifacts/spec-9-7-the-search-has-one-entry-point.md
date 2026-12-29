---
title: 'The search has one entry point'
type: 'refactor'
created: '2026-12-27'
status: 'review'
context: []
---

## Intent

**Problem:** `AStarSearch` has eight static `search` methods that differ by what they leave out. Shipped code calls one, from `AStarPathFinder`.

**Approach:** item [10](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/10-one-search-entry-point.md). `AStarSearch` keeps the one that is called. What only tests need moves to the tests.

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
| Unit tests | Green, no expectation changed; one assertion removed after the review, see below |
| Old search against new, on what the unit tests ask | 2,047 searches, the same points, moves, hops, cost and expanded nodes (a throwaway copy of the old class) |
| Bytecode of `AStarSearch` before Story 9.6 and after 9.8 | Every method but `search` is the same, so a search costs the same |
| The 45,320 pairs | See the checks of Story 9.8 |

## A defect found, and fixed apart

In a commit of its own, `fix(navigation): a search reads its two ends when it is asked for`.

- **What it was:** the search's task read the caller's `from` and `to` after `AStarPathFinder.find` had returned. A caller that changed one of these `Location`s right after asking could get a path between other places. It dates from `78c3c45` (Story 7.18, 2026-12-13), when exact positions replaced the block integers.
- **Who could hit it:** no shipped caller. `PathWalker` and `RoamingBrain` pass a fresh place for the body and a clone of the goal. Another user of the library could.
- **The fix:** both are copied before the task is made. The rest of what the task uses is safe: the numbers and the blocks are taken before too, the world is only named in the result, and the rule is called there by contract. `PathFinder.find` now says that the caller may change its locations afterwards.
- **The test:** `PathFinderIT.theEndsAreReadWhenThePathIsAskedFor` keeps the task back until both places have changed. It fails on the old code, 3 runs of 3.
- **What it does not explain:** the failure of `OneBlockLandingIT` in Story 9.4. Each lane of `HopRunner.search` passes new `Location`s that nothing changes.

## Review

An independent review of Stories 9.6 to 9.8 found no change of behaviour. One point here: an assertion of `AStarSearchTest`, on a search with no step height given, had come to check only the default of the test's own helper. It is removed, with its comment.

## Full checks, once, on the final code

Stories 9.6, 9.7 and 9.8 together, 2026-12-27, on freshly staged servers. NekotineCore: `gradlew build` green, 662 unit tests; whole integration suite with `-Pnekotine.measurePhysics` green, 309 tests, none skipped. Vi6Clean: `gradlew build` green, 122 unit tests; whole integration suite with the full sweep green, 228 tests, none skipped. All ten reports of the sweep are the same as Story 9.5's, byte for byte, and so are the search's answers for the 45,320 pairs (md5 `24665f41...`).
