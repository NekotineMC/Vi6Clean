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

## Decided by the human, 2026-12-27

The human accepted every proposed answer.

1. **AD-6** gets, after its sentence on hints: "A hint may carry the geometry of its move (for a hop: its reach, its apex, its take-off, the band it lands in, the pillar it swings round). A walker that has it does not look for it in the blocks again; what follows from its own line, such as whether that line meets the pillar, stays its question. A path that names a parkour hop gives its geometry."
2. **A `PARKOUR` point without a description** is refused, with an error that reaches the log: `IllegalStateException`, since `PathWalker.tick` catches `IllegalArgumentException` at adoption and ends STUCK without a word.
3. **1b** keeps today's flight. The air brake is fixed later, in a story of its own.
4. **2a, 2b, 2c, 2d, 2e:** the walker follows the path. Bots try these hops, which they refuse today; no path of the map takes one.
5. **2c':** the search stops offering that hop, in its own commit, before the switch.
6. **4, a block that changes between the search and the adoption:** accepted, as for the path's points.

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

## Tasks of part 2

1. **2c' first, alone:** the search no longer offers a 3-long hop up under a slab at the landing's head level, posts or not. As narrow as the measurements allow: state the rule and the measured rows behind it. The answers for the 45,320 pairs do not change; on random worlds only such hops disappear.
2. **AD-6** in `ARCHITECTURE-SPINE.md`.
3. **Fixtures** (item 49): `PathWalkerHopTest.Parkour` and every other `HintedPathResult` of the tests (`Vi6RouteSweepIT.Rest`, `ParkourReachIT`'s path) give or forward the `Hop`. Rows that test the guessing move to `AStarSearchHopTest` or go, each with a line here saying where its case is covered. Rows on plain points do not change.
4. **Switch:** `readTrack` takes the reach, the apex, the band and the pillar from the `Hop`. The pillar is swung round only if the walker's own line meets its column, and not when the open column is the landing itself and the hop has a band (1b).
5. **Delete:** the pillar search, the ceiling loop, `capped`, the `landing` case of the post section, `unflyable`, and the three `parkour*` methods. The "no charge" branch of `tick` stays for plain gaps and `GAP_JUMP`.
6. **Proof of no second guess:** a test adopts a hinted hop with a block reader that fails if asked about the pillar, the ceiling or the landing's posts.
7. **The sweep's report** names the parts of each hop (pillar, ceiling, band, plate) in `*-moves.txt`.
8. **Leaf and post bands on hinted paths** (item 01, step 5): done only if the comparison shows they agree; otherwise this says why they stay in the walker.

### Proof of part 2

- Old and new walker in lockstep on one body, as in Story 7.27, over the sweep's walks and the hop courses: same keys, look, aim and status on every tick, but for the hops of the decisions above.
- `*-traces.txt` of the full sweep the same as the baseline, byte for byte, and the known failures unchanged.

## Part 1, done

NekotineCore, in commits of their own: the pins (tests only), the comments without story names, the carry. The walker's code is unchanged and nothing in it reads `getHop`.

- `Hop(charged, apex, takeOff, band, pillar)`, with `Band(acrossX, from, to)` and `Pillar(x, z, openX, openZ)`.
- The search keeps two more numbers per node, how many columns out the pillar stands and whether the hop lands beside posts. The band is asked of `postBand` again when the result is built, for the hops of the path only.
- `SearchedPath`, in the test package `astar`, gives the walker's tests the search's own path over their fake world.

### Proofs

| What | Result |
|---|---|
| Search answers, 45,320 pairs of the sweep, before and after | Identical files (points, moves, cost, expanded nodes, charge, apex, plate), md5 `24665f41...` |
| Old search against new on 400,000 random worlds, 1,600,000 searches | Same answers, and the rule is asked the same questions in the same order. Search time within 3% either way over three runs, which is noise |
| Nine recorded numbers changed on purpose, one at a time (`build/9-4/mutations.txt`) | Each makes at least one unit test fail |
| `Vi6NodeBudgetIT` | Green, 2 tests |
| New and changed test classes, 3 times in a row | `AStarSearchHopTest` (86) and `PathWalkerHopTest` (95) green each time, after the merge of Story 9.3. The other tests of the search and the walker, and `PathFinderIT` (69), once |

### What was compared

At adoption, on the same blocks and rule as the search: `readTrack`'s own answers against `getHop`, for every hop of every path.

| Hops | Map: taken by the paths of the 45,320 pairs (places) | 400,000 random worlds | 12,000,000 small made worlds |
|---|---|---|---|
| All | 4,945 (67) | 733,381 | 1,939,427 |
| Round a pillar | 28 (1) | 40,520 | 274,507 |
| Under a ceiling | 1,006 (16) | 142,455 | 280,629 |
| Beside posts | 97 (1) | 6,960 | 689,256 |
| Off a near plate | 608 (5) | 3,852 | 85,946 |
| Off a far plate | 0 | 6,041 | 104,129 |
| Off a side plate | 0 | 2,656 | 47,027 |
| Off rungs | 0 | 6,278 | 429 |

- **4,945 counts a hop once for every path that takes it.** They are only 67 places.
- The searches also *offer* hops that no path takes: 3,222 places. Those were compared too, one by one, under `PathRule.ANY`.
- The counts of the small made worlds correct the first ones, which lost one thread's share, 4%.
- The body's place changed no hop: each path was read with the body in five places.

## The differences

**On the map, no hop that a path takes differs.** Of the 3,222 places only offered, 1a concerns two (`151 10 182 -> 153 10 184` and `174 10 126 -> 172 10 128`) and ceilings some; kinds 1b to 2e concern none.

How to read the rates: how many starts, spread over a stride, arrive on a test server at 1000 TPS, on the search's own path. Each is a single run. "Straight" is a run-up along x, "side" one along z, which turns on the take-off; "of 110" adds 27 straight and 28 side starts over two blocks. **They are at `FASTEST` unless said otherwise**; `SPRINT`, flown from 9 and 10 starts, gives the same picture. *Today* is the shipped walker. *Path* is a throwaway walker that takes the pillar and the band from the path as they are. *No brake* is today's walker without its brake in the air. `2x1` lands 2 columns along x and 1 along z; the pillar stands on the take-off's row.

| | Search records | Walker works out | Hops: map, made | Example | Evidence | It supports | Would settling it change how a bot moves? |
|---|---|---|---|---|---|---|---|
| 1a | `2x2`, a pillar at 2 | None: the body's line misses it | 0, 7,378 | `5 4 4 -> 7 4 6`, pillar `7 4` | Bare: 110 of 110 with all three. Beside posts: today 93, path 110, no brake 110. Onto a plate: today 89, path 94, no brake 89 | Neither: where they differ it is the brake, or 5 starts | Not with the proposed answer |
| 1b | `1x1`, a pillar at 1, landing beside posts | None: the open column is the landing, closed by its own post | 0, 32,054 | `6 4 6 -> 5 4 7`, pillar `5 6` | Today 48 of 110, path 105, no brake 103. `WALK`: 110 with all | **Not separated:** nearly all the gain is the brake's | Depends on the choice below |
| 1c | `2x1` or `3x1`, a pillar beside the landing, which is beside posts | None: the line to the band misses it | 0, 8,753 and 2,061 | `8 4 5 -> 6 4 4`, pillar `6 5` | `2x1`: 110 of 110 with all three. `3x1`: today 18, path 110, no brake 110 | Neither: the gain is the brake's | Not with the proposed answer |
| 1d | The same, landing on a plate | None: the line to the plate misses it | 0, 296 `3x1`, 30 `2x1`, 13 `1x3`, 1 `1x2` | `7 4 5 -> 4 4 4`, pillar `4 5` | `3x1`: today 47 of 55, path 39. `2x1` onto a south plate: 27 and 29. `1x3` onto a west plate: 47 and 47 | Walker for `3x1`, neither for the others | Not with the proposed answer |
| 2a | A band, one level down | No band, so STUCK on the take-off: water beside the landing, at its level | 0, 305 | `4 4 4 -> 7 3 4`, water at `6 3 4` | Path: 71 of 76, `SPRINT` 71 of 76, `WALK` 38 of 38. With air there: 73, 73 and 38 | Search | **Yes, outcome:** it flies |
| 2b | The same | STUCK: a post one below that column | 0, 4 | `4 2 0 -> 6 1 0`, post at `5 0 0` | Path: 228 of 228, `SPRINT` 228 of 228, `WALK` 114 of 114 | Search | **Yes, outcome:** it flies |
| 2c | A band, up, under a slab; 2 long | STUCK: that slab is at the head's level in the column beside | 0, 1 | `4 4 7 -> 4 5 5` | Path: 110 of 110 up 3/16, and 38 of 38 up half a block | Search | **Yes, outcome:** it flies |
| 2c' | The same, 3 long | The same | 0, 2 | `7 4 6 -> 4 5 6`, slab at `5 6 6` | Path: **0 of 110**, `SPRINT` too. With no post, today: 0 of 55 | **Walker, by luck:** no body makes this hop, posts or not | **Yes, outcome:** a fall instead of STUCK |
| 2d | A band, up | STUCK: a rung at the head's level in that column | 0, 2 | `4 3 8 -> 6 4 8`, rung at `5 5 8` | Next table | Search for a straight run-up. **No answer** from the side | **Yes, outcome:** it flies |
| 2e | A band | STUCK: the rule forbids that column, which is the search's start | 0, 77 | from `4 4 4`: `3 4 3 -> 5 4 4` | None: a question about the rule, not about the body | **No answer** | **Yes, outcome**, if the path is followed |
| 3a | An apex under a ceiling at the take-off's head level, over a lower landing | Not capped | 0, 4,647 | `4 4 4 -> 4 2 6` | The reach law was measured with that height (`ParkourReachIT`'s ceiling rows). 3a was not flown apart | Search | No, only what is recorded |
| 3b | A full apex: the block over the head is high enough, or is a pillar's | Capped | 0, 31,078 | `8 4 5 -> 7 4 4`, over the pillar `7 5` | The same | Search | No, only what is recorded |
| 4 | The blocks of the snapshot, and the caller's rule | The live blocks, and the rule the walker holds when it adopts: `ANY` after `follow` | Not counted | See below | From the code | Search for the rule. **No answer** for a block that changes | Only if a block changes in those ticks |

There are 391 hops of kind 2 among 696,216 beside posts, and 50,586 of kind 1 among 315,027 round a pillar, all in made worlds. The walker never finds a pillar the search does not, nor another one. Where both give a band, it is the same to 1e-9. The take-off's plate agrees for all 2,677,753 hops.

### 2d: is it the rung?

The same rise of one block beside posts (a fence and a pane), with and without a ladder at the head's level beside the landing. *Path* flies the ladder rows with posts; without posts the shipped walker flies them already.

| Up one block | Straight, no ladder | Straight, ladder | Side, no ladder | Side, ladder | Side, ladder, no posts, today |
|---|---|---|---|---|---|
| 2 long | 41 of 54 | 82 of 108 | 56 of 56 | **29 of 112** | 23 of 56 |
| 2 long, `WALK` | 54 of 54 | 108 of 108 | 56 of 56 | **83 of 112** | 37 of 56 |
| 3 long | 54 of 54 | 108 of 108 | 56 of 56 | **65 of 112** | 32 of 56 |

So the ladder is the cause from the side, with posts or without; straight it costs nothing. The straight misses, 2 long, are all onto the fence, and happen without the ladder too. The search offers these hops, and the walker flies them wherever no post stands there: its STUCK beside posts is an accident, not a judgement of the ladder.

### 4: the snapshot and the live world, the caller's rule and `ANY`

Read from the code.

- **Blocks.** `AStarPathFinder.find` takes the snapshot in the tick that asks. The search runs off the main thread and hands its answer over by `runTask`, so the walker adopts it one or two ticks later at 20 TPS, more when the search takes longer than a tick, or at the landing when the body is in the air. A walker with no path yet gives up after 40 ticks. A block changed in between is read live by the walker and not by the path: a forcefield, a door, a player's block. Later changes are seen by neither: both keep what they had at adoption until the next search.
- **Today** the walker then has the path's points, moves, charge and apex from the snapshot, and the pillar and the band from the live world. **After the switch** all come from the snapshot. A pillar taken away is swung round for nothing, one put there is flown into, a new post in the landing is flown into. The points, which no one checks, already have the same weakness.
- **The rule.** `walkTo` and `rewalkTo` read the path with the rule the walker holds at adoption. `walkTo` on a walk under way replaces it while the older search still runs, so the path may be read with a newer rule than its own; `rewalkTo` drops the older search. In Vi6 this happens each tick with rules that say the same (`GuardBrain`, `MeleeController`).
- **`follow(path)`** reads with `PathRule.ANY`. No shipped code of Vi6Clean or NekotineCore calls it, only tests; it is public, for other projects. There, a post the caller's rule opens is still a post for the walker, and gives a band or a STUCK the search did not mean.
- **Proposed answer:** the path's word, for both. It makes `follow` right for hops, and the exposure to a changed block is that of the points already. If a block that changes matters one day, the answer is to search again, not to read some of the facts live.

### Proposed answers

- **Pillar (1).** The walker takes the pillar from the path and never looks for one in the blocks. It swings only if its own line to its aim meets that one column. 1a, 1c and 1d then fly as today. Taking the pillar as it is would cost `3x1` onto a plate 8 starts of 55, and gain `2x2` onto a plate 5 of 110.
- **1b needs a choice**, next section.
- **The brake.** Beside posts, today's pillars with the brake off land 110 of 110 in 1a and 1c, and 103 in 1b. Onto a plate the brake plays no part: 1a stays at 89. It is a bug of its own (below).
- **Band (2a, 2b, 2c).** The path's.
- **Ceiling (3), snapshot and rule (4).** The path's.

### Choices for the human

1. **1b, a `1x1` round a pillar onto a landing beside posts.**
   - *Keep today's flight for now.* The walker must then also not swing when the open column is the landing itself and the hop has a band: both are in the `Hop`, so it reads no block. Nothing a bot does changes with the switch, and the traces can be compared byte for byte.
   - *Follow the path.* 105 of 110 instead of 48, for a reason that is mostly the brake's.
   - *Fix the brake first*, as a story of its own, and measure 1b again: 103 against 105 says little is left for the swing.
   - Suggested: the first, with the brake as a story of its own.
2. **2c', 3 long and up under a slab.** Following the path turns a STUCK into a fall. The search should not offer it, posts or not. Suggested: refuse it in the search, in its own commit or story, before the switch.
3. **2d, up past a ladder.** Follow the path, as the walker already does where no post stands, and treat the ladder as a defect of its own; or have the search refuse those hops first. Suggested: follow the path.
4. **2e, back over a start the rule forbids.** Follow the path, since the search let the body stand there; or have the search refuse it. Suggested: follow the path.
5. **4, a block that changes between the snapshot and the adoption.** Accept it, as for the points; or keep a live look at the pillar and the landing's posts, which is what the switch is meant to remove. Suggested: accept it.

### Not differences: what stays in the walker

- The next point's posts narrow the landing's band in 4,267 hops (`7 4 7 -> 4 4 7`). The path's band is what that work starts from.
- A seam is pulled back off a side plate in 73 hops, straight ones between plates nailed on opposite sides (`4 4 4 -> 4 4 6`). The seam is the walker's.

## Bugs seen, left alone

Each has its entry in `deferred-work.md`, with the rates. No path of the 45,320 pairs takes any of them; some are offered on the map, as said there.

1. The brake in the air drops a body short of a diagonal landing beside posts.
2. The search takes a hop round a pillar in any column of the row, where only those at the landing's column were measured.
3. Hops round a pillar onto some plates often miss.
4. A `3x0` hop up half a block onto a landing beside posts misses out of a turn.
5. A 3-long hop up 3/16 under a slab is offered and never made.
6. A rise past a ladder beside its landing often misses out of a turn.
7. A `2x0` rise of one block onto a landing with a fence post misses half its straight starts at `FASTEST`.

## Tasks added to part 2

- Every wrapper of a path forwards `getHop`: `Vi6RouteSweepIT.Rest`, `ParkourReachIT`'s path (which must then describe its hops), `PathWalkerHopTest.Parkour`, and any other `HintedPathResult`.

## Review

| # | Finding | Answer |
|---|---|---|
| 1 | 2d had no control | Flown: the ladder is the cause from the side |
| 2 | 2c's example is 3 long and was not flown | Flown: 0 of 110. 2c is split |
| 3 | 43 hops of 1d not flown | `2x1` and `1x3` flown; the 26 with a band narrowed by a block beside the plate are not |
| 4 | 1b's gain is the brake's | Reworded, with three choices |
| 5 | "110 without the brake" holds beside posts only | Said so |
| 6 | Snapshot against live blocks, caller's rule against `ANY` | Kind 4 |
| 7 | The AD-6 sentence contradicted answer 1 | Replaced |
| 8 | 4,945 and the paces | Said so |
| 9 | The bugs' reasons and rates | Corrected, in `deferred-work.md`, checked against every hop the map offers |
| 10 | `Hop`'s Javadoc | Corrected |
| 11 | Bands toward -z were not pinned | Pinned: across z on a diagonal, and a straight hop |

Found on the way: the count of the small made worlds was 4% low, and the map offers hops of kinds 1a and of bugs 1, 2, 3 and 7 that no path takes.

## Departures

- `AStarSearch.Result` holds one `Hop[]` instead of the three arrays. `AStarPath` answers the three `parkour*` methods from it, so each number is kept once.
- The comparison ran on made worlds, not on the courses of `bots-test-host`: those are built by the tests one by one. The map and the server courses used real blocks.
- The landing rates of *Path* and *no brake* come from a throwaway patch of the walker, not committed. The harnesses, courses and results are under `build/9-4/`, with a `README.txt`.

## Not checked

- The full suites and the sweep's walks: the walker is unchanged, and the search's answers are the same.
- `ParkourReachIT`: no movement changed in part 1.
- That a lone hop at 20 TPS lands as at 1000: the rates come from the 1000 TPS server.
- 1d with a band narrowed by a block beside the plate, 26 made hops.
- Whether the landings beside posts that the map offers have nothing behind them, which the brake needs.
- Whether the map offers a rise past a ladder with no post there.
- Kind 4 on a server: it is read from the code.
- Hops whose landing's posts are neither a fence nor a pane.
