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
- **Jardin exit box:** `x 188..191, y 10..12, z 99..100`, the one block row z 99 over open spruce trapdoors (`half=top`, leaf on the south edge). `RoamAreas.standableSpot` finds no spot in it, so `exitSpots` drops Jardin.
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
- [ ] A3 `AStarSearchTest` -- neo, climb jump, leaf edge, gap over water, leaf-holding landing rows.
- [ ] A4 `PathFinderIT` -- one real-block structure per kind, searched at `WALK` and `FASTEST`.

*Walker:*
- [ ] B1 `PathWalker` + `PathWalkerTest` -- leaf edge (stand, walk, land and drop with the box overlapping the leaf, the 7.18 off-centre aim) and the gap over water.
- [ ] B2 `PathWalker` + `PathWalkerTest` -- diagonal gap and head-hitter: line-up, take-off edge, air yaw, landing.
- [ ] B3 `PathWalker` + `PathWalkerTest` -- neo: aim past the edge, then at the landing.
- [ ] B4 `PathWalker` + `PathWalkerTest` -- climb jump release and every STUCK-on-take-off row.
- [ ] B5 `PathWalkerIT` -- a walk per kind at `FASTEST` (and the leaf edge and water gap at `WALK`): phases `WALKING, ARRIVED`, no `PlayerFailMoveEvent`, no damage, end block = landing; plus the STUCK rows.

*Vi6:*
- [ ] C1 `RoamAreas` -- the exit spot uses A*'s floor rule (leaf edges included); with none standable, a standable cell sharing a face with the box at a box feet level, from which leaving walks on through that face. `Vi6StealIT.REACHABLE_EXITS` + Javadoc: add Jardin and Secretariat.
- [ ] C2 `Vi6ParkourIT` (on the `Vi6ClimbIT` template, `Check`s probing every cell first) -- Jardin at `WALK` and `FASTEST` (bank, gap, ledge, hole, box); Secretariat (a) and (b) (ladder, slab, head-hitter jump, pane walk, hole, box); a `PARKOUR` or `GAP_JUMP` point where each route jumps. `deferred-work.md` -- close the 7.10 parkour half.

**Acceptance Criteria:**
- Given the matrix rows, when the unit tests run, then each behaves as stated.
- Given the new `PathFinderIT`, `PathWalkerIT` and Vi6 route ITs, when run 3 times in a row, then they are green each time.
- Given NekotineCore `build` and `integrationTest`, and Vi6 `gradlew`, `build` and `cleanIntegrationTest integrationTest`, then all are green.

## Implementation Notes

**Package A1 (search model), 2026-12-15.** `PathMove.PARKOUR` exists and `AStarSearch` now offers the four kinds, relaxed *after* `gapJumps` and the walks so equal-cost strides keep their old hint: a straight parkour leap over ≤ `MAX_PARKOUR_GAP = 2` columns (also out of a climbable cell — the climb jump — never out of a door leaf or a plate); a diagonal landing 1–3 cells on each axis, never 3 on both, whose swept columns are void, or ground flush with the take-off floor with air over it (the platform beside the line), with at most one full-block wall pillar and only on the take-off's own row or file (the neo) — a leaf, door or post in the sweep always refuses, and a sweep with no void column is no hop; and the head-hitter, a ceiling column capping the arc. The reach model, all from `ParkourReachIT` (kept as written, green; report `bots-test-host/build/it-server/build/reports/parkour-reach.md`): apex 1.25 above the floor (`PARKOUR_APEX`), capped at `ceilingBottom − PARKOUR_BODY (1.8)`; reach `PARKOUR_REACH (3.34)` × √(rise/1.25) at SPRINT/FASTEST and `WALK_PARKOUR_REACH (1.85)` walking — measured 3.34 landed / gap-4 fell flat, 1.85 landed / gap-3-walk fell, a room-2 ceiling apex 0.20 landed 1.06, the Secretariat slab apex 0.70 landed; landings up stay ≤ `MAX_GAP_UP = 2`; a landing's top must sit `PARKOUR_LANDING_MARGIN (0.2)` below the apex, and an up-landing under a ceiling lower than the flight's apex is refused (head stall — `secretariat`'s and `ceil-2-too-high`'s difference); landing needs `offset − 0.5 − PARKOUR_EDGE (= BODY_HALF_WIDTH)` ≤ reach. Water gap columns are a new `Cell.LIQUID` (`BlockModel.Kind`/`Reading` too, WATER only; lava stays BLOCKED, no swimming); measured water gaps landed at both paces. An open trapdoor leaf's **edge is a floor everywhere** (`holds`), per the human ruling — walks, steps, drops and landings stand on it; the 7.8 `crosses` momentum guard stays. Known under-offers vs measurement, deliberately: WALK refuses the (2,2) diagonal (measured landed) and the climb-2 leap (measured 2.11). Tests re-scoped with the user's sanction: `aGapIsNotJumpedOntoALandingHigherThanTheTakeOffFloor` now refuses the *gap jump* and pins the PARKOUR hop; `noGapJumpTakesOffFromAClimbCell` refuses the *gap jump* out of a rung and pins the measured 3-cell climb leap; `anOpenTrapdoorLeafIsAFloorCrossedOnlyAlongItsFreeFaces` (renamed) asserts the leaf top is stood on, dropped onto and walked, faces rule unchanged. Two further 7.4 cost pins were re-tuned, not removed: `thePaceChangesThePathAndTheFastestJumpsRatherThanDetour` tolerates a PARKOUR stride walking (`assertWalkedOrHopped`), and `aGapJumpCostsItsTravelTimeAtThePace` moves its flip costs to 0.15/0.35 and 0.5/0.8 because hop detours are now the cheaper way round. Not done here: the per-kind `AStarSearchTest` blocks, the `PathFinderIT` structures, the whole-repo `build` and the 3-run IT gate (Package A2), everything of Package B (the walker must handle PARKOUR strides: non-axis gaps, diagonal yaw, capped apex behind `canSprint`, STUCK-on-take-off at WALK), and Package C.

**Package A2 (diagonal gap and head-hitter unit tests), 2026-12-15.** Test only: no production change, nothing committed. Eight `AStarSearchTest` tests pin the two kinds' matrix rows with exact points, moves and costs -- `diagonalsOffBothAxesAreHoppedAtSprintPace` ((1,1), (2,1), (2,2), (3,1), (3,2) at SPRINT and FASTEST, each one `PARKOUR` point), `aDiagonalBeyondTheParkourReachIsNotHopped` (the (3,3) corner refused at FASTEST, (2,2) and (3,1) refused at WALK, (2,1) hopped walking), `aHeadHitterClearsAGapUnderALowCeiling`, `aHeadHitterRisesHalfABlockOntoTheWindowLedge`, `noHeadHitterLandsAboveTheCappedApexsMargin`, `theWalkingPaceHopsNoParkourUnderACeiling`, `noParkourHopThroughALeafADoorOrAPost`, `noParkourHopOverAColumnTheRuleForbids`; fixtures `diagonalGap(a, b)` (two islands on a field, the rectangle between them void, so a way round always exists), `headHitter(gap, above, shape)` (`gapCorridor` under a full block or a top slab), `window(raised)` (the Secretariat: feet on a bottom slab at 1.5, a full block at feet+2, a ledge 2 cells on), `parkourCost(pace, blocks)`, `assertNoDiagonalHop`, `assertCorridorCut`. Confirmed arithmetic, all matching the search: a stride costs `gapCostPerBlock` per cell of its planar distance (`(n + 1) * gapCostPerBlock` straight, `hypot(a, b) * gapCostPerBlock` diagonal), `gapCostPerBlock` being 1 walking and `WALK_SPEED / SPRINT_JUMP_SPEED` = 0.674375 at *both* sprint paces; `ceilingRise` reads only the cell at feet+2 (a ceiling higher caps nothing, 7.4's `columnOpen` bound agrees) for a cap of `bottom - floor - 1.8`, so a full block leaves an apex of 0.20 and a reach of 1.34 cells (a 1-block gap only, and a (2,1) diagonal of 1.44 refused even at FASTEST) and a top slab 0.70 and 2.50 (the 2-block gap clears); the same ceiling kills the plain `GAP_JUMP`, so `PARKOUR` is the only hop and that is asserted; a capped apex is refused outright at WALK (`jumpsUnderACeiling`). The Secretariat ledge's floor, 2.0, sits exactly on `floor + apex - margin` (1.5 + 0.7 - 0.2) and is hopped, the same ledge half a block higher (2.5) refused -- and the identical 2.5 ledge under open sky hopped, the full apex reaching 2.55, which is what makes the row the ceiling's and not the rise's. No matrix row disagreed with the search. Two notes on the test scaffolding: at WALK the capped (1,1) corner is still *crossed*, by a walked diagonal (the 7.2 pillar-corner rule, and the hop would cost the same sqrt 2), so the WALK row is pinned as "no `PARKOUR` move" rather than "not reached"; and A1's `assertWalkedOrHopped` forgives only `PARKOUR` among non-adjacent strides, so a detour that legitimately crosses a 3-wide void by `GAP_JUMP` fails it -- left as is, the detours here assert `reached()` and not-hopped instead. Gate: `NekotineCore/gradlew.bat spotlessApply` then `:core:test` green (298 tests, 131 in `AStarSearchTest`), and `:core:spotlessCheck :core:test --rerun-tasks` green. Not done here: A3's rows (neo, neo blocked side, climb jump, gap over water, leaf edge), A4's `PathFinderIT`, and all of Packages B and C.

## Spec Change Log

## Review Triage Log

## Design Notes

Vanilla: a sprint-jump covers about 3.85 blocks flat in 12 ticks (`SPRINT_JUMP_SPEED` 0.32). A ceiling at y+2 cuts the apex to about y+0.2, so a head-hitter clears no rise. In a climbable block, horizontal speed is clamped to 0.15, so a climb jump has a short reach until the body leaves the column. A neo turns in the air: the body holds forward and the walker changes yaw only, as for 7.12's turns.

## Verification

**Commands:**
- `NekotineCore/gradlew.bat build` -- green.
- `NekotineCore/gradlew.bat :bots-test-host:integrationTest --tests "*PathFinderIT" --tests "*PathWalkerIT" --rerun` -- green, 3 runs in a row.
- `gradlew.bat` then `gradlew.bat build` -- green.
- `gradlew.bat cleanIntegrationTest integrationTest` -- green; the Vi6 route ITs green 3 runs in a row.
