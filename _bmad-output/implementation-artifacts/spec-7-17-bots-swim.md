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
- [ ] M1 `SwimReach` + `bots-test-host` `SwimReachIT`. The real `PathWalker` follows test-built hinted paths through real water, and every row is traced per tick: position, `isInWater`, remaining air, keys.
  - Rows:
    - the surface swim speed at WALK and FASTEST (sprint key held: speed, pose);
    - rise per tick with jump held, and sink per tick with it released;
    - the surface float height (feet y over the water block);
    - a bank exit for bank tops 0.5, 1 and 1.5 above the surface;
    - wading speed;
    - breath: air lost per tick submerged and regained per tick in air.
  - The constants are pinned in `SwimReach` and asserted. The report goes to `build/it-server/build/reports/swim-reach.md`.

*Acceptance (parallel with M1, Vi6 only):*
- [ ] V1 `Vi6SwimIT` (real map, `map()`).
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
- [ ] W3 `PathWalker` + `PathWalkerTest`: a fall into water off the path, followed by a re-search from the water; the breath guard (surface when air runs low).
- [ ] W4 `PathWalkerIT`: a pool crossed and a body dropped into a pool at WALK and FASTEST. Each row asserts `ARRIVED`, no STUCK, no `PlayerFailMoveEvent`, and health unchanged.

*Close:*
- [ ] C1 V1 is green 3 runs in a row. In `deferred-work.md`, close the Story 7.2 Jardin pond entry and the T25 entry. Update the "no swimming" Javadocs.

**Acceptance Criteria:**
- Given the matrix rows, when the unit tests and `PathFinderIT` / `PathWalkerIT` run, then each row behaves as stated.
- Given `SwimReachIT`, `PathFinderIT`, `PathWalkerIT` and `Vi6SwimIT`, when run 3 times in a row, then all are green each time.
- Given NekotineCore `build` and `integrationTest`, and Vi6 `gradlew`, `build` and `integrationTest`, then all are green.

## Implementation Notes

## Spec Change Log

## Review Triage Log

## Verification

**Commands:**
- `NekotineCore/gradlew.bat :core:test` -- green after each merge.
- `NekotineCore/gradlew.bat :bots-test-host:integrationTest` -- full suite once per batch, 3 runs green at the end.
- `gradlew.bat` then `gradlew.bat build` then `gradlew.bat integrationTest` (Vi6) -- green; 3 runs green at the end.
