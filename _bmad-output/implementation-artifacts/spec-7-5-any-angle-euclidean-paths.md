---
title: 'Story 7.5: Any-angle (Euclidean) paths'
type: 'feature'
created: '2026-12-08'
status: 'done'
baseline_commit: '727346575a941846739ef2759684429af1613621'
nekotinecore_baseline_commit: '25c05ca041261b2305738a6758b8f1096619cfe3'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A* paths are block-to-block moves on 8 headings, and the walker aims at each block centre in turn, so a bot crosses a room in 45° zigzags and breaks its line at every step, where a player runs straight.

**Approach:** Decision (human, 2026-12-08), option C: the pathfinder owns the route and what is allowed, the walker owns how it is travelled. A* and its costs do not change. The walker looks ahead along its path and heads in a straight line for the furthest point it can reach: the line's swept body stays over floor with clear feet and head, may climb one-block steps, and every block it crosses is allowed by the caller's rule. Recorded against the epic's AC: a shortcut's cost is not re-priced in the search; the walker only takes lines shorter than the path stretch they replace.

## Boundaries & Constraints

**Always:** A line runs from the body to a later path point P. The points it replaces (the cursor up to P) are flat walks or one-block steps up; a drop, a gap jump, a door (feet or head), and from Story 7.9 a sneak point, ends a line before it. Every column the body's box (half-width 0.3 plus a small margin) sweeps along the line has a floor and open feet and head at the line's level there; the level only rises, one block at a time, and the column before each rise has its y+2 open (the step jump's headroom). Floor, open and door use A*'s block model (`SnapshotView.classify`), with the rule's `passage` override applied first; the rule's `allows` must hold for each swept column at its feet level, and its `cost` must be 0 there unless the column is a path point. In `walkTo`, the walker checks with its rule, through a `BlockView` of the live world; on a path given to `follow`, with `PathRule.ANY` (a vanilla mob's path gets lines too). On a line, the walker jumps a rise once on the ground within reach of its edge, and keeps Story 7.3's rule: sprint-jumping stops early enough to land before a rise, a door or the line's end, and needs headroom over every swept column. If the body leaves its line (a hit, a missed step), the walker falls back to the path point after the nearest one and looks ahead again. World reads per tick are bounded: at most a fixed look-ahead in points and a fixed number of line checks per tick. Real inputs only, no velocity set (NFR1). Callers of `PathFinder` and `PathWalker` do not change (AD-6).

**Never:** No change to A*, its costs, `HintedPathResult` or the pathfinder port. No step-height handling: every rise is still jumped (Story 7.8). No sprint-jump landing onto a step. No lines across drops, gaps or doors. No Vi6 changes.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Open room | Corner to corner at a non-45° angle (e.g. 12 × 5) | Body within 0.5 block of the straight line; distance walked within 5% of Euclidean |
| Fastest pace | Same room, FASTEST | Sprint-jumps along the line |
| Step mid-line | Long non-45° line with a one-block rise across it | Stays within 0.5 block of the line on both sides, jumps the rise, no STUCK |
| Forbidden region | Rule forbids a box between the corners | Body never enters it; walks round on the A* path |
| Hole or wall off the path | Shortcut would cross a missing floor or a pillar | No line there; path points followed |
| Drop, gap, door | On the path | Line ends before it; taken as today |
| Knocked off line | Body pushed sideways | Falls back to the path, arrives, no STUCK |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java` -- `tick()` cursor loop (~470-510), `drive()` (~726: step jump on `ys[cursor] > level` within `STEP_REACH`), `movement()`/`sprintJumps()` (~766-840: stretches of unit moves, `LINE_TOLERANCE`, `SPRINT_JUMP_REACH`, headroom via `Clearance`), `adopt()` (nearest point + 1; reuse for the fallback), `Track` (`isGap`, `isDrop`, `isFlat` stay geometry-based on the unchanged points). Fields `rule` (goal mode) and `track.world()`. Class Javadoc "Paths".
- `.../navigation/PathWalker.Clearance` -- the world-read seam; extend it (floor, open, door, block data for the rule) rather than reading the world directly, so `PathWalkerTest` can fake it.
- `.../navigation/astar/SnapshotView.classify`, `Cell` -- package-private; add a small public facade in `astar` the walker can call so both use one block model (Story 7.8 will change `classify`).
- `.../navigation/PathRule.java`, `BlockView.java`, `Passage.java` -- the rule takes a `BlockView`; Vi6's `passage` reads block data from it (`Vi6PathRules.Rule`).
- `NekotineCore/core/src/test/.../navigation/PathWalkerTest.java` -- `FakeBody`, `Recorder`, the `Clearance` fake at ~275, `walker(...)` at ~292.
- `NekotineCore/bots-test-host/src/integrationTest/.../PathWalkerIT.java` -- `structure()`, `spawn`, `find(bot, to, rule|pace)`, `Walk` (feet, locations, phases), `MoveEvents.fails`, `runway`, `jumps`; existing courses (`walkDiagonalCourse` asserts the feet pass the top pillar) must stay green.
- `NekotineCore/README.md` -- navigation section (French): how the walker follows paths.
- Deferred work: no entry or open action item names Story 7.5.

## Tasks & Acceptance

**Execution:**
- [x] `core/.../navigation/astar/` -- public facade over `classify` (floor / open / door from `BlockData`).
- [x] `core/.../navigation/PathWalker.java` (and a package-private line helper if it reads better) -- look-ahead lines, rise jumps on a line, sprint-jumps along a line, fallback, bounded checks, Javadoc.
- [x] `core/src/test/.../PathWalkerTest.java` -- line taken in an open grid; refused over a hole, a pillar, a forbidden or costed column, across a drop, gap or door; passage override honoured; rise jumped at its edge; fallback after a push; `follow` uses `ANY`; check budget per tick; determinism.
- [x] `bots-test-host/.../PathWalkerIT.java` -- open-room non-45° walk at WALK and FASTEST (line distance, 5% length, sprint-jumps), step mid-line, forbidden box between the corners; all existing ITs green.
- [x] `NekotineCore/README.md` -- docs.
- [x] NekotineCore gitlink in Vi6Clean -- NekotineCore branch, then `git add NekotineCore` on the Vi6 story branch.

**Acceptance Criteria:**
- Given the matrix's structures in `bots-test-host`, when a bot walks each, then it behaves as the matrix says, with no STUCK report and no `PlayerFailMoveEvent` refusal.
- Given these tests and the Vi6 soak test, when they run 3 times in a row, then they give the same result each time and the soak test stays green (NFR10).

## Implementation Notes

- NekotineCore `88dd0e2` on `feat/bots-7-5-any-angle-paths`: `astar.BlockModel` (public facade over `SnapshotView.classify`), `PathLine` (package-private line check: swept-box columns, per-column level, rises, support coverage, headroom, rule), `PathWalker` (look-ahead, `LineBlocks` applying `passage`/`allows`/`cost`, rise jumps, sprint-jumps on a line, fallback, `Clearance.kind`/`view` seam). Constants: `LOOKAHEAD` 12, `MAX_LINE_CHECKS` 4, `LINE_MARGIN` 0.2 (also the stray limit), `RISE_REACH` 0.6, `SPRINT_RISE_REACH` 1.3.
- The rise reach depends on the movement: a first IT run at FASTEST with one reach (0.3) hit the rise's edge before the body was a block up, slid sideways and fell back to the path; sprint jumps travel about 1 block before they are a block up (measured on the bot).
- Stuck progress counts a cursor past its highest point so far, so a line taken and left in a loop cannot hold off STUCK.
- Verification: NekotineCore `build` green; `integrationTest --rerun-tasks` green 3 times (149 tests). Vi6Clean `gradlew`, `build` green; `integrationTest` 3 runs: `Vi6SoakIT` green each time, but `Vi6ChaseIT.aGuardEngagesAnInsideThiefInSightAndHitsIt` failed in 2 of 3 full runs (about 2 in 7 runs alone; 0 in 4 runs at the NekotineCore baseline). Its walking guard chases a walking roaming thief that now walks straight, so the guard rarely gets within reach; Story 7.6 (chasing guards at the fastest pace) is expected to fix it. Not changed here (no Vi6 changes in this story).

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | BH, VG | No test that a longer line found while on one replaces it | medium | patch: unit test, body moved past the hole on the line to (6, 5), then heading to (12, 5) |
| 2 | VG | STUCK while on a line untested (body held still; body pushed off and back on in a loop) | medium | patch: two unit tests in a floored room |
| 3 | BH, ECH | `LineBlocks.pathPoint` scans points 0..end, exempting already-passed points from the cost rule, and costs O(path) per column | medium | patch: exempt only the points the line replaces (from the point the body left the path at, to `end`) |
| 4 | ECH | `allows` only asked at each column's own level; columns passed above it (around a rise) are not asked at the feet levels crossed | low | patch: ask `allows` at every feet level in the headroom loop |
| 5 | BH, ECH | Push IT does not prove the push happened | low | patch: assert the push tick was reached |
| 6 | ECH | Forbidden-box IT calls `structure()` again and never clears it (chunk tickets) | low | patch: take the box from the walk's own structure, or clear it |
| 7 | BH | `Vector` import out of order in `PathWalkerIT` | low | patch: move it |
| 8 | BH | Hole, wall, drop, gap and door rows only unit-tested, not in an IT | low | patch: one IT with a hole beside the line and a pillar on it, the bot never over the hole; drop/gap/door are already walked by existing ITs |
| 9 | BH | `LOOKAHEAD` cap never reached by a test | low | patch: unit test on a path longer than `LOOKAHEAD + 1` points |
| 10 | BH | `Vi6ChaseIT` flakiness not recorded for Story 7.6 | high | human decision 2026-12-08: the test was flawed (a walking guard only caught a walking thief that zigzagged); split it: `aGuardEngagesAnInsideThiefInSightAndHitsIt` hits a thief standing still, and `aSprintingGuardCatchesAWalkingThief` (guard walker at `SPRINT`, thief roaming) needs no Story 7.6 |
| 11 | ECH | Rises may be 1e-6 apart, a near 2-block climb | maybe-false (medium) | defer: build a diagonal full-block staircase and see whether a line climbs two levels within a block |
| 12 | BH | A missed rise keeps the line; body re-jumps until STUCK | low | rejected: re-jumping a 1-block rise is what a player does; a sideways slide past `LINE_MARGIN` falls back (seen in the first IT run); STUCK after 40 ticks otherwise |
| 13 | ECH | Blocks changing on a held line → STUCK, not a fallback | false | the same as before this story: `aWallPlacedAfterPlanningIsStuckAndTheBotStops` expects STUCK |
| 14 | ECH | `best` reset on a fallback/retake every tick → STUCK while moving | low | rejected: a retaken line starts at the body (offset 0), so it alternates only under repeated pushes; finding 2's test pins STUCK semantics |
| 15 | ECH | `walkTo` with a new rule keeps a line checked under the old rule | low | rejected: the old path itself is followed under the old rule until the new search lands; a line ends within 12 points |
| 16 | ECH | On a slab floor the line drops each tick | false | the body's level is the slab block and `PathLine.level` finds the floor one up: a rise at distance 0, so it jumps, as the walker already did on slabs before (`ys[cursor] > level`); slabs are Story 7.8 |
| 17 | ECH | Support checked with the widened box | low | rejected: the body is in the air within the rise reach; holes are refused per swept column anyway |
| 18 | BH | `PathLine.check` branches lack direct tests | low | rejected: no defect shown; 7.8 will add shape tests |
| 19 | BH | `LineBlocks.kind` reads a block twice under a rule | low | rejected: negligible, bounded by the per-tick check budget |
| 20 | BH | `LINE_MARGIN` sets both sweep width and stray limit | low | rejected: the constant's Javadoc says so |
| 21 | BH | Negative or NaN rule cost refuses a line | false | the frozen intent requires cost 0 off path points |
| 22 | BH | Budget test's read bound is room-specific | low | rejected: test-only, holds for the room it builds |
| 23 | BH | Forbidden-box IT checks no length; rise IT checks no jump | low | rejected: ending one level up proves the rise was jumped (step height 0.6); the box row's point is avoidance |

## Verification

**Commands:**
- `cd NekotineCore && gradlew.bat build` -- expected: green
- `cd NekotineCore && gradlew.bat integrationTest --rerun-tasks` 3 times -- expected: green each time
- `gradlew.bat`, then `gradlew.bat build` and `gradlew.bat integrationTest` in Vi6Clean -- expected: green (soak test)

## Verification Result

- NekotineCore (after the review patches, `87cfb47`): `gradlew build` green; `gradlew integrationTest --rerun-tasks` green 3 times in a row (150 tests).
- Vi6Clean, before the chase-test split: `gradlew`, `build` green; `integrationTest` 3 runs, `Vi6SoakIT` green each time, `Vi6ChaseIT.aGuardEngagesAnInsideThiefInSightAndHitsIt` failed once (review finding 10).
- Vi6Clean, after the split (human decision): the two chase tests green in 7 runs out of 7 that reached them (2 more runs stopped on the known paperweight dev-bundle lock race, counted as failed and rerun); `gradlew integrationTest --rerun-tasks` green 3 times in a row (149 tests, `Vi6SoakIT` 3 repetitions each); `gradlew` and `gradlew build` green.
