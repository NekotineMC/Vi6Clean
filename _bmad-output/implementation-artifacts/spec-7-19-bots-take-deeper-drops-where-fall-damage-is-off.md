---
title: 'Story 7.19: Bots take deeper drops where fall damage is off'
type: 'feature'
created: '2026-12-23'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: 'bdbcfb90b17df0c9a3904b3ec95027804fdf46f9'
baseline_commit_nekotinecore: 'f8829329c4065ae283780e1edcb86770889896ab'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The search never drops a body more than 3 blocks, the height that costs no health. Vi6 turns fall damage off in the map phase, so players jump down from anywhere while a bot walks round, or never gets in: the Prototype spawn's only ways in are roof hatches 5 to 6 blocks deep.

**Approach:** Where the world's `FALL_DAMAGE` rule is off, let a walked drop go deeper, priced by its measured ticks, and make the walker carry on from it. Where the rule is on, nothing changes.

## Boundaries & Constraints

**Always:**
- The bound is read from the world when the search takes its snapshot; with fall damage on it stays 3.
- Only walked drops get deeper, straight and diagonal. A jump still lands at most 3 lower.
- A drop's ticks are measured on a server, not computed.
- Real inputs only. Long searches stay within `DEFAULT_NODE_BUDGET`.

**Never:**
- Falls onto a ladder's rungs (deferred work, Story 7.14); routes round a landing the bot cannot leave.
- A change to health, or to what a bot does where falls hurt.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Deep drop, damage off | A 6-block edge on the way | Taken when faster; lands, carries on, no STUCK, no refusal |
| Deep drop, damage on | Same course | Not offered; walks round, or a partial path |
| Drop of 1 to 3 | Either rule | Same path and cost as today |
| Gap jump, landing 4 lower | Damage off | Not offered |
| Deep drop into water | Surface cell below | Taken like a dry one, swims on |
| Search from a body in mid-fall | Floor further than 3 below, damage off | Starts on the floor it falls to |
| Prototype spawn | Hatch, 5 to 6 blocks | In by FabLab's or its own hatch, unhurt, walks on to its goal |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/.../navigation/astar/AStarSearch.java`: `MAX_DROP` 3 and `DROP_TICKS` {13, 15, 17}, indexed by the drop; the straight drop in `expand`, `diagonalDrop`, `settle` (start and goal), and `landing` for jumps, which must keep 3.
- `AStarPathFinder.find`: takes the snapshot on the main thread, 16 blocks under the lower of start and goal (`DEFAULT_MARGIN`); passes everything to `AStarSearch.search`.
- `PathWalker`: `offPath` reads only a grounded body, and `OFF_PATH_DISTANCE` (4) is "one past the deepest drop a path plans".
- `Vi6PhaseInMap`: sets `FALL_DAMAGE` false.
- Measured in Story 7.22 with a cap of 6: Prototype 91 areas at `WALK`, 94 at `FASTEST`; worst search 18 891 nodes; 204 of 206 Camion paths change; no area lost.

## Tasks & Acceptance

**Backlog hits** (`deferred-work.md` and open `action_items`, for "7.19"): the Prototype and Camion entries, both closed by Story 7.22 after this one. No open `action_items` hit.

**Execution:**
- [x] `ParkourReachIT` -- measure walked drops of 1 to 16 blocks with the real walker, straight and diagonal, onto floors and water -- ticks for the search, and what the walker does
- [x] `AStarSearch`, `AStarPathFinder`, `AStarSearchTest` -- the bound from the world, the price, the matrix rows
- [x] `PathWalker`, `PathWalkerTest` -- a path or a search in the middle of a drop; `rewalkTo`
- [x] `PathFinderIT`, `PathWalkerIT` -- courses with fall damage on and off
- [x] `Vi6SpawnEntranceIT` -- Prototype walks on to its goal; accepts FabLab

**Acceptance Criteria:**
- Given the Prototype spawn, when infiltration starts, then the thief drops through a hatch, is inside, lands unhurt and reaches its goal with no STUCK and no `PlayerFailMoveEvent`, 3 runs in a row.
- Given long searches on Solar Industries, when deeper drops are allowed, then `Vi6NodeBudgetIT` stays green.
- Given both full integration suites, when they run 3 times in a row, then every run is green.

## Implementation Notes

- The bound with fall damage off is 16 blocks, the depth the snapshot is sure to hold under a path. A choice of the implementation: no fall on a Vi6 map is known to need more.
- Built on the Story 7.22 branch, whose test proves it; both stories go to `bot` in the same pull requests.

- Measured 2026-12-23 (`ParkourReachIT.measureWalkedDrops`, 1504 drops of 1 to 16 blocks by the real walker): all arrive, no refusal, no damage. The fall takes 5, 7, 9, 10, 12, 13 ... 22 ticks, whatever the pace or entry. Priced at the fall plus 8, which keeps today's 13, 15 and 17.
- The search with the bound at 16 gets in from Prototype at `WALK`; the nearest goals go through FabLab. Camion now gets in at `WALK`.
- Three Vi6 tests expect routes that a deeper drop now shortens: `Vi6PaceUpIT.aLeavingThiefPacesUpToAnExit` and the two slab rows of `Vi6ParkourIT`.

- Disturbed drops, measured 2026-12-23 (`measureDisturbedDrops`, 3296 walks): all arrive wherever the floor goes on after the landing, the hatch as the map has it included; a body stands on the panel at 171 10 158. 232 walks fail, all where a gap jump follows a one-block landing: a path adopted in mid-fall skips the landing, or the search starts in mid-air.
- Walker, for that and Story 7.22's entry 4: a drop holds back a new path and a new search as a gap does; `rewalkTo` starts a new walk while the body carries on along its old path.
- An unreachable goal is searched twice, 2.5 to 3 times today's time on a made-up field, off the main thread.

- Every spawn, 3 runs and one at 20 TPS: in on the first try, then at its goal, unhurt, nothing refused. Prototype by FabLab in 44 ticks, at its goal in 62; by its own hatch in 78, landing on the trapdoor's edge at y 10, at its goal in 93.
- Node budget with deep drops: 4 370 nodes at most for the routes, 18 631 for a goal no pace reaches (330 ms, the second search included, off the main thread; at most 1 ms on it).

- Final verification 2026-12-23: both full suites green 3 runs in a row (272 and 207 tests), then once more on the final code with the fall damage rule's server tests (274 and 207).

## Spec Change Log

## Review Triage Log

**Package 1, the measurement (NekotineCore e29891c).** Falls and prices recomputed; sound.

| Finding | Verdict | Route and evidence |
|---|---|---|
| The thief's walk is restarted at the top of the fall; no row does that | high | patch: rows; the fix joins Story 7.22's entry 4 |
| Prototype's landing holds a near and a side panel; only the far one was flown | high | patch: the hatch as the map has it |
| A search may start, and its path be adopted, in the middle of a drop | medium | patch: rows, then the walker |
| An edge reached out of sprint jumps; a ledge beside the fall; a flush corner | medium | patch: rows |
| Few of the claims are asserted; removable rows; clean-up order | medium | patch |
| Water costs more after the landing than the price says | medium | accepted: the swim's own cost follows |

**Package 2, the search (NekotineCore 2a7ce63).** With fall damage on, nothing changes; moves and prices sound.

| Finding | Verdict | Route and evidence |
|---|---|---|
| A partial path can end at the bottom of a pit the bot cannot leave | high | patch: a goal not reached is answered by the search at 3, today's path |
| A goal in the air settles up to 16 lower: a guard walks into the shaft its target jumps over | medium | patch: only the start settles deep |
| A start falling towards water does not settle on it | medium | patch, at the deep bound |
| A drop onto a trapdoor's near or side panel may miss it | medium | being flown on the hatch as the map has it |
| Node count at 16 not measured | medium | `Vi6NodeBudgetIT` green at 16; unreachable goals counted with the patch |
| Documentation; two weak test rows | low | patch |
| A door entered from above; a hanging vine priced as free fall | low | older, no map case: not scheduled |

**Package 3, the walker (NekotineCore 06c0201) and `RoamingBrain`.** Design sound; before it, 90 goal or pace changes of 384 fell in the gap, after it none.

| Finding | Verdict | Route and evidence |
|---|---|---|
| A body landed on a carpet one block down counts as falling: a moved goal ends STUCK | medium | patch: a margin, unit test |
| The first tick off a diagonal edge may be missed | low | patch if simple, else stated |
| The server test never strikes on that first tick | low | patch |
| Untested calls while the body carries on; texts | low | patch |
| A block closing over the hole under the body | low | accepted: the stuck delay ends it |

**Package 4, the map tests (5001212).** No way found for a stuck, moved or misplaced thief to pass.

| Finding | Verdict | Route and evidence |
|---|---|---|
| The crossing test guards the keys, not the leap, and its goals leave out leaps still missed | medium | patch: said in the test and in `deferred-work.md` |
| The nodes of an unreached goal's first search are not counted | medium | patch: `SearchStats` gives the sum; 38 000 at most |
| No way in: a null entrance throws instead of explaining | medium | patch |
| Damage outside is logged, not asserted; keys checked after the landing | low | patch |
| `ChaseBrain.walkFlee` could use `rewalkTo` | low | not here: noted on the 7.16 deferred entry on fleeing |

Both full suites green 2026-12-23: 270 and 205 tests.

## Verification

**Commands:**
- `./gradlew build` in both repositories -- expected: green after each merge
- both full integration suites -- expected: green once after each NekotineCore change, 3 runs in a row at the end
