---
title: 'Story 7.17: Bots swim'
type: 'feature'
created: '2026-12-20'
status: 'done'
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
- **Bank exits use a dip-and-rise manoeuvre (2026-12-20, after M1b).** M1b showed three things:
  - the bot's water physics match vanilla line by line;
  - a head-dry float climbs a bank only when its feet ride above the `jumpOutOfFluid` probe gate (bank top − 0.6): WALK floats never do, FASTEST floats only at one bob phase;
  - a body rising into the wall from below climbs +1.0 and +1.5 every time at FASTEST.

  At the bank wall, W2's walker releases jump to sink, then holds forward and jump (plus sprint when the body can sprint) to rise into the wall, as a player does. The head goes under water briefly. A body that cannot make it is STUCK at the wall. Package M1c measures the manoeuvre at both paces before the search prices bank exits. This relaxes "the head stays above water" for the exit only.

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

- [x] W0 `PathWalker` + `PathWalkerTest`: while the body's feet or eye block is water (read through `Clearance`, no `Body` change), hold jump along with the move's other keys. Nothing else changes.
- [x] M1b `SwimReachIT` + `SwimReach`: re-measure rise, float band, bank exits (+1, +1.5, +2), surface speed and breath with W0's held jump, at WALK and FASTEST. Restate the constants and their Javadoc from the new rows.

- [x] W0b `PathWalker` + `PathWalkerTest`: the dip-and-rise bank exit. When the body is in deep water at a path point whose next point is a bank (a floor higher than the water), with its box against the bank's face and its feet below the probe gate (bank top − 0.6), it releases jump until its feet are low enough to rise into the wall, then holds forward, jump and, when `canSprint()`, sprint. Constants come from `SwimReach`. A body that cannot climb out within a bounded number of tries is STUCK at the wall.
- [x] M1c `SwimReachIT` + `SwimReach`: measure W0b. From a surface float at WALK and FASTEST, every bob phase, onto banks at +1.0, +1.5 and +2.0: climbed or not, ticks, minimum air. Pin the exit time and the highest bank as constants. Re-pin `SwimReachIT:330` (a walked rise now stands on +1.0 and +1.5), and measure the provisional `EXIT_DIP`, `EXIT_TRIES`, `EXIT_RISE_STALL` and `EXIT_RISE_GAIN` (W0b review row 6).

*Acceptance (parallel with M1, Vi6 only):*
- [x] V1 `Vi6SwimIT` (real map, `map()`).
  - First it probes and records the pond region (x 185..192, y 5..10, z 99..106: water depth, seagrass, trapdoor states) into Implementation Notes.
  - Then it runs the `Vi6StealIT` steal-and-leave flow, places the leaving thief at 187.5 8 102.5, and asserts that it leaves through a `REACHABLE_EXITS` exit within `LEAVE_TIMEOUT_TICKS`, with health unchanged.
  - Committed red, with its failure recorded.

*Search (sequential):*
- [x] S1 `BlockModel`, `Cell`, `SnapshotView` + unit seam. Seagrass and kelp become LIQUID; bubble columns, lava and waterlogged non-floors stay BLOCKED. Adds a `BlockModel.read` unit seam (closes the 7.16 T25 deferred entry).
- [x] S2a `AStarSearch` + `AStarSearchTest` + `PathMove`: the surface cell (feet LIQUID, head OPEN, over water or a floor), straight and diagonal `SWIM` moves on one level at the measured swim and wade costs, in and out at the same level, lava and rule rows, heuristic admissibility. Fixes the S1 review row 9 comment. (Split from S2 on 2026-12-20 so the search can start while M1c measures the exit.)
- [x] S2b `AStarSearch` + `AStarSearchTest`: entering from a bank (step down or drop ≤ `MAX_DROP` into water) and climbing out onto a bank up to `BANK_RISE_MAX`, priced with M1c's `EXIT_STAND_TICKS`. Needs M1c.
- [x] S3 `AStarSearch` + `AStarSearchTest`: a start below the surface rises to it (the `settle` / `stoodOn` path), and the Start in water row.
- [x] S4 `PathFinderIT`: real-block rows for each search row of the matrix; re-scope `crossesGap`.

*Walker (sequential):*
- [x] W1 `Body`, `BotControlPort` (+ `BotPlayer` only if M1 showed a gap): in-water and remaining air.
- [x] W2 `PathWalker` + `PathWalkerTest` (also the W0 review row 2: the `onGround` gates in `midFlight`, `searchIfMoved` and `arrived` for a bobbing body; the S1 review row 6 stale comment; and the M1c gap: a sprinted surface float must arm the bank exit at every bob phase):
  - in water, hold jump per the measured float, steer to each point, arrival without ground;
  - the bank-exit jump;
  - a body that cannot climb a bank is STUCK, never drowned.
- [x] W3 `PathWalker` + `PathWalkerTest`: a body far off its path (a teleport, or a fall into water) makes the walker search again from where the body is (V1 needs this: its first pond path must come without a STUCK); the breath guard (surface when air runs low).
- [x] W3b `PathWalker` + `PathWalkerTest`: a body in water its path did not plan for (neither the cursor point nor the previous one is wet, and no drop into water is planned) searches again from where it is, even within `OFF_PATH_DISTANCE`; a test for a hop that falls short into water.
- [x] W4 `PathWalkerIT` + `SwimReachIT` (W2 review row 2: widen the arm reconstruction to the afloat rule, re-pin the moved rows, re-record the report): a pool crossed and a body dropped into a pool at WALK and FASTEST. Each row asserts `ARRIVED`, no STUCK, no `PlayerFailMoveEvent`, and health unchanged.
- [x] W4c `SwimReach` + `AStarSearch` + tests: `EXIT_STAND_TICKS` 60 → 64 (the sprinted climb measured 62, plus the 2-tick margin). Remove `SwimReachIT`'s `+2` overload, re-pin the bank-exit costs (`AStarSearchTest`, `PathFinderIT`), and refresh `SwimReach`'s stale Javadoc (W4a review rows 7 and 8).

*Close:*
- [x] C1 (done 2026-12-22 on top of Story 7.23; runs in its spec's Implementation Notes) V1 is green 3 runs in a row. In `deferred-work.md`, close the Story 7.2 Jardin pond entry and the T25 entry. Update the "no swimming" Javadocs. Depends on Story 7.23: `Vi6SwimIT`'s exit assertion passes only once the hedge crossing works.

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

**W0 (walker holds jump in water, OpenCode), 2026-12-20.** NekotineCore `7dbd929`, merged at `c01fbc6`. `swimsUp` holds jump when the fluid depth from the feet to the column top exceeds 0.4 × eye height (`BotPlayer.jump`'s threshold). The fluid top is `(8 − level)/9` for flowing water, 8/9 for sources, plants and waterlogged blocks, and a full block under another wet cell. It holds while driving and while waiting. Climbs, sneak points, climb-cell entries and braking hops keep their keys. `Clearance` gains `water` and `waterLevel`. `:core:test` 445 green; `PathWalkerIT` 73 green.

**M1b (re-measure with the held jump, OpenCode), 2026-12-20.** NekotineCore `8d4dcff`. Every row ran 3 times with byte-identical CSVs. Constants:

| Constant | Value |
|---|---|
| `SWIM_SPEED` (FASTEST, either pose) | 0.195 |
| `SURFACE_SPEED` (WALK) | 0.098 |
| `WADE_SPEED` | 0.108 |
| `WADE_FAST_SPEED` | 0.217 |
| `RISE_PER_TICK` (FASTEST) | 0.134 |
| `RISE_WALK_SPEED` | 0.131 |
| `STEP_KICK` | 0.300 |
| Float band (`FLOAT_LOW` WALK edge to `FLOAT_HIGH` FASTEST edge) | 0.228 to 0.368 |
| `BANK_RISE_MAX` | 1.5 |
| `AIR_MAX` / `AIR_LOSS_PER_TICK` / `AIR_GAIN_PER_TICK` | 300 / 1 / 4 |

`SINK_PER_TICK`, `CRAWL_SPEED` and `JUMP_HOP_IN_WATER` are removed.

Bank exits:

| Approach | Pace | +1.0 | +1.5 | +2.0 |
|---|---|---|---|---|
| From the floor | WALK | never (peak 0.745) | never | never |
| From the floor | FASTEST | climbed | climbed | never |
| From a surface float | WALK | never | never | never |
| From a surface float | FASTEST | only when riding 0.418 (gate 0.400); not at 0.368 or 0.318 | same | never |

The review confirmed `BotPlayer` mirrors vanilla's `jump`, `jumpInLiquid`, `travelInWater` and `jumpOutOfFluid`; the swimming pose is server-derived.

**Walker gap (for W2):** FALL_IN stalls at the pool edge at both paces. A drop point counts as reached only on landing, and a body holding jump never lands in water.

**Vi6SwimIT probe at NekotineCore `8c09f21` (2026-12-21).**
- **Swimming:** the walker searched again from the pond 2 ticks after the drop, swam to 187 8 103 and climbed out onto 187 9 104.
- **First failure, dry: Story 7.23.** The new path crosses the Jardin's west hedge over leaf tops: `187,10,103 → 186,11,103` (a moss carpet on azalea leaves) `→ 185,11,102` (the top of `spruce_trapdoor[facing=west,half=top,open=true]` at 185 10 102) `→ 184,9,102`. The body stalls on the carpet at 187.2 11.06 103.5 and is STUCK after 40 ticks, not in liquid. The brain then re-picks its exit.
- **Second failure, in water: W3b.** Later, a hop from 189 9 103 across the pond cell 189 8 102 onto the leaf top of `spruce_trapdoor[facing=south,half=bottom,open=true]` at 189 9 101 falls short into the kelp at 189 8 101. The body is about 2 blocks from its track, so W3 does not fire, and it is STUCK in liquid about 30 ticks later.

## Spec Change Log

**Batch run after W0, M1b, S1 and W0b (NekotineCore `27ade9c`), 2026-12-20.** NekotineCore `:bots-test-host:integrationTest`: 235 tests, 1 failed, `SwimReachIT` (the M1b pin W0b broke on purpose; M1c re-pins it). Vi6 `integrationTest`: 168 tests, 1 failed, `Vi6SwimIT` (the finish line). It now fails one assertion later (`Vi6SwimIT.java:275`): a path searched from the pond is adopted, but it does not reach its final point.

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

**W0 review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.**

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC+Claude | The cell read counts waterlogged floors and thin flowing water, so the bot would ground-jump every 10 ticks where vanilla does not swim (fluid height ≤ 0.4 × eye height) | medium | Fixed in W0: hold only when the fluid depth at the body > 0.4 × eye height |
| 2 | OC | A bobbing body is never `onGround`, which stalls `midFlight` adoption, `searchIfMoved` and `arrived` | medium | W2 (swim drive); marked at the three gates |
| 3 | OC | GLIDE ticks of a braking hop take the hold, contrary to the Javadoc | low | Fixed in W0: exclude the whole braking hop |
| 4 | OC | Sneak points and climb-cell entries hold jump in water | low | Fixed in W0: they keep their own keys |
| 5 | OC | Tests pinned the waterlogged-slab false positive | low | Fixed with 1 |
| 6 | OC | The `water` Javadoc overstates the read | low | Fixed with 1 |

**M1b review (OpenCode reviewer, read-only), 2026-12-20.** The reviewer recomputed every constant from the CSV, and all reproduce. All 13 M1 findings are fixed (part 1).

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | The `STEP_KICK` Javadoc threshold contradicts the trace (the real gate is the probe at top − 0.6) | medium | Fixed in M1b |
| 2 | OC | `FLOAT_HIGH` misquotes the unclimbed rides | medium | Fixed |
| 3 | OC | `RISE_PER_TICK` claims "no jump press", which its own row refutes | medium | Fixed |
| 4 | OC | `FLOAT_LOW` cites a 200-tick watch for a 113-tick row | low | Fixed |
| 5 | OC | De-pose not marked unmeasured; "stood" defined loosely | low | Fixed |
| 6 | OC | Report silent on removed constants | low | Fixed |
| 7 | OC | Scratch left over; stale report path | low | Fixed |
| 8 | OC | Is `BotPlayer` water physics vanilla? | false | It is, line by line; a client climbs reliably only by rising from below, hence the dip-and-rise decision |

**S1 review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** The reviewer compared every branch of the old and new `read`: apart from the four plants, nothing reads differently, and laziness is kept. Every LIQUID reader (`sweptVoid`, `takesOffFrom`, `ceilingRise`, `airOrWater`, `fliesOver`, `capsColumn`, `openCell`) is right for a plant with no collision box.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | Class Javadoc still files liquids under BLOCKED | medium | Fixed in S1 |
| 2 | OC+Claude | A test labelled "ladder" uses a door leaf's boxes | medium | Fixed in S1: relabelled |
| 3 | OC+Claude | The `state()` proxy answers null instead of refusing; full `java.lang.reflect.Proxy` name | low | Fixed in S1: it throws |
| 4 | OC | `classifyMaterial` returning null and the moss/firefly OPEN branch are unpinned | low | Fixed in S1 |
| 5 | OC | Four positional booleans at the `classifyTags` call | low | Dropped: inherent to the seam, read-level covered by PathFinderIT |
| 6 | OC+Claude | `PathWalker` comment says BlockModel reads plants BLOCKED | low | W2 (W0b holds `PathWalker` now) |
| 7 | OC | The author's report overstates `fliesOver` (only the row under the feet changed) | low | Dropped: scratch report, not committed |
| 8 | OC | `Reading.LIQUID` constant doc names water only | low | Fixed in S1 |
| 9 | OC | `AStarSearch` says "the grid has seven cells" (pre-existing) | low | S2 (first package to touch `AStarSearch`) |

**W0b review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** Outcome before fixes (SwimReachIT, 600-tick stall budget): at WALK the walker stands on +1.0 and +1.5 banks after one dip and rise; +2.0 ends STUCK after 3 tries; FASTEST rows unchanged; lowest air 270 or more. `SwimReachIT:330` (a walked rise never stands) fails as expected; M1c re-pins it.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | Claude+OC | The walker's stall watchdog (default 40 ticks, 3D distance to the cursor) runs before the exit and ends a walked exit STUCK mid-dip | high | Fixed in W0b: no stall accounting while an exit is armed; fresh budget on hand-back; unit test with the default 40 |
| 2 | Claude+OC | Breath bound is per phase (worst case 900 ticks), not the whole manoeuvre | medium | Fixed in W0b: one whole-exit counter capped at 150 |
| 3 | OC | Once armed, the exit never re-checks the body (dry ground, a climb appearing) | medium | Fixed in W0b: disarm on dry ground or a climb |
| 4 | OC | The "water covers the deck" test never reaches the surface rule | medium | Fixed in W0b |
| 5 | OC | The dip's onGround stop is untested; the tries test does not pin 3 | low | Fixed in W0b |
| 6 | OC | `EXIT_RISE_STALL`/`EXIT_RISE_GAIN` rationale is wrong and they are hand-picked | low | Fixed in W0b: reworded, provisional for M1c |
| 7 | OC | The dip timeout counts a try for a rise that never ran | low | Fixed with 2 |
| 8 | OC | Arming on a corner contact or an aimed bank point | low | Fixed in W0b |

After the fixes (PathWalkerIT + SwimReachIT once): same outcomes; +1.5 WALK banks stand about 8 ticks sooner without bobbing over the wall top. `:core:test` 462 green after the merge.

**S2a review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** No correctness bug: the reviewer checked the costs (WALK swim 2.202 and wade 1.998, SPRINT/FASTEST 1.107 and 0.994 per walked block), admissibility and consistency at every pace, the dry moves, and the Jardin hop fixtures. `PathFinderIT` has 50 tests (the earlier "52" was a miscount); its only failure is `crossesGap(WATER)` at :480, which S4 re-scopes.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | `AStarPathFinder` Javadoc still says liquids block | medium | Fixed in S2a |
| 2 | OC | "No water speed reaches a dry one" is false in absolute terms | low | Fixed in S2a: per pace |
| 3 | OC | The test's heuristic mirror lacks the new water term in `cheapest` | low | Fixed in S2a |
| 4 | OC | No trapdoor or door lid row; SPRINT swim unpinned | low | Fixed in S2a |
| 5 | OC | "No drop into water" is untested | low | Fixed in S2a: a refusal row S2b will flip |
| 6 | OC | Scratch left in `build/` | low | Fixed in S2a |
| 7 | Claude | The Jardin pond has trapdoors at head height: a water cell under an open trapdoor is no surface cell, so the drop cell may not be a swim start | note | S3 (start in water) and W3 to check against the V1 probe |

Merged at NekotineCore `c3b574c`; `:core:test` 473 green.

**M1c review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** The reviewer recomputed every exit duration from the CSV. `EXIT_STAND_TICKS` 60 is the 58-tick worst climb plus 2; the sprint needs no separate price, since it stands in 11–21 ticks with no tries. The reconstructed arm tick errs late, so the durations err long and 60 is no underestimate. POND_1 and the FASTEST +2.0 investigation hold.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | "+1.5 slab stands but never arrives" is a test artifact: the slab bank points sit at y 203, but `PathWalker.level` reads a body on a 203.5 top as level 204, so `reached` never matches | high | Fixed in M1c: with points at 204 the +1.5 rows arrive; claim retracted |
| 2 | OC | "Re-presses at the apex without sinking" is wrong: the failed rise falls through the dip gate during its 6 stall ticks | medium | Fixed in M1c: wording. No walker change, since no climbable bank needs a retry |
| 3 | OC | `BANK_RISE_MAX` Javadoc says "a climb is guaranteed" without the stand-vs-arrive status | medium | Fixed in M1c: +1.5 is crossed |
| 4 | OC | "All twelve slab rounds stand" (10 of 12) | medium | Fixed in M1c |
| 5 | OC | Class Javadoc claims every walked bank row stands (the +2.0 rows do not) | low | Fixed in M1c |
| 6 | OC | Outcome words not asserted; `exit-air > 0` vacuous; `kick-y >= -1.0` loose | low | Fixed in M1c |
| 7 | OC | `build/reports`, `spotless-*` left | false | Gradle's own output, not scratch |

Merged at NekotineCore `01b2bab` (`2412ecf`); `SwimReachIT` green 3 runs with byte-identical CSVs; `:core:test` 473 green. **Walker gap found (W2):** a sprinted (FASTEST) surface float crosses a +1.0 or +1.5 bank only from its earliest bob phase; the other two phases ride the wall and end STUCK, because the exit never arms. The likely cause is the float itself: at `FLOAT_HIGH` 0.368 the fluid depth is 0.889 − 0.368 = 0.52, under `swimsUp`'s 0.648, so the walker neither holds jump nor arms the exit.

**S3 review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** No correctness bug. Confirmed:
- `settle` keeps every dry start.
- `MAX_RISE` 15 is the default snapshot's top (the breath bound, 19, never binds), and the 15-vs-16 boundary is tested.
- An open trapdoor with `facing=east` puts its plate on the west face, as the Jardin test builds it.
- The diagonal face masks are right.
- A `DOOR` head over water cannot exist, so refusing it is safe.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | `MAX_RISE` assumes `DEFAULT_MARGIN`; a finder with a smaller margin strands a start (conservatively) | low | Fixed in S3: Javadoc |
| 2 | OC | The swim paragraph omits the momentum rule: a far-side plate also refuses entry | low | Fixed in S3: Javadoc |
| 3 | OC | Scaffolding heads not named | low | Fixed in S3: Javadoc |
| 4 | OC | `PathFinderIT:480` red since S2a with no marker | low | S4 |

Merged at NekotineCore `af38bf6` (`6648993`); `:core:test` 481 green.

**W1 review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** The brief wrongly named `ControlArbiter` as a `Body` wrapper (it implements `BodyControls`); it was skipped. The eye method is `isUnderWater()`, since Paper has no `isEyeInWater`. The `BotControlPort` reads follow the class's main-thread rule on the server-side player. `BodyWaterIT` measures in ticks with exact −1 and +4 deltas.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | Exit-flip latency unbounded (an index error instead of a message) | medium | Fixed in W1 |
| 2 | OC | `getMaximumAir` override never proven (default = vanilla value) | medium | Fixed in W1 |
| 3 | OC | The two flags only sampled together; feet-wet head-dry untested | medium | Fixed in W1 |
| 4 | OC | Silent-dry defaults carry no instruction to implementers (W3's guard would see full air forever) | medium | Fixed in W1: Javadoc. W3 also keys on air falling |
| 5 | OC | The default value comes from the measurement class | low | Fixed in W1: `Body.FULL_AIR` |
| 6 | OC | `isUnderWater` Javadoc overstates the Paper API | low | Fixed in W1 |
| 7 | OC | Window docs off by one; a constant printed as measured | low | Fixed in W1 |
| 8 | OC | Third copy of the pool helpers | low | Dropped: test-only duplication |

Merged at NekotineCore `525b2b0` (`383a923`); `BodyWaterIT` green 3 runs; `:core:test` 483 green.

**W2 review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** The walker change is sound: all four gates are converted, the depth bookkeeping checks out, and W0's hold stays `swimsUp`-only. The fresh IT run (once, `PathWalkerIT` + `SwimReachIT`) shows:
- `FALL_IN` now arrives at both paces.
- The FASTEST `BANK_1` and `BANK_HALF` rows arrive in every round; at M1c, rounds 2 and 3 ended STUCK.
- The +2.0 rows still end STUCK within the exit's bounds.
- `PathWalkerIT` is green.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | Claude+OC | `AFLOAT_DEPTH` 0.5 clears the float band's shallowest depth (0.521) by only 0.021 | medium | Fixed in W2: 0.45 (margins 0.07 and 0.06) |
| 2 | OC | `SwimReachIT` red: its arm reconstruction is `swimsUp`-only, and at least 6 pins moved (all improvements or reclassifications) | medium | W4: widen the reconstruction, re-pin, re-record |
| 3 | OC | `reached`'s afloat branch has no failing-without-it test | medium | Fixed in W2 |
| 4 | OC | `afloat` Javadoc says "surface", but it holds at any depth | low | Fixed in W2 |
| 5 | OC | `exitDrive` hand-back wording | low | Fixed in W2 |

Merged at NekotineCore `f1c99fb` (`758691f`); `PathWalkerIT` 73 green; `:core:test` 490 green.

**S2b review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.** Cleared:
- The dry-drop behaviour is unchanged.
- Waterlogged climbables and kelp never read as surface cells.
- Only the four stated files changed.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC, checked by Claude | `bankExit` accepts any `standable` floor (SCAFFOLD, an open leaf's EDGE), but `PathWalker.isBank` arms only unaimed points over `Kind.FLOOR`: the search can hint a climb-out the walker never performs | medium | Fixed in S2b: SOLID bank floors only, plus leaf-bank and scaffold-bank refusal rows |
| 2 | OC | The `PathMove.STEP_UP` Javadoc says the two-block climb is "straight or diagonal"; it is only straight | low | Fixed in S2b |
| 3 | OC | The Jardin row checks one point by `contains`; its sibling rows check the whole list | low | Fixed in S2b |
| 4 | OC | The way-round row searches at the default weight; its cost-comparison siblings use 1.0 | low | Fixed in S2b |

Merged at NekotineCore `960ae8f` (`6defc49`); `:core:test` 503 green.

**W3 review (OpenCode reviewer, read-only, plus Claude), 2026-12-20.**
- **Cleared:**
  - the `BREATH_GUARD` boundary (fires at 130, not at 131);
  - the guard holds off with dry eyes and with full air;
  - the per-tick air reads run on the main thread;
  - `offPathPending` is cleared on every way back into a walk;
  - the coast leaves no stale `pending`;
  - the exit's breathless rise keeps sprint: its pitch looks up the wall, which is the exit's wall kick.
- **Deviation accepted:** the rule measures to the whole corridor, from `lineStart` or `cursor - 1` to the last point, not the brief's cursor segment. The literal rule would read every `lookAhead` line longer than 4 blocks as a stray. A body on a later stretch reads as on path: the walker drives back and loses time, not the walk.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | A synchronous throw from `find`, or a future that never completes, leaves `offPathPending` set with nothing in flight: the coast never ends | medium | Fixed in W3: the flag is set only after `search()` starts. No tick bound on the coast: the finder's node budget guarantees its future completes, and a tick bound would end slow but normal searches at 1000 TPS |
| 2 | OC | A stray during an armed bank exit bypasses the coast: the walker drives `exitKeys` toward the old bank for up to `EXIT_TICKS` and ends STUCK in water | medium | Fixed in W3: disarm the exit when farther than `OFF_PATH_DISTANCE`, then stray |
| 3 | OC+user | The `lineStart` anchor, the string-pulling case, is untested: the fake world forms no lines | low | Fixed in W3: the worst-case 12-point zig-zag line asserts no re-search along its chord, and does re-search when pushed more than 4 off it |
| 4 | OC | The coast comment says the search bounds the wait | low | Fixed in W3 |
| 5 | OC | Six em-dashes in untouched paragraphs rewritten to ASCII | low | Fixed in W3: restore |
| 6 | OC | The no-false-trigger rows hand-place bodies rather than use the parkour and hop fixtures | low | Fixed in W3: a driven `Parkour` 2.1 hop landing past the cursor |

Merged at NekotineCore `8c09f21` (`31b562e`); `:core:test` 519 green; `PathWalkerIT` 73 green (author's run).

**S4 review (OpenCode reviewer, read-only), 2026-12-21.** Cleared:
- every pinned cost, recomputed from the constants;
- each refusal row's operative gate (the other blockers were named and ruled out);
- the re-scoped `swimsGap` line;
- clean-up and hygiene.

The 1-wide lanes are a documented strengthening of "no way round". The pool row's same-level walk-out mirrors the unit fixture, and the STEP_UP onto a bank is asserted by the sunk-pool row.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | The matrix's +0.5 bank row is missing | medium | Fixed in S4: a bottom-slab bank row at both paces |
| 2 | OC | A comment calls the wade pace-independent | low | Fixed in S4 |
| 3 | OC | `aBankHalfABlock…` tests +1.5 (a name copied from the unit row) | low | Fixed in S4: the IT row renamed; the unit row's name is left as it is |
| 4 | OC | The lake row's FASTEST branch pins no cost | low | Fixed in S4 |
| 5 | OC | The plant row skips `assertAdjacent` | low | Fixed in S4 |

Merged at NekotineCore `25dbba5` (`24d6f24`). `PathFinderIT`: 64 green, 3 runs (author's). The FASTEST lake crossing chain-jumps its first stride (Story 7.16 PF-2), so its cost is 4.3778. `:core:test` green.

**W3b review (OpenCode reviewer, read-only), 2026-12-21.** The Jardin case fires: it was traced against the code, with the anchor `189,9,103` and cursor `189,10,101` both dry and the kelp feet wet. Also cleared:
- once per episode (the adopted path's start is wet);
- line and `lookAhead` cursor jumps;
- planned drops;
- bank-exit hand-backs;
- ladders at the water's edge;
- the existing water tests.

A failed re-search from a pocket still ends STUCK in liquid; that is W3's mandated reuse.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | OC | `swimsUp` holds with dry feet under head-level water; the adopted path's dry start re-fires the rule after every adoption: an unbounded search chain | medium | Fixed in W3b: gate on `afloat` or wet feet, plus a head-level-water row |
| 2 | OC | The `exitBank >= 0` guard is described as live; it is unreachable | low | Fixed in W3b: Javadoc |
| 3 | OC | A wet point just past the cursor is not in the scan: one spurious search | low | Fixed in W3b: scan to `cursor + 1` |
| 4 | OC | The five no-false-fire tests pass without W3b (regression pins only) | low | Noted |

Merged at NekotineCore `7fb9194` (`735b8d4`). `:core:test` 526 green. `PathWalkerIT` 73 green (author's run).

**Batch run after S2b, W3, S4 and W3b (2026-12-21).**
- **NekotineCore at `7fb9194`:** 250 tests, 1 failed. The failure is `SwimReachIT` ("RISE_HALF/WALK round: the body never armed the exit"), its arm reconstruction stale since W2; W4a fixes it.
- **Vi6 at NekotineCore `8c09f21` (after W3):** 168 tests, 1 failed. The failure is `Vi6SwimIT`: the pond is left, but the run hits the hedge stall (Story 7.23) and the short hop into kelp (W3b, now merged).

**W4 runs on Opus 5.5 subagents (2026-12-21).** The OpenCode LiteLLM endpoint was down, so W4a, W4b and their reviews ran as Claude Opus 5.5 subagents with the same briefs, by the user's decision for this time only.

**W4b review (Opus subagent, read-only), 2026-12-21.**
- Cleared: rows 2 and 3 prove a search started from the water. `getPath()` returns the adopted source object, so a different object means a newly landed search. Both rows fail without W3 and W3b, and row 3 fires through W3b alone. Clean-up, the sealed basins, tick-only timing and the GAP_JUMP check at the drop are all clear.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | Opus | The `BREATH_GUARD` air bound cannot fail (it needs 170 ticks under water); `wentUnder` is never asserted | medium | Fixed in W4b: `wentUnder` asserted per row (row 2 true; rows 1 and 3 false, measured); the floor documented |
| 2 | Opus | Row 1 at FASTEST may plan a 3-gap GAP_JUMP over the 3-long pool | medium | Fixed in W4b: a 4-long pool; the first path is `[START, WALK×6, DROP, SWIM×3, STEP_UP, WALK×4]` at both paces |
| 3 | Opus | `assertNotNull(drop)` cannot fail; a missed drop fails later with the wrong message | medium | Fixed in W4b: `dropTick` and `teleported`, asserted |
| 4 | Opus | The teleport assert sits inside an event handler (logged, not failed), and a refusal retries every tick | low | Fixed in W4b |
| 5 | Opus | The comments say the walls are two high; they are three | low | Fixed in W4b |
| 6 | Opus | Row 3 is a staged stand-in, not a mid-hop fall | low | Fixed in W4b |
| 7 | Opus | Samples are taken before the walker's tick, and the settle ticks are not sampled | low | Dropped: matters only for a tighter air bound |

Merged at NekotineCore `948ae4c` (`828fba6`). `PathWalkerIT` 76: the three W4b rows were green in 3 runs, but run 1 failed the Story 7.16 row `theBotLandsADiagonalGapAtFastestPace` (:3246) once, without a kept message. It is being investigated as a possible flake or a 7.17 regression.

**W4a review (Opus subagent, read-only), 2026-12-21.** The widened arm reconstruction (`swimsUp || afloat`) matches `armExit` on every row. Every moved pin is an improvement or a neutral reclassification caused by W2; no row is a regression, and air stays at 293 or more. The determinism loop is intact.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | Opus | BANK routing on `rises >= 1` lets a walked 0-rise stand skip `assertClimbed` | medium | Fixed in W4a |
| 2 | Opus | The report text still gives M1c's exit ticks and says the sprint rounds never reach the stand | medium | Fixed in W4a |
| 3 | Opus | The class Javadoc's walked tick numbers are stale (54–58, slab 12–14, pond 28) | low | Fixed in W4a |
| 4 | Opus | The stated cause of the 62 ticks is not supported by the trace (the extra ticks come before the dip, after an earlier arm) | low | Fixed in W4a |
| 5 | Opus | "dipping and rising" is wrong for the FASTEST slab rounds, which have 0 dips | low | Fixed in W4a |
| 6 | Opus | +2.0 swim-ticks pinned as `<= 8` | low | Fixed in W4a: FASTEST == 8, WALK <= 8 |
| 7 | Opus | `SwimReach`'s production Javadoc is stale since W2 (the sprinted +2.0 "never arms", FALL_IN "pinned forever", the float "only from the earliest phase") | low | Fixed in W4c |
| 8 | Opus | The sprinted bank climb takes 62 ticks, over `EXIT_STAND_TICKS` 60, which is defined as the slowest measured climb plus 2 | medium | Fixed in W4c: `EXIT_STAND_TICKS` 64; costs taken from the constant |

W4a merged at NekotineCore `9e47a83` (`bd4726d`). `SwimReachIT` green 3 runs with byte-identical CSVs (author's). The Story 7.16 row `theBotLandsADiagonalGapAtFastestPace` was green 8 runs in a row on its own at `948ae4c`; its one failure came while a second IT server was running. It is watched in the final runs.

**W4c review (Opus subagent, read-only), 2026-12-21.** Cleared:
- the heuristic never reads the constant, so it stays admissible;
- every pinned bank route has no dry alternative within the +0.8632 added cost;
- `climbed()` equals the search's price to the bit;
- no literal 12.948 is left.

| # | Source | Finding | Verdict | Action |
|---|---|---|---|---|
| 1 | Opus | `PathFinderIT:2359` still says "60-tick stand" | medium | Fixed (Claude) |
| 2 | Opus | A report literal of about 147 columns | low | Fixed (Claude): split |
| 3 | Opus | `SwimReach` says the later sprinted phases "dip"; the slab has no dip | low | Fixed (Claude): "rise once (after a dip at +1.0)" |
| 4 | Opus | "The sprinted body uses no manoeuvre" is true only from the pool floor | low | Fixed (Claude): scoped |
| 5 | Opus | The `climbed()` Javadoc omits the 2-tick margin | low | Fixed (Claude) |

Merged at NekotineCore `c5bde11` (`5739535`). `:core:test` 526 green; `PathFinderIT` 64 and `SwimReachIT` green (author's runs).

**Batch run at NekotineCore `c5bde11` (all 7.17 packages), 2026-12-21.**
- **NekotineCore:** `:core:test` 526 green; `bots-test-host` integration 253 green, including `SwimReachIT` and the Story 7.16 diagonal-gap row.
- **Vi6:** 168 tests, 1 failed, `Vi6SwimIT`.
  - **What now passes:** the thief swims out of the pond, is never STUCK in liquid, loses no health, and leaves the map through the Jardin exit 196 ticks after the drop.
  - **The only failed assertion is the same-exit one.** After the hedge stall on the carpet (Story 7.23), the brain re-picked its exit from Hangar to Camion, then to Jardin.

## Verification

**Commands:**
- `NekotineCore/gradlew.bat :core:test` -- green after each merge.
- `NekotineCore/gradlew.bat :bots-test-host:integrationTest` -- full suite once per batch, 3 runs green at the end.
- `gradlew.bat` then `gradlew.bat build` then `gradlew.bat integrationTest` (Vi6) -- green; 3 runs green at the end.
