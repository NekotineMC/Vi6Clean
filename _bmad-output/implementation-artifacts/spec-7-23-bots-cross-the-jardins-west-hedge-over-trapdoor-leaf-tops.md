---
title: "Story 7.23: Bots cross the Jardin's west hedge over trapdoor leaf tops"
type: 'bugfix'
created: '2026-12-21'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '5c7a222c7836fb8e1b9d2d14ddd35ab0a072acdd'
baseline_commit_nekotinecore: 'c5bde11dd19bad844b95c9e39f7d4b7e46f2b240'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
  - '{project-root}/_bmad-output/implementation-artifacts/spec-7-17-bots-swim.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A thief bot leaving the Jardin west over its hedge stalls on the moss carpet and is STUCK after about 40 ticks, so `RoamingBrain` gives up its first exit and `Vi6SwimIT`'s same-exit assertion fails. The reproduction (Implementation Notes, R1) traces this to the walker: `PathWalker.aimLeaves` aims a leaf point at the middle of its plate's band without regard to the block beside it, so the body's box runs against the leaves block beside the plate (186 10 103). Collision stops it there, and since the rise (1.0625) is within its step height (1.1), vanilla's step-up lifts it onto the carpet. Up there it never counts the point as reached.

**Approach:** Write the `bots-test-host` course IT first, while it still fails. Then the walker clips a leaf point's band against the neighbouring columns' collision at the body's level, the way `aimPosts` narrows a band past a post, so the body stands on the plate in the room that is really there. `Vi6SwimIT`'s same-exit assertion is the real-map finish line.

**Decisions (human, 2026-12-21):**
- Reproduce first on NekotineCore `bot` without 7.17, with the real `PathWalker` on the real hedge at WALK and FASTEST. Done: a Story 7.16 gap, identical on both bases (R1).
- Story branches `feat/bots-7-23-hedge` in both repos are cut from the 7.17 story-branch tips (7.17 also changed `AStarSearch`/`PathWalker`, and the finish line is 7.17's `Vi6SwimIT`).
- OpenCode packages, default model, one concern each; Claude runs the full IT suites; scope added mid-story becomes a new story through correct-course.
- **FASTEST hop onto the far plate (2026-12-21, after W1).** W1 fixed the walk, and the WALK row and `Vi6SwimIT` pass. At FASTEST the capped diagonal hop onto 185,11,102 overshoots the 3/16 panel's band and the body lands behind it, because `leafLanding` accepts a near plate with nothing beyond it to catch the overshoot. The human approved an `AStarSearch` change for this, in two packages:
  - M1 measures the overshoot;
  - S1 makes `leafLanding` refuse a near-plate landing when that overshoot does not fit inside the band and nothing beyond catches it.

## Boundaries & Constraints

**Always:**
- `core` uses the Paper API only. Real inputs only (NFR1). Measure in ticks (NFR10).
- The band is clipped from block collision shapes already read (`LineBlocks`/`Clearance`, `BlockModel` constants); no new magic numbers. A neighbour flush with the plate top, or a step that leaves `level()` unchanged (a carpet alone), does not clip.
- Story 7.4-7.17 behaviour and tests stay: `Vi6ParkourIT` Jardin hops, the leaf-plate rows of `PathWalkerIT`, `SwimReachIT`.
- New ITs green 3 runs in a row.

**Never:**
- No `AStarSearch` change unless a package proves the walker cannot hold a clipped band; that would go to the human first.
- No change to `reached`/`arrived` tolerances.
- No Vi6 brain change.
- Non-goals from the start-of-story grep: the Story 7.2 Jardin pond entry and the T25 entry (7.17's C1 closes them); the 7.14 Hangar-shaft descent and climbing-coverage entries; the closed 7.8 edge-cell and 7.10 climbing/parkour entries.
- A leaf cell whose band clips to nothing (the search offering a stand no body can hold) is not built here; it becomes a deferred-work entry.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Hedge course | Real `PathWalker`, the Jardin hedge rebuilt in `bots-test-host` | ARRIVED at WALK and FASTEST, no STUCK, no `PlayerFailMoveEvent`, health unchanged |
| Plate beside a full block a level higher | Leaf point, neighbour leaves+carpet | Aim inside the clipped band (187.3..187.4375 on the map); the body stands at the point's level |
| Plate beside air or a flush floor | Existing leaf rows | Aim unchanged |
| Jardin on the real map | `Vi6SwimIT` | Leaves through the first path's exit |

</frozen-after-approval>

## Code Map

Core sources under `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/`.

- `PathWalker.java`:
  - `aimLeaves` :2388-2413 builds the band (plate footprint ± `BODY_HALF_WIDTH` ∓ `FLOOR_OVERLAP`) on the plate's thin axis. This is the fix site.
  - `aimPosts` (after it) intersects or replaces the band. Keep that order and the intersection rule.
  - `writeAims`, `seamTakeOffs` :2435 read the band. A clipped band must still seam a hop off the plate correctly (the 185,11,102 PARKOUR take-off at FASTEST).
  - `reached` :2850 (level must equal the point's y; column must match when unaimed), `level()` :2791, `drive`. Read these; don't change them.
- `astar/BlockModel.java`: `postGap` :586 is the band-from-footprint precedent. `BODY_HALF_WIDTH` 0.3, `FLOOR_OVERLAP` 0.05. Moss carpet reads `Kind.OPEN` (:310).
- `astar/AStarSearch.java`: `standable` :2717 and `holds` :2782 accept the plate top. Unchanged.
- Tests:
  - `core/src/test/.../PathWalkerTest.java` for the aim unit rows.
  - `bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathWalkerIT.java`: `Walk` :147. The leaf-plate rows start at :3490 and :3730-3860.
- Vi6: `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6SwimIT.java`, unchanged. Its same-exit assertion is the finish line.

## Tasks & Acceptance

**Execution.** One OpenCode session per item, default model, in a fresh worktree cut from the story-branch tip with `bots-test-host/test-bundle` copied in. Scratch files go under the worktree's `build/`. After each package: merge, `:core:test`, then a short review by Claude plus one reviewer, logged below.

- [x] I1 `PathWalkerIT` -- the hedge course. Build the Jardin's blocks 1:1 at an offset:
  - an open east-facing bottom trapdoor over a 1-deep pit;
  - full azalea leaves one cell west, with a moss carpet on top;
  - a west-facing top-half open trapdoor (over its bottom-half twin) one cell further west and one cell north;
  - a floor 2 below beyond it.

  Start on the floor south of the first trapdoor. Rows at WALK and FASTEST assert ARRIVED, no STUCK, no `PlayerFailMoveEvent` and health unchanged, and log the path. Commit them red, with the failing tick recorded -- the test comes before the fix.
- [x] W1 `PathWalker` + `PathWalkerTest` -- `aimLeaves` clips the band against the neighbour columns along the plate's thin axis. A neighbour's collision that rises into the body's box above the point's level (a top that would change `level()`) or at head height bounds the band. Javadoc updated. Unit rows: the hedge plate (band 187.3..187.4375), a plate beside air, a plate beside a carpet-only neighbour, and a plate beside a flush full block.
- [x] M1 `ParkourReachIT` + `ParkourReach` -- measure, with the real walker at FASTEST, how far past a near plate's band a hop comes down: capped and uncapped, straight and diagonal, from every approach phase. Pin the worst case in `ParkourReach`.
- ~~S1 `AStarSearch` + `AStarSearchTest`~~ -- dropped 2026-12-21 after M1: the search's offer is takeable from an aligned run-up (see the M1 notes), so `AStarSearch` stays unchanged.
- [x] W2 `PathWalker` + `PathWalkerTest` -- a FASTEST hop onto a near plate lands when the body enters it across the plate's thin axis (the hedge's run-up). The brake works against the body's velocity across that axis, and/or the take-off is aligned before the jump, as the measurements show. Target: `ParkourReach.NEAR_LAND_CARRY`. The FASTEST hedge row goes green 3 runs in a row; the leaf, plate and M1 rows stay green.
- [x] I2 `PathWalkerIT` -- the hedge rows check the goal cell on the tick the walker reports ARRIVED, and that the body rests on the goal's floor within a cell of it, instead of the cell it rests in. All other rows keep the settled check.
- [x] V1 Vi6 -- no code change. `Vi6SwimIT` runs green with the same-exit assertion, after the gitlink bump.

**Acceptance Criteria:**
- Given the probe path (187,9,104 → 187,10,103 → 186,11,103 → 185,11,102 → 184,9,102), when the real walker follows it at WALK and FASTEST, then it arrives with no STUCK and no refusal.
- Given I1's rows and `Vi6SwimIT`, when each suite runs 3 times in a row, then all are green each time.
- Given NekotineCore `build` and `integrationTest`, and Vi6 `gradlew`, `build` and `integrationTest`, then all are green.

## Implementation Notes

**R1 (reproduction, Claude), 2026-12-21.**
- Setup: a scratch Vi6 probe IT (`Vi6HedgeProbeIT`, not committed) using the real `AStarPathFinder` and `PathWalker` on the IT map under the thieves' leaving rule, with a bot of step height 1.1. It was run once on NekotineCore `bot` `3b07219` and once on the 7.17 tip `c5bde11`. Both runs match tick for tick.
- Search: from 187 9 104 to 184 9 102 the path is `START 187,9,104 → STEP_UP 187,10,103 → STEP_UP 186,11,103 → WALK (PARKOUR at FASTEST) 185,11,102 → DROP 184,9,102`.
- Blocks:
  - 187 9 103 is `spruce_trapdoor[facing=east,half=bottom,open=true]`: a plate at x 187.0..187.1875, top y 10, over the pond.
  - 186 10 103 is `flowering_azalea_leaves` (full) with `moss_carpet` at 186 11 103 (top 11.0625). The carpet row runs 186 11 102..105.
  - 185 10 102 is `spruce_trapdoor[facing=west,half=top,open=true]` (x 185.8125..186, top 11.0), and 185 9 102 is its bottom-half twin.
  - The 187 10..11 103 cells are air.
- Trace at WALK, keys F:
  - Ticks 3-4: the body stands at y 10.0 at x 187.41 → 187.34, on the plate and clear of the leaves.
  - Tick 5: the move would carry the box's west edge from 187.038 to 186.964, into the leaves at 186 10 103 (x 186..187, y 10..11). Collision blocks it, and step-up resolves it: the body ends at x 187.26, y 11.0625, on the carpet, its box hanging 0.036 over column 186. It never enters the leaves.
  - From tick 8 it circles the aim x ≈ 187.09 (z 103.32..103.57), with yaw flipping 157.9 ↔ −22.1.
  - Tick 44: STUCK. `PlayerFailMoveEvent`: none.
- FASTEST (keys F+sprint): the same, lifted at tick 4 and STUCK at tick 43.
- Cause:
  - `aimLeaves`'s band for 187,10,103 is x 186.75..187.4375, with its middle at 187.09. A body aimed there would have its box at x 186.79..187.39, overlapping the leaves, which collision forbids at y 10, so step-up (1.1 ≥ 1.0625) lifts it onto the carpet as soon as its box reaches x 187.
  - `reached` then fails on level for point 1 (11 vs 10) and on column for point 2 (blockX 187 vs 186).
  - The clear band at the point's level is x 187.3..187.4375, and the body stood in it at ticks 3-4. The search's offer is takeable, so the walker is at fault.
- Verdict: a Story 7.16 gap, not a 7.17 regression.

**R1b (map roof, Claude), 2026-12-21.** R1 probed y 8..12 only, and I1's rebuild then searched the stride to 185,11,102 as a WALK at FASTEST. A second probe up to y 14 found a roof over the crossing:
- `spruce_trapdoor[facing=north,half=top,open=false]` at 186 13 102..104, and `spruce_trapdoor[facing=west,half=top,open=true]` at 185 13 101;
- jungle leaves at 185 14 101, 186 14 102, 187 14 102..103, 184 14 104 and 185 14 104, and bamboo at 187 13..14 101.

The roof caps the hop's arc. A capped hop costs `CAPPED_TICKS` 3 × 0.2158 = 0.647, against 1.088 for the walked diagonal. So FASTEST hops, while WALK never jumps under a ceiling (`AStarSearch:712`).

**I1 (course IT, OpenCode), 2026-12-21.** NekotineCore `pkg/7-23-i1`, off c5bde11. `PathWalkerIT` gains `jardinHedge`, which rebuilds the map 1:1 with the roof (`dx = x − 187`, `dz = z − 104`, `FEET_Y + y − 9`), and two rows, `theBotCrossesTheJardinHedgeOverItsTrapdoorPlatesAt{Walking,Fastest}Pace`.
- The rows search at step height 1.1. `parkourWalk` gains `stepHeight` and `settle`; the hedge rows settle 10 ticks before driving.
- Both rows are red, as on the map:
  - WALK: STUCK at tick 43, at (187.109, 11.0625, 103.538).
  - FASTEST: STUCK at tick 42, at (187.059, 11.0625, 103.409).
  - No refused move and no health lost. Two runs gave byte-identical traces.
- The paths match the map's: WALK walks to 185,11,102 and FASTEST hops there (PARKOUR, take-off `TAKE_OFF_BLOCK`).
- **Knife-edge:** driven from a cold spawn, with no settle, the FASTEST row crosses today. At tick 8 the sprint's swing carries the box 0.0085 of a block into the carpet's cell, and `reached` on cursor+1 (`PathWalker.java:1446`) skips the plate point. The map's bot was settled, and so are the rows.

**W1 (leaf band clip, OpenCode), 2026-12-21.** NekotineCore `a6dd4f1`, merged at `c7dc6b5`.
- `aimLeaves` clips the band against the feet and head cells of the two neighbour columns along its axis. A neighbour bounds it when it is `FLOOR`, `EDGE` or `DOOR` with a top at or above `ys + 1 − LEVEL_EPSILON`, or when it is `BLOCKED` or `POST`. The bound is the face ± `BODY_HALF_WIDTH`. A band clipped empty keeps the plate's band; that cannot happen while every neighbour's boxes stay inside its own cell.
- `seamTakeOffs` reads the plate's own band (`plateLo`/`plateHi`).
- The hedge plate's band goes from 186.75..187.4375 to 187.3..187.4375 (aim 187.36875). The far plate's stays 185.5625..186.25.
- `:core:test` passes, 264 tests. Hedge WALK is green 6 runs and then 3 more in a row, ARRIVED at tick 24 at (184.344, 9.0, 102.477). The `PathWalkerIT` leaf and plate rows pass, apart from the FASTEST hedge row.
- **FASTEST is still red, one move later.** STUCK at tick 57, at (185.5125, 9.0, 102.5), with no refusal.
  - Ticks 4 and 7: the plate and carpet points are reached.
  - Tick 10: jump is pressed 0.4888 past the carpet's centre. The seam is 0.3 and a FASTEST stride is 0.2456, so the jump comes 0.189 late.
  - The capped hop is `diagonalHop` a=b=1. `brakeOnPlate` fires on the first airborne tick and brakes for 8 ticks, yet the flight carries 0.418 past the aim (185.906), while the band reaches only 0.344 past it.
  - Tick 22: the body lands at x 185.5125, behind the 2-high panel wall (185 9..10 102). No rule advances it to the next point's level.
  - Search side: `leafLanding` (AStarSearch:2802-2811) accepts a near plate with nothing beyond it to catch the overshoot, and nothing in `ParkourReach` measures landing overshoot onto a plate. The fix needs an `AStarSearch` change, which goes to the human first (Boundaries).

**M1 (near-plate hop overshoot, OpenCode), 2026-12-21.** NekotineCore `pkg/7-23-m1`.
- `ParkourReachIT.measureNearPlateLandingOvershoot` runs the real walker at FASTEST onto a near west-facing panel (band 0.5625..1.25, aim 0.90625) with a 2-block drop beyond. Rows: the adjacent (1,1) diagonal and the straight 2-cell gap, capped (hedge roof) and open, off a block and off a carpet, at 11 phases across a stride, 3 rounds: 264 hops. The report is `parkour-reach-near-plate.md`/`.csv`, byte-identical over 3 runs.
- **All 264 land on the panel.** The worst carry past the band's far edge is +0.0425 (capped diagonal off a block). Straight rows stay 0.08 inside. The roof clips the apex and moves the come-down by 0.01-0.03 only.
- Pinned in `ParkourReach`: `NEAR_LAND_CARRY` 0.05, `NEAR_LAND_DEEP` 0.4, `NEAR_LAND_SHORT` 0.05.
- **The hedge differs in the run-up, not the hop.** M1's run-ups follow the hop's line. On the hedge the body reaches the carpet moving west from the step before. Ticks 8-10 move (−0.238, −0.116), (−0.241, −0.126), (−0.230, −0.149) per tick, about 27° off west, while the line to the aim runs about 59° off west. So at take-off it crosses the plate's thin axis at about 0.23 a tick, nearly twice an aligned run-up's. The brake presses backward along the line to the aim (yaw 149.3), so only about half of it works across the plate. x bleeds −0.123, −0.099, −0.077 … and the body lands 0.074 past the band.
- So the walker fumbles a takeable hop. S1 (a search refusal) is dropped and replaced by the walker package W2; no `AStarSearch` change (Claude, within the spec's walker scope).

**W2 (crossing run-up, OpenCode, finished by Claude), 2026-12-22.** NekotineCore `f4db416`, merged at `620fb23`.
- **The rule (`runUpCrossesThePlate`).** A diagonal hop onto a leaf plate is not pressed while the last step across the plate's thin axis, times `HOP_BRAKE`, reaches past the band's far edge by more than `NEAR_LAND_CARRY`. Meanwhile `lineUpYaw` steers the body back at its seam, which sheds the step. A path adopted since the last tick leaves no step to read, so the press waits one tick.
- **On the hedge:** tick 10 is held (0.2305 a tick across the plate), tick 11 presses (0.0168), and the body stands mid-band at tick 17. ARRIVED at tick 28.
- **Dropped:** turning the brake against the body's own step. Alone it landed 0.022 past the band; with the rule it added nothing. A first form of the rule, comparing the step with the hop line's share, turned M1's row red.
- **What was left red** was the end-cell check: after ARRIVED on the last DROP at sprint speed, the body coasts about 0.4 into the next cell. I2 reads the arrival tick instead; the coast is in `deferred-work.md`.

**Vi6RoamingIT's round length, 2026-12-22.** `guardsAndThievesRoamUntilTheRoundEnds` failed in 2 of the first 3 final Vi6 runs ("condition not met within 7200 ticks"). Those runs shared the machine with NekotineCore's suite.
- Each steal restarts the 4800-tick lost timer and each of the two thieves steals once, so a round may last 3 x 4800 + 100 ticks; the test allowed 7200.
- A scratch probe timed 12 rounds on each version. On the 7.17 tip (`c5bde11`): 2594 to 8686 ticks, one over 7200 (second steal at 3787). With 7.23: 2863 to 7142, none over.
- So the limit was too short before this story. It is now the longest legitimate round plus 500 ticks. No brain change.

**Final verification (Claude), 2026-12-22.**
- NekotineCore `a9d8125`: `:bots-test-host:integrationTest` green 3 runs in a row, 256 tests, both hedge rows included. `080b72f` only changes a README line and a Javadoc line after it; `build` green.
- Vi6 on NekotineCore `080b72f`, with the `Vi6RoamingIT` limit fixed: `build` green, `integrationTest` green 3 runs in a row, 168 tests, `Vi6SwimIT`'s same-exit assertion included. The 3 runs before that fix are in the round-length note above.
- NekotineCore PRs 37 (Story 7.17) and 38 (this story) are merged into `bot` at `41dca83`, whose tree is the tested one.

## Spec Change Log

## Review Triage Log

**I1 review (Claude, plus one Claude reviewer, read-only), 2026-12-21.**

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | both | `parkourWalk` now spawns and starts the walker in two `onMain` calls even at `settle == 0`. `onMain` goes through `callSyncMethod`, so at least one tick passes and the ~28 existing 5-arg rows lose their cold start. | high | Fix: keep spawn, step height and `start` in one `onMain` when `settle == 0`. |
| 2 | reviewer | The red result rests on a 0.0085-block edge, and `awaitTicks(10)` waits for at least 10 ticks plus `onMain` latency. | low. A settled idle body has zero velocity and is on the ground, so extra idle ticks should not change its first stride. Settled by I1's rows red 3 runs in a row now, and green 3 in a row after W1. | Check with 3 runs. |
| 3 | reviewer | FASTEST asserts PARKOUR somewhere in the path, not on the move into the far plate. The message is wrong for the WALK row. | low | Fix: assert the move at the far plate's index; per-pace message. |
| 4 | reviewer | `statuses().getLast()` throws on an empty list. | low | Fix: assert non-empty first. |
| 5 | reviewer | The javadoc claims 1:1 below the path: the map has grass at 186/187 8 101 and seagrass at 187 8 102; the course adds pond seals; the z 100 walls are left out. None of these touch the path. | nit | Fix: grass at 186/187 8 101; the javadoc names each deviation. |
| 6 | Claude | Spotless left orphan words in the Story 7.23 block comment ("is", "point" alone on a line). | nit | Fix: rewrap. |

All six fixed in the I1 session. The hedge rows were red 3 runs in a row with byte-identical traces (settles row 2), and the two older parkour rows going through the `settle == 0` path passed. Merged at NekotineCore `53a64d3`; `:core:test` green.

**W1 review (Claude, plus one Claude reviewer, read-only), 2026-12-21.**

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | both | `boundsTheBand` never counts an `EDGE` neighbour. An adjacent open trapdoor whose panel stands on the shared face is 1.0 tall, and step-up (1.1) lifts the body onto it, which is R1 again. An iron door blocks the body outright. | medium | Fix: `EDGE` (and `DOOR`) neighbours bound under the `FLOOR` rule. The footprint face already ignores a panel on the far face. |
| 2 | reviewer | `seamTakeOffs` rebuilds the plate's extent as `gapLo + 0.25` / `gapHi − 0.25`. After a clip that is no longer the plate, so a hop off a clipped plate gets the wrong seam (e.g. ≈ 0.29 instead of `GAP_TAKEOFF`), which silently changes Story 7.16 take-offs. | medium | Fix: `seamTakeOffs` reads the plate's own unclipped band. |
| 3 | reviewer | A clipped band can be as narrow as 0.1375, so a same-axis post band in `aimPosts` may now replace it where it used to intersect, and `fitsTheAims` may refuse a side. | low. No map case is known. | Drop: the full suites (Vi6 maps included) are the check. |
| 4 | reviewer | The unit rows never run the z branch or the high-side bound (`minX`, `hi = min`), nor a `BLOCKED`/`POST` neighbour, a head-level-only bound, or a half slab. | medium | Fix: add those rows. |
| 5 | reviewer | The "flush full block" row places the block at `ys − 1`, which the loop never reads, so it passes whatever the rule is. | low | Fix: replace it with a half slab at the feet level, which must not clip. |
| 6 | reviewer | `CARPET_RISE` (`FLOOR` 0.0625) is a reading no real carpet gives: `BlockModel` reads carpets as `OPEN`. | nit | Fix: covered by row 5's half slab; keep the `OPEN` carpet row. |
| 7 | reviewer | The Javadoc says a band "cannot empty"; that holds only while every neighbour box stays inside its own cell. A stair's union footprint clips at the cell face (conservative). | nit | Fix: state the condition. |
| 8 | Claude | Spotless wrapped the `PathWalkerTest` Story 7.23 comment badly. | nit | Fix: rewrap. |

Rows 1, 2 and 4-8 fixed in the W1 session (row 3 dropped). The new seam row was checked to fail when `seamTakeOffs` is given the clipped band.

**M1 review (Claude, plus one Claude reviewer, read-only), 2026-12-21.**

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | Claude | The constants' Javadoc said nothing of the run-up's alignment, and told a search what it "must" do (S1 was dropped). | medium | Fixed before review: the laws hold for an aligned run-up; the hedge's crossing run-up carries further. |
| 2 | reviewer | The diagonal phases press only at 0.31..0.45, with a hole at 0.32..0.38. Carry is not monotonic in the press point, and the worst case (+0.0425) sits at that hole, so the true maximum could pass 0.05. | medium | Fix: finer diagonal phases spanning a full stride; re-pin. |
| 3 | reviewer | `maxPastBand` reads flight ticks only; the 8 ticks after touchdown are never asserted. | medium | Fix: assert the panel holds through the post-landing ticks. |
| 4 | reviewer | The come-down sample is taken one tick early (grounded flag set while y is still 0.24 up), so a floor miss would be labelled "else". | low | Fix: sample the first tick standing at its rest height. |
| 5 | reviewer | `classify` needs the centre strictly inside the cell on z, but diagonal come-downs sit at z ≈ 0.10. | low | Fix: test the box's overlap with the panel. |
| 6 | reviewer | The press bound `GAP_TAKEOFF + 0.75` allows three strides. | low | Fix: one stride plus a margin. |
| 7 | reviewer | `NEAR_LAND_DEEP` is implied by `NEAR_LAND_CARRY`; the "can never carry off" claim overstates. | nit | Fix: drop `NEAR_LAND_DEEP`, or keep it only if something reads it; soften the claim. |

All fixed in the M1 session, with two rulings by Claude:
- A come-down that rests at plate height and does not fall is a stand, whatever its overlap.
- The diagonal press-span bar is 0.15, because `lineUpYaw` saturates an aligned diagonal run-up's press at 0.30..0.45.

Final: 420 hops, all standing. Worst carry +0.0471 at overlap 0.0029, pinned at `NEAR_LAND_CARRY` 0.05. Byte-identical over 3 runs. Merged at NekotineCore `0f23dc3`; `:core:test` green.

**W2 finding from M1.** On both open-diagonal families at phase 16, the hop comes down inside the band at rest height, at the panel's south edge (z 0.02). The walker does not count it as arrived: it steps back onto the take-off and leaps again, still WALKING at the end of the sample. This is recorded in the status column, not asserted.

**I2 review (Claude, plus one Opus subagent, read-only), 2026-12-22.** I2 was written by a Claude Opus 5.5 session (human, 2026-12-22: Opus instead of OpenCode for new sub-sessions).

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | reviewer | Nothing bounds where a hedge row's body rests any more: a coast of 1-2 blocks on the floor would pass. | low | Fixed: it rests at the goal's level, at most one cell away. |
| 2 | reviewer | `hedgeReport` prints the settled cell next to the arrival coordinates as if they were one moment. | nit | Fixed: each is labelled. |
| 3 | both | Javadocs said the checks cover every settle tick; only the resting place is read. | nit | Fixed. |
| 4 | both | The hedge comments still said the rows are red. | nit | Fixed; merged together with W2, which makes them true. |

**W2 review (Claude, plus one Opus subagent, read-only), 2026-12-22.**

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | Claude | The rule read the plate's far edge from the aim, which W1's clip moves by up to 0.275. | medium | Fixed: it reads `plateLo`/`plateHi`; a unit row fails with the old edge. |
| 2 | reviewer | On the first tick after a re-plan `previous` is null and the hop was pressed unread. | low | Fixed: the press waits one tick; unit row. |
| 3 | reviewer | A held straight hop has no line-up and would run on. | low, not reached at sprint speed | Fixed: only diagonals wait. |
| 4 | reviewer | (1,2) and (1,3) diagonals onto a near plate are untested under the rule. | low | Deferred. |
| 5 | reviewer | A neo's press against its pillar skips the rule. | nit | Documented. |
| 6 | reviewer | Wrong numbers and unclear or overclaiming comments; `Track`'s Javadoc missed the new fields. | low | Fixed. |
| 7 | reviewer | No unit row for the other axis and direction, nor for the press after the wait. | low | Fixed: mirrored row that ends with the press. |

## Verification

**Commands:**
- `gradlew :core:test` (NekotineCore) -- green after each merge.
- `gradlew :bots-test-host:integrationTest` and Vi6 `gradlew integrationTest`, run by Claude -- once per batch, then 3 runs in a row at the end, with `Vi6SwimIT` fully green.
