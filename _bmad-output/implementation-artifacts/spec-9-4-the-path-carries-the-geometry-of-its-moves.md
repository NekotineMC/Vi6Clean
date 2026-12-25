---
title: 'The path carries the geometry of its moves'
type: 'refactor'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** the search finds the pillar a hop swings round, its ceiling, its take-off plate and the room beside its landing's posts. The path carries almost none of it, so `PathWalker.readTrack` works the rest out again from the blocks, in another way, and the two can disagree.

**Approach:** items [01](../refactors/01-path-carries-move-geometry.md), [76](../refactors/76-pin-the-hop-records.md) and [49](../refactors/49-walker-tests-with-real-moves.md). In two parts:

1. **Pin, carry, compare.** The walker does not change. It ends with the list of differences.
2. **Switch and delete.** Only once every difference is settled with evidence, and the human has agreed to the new sentence of AD-6.

**Non-goals:** new moves or fixes to moves, the shape of `Track` (Story 9.5), the shape of `AStarSearch` (Story 8.5), removing a jump type, plain paths (Story 9.6).

## Waits for the human

- **AD-6.** Proposed sentence, after the one on hints: "A hint may carry the geometry of its move (for a hop: its reach, its apex, its take-off, the band it lands in, the pillar it swings round). A walker that has it does not work it out again. A path that names a parkour hop gives its geometry."
- **A `PARKOUR` point without a description is refused.** Suggested: with `IllegalStateException`, since `PathWalker.tick` catches `IllegalArgumentException` when it adopts a searched path and ends STUCK without a word.

Neither is written into the architecture or built in part 1.

## Settled

- `Hop`, a public immutable record in `fr.nekotine.core.navigation`: `charged`, `apex`, `takeOff` (the plate's code), and, or null, `band` (its axis and two ends, in world coordinates) and `pillar` (its column and the open column beside it).
- `HintedPathResult.getHop(index)` gives it, or null where the point is no parkour hop or nothing is known. The three `parkour*` methods stay until part 2.
- The search keeps small numbers per node beside `hopPlate` and builds each `Hop` with the result, for the nodes of the path only. `relax` and `recordHop` create no object. No answer of the search changes.
- What is no fact about the hop stays in the walker: the band handed on to the point after the landing, the ceilings `runUp` reads along the real stride, the seam worked out from the plate.

## Tasks of part 1

1. **Pin** (item 76): exact charge round a pillar, exact charge beside a post, exact apex under a ceiling; a helper that gives a searched path as a `HintedPathResult`, walked in `PathWalkerHopTest` without a server.
2. **Carry:** the type, the search fills it in, unit tests of each part in `AStarSearchHopTest`.
3. **Compare:** a throwaway harness, not committed, over every path of the full route sweep (all 45,320 pairs, not only the walked ones) and over the hop courses of `bots-test-host` or an equal set of made worlds, since one map lacks many hops. For each hop: the search's pillar, band and apex against the walker's `neos`, bands, `unflyable` and `capped`, and the take-off against the walker's plate. Count what agrees, list every kind of difference with one place to look at.
4. **Same answers:** the search's answers for the 45,320 pairs, before and after, byte for byte.

## Differences expected, from reading

| | The search | The walker |
|---|---|---|
| Pillar | only on the take-off's row (`(bit & 3) == 0`), full at the feet and the head, never `BLOCKED`, both levels allowed | in the row or the file, on the line to the landing's aim, `BLOCKED` or full at the feet only, with the column beside it open |
| Ceiling | the lowest cap, in blocks; high enough counts as none | any block over the head of any column; read only without a charge |
| Band | `postGap`, on the snapshot | `besidePosts`, on live blocks |

## Open work

Open entries of `deferred-work.md` that name `PathWalker`, `AStarSearch` or `HintedPathResult`, all non-goals:

| Entry (source spec) | Why not here |
|---|---|
| 7-22: a body that can no longer sprint takes a hop one up that only a sprint makes | A fix to a move. The charge leaves out the landing's rise, and so does `Hop.charged`. Part 2 does not settle it |
| 7-11: a goal in the closed cell of a pane is not reached | The search's goal, not a hop |
| 7-16: `ThiefBrain.walkFlee` does not use `rewalkTo` | Vi6's brain |
| 7-23: a body coasts after `ARRIVED` | After the walk, not a hop's geometry |
| 8-4: no test of a carpeted panel beside a plate or a post in front of the walker | A test of the shared block reading |
| 8-4: a leap off rungs onto stairs is judged by their lowest top | A fix to a move |
| 8-3: a bot whose searches all fail says nothing | No path, so no hop |

## Part 1, done

NekotineCore, in commits of their own: the pins (tests only), the comments without story names, the carry. The walker's code is unchanged and nothing in it reads `getHop`.

- `Hop(charged, apex, takeOff, band, pillar)`, with `Band(acrossX, from, to)` and `Pillar(x, z, openX, openZ)`.
- The search keeps two more numbers per node, how many columns out the pillar stands and whether the hop lands beside posts. The band is asked of `postBand` again when the result is built, for the hops of the path only.
- `SearchedPath`, in the test package `astar`, gives the walker's tests the search's own path over their fake world.

### Proofs

| What | Result |
|---|---|
| Search answers, 45,320 pairs of the sweep, before and after | Identical files (points, moves, cost, expanded nodes, charge, apex, plate), md5 `24665f41...` |
| Old search against new on 400,000 random worlds, 1,600,000 searches | Same answers, and the rule is asked the same questions in the same order. 1,519 s against 1,532 s of search time |
| Nine recorded numbers changed on purpose, one at a time | Each makes at least one unit test fail |
| `Vi6NodeBudgetIT` | Green, 2 tests |
| New and changed test classes, 3 times in a row | `AStarSearchHopTest` (86) and `PathWalkerHopTest` (95) green each time, after the merge of Story 9.3. The other tests of the search and the walker, and `PathFinderIT` (69), once |

### What was compared

At adoption, on the same blocks and rule as the search: `readTrack`'s own answers against `getHop`, for every hop of every path.

| Hops | Map, 45,320 pairs | 400,000 random worlds | 12,000,000 small made worlds |
|---|---|---|---|
| All | 4,945 (67 places) | 733,381 | 1,863,470 |
| Round a pillar | 28 (1 place) | 40,520 | 263,725 |
| Under a ceiling | 1,006 (16) | 142,455 | 269,601 |
| Beside posts | 97 (1) | 6,960 | 662,461 |
| Off a near plate | 608 (5) | 3,852 | 82,706 |
| Off a far plate | 0 | 6,041 | 100,040 |
| Off a side plate | 0 | 2,656 | 45,222 |
| Off rungs | 0 | 6,278 | 414 |

**On the map nothing differs**, on any of the facts. All differences below come from the made worlds, 2,596,851 hops.

The body's place changed no hop: each path was read with the body in five places.

## The differences

**None of them is on the map: every row touches 0 hops of the 4,945 there.** The counts below are from the made worlds.

"Lands" is how many starts, spread over a stride and from two run-ups, arrive on a test server on the search's own path. *Today* is the shipped walker. *Path* is a throwaway walker that takes the pillar and the band from the path as they are. Hops are given from the take-off: `2x1` lands 2 columns along x and 1 along z, with the pillar on the take-off's row. "Moves" says whether the proposed answer changes how a bot moves.

| | Search records | Walker works out | Made hops | Example | Evidence | It supports | Moves? |
|---|---|---|---|---|---|---|---|
| 1a | `2x2`, a pillar at 2 | None: the body's line misses it | 7,159 | `5 4 4 -> 7 4 6`, pillar `7 4` | Bare: 110 of 110 with both. Onto a plate: today 89 of 110, path 94. Beside posts: today 93, path 110 | Neither for the swing: see below | No |
| 1b | `1x1`, a pillar at 1, landing beside posts | None: the open column is the landing, closed by its own post | 30,809 | `6 4 6 -> 5 4 7`, pillar `5 6` | Sprinting: today 48 of 110, path 105. Walking: 110 with both | Search | **Yes:** aim, keys, outcome |
| 1c | `2x1` or `3x1`, a pillar beside the landing, which is beside posts | None: the line to the band misses it | 8,406 and 1,981 | `8 4 5 -> 6 4 4`, pillar `6 5` | `2x1`: 110 of 110 with both. `3x1`: today 18, path 110 | Neither for the swing: see below | No |
| 1d | The same, landing on a plate | None: the line to the plate misses it | 284 `3x1`, 43 others | `7 4 5 -> 4 4 4`, pillar `4 5` | `3x1`: today 47 of 55, path 39. The 43 others: not flown | Walker | No |
| 2a | A band, one level down | No band, so STUCK on the take-off: water beside the landing, at its level | 294 | `4 4 4 -> 7 3 4`, water at `6 3 4` | Path 180 of 190. With air there, 184 | Search | **Yes:** it flies |
| 2b | The same | STUCK: a post one below that column | 4 | `4 2 0 -> 6 1 0`, post at `5 0 0` | Path 570 of 570 | Search | **Yes:** it flies |
| 2c | A band, up | STUCK: a slab at the head's level in that column | 3 | `7 4 6 -> 4 5 6`, slab at `5 6 6` | Path 76 of 76 | Search | **Yes:** it flies |
| 2d | A band, up | STUCK: a rung there | 2 | `4 3 8 -> 6 4 8`, rung at `5 5 8` | Path 298 of 324 after a straight run-up, 177 of 336 from the side | **No answer** | **Yes**, if the path is followed |
| 2e | A band | STUCK: the rule forbids that column, which is the search's start | 70 | from `4 4 4`: `3 4 3 -> 5 4 4` | None: a question about the rule, not about the body | **No answer** | **Yes**, if the path is followed |
| 3a | An apex under a ceiling at the take-off's head level, over a lower landing | Not capped | 4,598 | `4 4 4 -> 4 2 6` | The reach law is measured with that height (`ParkourReachIT`'s ceiling rows); 3a was not flown apart | Search | No, only what is recorded |
| 3b | A full apex: the block over the head is high enough, or is a pillar's | Capped | 29,961 | `8 4 5 -> 7 4 4`, over the pillar `7 5` | The same | Search | No, only what is recorded |

There are 373 hops of kind 2 among 669,421 beside posts, and 48,682 of kind 1 among 304,245 round a pillar. The walker never finds a pillar the search does not, nor another one. Where both give a band, it is the same to 1e-9. The take-off's plate agrees for all 2,601,796 hops.

### Proposed answers

- **Pillar (1).** The walker takes the pillar from the path and never looks for one, and swings only if its own line to its aim meets that one column. That is a question about its aim, not about the blocks. 1a, 1c and 1d fly as today; 1b changes, for the better. Taking the pillar as it is would cost `3x1` onto a plate 8 of 55, and gain `2x2` onto a plate 5 of 110.
- **Why the gain beside posts is not the swing's (1a, 1c).** The walker brakes in the air for a landing with nothing behind it, except round a pillar. Beside posts that brake drops the body short. With today's pillars and the brake off, 1a and 1c land 110 of 110 too. The same `3x1` with no pillar at all lands 47 of 110 today, and 110 with the brake off. So it is a bug of the brake, listed below.
- **Band (2a, 2b, 2c).** The walker takes the band from the path.
- **Ceiling (3).** The walker takes the path's. `capped` is read only for a hop without a charge, and every searched hop has one, so nothing moves otherwise.

### No answer from evidence: for the human

- **2d.** Following the path turns a STUCK on the take-off into a try that nearly half miss from the side. The other choice is that the search stops offering it. No hop of the map is concerned.
- **2e.** The search never forbids the block the body starts on. The walker does, when the body's centre comes back over it. Suggested: follow the path, since the search let the body stand there already.
- **The 43 hops of 1d not flown** (29 `2x1`, 13 `1x3`, 1 `1x2`). They need a band narrowed by a block beside the plate. Under the proposed answer they fly as today.

### Not differences: what stays in the walker

- The next point's posts narrow the landing's band in 4,104 hops (`7 4 7 -> 4 4 7`). The path's band is what that work starts from.
- A seam is pulled back off a side plate in 67 hops, straight ones between plates nailed on opposite sides (`4 4 4 -> 4 4 6`). The seam is the walker's.

## Bugs seen, left alone

- **The brake in the air drops a body short of a landing beside posts** with nothing behind it, pillar or not: `3x1` 47 of 110, `1x3` 47 of 110, `2x2` 93 of 110 at `FASTEST`; 110 of 110 each without the brake.
- **The search offers hops round a pillar that no body makes** out of a run-up, at `SPRINT` and `FASTEST`, with either walker: `2x1` and `3x1` with the pillar at 1, `3x1` with the pillar at 2 (0 of 19 each), `2x2` with the pillar at 1 (5 of 19). None is on Solar Industries, whose one pillar hop is a `1x3`, which lands 55 of 55.
- **A hop round a pillar onto a plate** often misses: `1x1` 0 of 110 walking, and sprinting 0 of 55 onto a plate on the north side and 23 of 55 onto one on the west side; `1x2` 22 of 55; `2x1` 32 of 55; `2x2` 34 of 55 onto the plate on its north side.
- **`3x0` up half a block onto a landing beside posts, out of a turn:** 0 of 10. Not looked into.

## Departures

- `AStarSearch.Result` holds one `Hop[]` instead of the three arrays. `AStarPath` answers the three `parkour*` methods from it, so each number is kept once.
- The comparison ran on made worlds, not on the courses of `bots-test-host`: those are built by the tests one by one. The map and the server courses used real blocks.
- The landing rates of *Path* come from a throwaway patch of the walker. It is not committed.

## Not checked

- The full suites and the sweep's walks: the walker is unchanged, and the search's answers are the same.
- `ParkourReachIT`: no movement changed in part 1.
- That a lone hop at 20 TPS lands as at 1000: the rates come from the 1000 TPS server.
- Hops whose landing's posts are neither a fence nor a pane.
