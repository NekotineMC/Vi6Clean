# 01. The path carries the geometry of its moves

- **Status:** Ready after Story 8.5. First in the queue (human decision 2026-12-25)
- **Scope:** bot branch, NekotineCore `core`
- **Effort:** large. **Risk:** high, because it touches how every hop is flown
- **Depends on:** the tests first: [74](74-walk-tests-hide-exceptions.md), the first row of [78](78-checks-that-can-be-skipped.md), [79](79-split-the-large-tests.md). Includes [49](49-walker-tests-with-real-moves.md) and [76](76-pin-the-hop-records.md)
- **Blocks:** [02](02-track-as-a-list-of-points.md), [03](03-plain-paths-read-in-one-place.md)
- **Evidence:** confirmed by reading the code at Vi6Clean `5dbc079`, NekotineCore `1f9e766`

Line numbers below are from those commits. Story 8.5 reorganises `AStarSearch` before this starts, so check every reference to that class first and search by name.

## Context

Two classes share the work of moving a bot:

- `AStarSearch` decides which moves are possible. To accept a hop it finds the wall to swing round, the ceiling, the plate it takes off from and the room beside the landing's posts.
- `PathWalker` presses the keys. It needs the same facts.

The path between them carries almost none of it. `HintedPathResult` gives an enum (`PathMove`) and three numbers per hop: `parkourCharged`, `parkourApex`, `parkourTakeOff`. So `PathWalker.readTrack` (line 2552, about 330 lines) works the rest out again from the blocks:

| Fact | The search knows it in | The walker works it out again in `readTrack` | Needed for a plain path? |
|---|---|---|---|
| The pillar a hop swings round | `diagonalHop`, `neoPillar` branch (2417) | "A neo" (2827) | No |
| A ceiling over the hop | `diagonalHop` (2450), `parkourLanding` (2178) | "A ceiling" (2867) | No |
| The band beside a landing's posts | `postBand` (1750) | "POINTS PAST A POST" (2671), `landing` case | No |
| The plate a hop leaves from | `takeOffPlate` (2085), stored as `hopPlate` | "The seam" (2806) | Only for straight gaps |
| The band on a leaf's plate | `leafLanding`, `farPlate` | "POINTS ON A LEAF" (2605) | Yes |
| The side of a post to walk past | `postMove` (1608) | "POINTS PAST A POST" (2671) | Yes |

Three details show the waste:

- The first three rows run only when `parkour[i]` is true. Only a hint can set it, so the walker guesses exactly where the path's maker already knew.
- `parkourTakeOff` is recorded for every hop and no shipped code reads it.
- `capped` is read only when a hop has no recorded charge (`tick`, line 1163). A path from `AStarSearch` records one.

The walker also reads ceilings in a second place, `runUp` (line 1792). There it follows the flight of the body's real stride, block by block. That is not a guess about the path, so it stays.

`Track.unflyable` exists only for the case where the two classes disagree about a landing.

### Rule that must hold

NekotineCore is a library for any project, not for Vi6Clean alone. Architecture decision AD-6 says a walker accepts any Paper `PathResult`, a vanilla mob's included, and must work without hints. **This refactor keeps that.** It removes guessing for paths that carry the answer. It does not remove support for plain paths.

## What needs to change

1. **A description of the move.** Add an immutable type to `fr.nekotine.core.navigation` that says how the body reaches one point. For a hop: the distance charged, the apex, the take-off plate, the band to land in (if any) and the pillar to swing round (if any). Names and exact shape belong to the spec. Start with hops only, and add a variant only when the walker needs one.
2. **`HintedPathResult` gives that description per point.** It replaces the three `parkour*` methods, which are deleted at the end. Settle in the spec what a path that says `PARKOUR` without a description means. Suggested: refuse it, since no walker can fly it well. Beware: `tick` catches `IllegalArgumentException` when it adopts a searched path (line 1105) and ends STUCK without a word. Use another exception type, or log it.
3. **`AStarSearch` fills it in.** Do not create objects in `relax` or `recordHop`: they run for every candidate. Keep small numbers per node next to `hopPlate`, and build the descriptions in `path()` (3211), for the kept nodes only.
4. **`PathWalker` uses it.** Delete the pillar loop, the ceiling loop, `capped`, the `landing` case of the post section and `unflyable`. **Keep the "no charge" branch in `tick`** (line 1162): straight gaps use it, on plain paths and on `GAP_JUMP` hints, which record no charge. Only its `!capped` part goes.
5. **AD-6 gets one more sentence:** a hint may carry the move's geometry, and a walker that has it does not work it out again.

## Suggested steps

Each step is its own commit and leaves everything green.

0. **Pin.** Do [76](76-pin-the-hop-records.md): exact numbers for a pillar, a landing beside a post and a ceiling, and a searched path walked in a unit test.
1. **Carry.** Add the type, fill it in the search, test it in `AStarSearchTest`. The walker does not change.
2. **Compare.** In a throwaway harness, compare the search's description with the walker's own answer for every hop of the full route sweep. List every difference. One is likely: the search finds a pillar by cell, while the walker follows the line to the landing's *aim*, which a post or a leaf may shift.
3. **Settle each difference** with evidence (`ParkourReachIT` measurements, or a walk on the server), never by keeping whichever version passes. A difference that turns out to be a bug is recorded in `deferred-work.md` or fixed in its own commit.
4. **Switch and delete.** The walker reads the description and the guessing goes.
5. **Bands, if step 2 shows they agree.** Do the same for leaf and post bands on hinted paths. The side of a post depends on where the body stands when it adopts the path, so the search may not be able to answer. If so, leave that part in the walker and write down why.

## Why

- **One source of truth.** Today a fix to a jump has to be made twice, in two different ways, and the two can disagree.
- **Less code in the hardest class.** About a third of `readTrack` disappears.
- **Better for other projects.** Another pathfinder can describe its own hops, and another walker can use them, without copying `readTrack`.
- **It makes [02](02-track-as-a-list-of-points.md) natural.** Most of `Track`'s fields become one object per point.

## How to check it

- **Same search:** points, moves, cost and expanded nodes are identical for every pair of the full route sweep, before and after.
- **Same walks:** the `*-traces.txt` files of the full sweep are identical byte for byte, or each difference is explained. Story 7.27 used the same method, plus a lockstep harness that ticks the old and new walker on one body. See `_bmad-output/implementation-artifacts/spec-7-27-the-walker-reads-from-top-to-bottom.md`.
- **Known failures:** `src/integrationTest/resources/route-sweep/full.txt` and `sample.txt` do not grow.
- **Plain paths:** the `PathWalkerTest` rows that follow plain points stay green with no expectation changed.
- **No second guess:** a test lets a walker *adopt* a hinted hop with a block reader that fails if asked about the pillar, the ceiling or the landing's posts. Only the adoption: the flight reads ceilings in `runUp`.
- **What the sweep proves:** its reports only say `PARKOUR`. Print the parts of the description in `*-moves.txt`, to know how many hops have a pillar, a ceiling or a band.
- **Cost:** `Vi6NodeBudgetIT` stays green.
- `ParkourReachIT` once, with `-Pnekotine.measurePhysics`, and the other checks that `AGENTS.md` asks for when movement changes.

## Test fixtures to update

- `PathWalkerTest`: the `Parkour` record (line 4048, 67 uses). 29 of the 67 rows rely on the guessing. [49](49-walker-tests-with-real-moves.md) lists them by line, with the rows whose result changes.
- `ParkourReachIT` (line 1298) and `Rest` in `Vi6RouteSweepIT` (line 644) also implement `HintedPathResult`. In `ParkourReachIT`, hops that leave a near panel are given a charge of 0 and "a full block" (1994, 2370). Nobody reads that today, but the walker will. Give them their true plate, and mark them as plain gaps.
- `PathWalkerIT` reads `parkourTakeOff` (3237, and the tests from 4094 to 4149).

## Not in this refactor

- New moves or fixes to existing ones. Deferred bugs stay deferred.
- The shape of `Track`: that is [02](02-track-as-a-list-of-points.md).
- Reorganising `AStarSearch`: Story 8.5 did that. Keep its shape.
- Removing jump types. See [04](04-remove-unused-jumps-rejected.md) for why.
