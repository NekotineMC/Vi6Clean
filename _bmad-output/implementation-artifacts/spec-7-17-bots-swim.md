---
title: 'Story 7.17: Bots swim'
type: 'feature'
created: '2026-12-20'
status: 'in-progress'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '75f2afb1205dc6e79def7424db504bf842c23b6d'
baseline_commit_nekotinecore: '3b072190a3c64d8ee1ad74bfda751991ecfe0aaf'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
  - '{project-root}/_bmad-output/implementation-artifacts/spec-7-16-bots-take-parkour-jumps.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Nothing can swim. `BlockModel` reads water as `Cell.LIQUID`, which is neither passable nor a floor. Water is only something a parkour arc flies over. `PathWalker` has no water awareness, and the `Body` port exposes neither breath nor an in-water flag. A thief that falls into the Jardin pond (187 8 102, water and seagrass under the spruce trapdoors at y 9) searches again from inside the water and finds no path. It then cycles through every exit for good (`Vi6StealIT` "the thief did not leave", Story 7.2 entry).

**Approach:** Three steps, in order:
1. **Measure first.** A `bots-test-host` IT drives the real `PathWalker` through water and pins the numbers in one shared physics class, `SwimReach`, which both `AStarSearch` and `PathWalker` read (as `ParkourReach` is read).
2. **Search.** A* gets surface-swim cells and moves costed at the measured swimming speed: in, across, out onto a bank, and up from a start below the surface.
3. **Walker.** The walker swims those paths with real keys, keeps its head above water and climbs out.

The finish line is a Vi6 IT, written early while it still fails: a thief dropped into the Jardin pond swims out and leaves the map.

**Decisions (human, 2026-12-20):**
- Story 7.17 is split. The roaming thief's pace-up is Story 7.21. The Hangar spawn and the per-spawn entrance IT are Story 7.22, which depends on 7.17 and 7.21.
- Order inside the story:
  1. the measurement IT, with the physics class;
  2. the failing Jardin acceptance IT;
  3. the search;
  4. the walker.

  No search or walker code is written before the numbers exist. The measurement uses the real `PathWalker`, never a hand-driven rig.
- A human decision mid-story that adds scope becomes a new story through correct-course, not a new package.
- **Measure the held jump first (2026-12-20, after M1).** M1 found three things:
  - the walker only ever taps jump;
  - a head-dry float never climbed any bank;
  - only a body in the swimming pose (head under water) rose and got out.

  Package W0 makes the walker hold jump while its body is in water. M1b then re-measures rise, float and bank exits with it. The search waits for those numbers. The "head above water" rule stands if a held jump gets a body out; if it does not, that goes back to the human.
- **The Jardin finish line is tightened (2026-12-20, after V1).** The probe showed the pond is 1 block deep: water, seagrass and kelp at y 8 over stone at y 7, bubble columns on soul sand at 186 8 102..103. The test as first written passed today: the thief reported STUCK, then got out by luck. `Vi6SwimIT` now asserts three things from the same drop point:
  - the thief's first search from the water reaches its goal;
  - the walker reports no STUCK while the body is in liquid;
  - the thief leaves through the exit it first heads for.

## Boundaries & Constraints

**Always:**
- `core` uses the Paper API only.
- Real inputs only, never velocity or position (NFR1).
- Measure in ticks, never wall clock (NFR10).
- Every search and walker constant comes from `SwimReach`, backed by an asserted row of the measurement IT.
- Swimming is at the surface: the head stays above water, and breath never runs out on any path A* offers.
- Lava and the other liquid hazards still block.
- The rule is asked about every water cell crossed.
- Swim cost is travel time at the measured speed. The heuristic stays admissible: swimming is never cheaper per block than `cheapest`.
- Story 7.4–7.16 moves keep their behaviour and tests. The Jardin parkour routes in `Vi6ParkourIT` still assert that no tick is spent in liquid.
- Branches: `feat/bots-7-17-swim` in NekotineCore (off its `bot`) and in Vi6 (off `bot`). Each package gets a fresh worktree cut from that branch's tip and is merged back. The Vi6 PR carries the gitlink.
- New ITs are green 3 runs in a row.

**Never:**
- No diving or underwater passages, and no sprint-swimming (the swimming pose).
- No drop deeper than `MAX_DROP` into water (7.19).
- No bubble-column riding.
- No pace-up (7.21), and no Hangar slab or per-spawn IT (7.22).
- No waterlogged ladder or vine coverage (deferred 7.14 entry).
- No bot chat (8.3).
- No Vi6 brain change unless the acceptance IT proves one is needed; it would be raised to the human first.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Pool crossed | Floor, 3-wide pool 2 deep, floor beyond, with no way round | Path: drop or step in, swim cells, climb out onto the far bank; the bot arrives |
| Way round cheaper | Same pool with a short dry way round | Walks round (swim costed slower) |
| Start in water | Body below the surface in a 3-deep pool | Path rises to the surface, swims, climbs out; the walker never drowns |
| 1-block bank | Floor top 1 above the water surface | Climbed out (the measured bank rise) |
| Bank too high | Floor top beyond the measured rise | No exit there; another bank or unreachable |
| Wading | Water 1 deep over a floor, head in air | Crossed |
| Lava pool | Same pool in lava | Blocked; no path into it |
| Seagrass / kelp | Plants in the pool | Swum through like water |
| Rule forbids | `allows` false on a water cell | Not swum |
| Jardin pond | Thief placed at 187 8 102 while leaving | Swims out and leaves through an exit, health unchanged |

</frozen-after-approval>

## Code Map

The core sources are under `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/`.

- `astar/ParkourReach.java` is the template for a new `astar/SwimReach.java` (public final, constants and laws only). Its readers are `AStarSearch`, `PathWalker`, the ITs and the unit tests.
- `astar/BlockModel.java`:
  - `read` (:251-296): WATER becomes `Reading.LIQUID` (:257). SEAGRASS, TALL_SEAGRASS, KELP, KELP_PLANT and BUBBLE_COLUMN are BLOCKED (:259-262). Waterlogged non-floors are BLOCKED (:292).
  - The "a body does not swim" Javadoc is at :149.
- `astar/Cell.java:44-50`: LIQUID is the 8th of 8 values, packed in 3 bits. Reuse LIQUID; do not add a cell kind. Today `passable()` and `floor()` are both false for it.
- `astar/SnapshotView.java:165`: maps LIQUID to `Cell.LIQUID`; readings are cached per state.
- `astar/AStarSearch.java`:
  - Constants: :269-415 (`WALK_SPEED`, `TICK`, `HOP_TICKS`, ...).
  - Constructor and pace setup, `cheapest`: :619-654.
  - Start handling: `search` :712, `stoodOn` :771, `settle` :822 (water at the feet only moves up one level; no fallback).
  - `relax(current, x, y, z, PathMove, cost)`.
  - Places LIQUID is read today: `sweptVoid` :1858, `takesOffFrom` :2088, `ceilingRise` :2109, `airOrWater` :2210, `fliesOver` :2240 (its Javadoc reserves water at body level for 7.17), `landing` :2292 (water ends a drop).
  - Story 7.17 placeholders: :1564, :2236.
- `AStarPathFinder.java:57`: "No swimming" Javadoc.
- `PathMove.java`: add `SWIM` (a hint; the walker also infers water from the world).
- `PathWalker.java` (3215 lines):
  - The "never swims" Javadoc is at :51.
  - `tick` :1113-1216, `level` :2307, `reached` :2365, `arrived` :2399.
  - `Track.needsGround` :825, stuck detection :1197.
  - `drive` :2405-2560, `stepNeedsJump` :2337, `writeMovement` :3194.
  - `Clearance` :524; `WORLD_CLEARANCE` :580.
  - The re-search starts from `body.getLocation()` (:2257).
- `Body.java`, `BodyControls.java`: add read-only in-water/eyes-in-water and remaining air to `Body`. Implement them in `bots/.../internal/BotControlPort.java` (via `Bot.player()`: `isInWater`, `getRemainingAir`).
- `bots/.../internal/BotPlayer.java`:
  - `simulate` :130-217 reads the server's in-water flag from the last tick and does not run the client's `updateSwimming`.
  - `jump` :224-250 does `jumpInLiquid`.
  - Measure both; fix them here only if the measurement shows a bot cannot do what a client does.
- Tests:
  - `AStarSearchTest`: pond fixtures :4089-4330 and :4937-4984.
  - `PathWalkerTest`: pond at :4975.
  - `bots-test-host/src/integrationTest/.../ParkourReachIT.java`: report writer :2071, per-tick trace.
  - `PathWalkerIT`: `Walk` :147, `gapWalk` :1028, `pondWithLeaf` :3508.
  - `PathFinderIT`: `crossesGap` :448 asserts that water is not crossed at foot level (:480); re-scope it.
  - Shared fixtures: `BotMovementIT.Structure` / `MoveEvents`.
- Vi6:
  - `src/integrationTest/.../Vi6StealIT.java`: `steal` :103, `stealWith` :127, leave watcher :191-265, `LEAVE_TIMEOUT_TICKS` 3600, `REACHABLE_EXITS`.
  - `Vi6MapSpots`, `Vi6TestHooks.place`.
  - `Vi6ParkourIT`: `JARDIN_REGION` :157, `Region` probe :195.
  - `RoamingBrain` cycles exits on STUCK (:248-262) and leaves at `Pace.WALK`.
  - `RoamAreas` excludes liquid from spots (:311); keep that.

## Tasks & Acceptance

**Execution.** Each item below is one OpenCode session (default model) in a fresh worktree. Sessions that touch `AStarSearch.java` or `PathWalker.java` run one at a time. After each package: merge, run `:core:test`, then a short review by Claude plus one OpenCode reviewer, triaged in the log below. After each batch: both full IT suites once, in the background.

*Measure:*
- [x] M1 `SwimReach` + `bots-test-host` `SwimReachIT`. The real `PathWalker` follows test-built hinted paths through real water, and every row is traced per tick: position, `isInWater`, remaining air, keys.
  - Rows:
    - the surface swim speed at WALK and FASTEST (sprint key held: speed, pose);
    - rise per tick with jump held, and sink per tick with it released;
    - the surface float height (feet y over the water block);
    - a bank exit for bank tops 0.5, 1 and 1.5 above the surface;
    - wading speed;
    - breath: air lost per tick submerged and regained per tick in air.
  - The constants are pinned in `SwimReach` and asserted. The report goes to `build/it-server/build/reports/swim-reach.md`.

- [ ] W0 `PathWalker` + `PathWalkerTest`: while the body's feet or eye block is water (read through `Clearance`, no `Body` change), hold jump along with the move's other keys. Nothing else changes.
- [ ] M1b `SwimReachIT` + `SwimReach`: re-measure rise, float band, bank exits (+1, +1.5, +2), surface speed and breath with W0's held jump, at WALK and FASTEST. Restate the constants and their Javadoc from the new rows.

*Acceptance (parallel with M1, Vi6 only):*
- [x] V1 `Vi6SwimIT` (real map, `map()`).
  - First it probes and records the pond region (x 185..192, y 5..10, z 99..106: water depth, seagrass, trapdoor states) into Implementation Notes.
  - Then it runs the `Vi6StealIT` steal-and-leave flow, places the leaving thief at 187.5 8 102.5, and asserts that it leaves through a `REACHABLE_EXITS` exit within `LEAVE_TIMEOUT_TICKS`, with health unchanged.
  - Committed red, with its failure recorded.

*Search (sequential):*
- [ ] S1 `BlockModel`, `Cell`, `SnapshotView` + unit seam. Seagrass and kelp become LIQUID; bubble columns, lava and waterlogged non-floors stay BLOCKED. Adds a `BlockModel.read` unit seam (closes the 7.16 T25 deferred entry).
- [ ] S2 `AStarSearch` + `AStarSearchTest`:
  - the surface-swim cell (feet LIQUID, head OPEN), wading, and `SWIM` moves at the measured cost;
  - entering from a bank (step or drop ≤ `MAX_DROP`) and climbing out within the measured bank rise;
  - lava and rule rows;
  - heuristic admissibility.
- [ ] S3 `AStarSearch` + `AStarSearchTest`: a start below the surface rises to it (the `settle` / `stoodOn` path), and the Start in water row.
- [ ] S4 `PathFinderIT`: real-block rows for each search row of the matrix; re-scope `crossesGap`.

*Walker (sequential):*
- [ ] W1 `Body`, `BotControlPort` (+ `BotPlayer` only if M1 showed a gap): in-water and remaining air.
- [ ] W2 `PathWalker` + `PathWalkerTest`:
  - in water, hold jump per the measured float, steer to each point, arrival without ground;
  - the bank-exit jump;
  - a body that cannot climb a bank is STUCK, never drowned.
- [ ] W3 `PathWalker` + `PathWalkerTest`: a body far off its path (a teleport, or a fall into water) makes the walker search again from where the body is (V1 needs this: its first pond path must come without a STUCK); the breath guard (surface when air runs low).
- [ ] W4 `PathWalkerIT`: a pool crossed and a body dropped into a pool at WALK and FASTEST. Each row asserts `ARRIVED`, no STUCK, no `PlayerFailMoveEvent`, and health unchanged.

*Close:*
- [ ] C1 V1 is green 3 runs in a row. In `deferred-work.md`, close the Story 7.2 Jardin pond entry and the T25 entry. Update the "no swimming" Javadocs.

**Acceptance Criteria:**
- Given the matrix rows, when the unit tests and `PathFinderIT` / `PathWalkerIT` run, then each row behaves as stated.
- Given `SwimReachIT`, `PathFinderIT`, `PathWalkerIT` and `Vi6SwimIT`, when run 3 times in a row, then all are green each time.
- Given NekotineCore `build` and `integrationTest`, and Vi6 `gradlew`, `build` and `integrationTest`, then all are green.

## Implementation Notes

**M1 (measure, OpenCode), 2026-12-20.** NekotineCore `092c577`. `SwimReachIT` runs 9 rows at WALK and FASTEST, 3 rounds each, all driven by the unchanged real `PathWalker`. Pool: 3 deep (water at 200..202, surface 203.0); levels are measured from 202.0. Green 3 runs in a row. Report: `bots-test-host/build/it-server/build/reports/swim-reach.md`, with a CSV trace.

Findings:
- The walker only taps jump: WALK rows pressed it every ~11 ticks, FASTEST never.
- A WALK body in deep water sinks at 0.025 b/t to the floor and then makes no progress (review row 1).
- FASTEST (sprint key) keeps a body at the surface at 0.184 b/t with its head dry, air 300, and no swimming pose. `BotPlayer` never runs the client's `updateSwimming`, so the pose only appears for bodies that start submerged.
- A body in the pose rises 0.12 b/t from the floor, kicks +0.300 a tick against a wall face, and stood on the +1.0 bank. No head-dry float climbed any bank (+1, +1.5, +2).
- Wading 1 deep: 0.100 at WALK, 0.208 at FASTEST.
- Air: 300 max, −1 a tick under water, +4 a tick in air (one row).

Constants as committed:

| Constant | Value |
|---|---|
| `SWIM_SPEED` | 0.18 |
| `CRAWL_SPEED` | 0.01 |
| `WADE_SPEED` | 0.10 |
| `WADE_FAST_SPEED` | 0.21 |
| `SINK_PER_TICK` | 0.025 |
| `RISE_PER_TICK` | 0.12 |
| `JUMP_HOP_IN_WATER` | 0.08 |
| `STEP_KICK` | 0.3 |
| `FLOAT_LOW` | 0.0 |
| `FLOAT_HIGH` | 0.25 |
| `BANK_RISE` | 1.0 |
| `AIR_MAX` | 300 |
| `AIR_LOSS_PER_TICK` | 1 |
| `AIR_GAIN_PER_TICK` | 4 |

M1b restates them.

**V1 probe (Jardin pond, test map), 2026-12-20.**
- The pond is **1 deep**: water, seagrass and kelp at y 8 over stone and cobblestone at y 7, across x 186..193, z 101..103.
- Bubble columns (`drag=false`) stand at 186 8 102..103, on soul sand at y 7.
- Open and closed spruce trapdoors stand at y 9 along x 185 and 187..190.
- The grass banks have their feet at y 9: z 104 to the south, and 186..187 101 and 190 101..103.
- The drop cell 187 8 102 is seagrass on stone.
- The first version of the test passed:
  - Run 1 left through Jardin 161 ticks after the drop.
  - Run 3 reported STUCK about 40 ticks after the drop, on the 8-point path to the Jardin hole that starts at y 9. It then got onto the bank at 187.7 9 104.3 and left through Hangar 1448 ticks after the drop.
  - Health stayed at 20 and air at 300 throughout.

**V1 (acceptance IT, OpenCode), 2026-12-20.** Vi6 `12fb1dd`. `Vi6SwimIT`:
- `theJardinPondIsWaterUnderTheTrapdoors` probes 180..199 × 5..12 × 95..114. The pond floor is stone or cobblestone at y 7 over sandstone, and the drop cell is seagrass. It passes.
- `aThiefDroppedIntoTheJardinPondSwimsOutAndLeaves` failed 3 of 3 runs on assertion 1: no path searched from the pond was adopted. After the teleport, the walker keeps the pre-drop Hangar search (36 points from 129 14 106). It never searches again, and it reports STUCK in the seagrass about 34 ticks after the drop. Air stays at 300 and health at 20.
- **Consequence for W3:** the first path from the pond must come from a search the walker starts when its body is far off its path (a teleport, or a fall into water), not from the brain's search after a STUCK, because assertion 2 forbids STUCK in liquid.
- `Cell`/`Region` moved into `Vi6MapSpots`. `Vi6ParkourIT` and `Vi6StealIT` stay green.

## Spec Change Log

## Review Triage Log

**M1 review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** Every finding goes to M1b, which re-measures in the same two files.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | `CRAWL_SPEED` averages the sinking phase in; on the floor the body makes no progress (−0.0006 b/t) | high | M1b: split at the floor touch, pin the floor speed, report the `BotPlayer` gap |
| 2 | OC | FALL_IN "resurfaced" counts the falling ticks, so WALK never really resurfaces | high | M1b: count only after the lowest point; WALK 0, FASTEST 1 |
| 3 | OC | The posed `SWIM_SPEED` 0.177 is never computed; its window is hand-picked (posed 0.16–0.17 vs head-dry 0.184) | high | M1b: a posed z-slope metric with a stated window, asserted |
| 4 | OC | "until it drowns" / "walks to zero" are extrapolated | medium | M1b: Javadoc states only what was measured |
| 5 | OC | The head-dry float claims are written for every pace but are pace-dependent | medium | M1b |
| 6 | OC | `FLOAT_LOW` says "one block lower"; it is about a quarter | medium | M1b |
| 7 | OC | `FLOAT_HIGH`'s quoted round values (0.12/0.24) are not in the trace (0.193/0.243/0.218) | medium | M1b |
| 8 | OC+Claude | `JUMP_HOP_IN_WATER` describes a "held" jump that was only tapped | medium | M1b: re-measure with W0's held jump |
| 9 | OC | `BANK_RISE` misdescribes the WALK bank rows (they never reached the wall) | medium | M1b |
| 10 | OC | Some tolerances are too wide, and some claims are not asserted at all | medium | M1b |
| 11 | OC | Breath regain rests on one row, measured mid-climb | medium | M1b: a regain row in open air after a dive |
| 12 | OC+Claude | The held-jump rise is missing | medium | W0 + M1b (human decision) |
| 13 | OC | The rename from the brief's list and small wording slips are not reported | low | M1b |

**V1 review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** Every finding is fixed in V1 before commit.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC+Claude | Assertion 1 adopted the pre-drop Hangar search (first point 129 14 106), so it passed without any search from the pond | high | Adopt the first path whose first point is within 2 of the drop cell |
| 2 | OC | The exit at adoption is read from `brain.goal()`, not from the path | medium | Read it from the path's last point |
| 3 | OC | `watcherFailed` is never asserted | medium | Assert it |
| 4 | OC | Assertion 3 couples to the brain's pre-drop exit order, so it can go red with swimming working | medium | Kept (human's ask); trace the goal history; watch for it at C1 |
| 5 | OC | The class Javadoc describes a failure the runs did not show | low | Corrected |
| 6 | OC | The probe skips y 5..6 of the spec's box | low | Probe from y 5 |

## Verification

**Commands:**
- `NekotineCore/gradlew.bat :core:test` -- green after each merge.
- `NekotineCore/gradlew.bat :bots-test-host:integrationTest` -- full suite once per batch, 3 runs green at the end.
- `gradlew.bat` then `gradlew.bat build` then `gradlew.bat integrationTest` (Vi6) -- green; 3 runs green at the end.
