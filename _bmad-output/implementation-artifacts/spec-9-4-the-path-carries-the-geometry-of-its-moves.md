---
title: 'The path carries the geometry of its moves'
type: 'refactor'
created: '2026-12-25'
status: 'review'
context: []
---

## Intent

**Problem:** the search finds the pillar a hop swings round, its ceiling, its take-off plate and the room beside its landing's posts. The path carries almost none of it, so `PathWalker.readTrack` works the rest out again from the blocks, in another way, and the two can disagree.

**Approach:** items [01](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/01-path-carries-move-geometry.md), [76](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/76-pin-the-hop-records.md) and [49](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/49-walker-tests-with-real-moves.md). In two parts:

1. **Pin, carry, compare.** The walker does not change. It ends with the list of differences.
2. **Switch and delete.** Only once every difference is settled with evidence, and the human has agreed to the new sentence of AD-6.

**Non-goals:** new moves or fixes to moves, the shape of `Track` (Story 9.5), the shape of `AStarSearch` (Story 8.5), removing a jump type, plain paths (Story 9.6).

## Decided by the human, 2026-12-27

The human accepted every proposed answer.

1. **AD-6** gets, after its sentence on hints: "A hint may carry the geometry of its move (for a hop: its reach, its apex, its take-off, the band it lands in, the pillar it swings round). A walker that has it does not look for it in the blocks again; what follows from its own line, such as whether that line meets the pillar, stays its question. A path that names a parkour hop gives its geometry."
2. **A `PARKOUR` point without a description** is refused, with an error that reaches the log: `IllegalStateException`, since `PathWalker.tick` catches `IllegalArgumentException` at adoption and ends STUCK without a word.
3. **1b** keeps today's flight. The air brake is fixed later, in Story 8.6, "A bot lands its diagonal hops beside posts".
4. **2a, 2b, 2c, 2d, 2e:** the walker follows the path. Bots try these hops, which they refuse today; no path of the map takes one. 2d out of a turn lands 94 of 224 (29 of 112 at 2 long, 65 of 112 at 3 long), known and accepted.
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
   - Suggested: the first, with the brake as a story of its own (now Story 8.6).
2. **2c', 3 long and up under a slab.** Following the path turns a STUCK into a fall. The search should not offer it, posts or not. Suggested: refuse it in the search, in its own commit or story, before the switch.
3. **2d, up past a ladder.** Follow the path, as the walker already does where no post stands, and treat the ladder as a defect of its own; or have the search refuse those hops first. Suggested: follow the path.
4. **2e, back over a start the rule forbids.** Follow the path, since the search let the body stand there; or have the search refuse it. Suggested: follow the path.
5. **4, a block that changes between the snapshot and the adoption.** Accept it, as for the points; or keep a live look at the pillar and the landing's posts, which is what the switch is meant to remove. Suggested: accept it.

### Not differences: what stays in the walker

- The next point's posts narrow the landing's band in 4,267 hops (`7 4 7 -> 4 4 7`). The path's band is what that work starts from.
- A seam is pulled back off a side plate in 73 hops, straight ones between plates nailed on opposite sides (`4 4 4 -> 4 4 6`). The seam is the walker's.

## Part 2, done

In NekotineCore, each commit with green unit tests: the search's rule, the search's tests, the fixtures, the switch, the deletion, the error's own type; after the review, the narrower rule, what `ParkourReach` gives, the walker's lost cases, and the rule's last form. In Vi6Clean: AD-6, the gitlinks, the sweep's report.

- **`readTrack`** reads a `Hop` where the path names a parkour hop, or throws. The pillar search, the ceiling loop, the landing's own post reading, `Neo`, `capped`, `unflyable`, `charged` and `apex` are gone. `Track` holds `Hop[] hops` and `Hop.Pillar[] pillars`, the pillars the body's own line runs into. `runUp` and `fly` read the `Hop.Pillar` itself; no adapter turns a `Hop` into the old arrays.
- **Still asked of the blocks for a hop:** the head block of its landing, as for every point (a floor to sneak under); the floor under it (a leaf's plate); the posts beside the point *after* the landing.
- **1b:** a pillar is not swung round where its open column is the landing itself and the hop has a band.
- **2c':** `parkourJumps` offers no hop three blocks out onto anything higher than the floor left, where the take-off and the gap leave the jump 0.70 to rise or less, but a rise of 3/16 at most with a floor, a wall or a post behind the landing. The posts beside the landing play no part.
- **An undescribed hop:** `follow` throws `IllegalStateException`. A searched path makes `tick` throw it, and the server logs what a listener throws. A walk that needed that path is then `STUCK`; one that has a path keeps it.
- **`*-moves.txt`** names the parts of each hop: `PARKOUR FASTEST a -> b by c [near plate, ceiling, posts, pillar]: arrived`. The traces keep their format, and the lists of known failures are not touched.

### What stays identical

| What | Against | Result |
|---|---|---|
| The search's answers for the 45,320 pairs: points, moves, cost, expanded nodes, charge, apex, plate | Part 1's record, taken again on the final code | Same file, md5 `24665f41...` |
| `sample-traces.txt`, `sample.txt`, `sample-summary.txt`, `sample-failed-walks.txt` | The baseline | Same files, byte for byte, in each of 3 runs |
| `sample-moves.txt` without the new parts | The baseline | Same lines |
| Old and new walker in lockstep, the sweep's sample and `Vi6ParkourIT` | Every write, status, search asked and exception | 18,237 calls, no difference |

The full sweep runs once, on the final code, by the orchestrator.

### What changes on purpose

| | Before | Now | Test |
|---|---|---|---|
| 2a, down beside water | STUCK | Flown | `PathWalkerHopTest.aHopDownBesideAPostIsFlownOverWaterOrAPostBesideItsLanding`; on a bot, `HopBesidePostsIT.aHopOverWaterBesideItsLandingLands` |
| 2b, down over a post | STUCK | Flown | The same unit test; `HopBesidePostsIT.aHopOverAFenceBesideItsLandingLands` |
| 2c, 2 long and up under a slab | STUCK | Flown | `PathWalkerHopTest.aHopUpBesideAPostIsFlownUnderASlabAndPastARung`; `HopBesidePostsIT.aHopUpUnderASlabLands` |
| 2d, up past a ladder | STUCK | Flown | The same unit test; `HopBesidePostsIT.aHopUpPastALadderLandsFromAStraightRunUp` |
| 2e, back over a start the rule forbids | STUCK | Flown | `PathWalkerHopTest.aHopBesideAPostIsFlownBackOverAStartTheRuleForbids`. Not on a bot: it is a question about the rule, and the flight is that of any hop beside a post |
| 2c', 3 long and up under a slab, with nothing behind the landing that catches the body, or more than 3/16 up | Offered | Not offered | `AStarSearchHopTest.aHopThreeOutAndUpUnderASlabNeedsALowRiseAndSomethingBehindItsLanding`, which also pins that 3/16 with a floor behind, 2 long, and 3 long under a closed trapdoor stay offered; `whatCatchesABodyBehindALandingIsTheSameForTheSearchAndTheWalker` |
| A `PARKOUR` point without a `Hop` | Flown on a guess | Refused | `PathWalkerHopTest.aPathThatDoesNotDescribeItsHopIsRefused`, `aSearchedPathThatDoesNotDescribeItsHopIsNoSilentStuck`; in the log, `PathWalkerIT.aSearchedHopWithNoDescriptionIsToldInTheServerLog` |

**2d from the side lands 94 of 224** (29 of 112 at 2 long, 65 of 112 at 3 long). The human accepted it on 2026-12-27. It is the ladder's, with posts or without, and has its entry in `deferred-work.md`: not a regression to look for.

### 2c', the rule and the rows behind it

3 long, at `SPRINT` and at `FASTEST`, which press the same keys and land the same. 27 straight starts and 28 out of a turn for each rise. Rise is what the ceiling leaves of the jump.

| Up | 0.70 of rise, nothing behind the landing | 0.70, a floor behind it | 1.0125 (closed trapdoor), nothing behind, `FASTEST` |
|---|---|---|---|
| 1/16 | 0 of 55 | 22 of 27 straight, 0 of 28 in a turn | |
| 1/8 | 0 of 165 (off a floor, off a slab, beside a pane) | 66 of 81, 0 of 84 | 17 of 55 |
| 3/16 | 0 of 110 (off a floor, beside a pane) | 44 of 54, 0 of 56 | 17 of 55 |
| 1/4 | 0 of 165 | 0 of 81, 0 of 84 | 0 of 55 |
| 3/8 | not offered before either | the same | 0 of 55 |
| 1/2 | not offered before either | the same | 19 of 55 |
| 5/8, 3/4 | not offered before either | the same | 0 of 55 each |

What is behind the landing, off a floor, 27 straight starts and 28 out of a turn, the same at both paces:

| Behind | 1/8 and 3/16 up, each | 1/4 up |
|---|---|---|
| A floor, or a wall two blocks high | 22 of 27, 0 of 28 | 0 of 27, 0 of 28 |
| Water, an open trapdoor (under the landing's level on either side, or at it), a ladder, a door, a cobweb | 0 of 27, 0 of 28 | 0 of 27, 0 of 28 |

- **The rule refuses what no start landed,** at 0.70 of rise or less over the take-off and the gap, onto anything higher than the floor left: every landing with nothing behind it that catches the body, and every rise over 3/16. 2 long, every rise of these that the search offers lands 55 of 55.
- **What catches the body** is what `PathWalker.fly` looks for before it brakes in the air: a floor, scaffolding or a post, from two blocks under the landing's feet to its head. Water, a panel, a rung, a door or a cobweb is none, and the starts miss as over air. Scaffolding or a post behind was not flown.
- **Rises over 3/16 the search could offer here,** from the tops and bottoms of every block state of this version: 1/4 only, flown. The law would also reach 9/32, from an end portal frame onto a lily pad under a cocoa, but a lily pad is narrower than its block, which charges the hop 1/16 more, past its reach: asked on a server, it is not offered.
- The rule had two earlier forms: one refused every landing, the other only one with plain air behind it.
- **What stays offered falls out of a turn:** up to 3/16, with something behind. It is in `deferred-work.md`. Beside posts the old walker ended `STUCK` on it, the new one flies it: straight, 22 of 27 land.
- A level hop of 3 there never lands either with air behind it, but the decision is about rises. It is in `deferred-work.md`.
- A ceiling over the landing alone does not count, since no such row was flown.
- The misses are of the shipped walker, brake included. Story 8.6 may look again.
- Old search against new, on 400,000 random worlds (1,600,000 searches) and 12,000,000 small made worlds: the answers differ in 79 and 81 searches, all of which are offered such a hop; no path takes one any more, 4 and 30 did.

### Lockstep

The harness of Story 7.27, changed to write down each difference with its cause and go on, instead of stopping at the first. After a difference that walker is not compared further. The old walker gets the same charge and apex through `getHop`.

| Run | Calls compared | Walkers that differ | Cause |
|---|---|---|---|
| `PathWalker*Test`, searched paths and pillars in the file included | 2,984 | 10 | 5 the band (decision 4), 4 the refusal (decision 2), 1 a wall the path does not name (decision 1) |
| `HopInATurnIT`, `LandingCeilingIT`, `OneBlockLandingIT`, `PathWalkerIT`, `HopBesidePostsIT` and part 1's courses round pillars, beside posts, onto plates and past ladders | 377,200 | 1,347 | 1,346 the band, 1 the refusal |
| The sweep's sample, `Vi6ParkourIT` | 18,237 | 0 | |

Every band difference is the same tick: on the take-off, the old walker ends `STUCK` and the new one goes on. No difference has another cause.

**Every hop of the made worlds, read by both walkers** at adoption, the body in two places: 733,380 hops of the random worlds and 1,939,394 of the small ones. The aims, bands, seams, leaves, sneaks, climbs, charges and pillars are equal to the last bit, but for the 390 hops the old walker refused.

### Rows of `PathWalkerHopTest`

By the old line of item 49.

| Row | What became of it |
|---|---|
| 4251, a ceiling over each column | Gone. Which columns cap: `AStarSearchHopTest.aCeilingOverAnyColumnOfAHopCapsItAndARungDoesNot` (new). That a walk refuses the apex: `aHopRecordedUnderACappedApexIsStuckAtWalkAndFlownAtSprint` and `aCeilingStopsAWalkWhateverTheReachAndASprintByItsReach` (new) |
| 4340, a rung at the ceiling | Gone, to the same search test |
| 4442, 4449, the blocks read for a hop | Gone. Now none: `aHopsPillarCeilingAndPostsAreNotLookedForInTheBlocks` (new) |
| 4537, a pillar in the file | Stays, as a hop described by hand, at `SPRINT`: `aNeoOnTheTakeOffsFileSwingsTheSame`. No search of the library offers it, but another maker's path may name one |
| 4694 two pillars, 4710 a block at the open column's head, 4731 a leaf, a post, a door or a slab, 4760 a wall the rule opens | Gone, to `AStarSearchHopTest.aNeoSwingsPastNothingButAFullWall`, which now has each |
| 4831, the line to the aim, not to the centre | Replaced by `aHopWhoseLineMissesItsPillarIsNotSwungRoundIt`, on searched paths: 1a and 1d. Its own pillar was in the file: `aHopPastAPillarInTheFileItsLineMissesIsNotSwung` |
| 5260, a landing with no band | Gone. The search offers none (`noHopLandsInOrAcrossAPost`), and the walker takes the path's word |
| 4501, 5174, round a pillar | Run at `SPRINT`, with their true charge |
| 5784, round a pillar | Its walking row takes the `1x1` hop, which a walk reaches; the others were at `FASTEST` |
| 4268, 4303, 4920 | Describe their apex, 0.2. 4303 stays an integer stand-in, as it says: no jump of 0.2 rises a block |
| 4009, 5739, 5754, off a plate | Say their plate, and the near one its charge |
| 5010, 5044, 5080, 5119, 5135, 5237, 5907, 5935, 5959 | Describe the band before the pane |
| 5662, the brake over a gap | A plain path: a hop of 5 has no charge a body reaches |
| The other rows | Unchanged but for a true charge |

New besides those: `aHopRoundAPillarOntoPostsIsNotSwungIntoThem` (1b) and `aPathThatTurnsPastItsLandingStaysOnTheHopsSideOfThePosts`; in `AStarSearchHopTest`, `aCeilingOverALeapOffRungsCapsIt` (4920's case) and a pillar three blocks high, which caps nothing (4806's). No row on plain points changed.

After the review:
- `aPillarIsSwungRoundTheSameOnEitherAxisAndEitherWay`: one run-up, flight and walk round five pillars, in the row and in the file, in all four signs, gives the same keys and the mirrored heading on every tick.
- `aParkourPointOneBlockOffIsWalkedPastItsPost`, `aHopThatFliesOrRisesNothingIsNoHop`, `aRefusedPathLeavesTheWalkUnderWay`, `aNewWalkWhosePathIsRefusedEndsStuckAndDoesNotCarryOnAlongTheOldOne`.
- 4774 is `aDiagonalThatNamesNoPillarIsNeverASwing`. Its straight half could not fail; a diagonal `Hop` that names no pillar, with a wall there, takes its place.

### Proofs of the tests

- The old walker fails the tests of 2a to 2e, of the refusal and of the blocks not asked for.
- Eleven changes to the new one, one at a time: always swing, never swing, swing onto posts, the pillar's other face, the band's other axis, the other side for the next point, one more look at the landing, no refusal, no `STUCK` after it, the apex ignored by a sprint, and by a walk. Each fails at least one test. The last two and the next point's side did not at first: three tests were added.

### Leaf and post bands on hinted paths: they stay in the walker

- Which side of a walked post depends on where the body stands when it adopts the path (`bodyAt`), which no search knows.
- The band of a leaf is one reading of the plate and its neighbours, needed for plain paths too. Carrying it would add to `Hop`'s kind and delete nothing.

### Review of part 2

One independent review, 2026-12-27. It found no change for any path the library's own search makes, beyond the decisions. It found abilities other users of the library lost.

| What the old walker did, for a path made elsewhere | After the switch | Now |
|---|---|---|
| Swung round a pillar in the take-off's file, along z | Lost: `Hop.Pillar` could say it, the walker flew it wrong | Kept. `Hop.Pillar.inRow()` gives the axis, in the three places that need it |
| Walked a `PARKOUR` point one block off past its post | Lost: the post was not looked at | Kept |
| Found the pillar, the ceiling and the band of an undescribed hop | Refused | Refused, by decision 2 |
| Found the band of a landing with posts | The path's word | The path's word. `Hop.band` says its maker must give one |
| Swung round a wall the path does not name | Not swung | Not swung, by AD-6 |
| Took a charge or an apex of 0 as "nothing is known" | Flown at any pace | `Hop` refuses one that is not more than 0 |

| Other finding | Answer |
|---|---|
| 2c' was wider than its measurements, all with air behind the landing | Measured with a floor behind, and narrowed |
| Another maker could not compute the charge | `ParkourReach.carry`, `climbExitCarry` and `bandOffset` are public. `ParkourReachIT` uses the first two instead of its copy |
| Javadoc: who must give a band, who must forward `getHop`, that each new search repeats the error, that a `PARKOUR` point needs its `Hop`, what `TAKE_OFF_BLOCK` is | Said, in the README too |
| The refusal was not tested during a walk, nor under `rewalkTo` | Two tests |
| Half of row 4774 could not fail | Replaced |
| `UndescribedHop` against all `IllegalStateException` | Left: it would change what a null passage does |
| The wording of AD-6 on the take-off | Left to the human |

The re-review of those fixes, the same day, was clean but for two points:

| Finding | Answer |
|---|---|
| "Nothing behind the landing" was plain air for the search, and no floor, scaffolding or post for the walker | Flown with water, open trapdoors, a ladder, a door and a cobweb behind: none lands. The search reads it as the walker does |
| `getHop`'s Javadoc did not say that a `Hop` built inside it can fail without a word | Said: build it when the path is made |

With it, the coordinator asked to refuse 1/4 with a floor behind, which never landed either. The search did offer it.

Proofs after the review:
- Seven more changes to the walker, one at a time, each fail a test: the axis ignored in each of the three places and in the width of the line, a point one block off taken for a hop in either half of the post section, the refusal not caught.
- **Any pillar, told by hand:** in the 12,000,000 made worlds, every hop of 1 to 3 blocks each way with one wall in its row or file and an open column beside it. The old walker finds it in the blocks, the new one is told of it. Both swing round the same one, 6,829,068 in the row and 6,837,439 in the file, and leave the same 5,063,237 alone. No difference.
- **No search makes a `Hop` of 0:** a check on every hop offered, over those worlds and searches, never failed.
- A grounded body on an equal diagonal is told off its take-off along x only (`onTakeOff`), so a pillar in the row and one in the file differ there. Older than the story, and the same in the old walker.
- `Hop`'s refusal is an `IllegalArgumentException`. A path that builds its `Hop` inside `getHop` with a charge of 0 throws it while the walker reads the path, and `tick` takes that one for no path, without a word. `getHop`'s Javadoc warns of it.

### Results of the final code

| What | Result |
|---|---|
| `:core:test`, `spotlessCheck` in both repositories | Green, 661 tests |
| `AStarSearchHopTest` and `PathWalker*Test`; `HopBesidePostsIT` (4) and `PathWalkerIT` (96); `Vi6RouteSweepIT`, the sample | Green, 3 times in a row each |
| `HopInATurnIT` (3), `LandingCeilingIT` (2), `OneBlockLandingIT` (4), `PathFinderIT` (69) | Green, once |
| `ParkourReachIT` with `-Pnekotine.measurePhysics` (7) | Green, once. `near-panel-far-1`, now a plain gap, is still flown, not refused: short at a walk, landed at a sprint |
| `Vi6NodeBudgetIT`, `Vi6ParkourIT` | Green, once |

### Full checks

| Repository | Result, 2026-12-27 |
|---|---|
| NekotineCore | `gradlew build` green, 661 unit tests; whole integration suite with `-Pnekotine.measurePhysics` green, 308 tests, none skipped. It was the fourth run: the first three failed on the two points below |
| Vi6Clean | `gradlew build` green, 122 unit tests; whole integration suite with the full sweep green, 228 tests, none skipped. After it only test files of NekotineCore changed |
| Full sweep against the baseline | `full-traces.txt` (90,686 lines), failed walks, summary and known failures the same, byte for byte, and so the sample's. `*-moves.txt` is the same once the new parts are taken off (29 and 14 lines have one) |

### A test fault found by the full run, and settled

`PathFinderIT.atWalkingPaceOnlyAOneBlockGapIsJumped` failed in the first full run of NekotineCore, and again with `aFenceGateOnALedgeStillBlocks` in the second. Neither the search nor the walker was wrong.

- **Cause:** a vine. `ParkourReachIT.measureHungRungTakeoffs` hangs vines, which spread on random ticks, within seconds at 1000 TPS. The new block is not among those the test clears, and `PathFinderIT`, the next class, climbed it. It only happens in runs with `-Pnekotine.measurePhysics`, by chance, and is older than this story.
- **Evidence:** after that measurement alone, a vine stood at `-1 201 0`, where both failures crossed.
- **Fix:** `BotMovementIT.structure()` sets `RANDOM_TICK_SPEED` to 0, as Vi6Clean's map phase does. With growth on, 25 columns of vines spread to 8 more blocks in 6,000 ticks; without it, none.
- Looked for first, and not the cause: chunks reloaded with old blocks (6,269 rounds), and the order of the tests in `PathFinderIT` (767 rounds).

### A failure not explained

`OneBlockLandingIT.aSprintLandsStraightHops` failed once, in the third full run, in one lane of one course. It passed in the two full runs before, on the same shipped code, and in 40 runs of its own after. What is known and what was tried is in `deferred-work.md`. A failed hop now says which path it was on.

### Departures of part 2

- **`ParkourReachIT`'s hops off a near panel** are `GAP_JUMP` points with no `Hop`, not hops that say a near plate. Item 01 asks for both. A plain gap has no description to say it in, and a `PARKOUR` with the true charge would be refused at a walk (2.0125 against 1.85), so the row would no longer measure its landing. Nothing says "a full block" any more.
- `HopBesidePostsIT` is new, so that the hops of decision 4 are landed by a bot and not only pressed in a unit test. It uses a pane: beside a fence some starts miss, as part 1 measured.
- The `STUCK` of an undescribed searched path needs its own exception type, private to the walker: the `IllegalStateException` of a rule that returns a null passage keeps what it did.
- `Vi6SearchRecordIT` and the lockstep are throwaway, as before: `build/9-4/p2` and `build/9-4/lock`.

### Not checked in part 2

- 2d out of a turn has no committed test: it misses often, by the ladder, and a rate is no assertion.
- 2e on a bot.
- That the lockstep covers a hop with a changed block (kind 4): the harness reads the same world twice.

## Bugs seen, left alone

Each has its entry in `deferred-work.md`, with the rates. No path of the 45,320 pairs takes any of them; some are offered on the map, as said there.

1. The brake in the air drops a body short of a diagonal landing beside posts. Story 8.6 fixes it.
2. The search takes a hop round a pillar in any column of the row, where only those at the landing's column were measured.
3. Hops round a pillar onto some plates often miss.
4. A `3x0` hop up half a block onto a landing beside posts misses out of a turn.
5. A 3-long hop up 3/16 under a slab is offered and never made. Closed by part 2.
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
