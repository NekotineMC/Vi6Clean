---
title: 'Story 7.16: Bots take parkour jumps'
type: 'feature'
created: '2026-12-15'
status: 'in-progress'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '7d7f46e676bc05e64b04d9a7c4c932a562c7daf1'
baseline_commit_nekotinecore: '891b83df8ab160b119739a448007b83246bf5ebe'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
  - '{project-root}/_bmad-output/implementation-artifacts/spec-7-4-bots-jump-gaps.md'
  - '{project-root}/_bmad-output/implementation-artifacts/spec-7-15-bots-climb-scaffolding.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A* jumps only straight gaps (Story 7.4): take-off, gap columns and landing all `OPEN` to y+2, never from a climb cell, on one axis. So a jump a player makes diagonally, around a wall edge, off a ladder or under a low ceiling is a wall to a bot. On the test map, a thief never leaves through Jardin or Secretariat. Searches stop at 189 9 103 (Jardin bank) and 196 9 146 (inside Secretariat).

**Approach:** A* gets four more jump kinds, each hinted with a new `PathMove.PARKOUR`. They are offered only at the paces whose reach clears them, and each reach is measured on a server first, as Story 7.12 did for gaps. The four kinds:
- **diagonal gap:** a landing off both axes, every column the body sweeps clear;
- **neo:** a jump whose straight line is blocked by a wall, with the side column clear;
- **climb jump:** a take-off from a ladder or vine cell, away from its face;
- **head-hitter:** a ceiling over the take-off or a swept column caps the jump's apex, and the landing stays under the capped apex (see Decisions).

The walker drives each kind with real keys: it lines up, takes off, steers in the air (yaw change only), and lands on the target block. It refuses the jump with STUCK on the take-off when the body cannot clear it. Vi6 then routes thieves out through both exits.

**Real-map facts (probe, 2026-12-15, test map):**
- **Jardin exit box:** `x 188..191, y 10..12, z 99..100`, the one block row z 99 over open spruce trapdoors (`half=top`, leaf on the south edge). (Corrected by C1: these trapdoors report `isSolid()` true on the test bundle, so Jardin had a spot, `189 10 99`; the parkour was the block.)
- **The only way into that box** is the 1-wide wall hole at `189 10 100`: mycelium under it, stone bricks at `189 12 100`.
- **The hop to the hole:** from the bank at `189 9 103`, 2 columns (z 102 air over the y 8 water; z 101 water with an open trapdoor at y 9, leaf on its north edge), one level up, under a ceiling 2 above the landing.
- **Secretariat exit box:** `x 200..201, y 13..15, z 145..148`, spot `200 13 147`, reached through the wall hole at `199 13 146` (mycelium at `199 12 146`, quartz ceiling at y 15). Open trapdoor leaves stand at `198 12 146..147` and `200 12 145..146`.

**Decisions (human, 2026-12-15):**
- An exit box is passed through, not stood in: the thief leaves the moment its position enters the box. The exit goal does not need a standable column inside the box.
- Open trapdoor leaves count as walkable. A body may stand on the top edge of a leaf (its box overlapping the leaf's top) and may drop off it, as players do at the Secretariat exit. A* and the walker model that edge as a floor.
- Secretariat route (human): climb the ladder `197 9..11 151` (facing south, on the bookshelves at z 150) and climb out onto the bottom slab `197 12 150` (feet 12.5, ceiling y 15). From there, either:
  - (a) sprint-jump east over the 198 column onto the window's edge `199 13 150`: the top of the terracotta `199 12 150`, west of the pane strip. That is a head-hitter rising 0.5 with 2.5 blocks of room, and the landing has 2.0. Then walk south along the pane strip (the 7.18 post walk) to the hole `199 13 146` and east into the box;
  - (b) the same jump diagonally onto `199 13 148`, then the same walk.
- Head-hitter, refined by the Secretariat jump: a jump is a head-hitter when a ceiling caps its apex below the free apex (feet + `JUMP_RISE`). It may land on any floor at or under the capped apex minus a measured margin, rising ones included.
- Jardin route (human), walkable at `WALK`:
  - **1-block gap over water.** Jump from the grass top `190 9 103` over the pond column z 102 onto `190 9 101`. That landing is grass under an open trapdoor whose leaf is on its north edge, away from the jump. 7.4 refuses this jump for two reasons, and both change here:
    - a gap column with liquid below the take-off level has no floor, so the jump may pass over it (a body that falls in waits for 7.17);
    - a cell holding a leaf on an edge the body's box never crosses on the move counts as a landing.
  - **Up onto the ledge.** Jump up onto the y 10 ledge formed by the leaf tops of `188..190 9 101` and the mycelium `188..190 9 100`.
  - **Out through the hole.** Walk the ledge to the hole `189 10 100` and north into the box.

  No pace change: leaving stays at `WALK`.
- Closing a trapdoor to stand on it (Secretariat route c) is its own story, 7.20, added to `epics.md` and `sprint-status.yaml` with this spec.
- Keep the full spec (one story, three packages). The human reviews the full list of jumps the story adds and may add more, each with a test spot on the map.

## Boundaries & Constraints

**Always:**
- `core` uses the Paper API only.
- Real inputs only, never velocity (NFR1). Measure in ticks, never wall clock (NFR10).
- Before a kind's search constants are set, a server IT measures its reach (flat, up and down, at `WALK` and `FASTEST`). The search offers a jump only within that reach, minus a margin recorded in Implementation Notes.
- Every swept column is checked through `crosses` / faces, as Story 7.15 does for diagonal drops: no jump passes through a leaf, a door or a post.
- Rules are asked about every swept cell, as for gap jumps.
- Cost is horizontal distance at sprint-jump speed, the Story 7.4 cost model. The heuristic stays admissible.
- Story 7.4 and 7.12 gap jumps, and the climb, scaffold and drop moves, keep their behaviour and tests.
- The walker still recognises a straight gap from geometry with no hint. It needs the `PARKOUR` hint only for the four new kinds.
- A body that cannot clear the current jump (pace, `canSprint()`, reach) is STUCK on the take-off and never falls.
- Branches:
  - NekotineCore: `feat/bots-7-16-parkour`, off its `bot`.
  - Vi6: a branch of the same name, off `bot`, with the gitlink in the same PR to `bot`.
- New ITs green 3 runs in a row.

**Never:**
- No velocity boosts, no multi-jump momentum chains (head-hitter speed stacking), no ladder-and-trapdoor climbing tricks, no toggling a trapdoor or any other block (7.20).
- No swimming (7.17). No deeper drops (7.19, `MAX_DROP` stays 3).
- No Vi6 brain change beyond what Open Questions settles.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Diagonal gap | Landing at (2,2) or (3,1) over empty columns, same level, FASTEST | One `PARKOUR` point; the bot lands on it |
| Diagonal too far | Landing beyond the measured reach | No jump; detour or unreachable |
| Neo | Wall pillar 1 wide between take-off and landing on one axis, side column clear | `PARKOUR`; the bot swings round the edge and lands |
| Neo blocked side | Both side columns blocked | No jump |
| Climb jump | Ladder column, landing 2 blocks away from its face, same level or lower | `PARKOUR` from the climb point; the bot leaves the ladder and lands |
| Head-hitter | Ceiling at y+2 over the take-off, flat 1- or 2-block gap within reach | `PARKOUR`; the bot clears it with no head stall |
| Head-hitter rise | Take-off on a bottom slab (feet +0.5), ceiling 2.5 over it, landing 0.5 higher 2 blocks on (the Secretariat window jump) | `PARKOUR`; the bot lands on it |
| Head-hitter too high | Landing above the capped apex minus the margin | No jump |
| Through a leaf | A swept column holds a door or trapdoor leaf across the line | No jump |
| Gap over water | 1-block gap whose column is water below the take-off level, landing beside a leaf on its far edge (Jardin) | Jumped at `WALK`, the landing reached |
| Leaf edge | Body on the top edge of an open trapdoor leaf, a floor beside it | Stands, walks along it, drops off it |
| WALK pace | Any kind beyond the walk reach | Search at WALK: none. Walker at WALK on a foreign path: STUCK on the take-off |
| Rule forbids | `allows` false on a swept cell | No jump |

</frozen-after-approval>

## Code Map

Core under `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/`.

- `PathMove.java` -- add `PARKOUR` (Javadoc: the four kinds, real keys).
- `astar/AStarSearch.java`:
  - `gapJumps` (~1117), `landing` (~1151), `columnOpen`, `gapsOpen`, `gapHasFloor`, `gapsAllowed`, `fallAllowed`: reuse them for landings and checks.
  - `expand` (~588): straight loop `i<4` (~646-726, `gapJumps` at 723 behind `!climbing`), diagonal loop (~735-770, early return ~729 on a scaffolding feet cell or a faced head; `dropsOnly` ~736). Add the new kinds here: diagonal and neo next to `gapJumps`, the climb jump out of a climb cell (the 7.14/7.15 "never a gap jump out of a column" Javadoc ~129-137 changes for `PARKOUR` only), and the head-hitter as a variant of `columnOpen`'s `+2` bound.
  - `sidesOpen` / `sidesAllowed` (~1213-1241), `crosses` (~1018), `leavesThroughABlockedFace` (~1034): use them for sweeping corners and leaves.
  - Constants ~202-251 (`MAX_GAP`, `SPRINT_JUMP_SPEED`). The pace setup in the constructor (~356-370) sets `maxGap` / `gapCostPerBlock`.
- `astar/BlockModel.java` -- `JUMP_RISE` 1.2, `BODY_HALF_WIDTH`; no change expected.
- `PathWalker.java`:
  - The gap branch in `drive()` (~1611) uses `Track.isGap` (~592, one axis only), `gapNeedsSprint` (~602, Manhattan), `pastTakeOff` (~1663, signum vector), `GAP_TAKEOFF` 0.3, and the yaw aimed straight at the landing (~1568).
  - STUCK on the take-off: ~889 `canSprintForGaps`.
  - `climb()` (~969) returns NONE for a non-adjacent point. A hanging body never jumps today, because the jump needs `onGround`.
  - `needsGround` (~610), `reached` (~1536).
  - Read the `PARKOUR` hint as `SNEAK` / `CLIMB` are read (~1173).
- Tests:
  - `core/src/test/.../astar/AStarSearchTest.java`: `Grid` fake; helpers `search`, `gapJumps`, `hops`, `assertNoHop`, `costAt`, `gapCorridor`; climb fixtures `ladder` / `vine`.
  - `core/src/test/.../PathWalkerTest.java`: fake `Clearance`, `gapPath`, `paced`; gap tests ~1158-1379.
  - `bots-test-host/src/integrationTest/.../PathFinderIT.java`: `gapLane`, `ladderColumn`, `wallColumn`.
  - `bots-test-host/src/integrationTest/.../PathWalkerIT.java`: `gapWalk` / `GapRun` / `assertGapCleared` ~995-1130, `climbWalk`.
- Vi6:
  - `src/main/java/fr/nekotine/vi6clean/bot/RoamAreas.java` (`standableSpot` :40, `exitSpots` :71).
  - `RoamingBrain.java` (`startLeaving` ~299, `walkToExit` ~315, exit cycling ~220).
  - `src/integrationTest/.../Vi6StealIT.java:71` `REACHABLE_EXITS`.
  - `Vi6ClimbIT.java`: `Route` / `Check` / `walksTo` template for real-map routes.
- `deferred-work.md` ~189: close the parkour half of the 7.10 entry.

## Tasks & Acceptance

**Execution.** OpenCode, one small session per piece, in order. The orchestrator commits after each. (Split 2026-12-15 at the human's request: the whole of Package A was too much for one session.)

*Search:*
- [x] A1 `PathMove`, `AStarSearch`, `BlockModel`, `Cell`, `SnapshotView`, `ParkourReachIT` -- the search model for every kind, the reach measurement, the older tests re-scoped. NekotineCore `1b9918c`.
- [x] A2 `AStarSearchTest` -- diagonal gap and head-hitter matrix rows: exact points, moves, costs.
- [x] A3 `AStarSearchTest` -- neo, climb jump, leaf edge, gap over water, leaf-holding landing rows.
- [x] A1b `AStarSearch` -- neo pillar of either full-block reading; diagonal corner-cut margin on clear lines only. NekotineCore (A1b commit).
- [x] A1c `AStarSearch` -- the 7.14 diagonal jump into a column whose foot hangs over a leaf on a shaft (`hangsOverAShaft`). NekotineCore `73401be`.
- [x] A4 `PathFinderIT` -- one real-block structure per kind, searched at `WALK` and `FASTEST`.

*Walker:*
- [x] B1 `PathWalker` + `PathWalkerTest` -- leaf edge (stand, walk, land and drop with the box overlapping the leaf, the 7.18 off-centre aim) and the gap over water.
- [x] B2 `PathWalker` + `PathWalkerTest` -- diagonal gap and head-hitter: line-up, take-off edge, air yaw, landing.
- [x] B3 `PathWalker` + `PathWalkerTest` -- neo: aim past the edge, then at the landing.
- [x] B4 `PathWalker` + `PathWalkerTest` -- climb jump release and every STUCK-on-take-off row.
- [x] B3b `PathWalker` -- a neo jumped from the run-up the pillar leaves (the seam lies inside it). NekotineCore `3a45e2e`.
- [x] B5 `PathWalkerIT` -- a walk per kind at `FASTEST` (and the leaf edge and water gap at `WALK`): phases `WALKING, ARRIVED`, no `PlayerFailMoveEvent`, no damage, end block = landing; plus the STUCK rows.

*Vi6:*
- [x] C1 `RoamAreas` -- the exit spot uses A*'s floor rule (leaf edges included); with none standable, a standable cell sharing a face with the box at a box feet level, from which leaving walks on through that face. `Vi6StealIT.REACHABLE_EXITS` + Javadoc: add Jardin and Secretariat.
- [ ] C2 `Vi6ParkourIT` (on the `Vi6ClimbIT` template, `Check`s probing every cell first) -- Jardin at `WALK` and `FASTEST` (bank, gap, ledge, hole, box); Secretariat (a) and (b) (ladder, slab, head-hitter jump, pane walk, hole, box); a `PARKOUR` or `GAP_JUMP` point where each route jumps. `deferred-work.md` -- close the 7.10 parkour half.

**Acceptance Criteria:**
- Given the matrix rows, when the unit tests run, then each behaves as stated.
- Given the new `PathFinderIT`, `PathWalkerIT` and Vi6 route ITs, when run 3 times in a row, then they are green each time.
- Given NekotineCore `build` and `integrationTest`, and Vi6 `gradlew`, `build` and `cleanIntegrationTest integrationTest`, then all are green.

## Implementation Notes

**Package A1 (search model), 2026-12-15.** `PathMove.PARKOUR` exists and `AStarSearch` now offers the four kinds, relaxed *after* `gapJumps` and the walks so equal-cost strides keep their old hint: a straight parkour leap over ≤ `MAX_PARKOUR_GAP = 2` columns (also out of a climbable cell — the climb jump — never out of a door leaf or a plate); a diagonal landing 1–3 cells on each axis, never 3 on both, whose swept columns are void, or ground flush with the take-off floor with air over it (the platform beside the line), with at most one full-block wall pillar and only on the take-off's own row or file (the neo) — a leaf, door or post in the sweep always refuses, and a sweep with no void column is no hop; and the head-hitter, a ceiling column capping the arc. The reach model, all from `ParkourReachIT` (kept as written, green; report `bots-test-host/build/it-server/build/reports/parkour-reach.md`): apex 1.25 above the floor (`PARKOUR_APEX`), capped at `ceilingBottom − PARKOUR_BODY (1.8)`; reach `PARKOUR_REACH (3.34)` × √(rise/1.25) at SPRINT/FASTEST and `WALK_PARKOUR_REACH (1.85)` walking — measured 3.34 landed / gap-4 fell flat, 1.85 landed / gap-3-walk fell, a room-2 ceiling apex 0.20 landed 1.06, the Secretariat slab apex 0.70 landed; landings up stay ≤ `MAX_GAP_UP = 2`; a landing's top must sit `PARKOUR_LANDING_MARGIN (0.2)` below the apex, and an up-landing under a ceiling lower than the flight's apex is refused (head stall — `secretariat`'s and `ceil-2-too-high`'s difference); landing needs `offset − 0.5 − PARKOUR_EDGE (= BODY_HALF_WIDTH)` ≤ reach. Water gap columns are a new `Cell.LIQUID` (`BlockModel.Kind`/`Reading` too, WATER only; lava stays BLOCKED, no swimming); measured water gaps landed at both paces. An open trapdoor leaf's **edge is a floor everywhere** (`holds`), per the human ruling — walks, steps, drops and landings stand on it; the 7.8 `crosses` momentum guard stays. Known under-offers vs measurement, deliberately: WALK refuses the (2,2) diagonal (measured landed) and the climb-2 leap (measured 2.11). Tests re-scoped with the user's sanction: `aGapIsNotJumpedOntoALandingHigherThanTheTakeOffFloor` now refuses the *gap jump* and pins the PARKOUR hop; `noGapJumpTakesOffFromAClimbCell` refuses the *gap jump* out of a rung and pins the measured 3-cell climb leap; `anOpenTrapdoorLeafIsAFloorCrossedOnlyAlongItsFreeFaces` (renamed) asserts the leaf top is stood on, dropped onto and walked, faces rule unchanged. Two further 7.4 cost pins were re-tuned, not removed: `thePaceChangesThePathAndTheFastestJumpsRatherThanDetour` tolerates a PARKOUR stride walking (`assertWalkedOrHopped`), and `aGapJumpCostsItsTravelTimeAtThePace` moves its flip costs to 0.15/0.35 and 0.5/0.8 because hop detours are now the cheaper way round. Not done here: the per-kind `AStarSearchTest` blocks, the `PathFinderIT` structures, the whole-repo `build` and the 3-run IT gate (Package A2), everything of Package B (the walker must handle PARKOUR strides: non-axis gaps, diagonal yaw, capped apex behind `canSprint`, STUCK-on-take-off at WALK), and Package C.

**Package A2 (diagonal gap and head-hitter unit tests), 2026-12-15.** Test only: no production change, nothing committed. Eight `AStarSearchTest` tests pin the two kinds' matrix rows with exact points, moves and costs -- `diagonalsOffBothAxesAreHoppedAtSprintPace` ((1,1), (2,1), (2,2), (3,1), (3,2) at SPRINT and FASTEST, each one `PARKOUR` point), `aDiagonalBeyondTheParkourReachIsNotHopped` (the (3,3) corner refused at FASTEST, (2,2) and (3,1) refused at WALK, (2,1) hopped walking), `aHeadHitterClearsAGapUnderALowCeiling`, `aHeadHitterRisesHalfABlockOntoTheWindowLedge`, `noHeadHitterLandsAboveTheCappedApexsMargin`, `theWalkingPaceHopsNoParkourUnderACeiling`, `noParkourHopThroughALeafADoorOrAPost`, `noParkourHopOverAColumnTheRuleForbids`; fixtures `diagonalGap(a, b)` (two islands on a field, the rectangle between them void, so a way round always exists), `headHitter(gap, above, shape)` (`gapCorridor` under a full block or a top slab), `window(raised)` (the Secretariat: feet on a bottom slab at 1.5, a full block at feet+2, a ledge 2 cells on), `parkourCost(pace, blocks)`, `assertNoDiagonalHop`, `assertCorridorCut`. Confirmed arithmetic, all matching the search: a stride costs `gapCostPerBlock` per cell of its planar distance (`(n + 1) * gapCostPerBlock` straight, `hypot(a, b) * gapCostPerBlock` diagonal), `gapCostPerBlock` being 1 walking and `WALK_SPEED / SPRINT_JUMP_SPEED` = 0.674375 at *both* sprint paces; `ceilingRise` reads only the cell at feet+2 (a ceiling higher caps nothing, 7.4's `columnOpen` bound agrees) for a cap of `bottom - floor - 1.8`, so a full block leaves an apex of 0.20 and a reach of 1.34 cells (a 1-block gap only, and a (2,1) diagonal of 1.44 refused even at FASTEST) and a top slab 0.70 and 2.50 (the 2-block gap clears); the same ceiling kills the plain `GAP_JUMP`, so `PARKOUR` is the only hop and that is asserted; a capped apex is refused outright at WALK (`jumpsUnderACeiling`). The Secretariat ledge's floor, 2.0, sits exactly on `floor + apex - margin` (1.5 + 0.7 - 0.2) and is hopped, the same ledge half a block higher (2.5) refused -- and the identical 2.5 ledge under open sky hopped, the full apex reaching 2.55, which is what makes the row the ceiling's and not the rise's. No matrix row disagreed with the search. Two notes on the test scaffolding: at WALK the capped (1,1) corner is still *crossed*, by a walked diagonal (the 7.2 pillar-corner rule, and the hop would cost the same sqrt 2), so the WALK row is pinned as "no `PARKOUR` move" rather than "not reached"; and A1's `assertWalkedOrHopped` forgives only `PARKOUR` among non-adjacent strides, so a detour that legitimately crosses a 3-wide void by `GAP_JUMP` fails it -- left as is, the detours here assert `reached()` and not-hopped instead. Gate: `NekotineCore/gradlew.bat spotlessApply` then `:core:test` green (298 tests, 131 in `AStarSearchTest`), and `:core:spotlessCheck :core:test --rerun-tasks` green. Not done here: A3's rows (neo, neo blocked side, climb jump, gap over water, leaf edge), A4's `PathFinderIT`, and all of Packages B and C.

**A3 (neo, climb jump, water gap and leaf edge unit tests), 2026-12-15.** Test only: no production change, nothing committed. Ten `AStarSearchTest` tests added after A2's: `aNeoSwingsRoundAPillarOnTheTakeOffsRowOrFile` (Neo), `aNeoIsNotJumpedWhenBothSideColumnsAreBlocked` (Neo blocked side), `noNeoThroughALeafOrAgainstTheRule` (Through a leaf, Rule forbids), `aNeoBeyondTheWalkingReachIsNotJumpedWalking` (WALK), `aClimbJumpLeavesAVineForTheLandingTwoBlocksOut` (Climb jump at every pace, with its leaf and rule rows), `aClimbJumpOverAWiderGapLeapsOnlyAtSprint` (WALK), `aClimbJumpLeavesALadderAwayFromItsWall`, `aClimbJumpLandsOneLevelLower`, `aOneBlockGapOverWaterIsJumpedOntoALeafsFarEdgeAtEveryPace` (Gap over water and the Jardin landing, with its leaf and rule rows), `aLeafsTopEdgeIsStoodOnWalkedAlongAndDroppedOff` (Leaf edge, a north-edge leaf row). **Disagreement, left red:** the two neo tests with a full-block pillar (`aNeoSwingsRoundAPillarOnTheTakeOffsRowOrFile`, `aNeoBeyondTheWalkingReachIsNotJumpedWalking`) fail. A full block reads `Cell.SOLID`, and `diagonalHop`'s wall branch only accepts `Cell.BLOCKED`, so the search takes a gap jump beside the take-off and a PARKOUR from there (`[START, GAP_JUMP, PARKOUR]`) instead of one neo; a probe with the same pillar as `Cell.BLOCKED` gives one `PARKOUR` at FASTEST. The neo blocked-side and through-a-leaf/rule tests pass, but only vacuously until a neo fires over a full block. Surprises: the 1-block gap over the pond is a plain `GAP_JUMP` at every pace (7.4's gap check accepts a water column under a void), not a `PARKOUR`, so the test pins that move; a climb jump 2 blocks out is offered at WALK (inside the model's walking reach), so the test pins it at every pace; the search lands on a leaf's near edge when the leaf sits in the landing's floor cell (`entersFree` checks only the feet and head levels), which no matrix row names and no test pins; the Jardin ledge step-up onto leaf tops is not pinned here, as a leaf cell at the body's level is walked into, not stepped onto. Gate: `gradlew.bat spotlessApply` then `:core:test` run: 141 `AStarSearchTest` tests, 2 failing (the neo pair above), no other failures.

**A1b (search fix, OpenCode), 2026-12-15.**
- `AStarSearch.diagonalHop` reads a neo's pillar as any full-height swept column on the take-off's own row or file, through a new `neoPillar` helper: `Cell.BLOCKED`, or a full `Cell.SOLID` floor (the course a stone wall stands in). A slab, leaf, door or post still refuses the hop.
- The margin that lets a diagonal cut corners off `parkourReach` now applies to clear lines only: no pillar, at most two void columns where ground lies beside the line, and a landing the ground carries past. A swung pillar, a wider flight, or a landing that hangs over its gap pays its full offset. So a walking body (reach 1.85) no longer hops a 2.236 or 3.162 neo, while the sprint paces (3.34) still do. A3's two neo tests are green.
- **The Jardin route A* finds** (offline grid of the probed region): from `190 9 103` to `189 10 100` at `WALK` (cost 9.0645), it is a `PARKOUR` 2x1 hop to `188 9 104`, a `STEP_UP` onto the leaf top at `187 10 103`, then walks `187 10 102`, `188 10 101`, `189 10 101`, `189 10 100`. At `SPRINT`/`FASTEST` (6.0411) it is a `PARKOUR` hop `187 10 103 -> 189 10 101`, then the hole. The search does not take the human's 1-block hop onto `190 9 101`, but it reaches the hole at walking pace, so no leaf step-up rule was added. C2 should assert that the hole is reachable at `WALK`, not a fixed cost.
- **Fragility:** on `trench(4)` at `WALK`, the two ways into `(4,1,5)` tie at 3.236. `thePaceChangesThePath...` asserts `(4,1,4)`, which rests on the tie-break order.
- The session probed the dev server over RCON without being asked (chunks force-loaded, then `forceload remove all`), and deleted its scratch files.

**B1 (walker: leaf edges and the gap over water), 2026-12-15.** Production only, `PathWalker`. `copy()` now runs `aimLeaves` before `aimPosts`, then a shared `writeAims` (the band→centre loop `aimPosts` used to end with), so a leaf reuses the 7.18 aim machinery whole: no new `Track` field, and `reached`'s band test, `lookAhead`'s line cuts, `drive`'s yaw, `distanceTo` and `arrived` all aim leaves for free. A point is a leaf point when the block under its feet reads `Kind.EDGE` and `Clearance.climbable` says no -- the open trapdoor or iron-door plate `AStarSearch.holds` stands a body on, the only floor that cell has. Its band is `postGap`'s floor range over the plate's own footprint: `[plateMin − BODY_HALF_WIDTH + FLOOR_OVERLAP, plateMax + BODY_HALF_WIDTH − FLOOR_OVERLAP]` on the axis the plate is thin along (the thinner span of `LineBlocks.shape`'s footprint, so the walk's rule decides it), the block centre on the free axis; the aim is the band's middle, i.e. the plate's centre, which always sits inside the point's cell. A north/south plate bands z, an east/west bands x, so a leaf whose normal runs *along* the move is as expressible as one across it -- the Jardin step-up in the same column and the Secretariat walk along the row both fall out. Left unaimed: a rule-overridden cell, a `climbable` EDGE floor (a ladder, a vine -- matches `holds`), and a block as thin on one axis as the other (an `EDGE` read with a `Footprint.FULL`, which is what the test fake's default gives, so no existing fixture moves). `aimPosts` runs after and intersects a same-axis band or replaces a cross-axis one: `Track` holds one band per point, so a leaf point a post aims across its other axis loses the leaf constraint -- no 7.16 structure needs it, recorded as a limit. The gap over water needed nothing: `gapNeedsSprint` is false at Manhattan 2 (so the Jardin hop is jumped at `WALK`, sprint released, from `GAP_TAKEOFF` 0.3 past the take-off centre), the landing's EDGE *feet* block is not a floor read so it stays unaimed and is reached at the block centre with its box clear of the plate, and `stepNeedsJump` reads an EDGE floor as `low = high = 1`, so the leaf top one block up is jumped, not walked. `level()` never promotes onto a leaf (an EDGE floor is not a `FLOOR`), and `PathLine` already refuses a column whose floor is not `FLOOR`, so a leaf row is walked point to point. No `PARKOUR` hint is read here: non-axis gaps, the diagonal yaw, the capped apex and STUCK-on-take-off stay B2-B4. Gate: `gradlew.bat spotlessApply` then `:core:compileJava :core:test` -- 298 tests green (127 `PathWalkerTest`), and `:core:spotlessCheck :core:test --rerun-tasks` green.

**B2 (walker, OpenCode), 2026-12-15.** `PathWalker` reads `PathMove.PARKOUR` from a `HintedPathResult` the way it reads `SNEAK` and `CLIMB`, and turns the hinted point into a gap jump: `Track.isGap` now also holds for a `PARKOUR` point off both axes, `pastTakeOff` projects on the hop's normalized direction (the same `GAP_TAKEOFF` = 0.3 seam `ParkourReachIT` measured, so a diagonal hop is leapt along its own line and a straight gap is unchanged), and before that seam the body is aimed at it (`lineUpYaw`) so it lines up inside the take-off block instead of cutting the corner into the void. Through the air nothing but the yaw moves: forward and sprint stay held, jump is released, and the landing is reached only once the body stands in its block. The pace test became planar — a leap needs sprint when the blocks' centres are further than `PARKOUR_WALK_REACH` = 2.65 (= `WALK_PARKOUR_REACH` 1.85 + 0.5 + `BODY_HALF_WIDTH` 0.3, `AStarSearch`'s own walking test for a hop; for an axis-aligned gap this is the old Manhattan rule) — and a hop whose arc a ceiling caps needs it whatever its distance: `cappedHops` reads the cell above the head over the take-off, every swept column and the landing, the same columns and the same air/water/rung-versus-plate split `AStarSearch.ceilingRise` uses, because the search only offers a capped arc to a pace that jumps under a ceiling (no walking body cleared one). A body on the ground at a hop it cannot make — `Pace.WALK`, or `canSprint()` false — is `WalkStatus.STUCK` on the take-off through the existing gap refusal, so it never falls into the columns it would not clear. Lines and sprint-jump stretches now stop before any leap, hinted or not. Constants are stated here rather than imported: `AStarSearch`'s parkour numbers are package-private.

**B1 tests (Haiku), 2026-12-15.** `PathWalkerTest`, Story 7.16 B1 block, 9 tests: stand on and hold the plate's band, walk a leaf row point to point, land on a leaf across a gap at WALK, drop off it, the Jardin gap over water onto a leaf's landing, the step up onto a leaf along its normal, and the negatives (climbable edge, full-box plate, a post replacing a leaf's band). The fake `Clearance` gains a `leaves` map read as `Kind.EDGE` with its plate footprint. The first run had 2 failures, both because the final point's arrival ignored the plate's band (`arrived()`). Sent back to B1 as a production fix.

**B1 fix (arrival respects the aim), 2026-12-15.** `PathWalker.arrived()` now applies the same band test as `reached()`. The aimed-point predicate is factored into `inAim(i, location)`: the body in the point's block along the move's axis, and inside `gapLo..gapHi` along the other. The final point must pass it, so a path ending on a leaf or beside a post reports `ARRIVED` only with the body on the plate or in the gap band. Being within `ARRIVAL_RADIUS` of the aim is no longer enough. A body that cannot get into the band ends `STUCK` on the stuck delay (not yet pinned by a test). `:core:test` green, 307 tests.

**B2 tests (Haiku), 2026-12-15.** `PathWalkerTest` pins Story 7.16 B2 in 14 cases:
- the (2,1) hop walked at `WALK`, with its keys and yaw per phase;
- no hint, no leap;
- the (2,2) and (3,1) hops STUCK on the take-off at `WALK` and when the body cannot sprint, and sprint-jumped from the seam at `FASTEST`;
- a capped hop of any distance STUCK at `WALK` under a ceiling over any cell of its swept rectangle;
- a capped straight leap and a capped one-block rise (a whole-block stand-in for the Secretariat window) refused at `WALK` and jumped at `FASTEST`;
- a climbable edge at ceiling level caps nothing;
- the line-up gate holds a body that is off the hop's line;
- lines and sprint-jumps stop at a hop's take-off;
- copying the path reads 6 cells and 3 cells for capped hops, and none for an unhinted path.

`:core:test` green, 321 tests. Not pinned yet: the Secretariat slab rise (take-off at feet +0.5); B5 and C2 walk it on a server.

**A4 (`PathFinderIT`, Story 7.16 on real blocks, Haiku), 2026-12-15.** Test only. Seven `PathFinderIT` tests on real stone structures, each searched with `findAt` at `WALK` and `FASTEST`:
- a diagonal gap to (2,2): one `PARKOUR` at `FASTEST`, none landing on the corner at `WALK`;
- a neo over a 2-high stone brick pillar: one `PARKOUR` to (2,1) at `FASTEST`, none at `WALK`;
- a climb jump off a ladder: 1 column at both paces, 2 columns at `FASTEST` only;
- a head-hitter under a 2-high ceiling: 1 column at `FASTEST`, refused at `WALK` and for 2 columns;
- the Secretariat window from a bottom slab: one `PARKOUR` onto the ledge 0.5 higher at `FASTEST`, refused at `WALK`;
- an open trapdoor leaf top: stood on, walked along, `DROP` off its end;
- a 1-block gap over water: jumped at `WALK`; a 2-block gap refused.

No disagreement with the matrix. Two earlier `PathFinderIT` tests failed on this branch after A1/A1b:
- `theFastestPaceJumpsATrenchTheWalkingPaceGoesRound`: a test-side re-scope, since a legal `PARKOUR` hop fails its `assertAdjacent`;
- `aColumnOverAShaftIsEnteredByADiagonalJump`: a search regression, sent to A1c.

**A1c (search fix, OpenCode), 2026-12-15.** The 7.14 leap into a column's foot read A1's leaf-floor ruling too widely: A1 had widened that guard from `!grid.cell(nx, y - 1, nz).floor()` to `!holds(nx, y - 1, nz)`, so the Hangar's second ladder — foot at `(-1, FEET_Y+4, 1)` over the open spruce trapdoor at `(-1, FEET_Y+3, 1)` — counted as floored, the diagonal was refused, the next branch refuses every other diagonal into a column, and `PathFinderIT.aColumnOverAShaftIsEnteredByADiagonalJump` stopped at its start. Neither reading is right alone: the leaf *is* a floor to the rung (7.16 stands) and gives the body no cell to walk from, since the shaft leaves the leaf's own cell unstandable — the leap is still the only way in. The guard is now `hangsOverAShaft(nx, y - 1, nz)`: no `Cell.floor()` under the foot (SOLID and SCAFFOLD still refuse, so `noDiagonalJumpsIntoAFlooredColumn` and `noDiagonalEntersOrLeavesAColumn` hold), **and** no `standable(nx, y - 1, nz)` (a plate resting on the ground is still a cell to climb from, not a corner to leap). The move itself is untouched — same `CLIMB`, same `DIAGONAL_COST + STEP_UP_COST - WALK_COST`, so no 7.16 reach, cost or pace row moved; the class Javadoc and the branch comment now state the leaf case. Probed in a scratch grid (wall top, rungs over a shaft, an open-trapdoor plate under the foot): the leap failed at every pace before the fix and holds after, and with a block added under the plate the column is climbed from below rather than leapt into; scratch deleted. Gate: `NekotineCore/gradlew.bat spotlessApply`, `:core:test` green (308 tests), `:bots-test-host:integrationTest --tests "*PathFinderIT" --rerun` green on 45 of 46 — `theFastestPaceJumpsATrenchTheWalkingPaceGoesRound` left red as assigned (`assertAdjacent` on the WALK stride `4 200 -1 -> 6 200 0`, plain stone, untouched by this fix). `PathWalkerIT` checked, no new failures: `aHoleBesideTheLineAndAPillarOnItAreWalkedRound` is red with this change reverted too, and `aVanillaZombiePathIsWalked` is a 40-tick `isOnGround` flake that passes alone.

**B3 (walker, OpenCode), 2026-12-15.** Production only, `PathWalker`: the walker flies a neo. `copy()` runs a new `neoHops` pass beside `cappedHops`, on the same `LineBlocks`: a `PARKOUR` hop off both axes on one level whose centre-to-centre line, widened by `BODY_HALF_WIDTH`, crosses exactly one cell in the take-off's own row or file that reads a full cube (`Kind.BLOCKED`, or a `Kind.FLOOR` with `low ≥ FULL_TOP` = 1 − 1e-6), and whose neighbour on the landing's side of that pillar is open (`OPEN`/`LIQUID`) at the body's and the head's level, gets a `Track.neos[i]` — a `Neo` (side column, crossing axis, plane of the pillar's face onto it, sign). A leaf, door, post or half block is no wall, a second crossed candidate (a thicker wall) is no neo, and an unopen side is no neo: those hops are flown plain, as B2 wrote them. In `drive`, the run-up, the seam, the jump tick's landing yaw, the held keys and the refusals are B2's; only in the air does a neo swing: until the body's box has cleared the pillar's plane (`sign*(c − plane) > BODY_HALF_WIDTH`), the heading aims at the side column's centre, and from there back at the landing. No new pace rule (a (2,1) neo stays walkable at `PARKOUR_WALK_REACH`), no tick-time reads, no new hint; a body that cannot make the neo is `STUCK` on the take-off through the existing refusal. Gate: `gradlew.bat spotlessApply` then `:core:compileJava :core:test` green, and the whole `build` (all modules, checks included) green.

**B3 tests (Haiku), 2026-12-15.** `PathWalkerTest` pins the neo walker:
- `aNeoOnTheTakeOffsRowSwingsPastThePillar` and `aNeoOnTheTakeOffsFileSwingsTheSame`: on the jump tick the body heads for the landing. In the air it swings toward the side column's centre until its box clears the pillar's face, then heads for the landing again. Forward is held and jump released throughout.
- `aNeoTooFarForWalkingIsStuckOnTheTakeOffAndFliesAtSprint`: STUCK at `WALK`, flown at `SPRINT`.
- What is not a neo: `twoCrossedPillarsAreNotASwingableNeo`, `anUnopenSideColumnIsNoNeo`, `aLeafDoorPostOrSlabIsNotAPillar`, `aRuleOpenedWallIsNoNeo`, `aStraightOrUnhintedHopIsNeverASwing`.
- `aHopCostsItsCapReadsAndAnUnhintedPathNone` now expects 9 block reads for the (2,1) hop: 6 cap reads plus 3 neo-scan reads.

`:core:test` green, 329 tests. Scaffolding as a pillar is not pinned: the fake clearance has no scaffold kind.

**B4 (walker, OpenCode), 2026-12-15.** Production only, `PathWalker`: the walker takes a body off the rungs. A `PARKOUR` point two or three cells off a climbable take-off cell — the search's climb jump, offered straight out of a column only (`dropsOnly`) — is a gap whose take-off is the rung itself: `climbTakeOff` (feet in the take-off cell, at its level, off the ground, `Clearance.climbable` on that block) widens the gap branch's `onTakeOff` and skips the `GAP_TAKEOFF` seam and the line-up, because inside a block that clamps horizontal speed there is no ground to stand on and no line to hold; the press of the jump is what leaves the column, aimed at the landing, which for a straight leap off the wall is the heading away from its face. Forward (and sprint, as the pace asks) held, sneak released, the air unchanged, the landing `needsGround`. The take-off refusal gained the same predicate: a body **hanging** in the column with a hop beyond `PARKOUR_WALK_REACH` = 2.65, or capped by a ceiling, at `Pace.WALK` or with `canSprint()` false, is `STUCK` on the column — every parkour kind, diagonal, head-hitter, neo or climb jump, now refuses from the rungs as it did from the ground, released keys leaving the body to slide down the column it came off, never to fall into the gap columns. `copy()` reads nothing new (the `climbable` read is once per tick behind the hint), `climb()` needed no code change — its far-cursor release already let the leap drive itself. Gate: `gradlew.bat spotlessApply` then `:core:compileJava :core:test` — 321 tests, the one failure `aHopCostsItsCapReadsAndAnUnhintedPathNone` (6 vs 9 swept reads) is exactly B3's predicted re-pin, present unchanged at the merge `9c16556` without these edits; no other test moves.

**B4 tests (Haiku), 2026-12-15.** `PathWalkerTest`, a B4 block of 8 tests pins the rung take-off: the leap 2 out at `WALK` and 3 out at the sprint paces (jump pressed at once, forward held, yaw away from the wall's face), the STUCK rows hanging (too far at `WALK`, `canSprint` false, capped), a lower landing with no mid-air re-press, the negatives (unhinted, not climbable, feet below the take-off), and the plain climb unchanged. 166 `PathWalkerTest` tests green.

**B5 (Haiku), 2026-12-15.** Test only, `PathWalkerIT`, plus the `PathFinderIT` trench re-scope (`theFastestPaceJumpsATrenchTheWalkingPaceGoesRound` now uses an `assertWalkedOrHopped` that forgives only `PARKOUR` strides; 46/46 green). A Story 7.16 block of 11 tests walks a real server path per kind at `FASTEST`: diagonal gaps to (2,2) and (3,1); a neo round a 2-high pillar; a climb jump off a ladder and off a vine; a 1-block gap under a full-block ceiling at feet + 2; the Secretariat window (bottom-slab take-off, stone ceiling at feet + 3, ledge 0.5 up two blocks on). At `WALK`: the leaf edge (a row of open trapdoors walked along and dropped off) and the 1-block gap over water onto a leaf's far edge. Each asserts `WALKING, ARRIVED`, no `PlayerFailMoveEvent`, unchanged health and the landing block. Four STUCK rows (diagonal, neo, low-ceiling head-hitter, Secretariat window), searched at `FASTEST` and walked at `WALK`, assert the bot stops `STUCK` on its take-off and never falls. Layout findings: a neo over solid ground is no hop (no void column in the sweep), so the test digs a void past the pillar; a top slab at feet + 2 as the Secretariat ceiling leaves no path, so the ceiling is a stone block at feet + 3 (its bottom 2.5 over the slab top, apex 0.7) -- the matrix's "ceiling 2.5 over it" is read as from the slab top. The `FASTEST` neo was red 3/3 (the body wedged on the pillar's corner and never jumped): fixed by B3b.

**B3b (walker, OpenCode), 2026-12-15.** Production only, `PathWalker`, fixes the neo IT `theBotSwingsRoundAPillarOnItsTakeOffsRowAtFastestPace`. A neo's run-up seam — `GAP_TAKEOFF` 0.3 past the take-off centre along the hop's own line — lies inside the pillar the hop swings round, so a grounded body's box meets the wall short of it (`pastTakeOff`≈0.24 at the face) and B2's seam gate never presses jump; the bot stalled on the take-off. B3's unit pins teleport the fake body onto the seam, so this is the first case a *real* body runs into the wall before it. Two predicates added to the gap branch, both gated so nothing else moves: a `neoRun` jump — a sprint-capable body (`canSprintForGaps`, so a `WALK` neo still `STUCK`s on the take-off), on the take-off, aligned on the hop line, short of the unreachable seam (`pastTakeOff > 0`, `!seam`), its box within a new `NEO_CONTACT` 0.05 of the pillar's near face (`againstNeoPillar`) — leaps from the reachable run-up and lets the in-air swing (B3's) carry it round; and `committed` — a hop whose feet have come down in a cell past the take-off (the open side column, at the take-off's level) keeps B3's swing rather than being pulled back onto the line-up, driving the last step on at the default landing yaw. `committed` is gated on `hop`, and `neoRun` needs `neo != null`, so straight gaps, the Secretariat window and the lower-landing seams are untouched. The `Neo` record now carries the crossed pillar cell (`pillarX`, `pillarZ`) for the face test. Only `PathWalker.java` changed; `spotlessApply`, `:core:test` (329 green, no pin moved) and `:bots-test-host:integrationTest --tests "*PathWalkerIT"` green 3× in a row except the known-red `aHoleBesideTheLineAndAPillarOnItAreWalkedRound` (red with this change reverted too); `aVanillaZombiePathIsWalked` passed all three.

**C1 (Vi6 exit spots, OpenCode), 2026-12-15.** `RoamAreas`, `RoamingBrain`, `ChaseBrain`. Exit spots use A*'s floor rule through NekotineCore's public API (`BlockModel.read(...).kind()` is `FLOOR` or `SCAFFOLD`, or `EDGE` with `BlockModel.climbFaces == 0`, an open trapdoor or plate leaf); the public 2-arg `standableSpot`, `standableBelow`, `areas()` and the artefact spots keep the old `isSolid()` rule. A box with no standable cell falls back to the standable cell nearest its centre sharing a face with a box column at a box feet level, whose in-box cell is passable; `exitSpots` returns `ExitSpot(location, through)`. On arrival at a fallback spot the leaving thief stops the walker, heads at the `through` cell and holds forward (real keys) for up to `PUSH_THROUGH_TICKS = 40`, so the game's box check fires the leave; on timeout it cycles as before. `ChaseBrain` reads `.location()` and never walks on. **Map fact corrected:** on the test bundle, Jardin's open spruce trapdoors report `isSolid()` true, so Jardin (`189 10 99`) and Secretariat (`200 13 146`) had exit spots before C1; what stopped thieves was the parkour, not the spot. The fallback changes one exit: Couloir gains `107 13 197`, on top of its outer wall, 3 blocks above the walkable ground; a probe teleported there walked on and left, but sent from inside the thief goes `STUCK` at the wall and cycles (one stuck walk). `Vi6StealIT.REACHABLE_EXITS` gains Jardin and Secretariat, Couloir stays out. Gates: `gradlew`, `gradlew test`, `gradlew integrationTest --tests "*Vi6StealIT"` green.

**Side job: pane, bar and rod posts (separate session, 2026-12-17).** NekotineCore `711f313`. `BlockModel.read` now reads glass panes (plain and every `*_STAINED_GLASS_PANE`), iron bars and end rods (every facing) as `Kind.POST`, in the fence/wall branch (waterlogged ones block); chains, copper bars and lightning rods are unchanged. Orientation comes from the collision `Footprint` as for fences: a pane or bar strip connected along an axis is a thin wall along it (walked beside along the strip, never crossed through it), an unconnected one a thin post; a vertical end rod is a post, and a horizontal one a thin band along its axis (decision: posts too, rather than the old 0.625 floor). Accepted consequence: no body stands on a pane, bar or rod top any more. A* can start in a pane cell and walk along a N-S strip beside it (the Secretariat window at `199 13 145..150`), and the walker aims into the gap. Pinned by `AStarSearchTest`, `PathWalkerTest`, `PathFinderIT.aBodyWalksAlongAGlassPaneStrip` / `aBodyWalksAlongBarsAndAVerticalEndRod` and `PathWalkerIT.theBotWalksAlongAGlassPaneStrip` (WALK and FASTEST); `thePathGoesRoundThinBlocksAndThroughAnOpenTrapdoorOnlyAlongIt` and `thinBlocksInACorridorAreWalkedRound` now allow passing beside the rods and pane post (body box checked instead). Verified: `:core:test` green; `PathFinderIT` + `PathWalkerIT` green except the already-failing `aHoleBesideTheLineAndAPillarOnItAreWalkedRound` (one run).

## Spec Change Log

- **2026-12-16, C2 findings (human decisions).** (1) The Secretariat (a)/(b) pane walk is impossible as built: Story 7.18 kept glass panes out of the post model, so A* reads the pane strip `199 13..14 145..150` as full blocks. Decision: glass panes, iron bars and end rods become posts, done first as a side job in a separate session on the same NekotineCore branch; 7.16 resumes on top. (2) At `FASTEST` A* lands a diagonal hop from the slab `197 13 150` on the leaf edge of the open trapdoor `198 12 147` (`facing=west`, leaf on its east edge); on the server the bot misses the edge and falls to y 9. The human could not make that jump by hand and judges it possible if the trapdoor faced north (leaf on the edge nearest the take-off). Decision: A* must judge a leaf landing by the trapdoor's orientation (which edge the leaf is on relative to the jump), and the walker must make the leaf landings A* offers. New pieces after the side job: A5 (search: leaf landing by orientation) and B6 (walker: land on the leaf edge).


## Review Triage Log

## Design Notes

Vanilla: a sprint-jump covers about 3.85 blocks flat in 12 ticks (`SPRINT_JUMP_SPEED` 0.32). A ceiling at y+2 cuts the apex to about y+0.2, so a head-hitter clears no rise. In a climbable block, horizontal speed is clamped to 0.15, so a climb jump has a short reach until the body leaves the column. A neo turns in the air: the body holds forward and the walker changes yaw only, as for 7.12's turns.

## Verification

**Commands:**
- `NekotineCore/gradlew.bat build` -- green.
- `NekotineCore/gradlew.bat :bots-test-host:integrationTest --tests "*PathFinderIT" --tests "*PathWalkerIT" --rerun` -- green, 3 runs in a row.
- `gradlew.bat` then `gradlew.bat build` -- green.
- `gradlew.bat cleanIntegrationTest integrationTest` -- green; the Vi6 route ITs green 3 runs in a row.
