---
title: 'Story 7.8: A* reads blocks by their collision shape'
type: 'feature'
created: '2026-12-08'
status: 'done'
baseline_commit: 'f6d92366cccf9ffb9b7e4f3e5e1dc4cce5d2bfc2'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A* reads blocks by `material.isSolid()`: a non-solid block with a collision box (end rod, chain, lantern) reads open, so a bot walks into it (Story 6.3, 106 10 175); an open trapdoor reads as floor, so a bot falls through (Story 7.2, Jardin pond); every partial floor counts as a full block, and the walker reads its level as `floor(y)`, so a bot standing on a slab or dirt path never "reaches" its point. Every 1-block rise is jumped, even with Vi6's 1.1 step height.

**Approach:** One block model in `core`, read from each block's collision shape (`BlockData#getCollisionShape`, once per distinct state per search, off-thread from the snapshot): a shape under the body's centred footprint is a floor with a low and a high top; a shape only along some faces is an edge cell the body crosses only through its free faces; no shape is open. A* and the walker take the body's step height (`Body#getStepHeight`, its `STEP_HEIGHT`): a rise within it is walked, costed and driven as a walk, and does not end a sprint-jump stretch on a line.

## Boundaries & Constraints

**Always:** `core` stays Paper-API only; shapes are read off-thread only for states whose shape is cached per state (not the 7 dynamic-shape blocks, classified by material). Real inputs only, no velocity. Ticks, never wall clock (NFR10): each new test green 3 runs in a row in `bots-test-host`; Vi6 `integrationTest` (with `Vi6SoakIT`) green 3 runs. Existing tags keep winning over shapes (fences/walls/gates, carpets, liquids and hazards); doors are edge cells (human decision 2026-12-08), wooden ones keep their DOOR handling (door cost, the walker opens them). `PathFinder` callers that pass no step height keep working (vanilla 0.6). NekotineCore ships with its gitlink in the same Vi6 PR, which targets `bot`.

**Never:** No sneaking, ladders, swimming (Stories 7.9, 7.10). No new gap-jump kinds. No change to Vi6 game logic or `RoamAreas`. No world read from the search thread beyond `getCollisionShape` of a non-dynamic state.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Thin blocks | End rod, chain, standing lantern, pane post in a 3-wide corridor | Path goes around; walker ARRIVED, no STUCK, no `PlayerFailMoveEvent` refusal |
| Edge cell | Open trapdoor on a block's west face | Not a floor; crossed along z, never through its west face; no diagonal or line through it |
| Doors | Wooden door, closed or open, in a corridor or a doorway; iron door, closed or open | Edge cells: a wooden door's faces are read from its open shape (the walker opens it), so the path crosses the doorway and never the face the opened leaf lies on; an iron door uses its current shape (closed blocks the doorway, open lets it through); no diagonal into or out of either |
| Partial floors | Row of bottom slabs; row of closed bottom trapdoors | Walked across; walker level = feet block above the slab; ARRIVED |
| Walked step | Full-block step, step height 1.1 | Costed as a walk, driven with no jump (`PlayerJumpEvent` count 0) |
| Jumped step | Same step, vanilla 0.6 | Jumped (≥1 `PlayerJumpEvent`), costed `STEP_UP_COST` |
| Slab rise | Ground → bottom slab, 0.6 | rise 0.5: walked |
| Too high | Bottom slab → full block one level up | rise 1.5 > `JUMP_RISE`: no move |
| Line rise | Sprint-jump line crossing a walkable rise | Stretch does not end at the rise; body keeps sprint-jumping |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/.../navigation/astar/BlockModel.java` -- public model: add `Kind.EDGE`, record `Reading(Kind kind, double low, double high, int faces)`, `read(BlockData, World)` (tags/material first, then shape), and a pure `ofShape(Collection<BoundingBox>)` for plain tests. Replaces `kind(BlockData)` (only `PathWalker.WORLD_CLEARANCE` calls it; Vi6 does not).
- `.../astar/SnapshotView.java` -- `classify` delegates to `BlockModel`; keeps its `World`; `ConcurrentHashMap<BlockData, Reading>` cache. Dynamic shapes: `MOVING_PISTON`, `BAMBOO` → BLOCKED; `SCAFFOLDING` → full floor; `SULFUR_SPIKE` → hazard; `FIREFLY_BUSH` → OPEN (`POWDER_SNOW`, `POINTED_DRIPSTONE` already hazards).
- `.../astar/Cell.java`, `CellGrid.java` -- add `Cell.EDGE` (passable); `CellGrid` default `faces`, `low`, `high` (0, 1, 1) so `AStarSearchTest`'s `Grid` still compiles.
- `.../astar/AStarSearch.java` -- `standable`/`passable` accept EDGE; every `== Cell.OPEN` check (diagonals, gaps, `clear`, `columnOpen`, `sidesOpen`) stays strict; straight moves check exit faces of source cells and entry faces of target cells; rise rule (Design Notes) in `expand`, `diagonalStepUp`, `gapJumps`. `PassageGrid` caches a packed int (ordinal, faces, low/high in 1/64); overrides: OPEN → faces 0, FLOOR → 1/1. New `stepHeight` search parameter; old overloads use `VANILLA_STEP_HEIGHT` 0.6.
- `.../astar/AStarPathFinder.java`, `PathFinder.java` -- new `find(from, to, rule, pace, stepHeight)`: default ignores step height; A* overrides; Javadoc walking model updated (partial blocks no longer full).
- `.../navigation/Body.java` + `NekotineCore/bots/.../internal/BotControlPort.java` -- `double getStepHeight()` (attribute value).
- `.../navigation/PathWalker.java` -- `search()` passes `body.getStepHeight()`; `Clearance.kind` → `read` (Reading); ground level on a partial floor: on the ground with `y - floor(y) > LEVEL_EPSILON` and a FLOOR at `floor(y)` in a column the body's box overlaps → `floor(y) + 1`; off-line step jump only when the rise to the point's floor (`ys - 1 + low` minus body y) or the target's `high - low` exceeds the step height; on a line, jump only for a jumped rise. Class Javadoc (Paths, Lines).
- `.../navigation/PathLine.java` -- `Blocks` gains `low`/`high` of a FLOOR; `check(..., stepHeight)` marks each rise walked or jumped, refuses a jumped rise over `JUMP_RISE` and a level whose floors spread more than the step height; keeps column levels; `stretchEnd` → next jumped rise; headroom for sprint-jumps at each column's level + 2. EDGE is not OPEN, so lines avoid it.
- Tests: `core/src/test/.../AStarSearchTest`, `PathWalkerTest` (fakes `FakeBody`, `clearance`), new `BlockModelTest`; `bots-test-host/.../PathWalkerIT` (+ `BotMovementIT.structure`, jump listener at line ~176 as template), `PathFinderIT`.
- `deferred-work.md` -- close the Story 6.3 end-rod entry (~line 152); annotate the Story 7.2 pond entry (~164): open trapdoors are no longer floors, recheck stays with 7.10. No open action item names 7.8.

## Tasks & Acceptance

**Execution:**
- [x] `BlockModel.java`, `SnapshotView.java`, `Cell.java`, `CellGrid.java` -- shape model and per-search cache.
- [x] `AStarSearch.java`, `AStarPathFinder.java`, `PathFinder.java` -- edge faces, rise rule, step height.
- [x] `Body.java`, `BotControlPort.java`, `PathWalker.java`, `PathLine.java` -- step height, floor-aware level, walked rises.
- [x] `BlockModelTest` (new), `AStarSearchTest`, `PathWalkerTest` -- matrix rows at unit level (shapes from `BoundingBox` lists).
- [x] `PathWalkerIT` -- end rod + chain corridor, trapdoor floor, slab floor, 1.1 vs 0.6 full-block step counting `PlayerJumpEvent`; `PathFinderIT` -- path avoids the rod cells.
- [x] NekotineCore commit on a story branch off its `bot` (PR to `bot`); `git add NekotineCore` here; `deferred-work.md`.

**Acceptance Criteria:**
- Given the matrix rows, when the tests run, then each behaves as stated.
- Given `gradlew integrationTest` in `NekotineCore` and in Vi6, 3 runs in a row, then all green each time.

## Implementation Notes

- A straight move may only enter an edge cell heading toward a free face (the face ahead too, not just the entry face): in the Vi6 run a thief entered an open-trapdoor cell heading at its leaf, its momentum carried its box onto the 1.0-high leaf, and with step height 1.1 it climbed on top. `AStarSearchTest` pins it.
- Boxes that only partly cover the footprint count as floors (a standing lantern, a flower pot, a bed); boxes outside it are ignored for floor tops (a cauldron's rim).
- On a line, rise heights are taken conservatively over all of a level's columns, so some lines over mixed floors are refused and the walker falls back to path points.
- Wooden-door open-shape faces are covered by unit tests and the existing oak-door course ITs, not by a new doorway IT.
- `Vi6FleeIT.aGuardCatchesAThiefFleeingBehindAWall` fails 3 of 3 full Vi6 runs (green alone): with step height 1.1 rises are walked and the guard hits the thief before the wall at `WALL_FLEE_SPOT` hides it (lost 0 ticks, needs 20); the thief's run is the same tick for tick as without 7.8. Fixed by moving `WALL_FLEE_SPOT` to 168.5 9 151.5 (human decision 2026-12-09), the only one of 57 spots in the guard's sight where it hits the thief after losing sight (11 of 11 probe runs, 41 to 66 lost ticks).

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | VG, BH | Nothing checks the walker passes `body.getStepHeight()` to `find(..., stepHeight)`; `PathWalkerTest.ManualFinder` overrides only the 3/4-arg `find` | medium | patch (VG pre-verified): record step height in `ManualFinder`, assert 1.1 reaches the search |
| 2 | VG | Head clearance at each column's level past a walked rise untested (`riseRoom` has no ceiling) | medium | patch (VG pre-verified): ceiling at the risen level + 2 stops the sprint-jump |
| 3 | VG, BH | `BlockModel.read` untested: material cases, waterlogged non-floor (edge cells), wooden door faces from the open clone | medium | patch (VG pre-verified): `PathFinderIT` cases for a waterlogged open trapdoor/ladder, bamboo, moving piston, scaffolding |
| 4 | BH, ECH | Shapes read at (0,0,0) can touch the world (shulker boxes) | false | `ShulkerBoxBlock` has no `dynamicShape()`, so `getCollisionShape(level, pos)` returns the state's cached shape (built with `EmptyBlockGetter`); only the 7 dynamic blocks read the world, all classified by material |
| 5 | BH, ECH | Bowl blocks (cauldron, composter, hopper): only footprint boxes set the tops, so a cauldron reads as a 0.25 floor with its 1.0 rims ignored; walked into at 0.6, climbed at 1.1 | medium | patch: confirmed in `AbstractCauldronBlock.SHAPE`; a floor's `high` takes every box's top |
| 6 | ECH | Walker `level()` returns level + 1 for a body on a carpet whose box overlaps a thin FLOOR column (end rod) | medium | patch: count only a FLOOR whose low or high top matches the body's height |
| 7 | BH | Jumped same-level rise hinted `WALK` | low | rejected: hints are documented as optional (the walker infers moves from geometry); `STEP_UP` means one level up |
| 8 | BH | Door move needing a jump costs `max(DOOR, STEP_UP)`, cheaper than additive | low | patch: direct correction, door cost plus the jump surcharge |
| 9 | BH | A step-height change mid-walk starts no new search | low | rejected: Vi6 sets it at map-phase start before walks; bots use no step tools; fix adds state |
| 10 | BH | `PathFinderIT` trapdoor test never asserts the path goes through the trapdoor | low | patch: narrow the corridor at the trapdoor so the path must pass it, assert it does |
| 11 | BH | Goal or dead end in an edge cell reachable only from the side (face-ahead rule): a ladder at a corridor's end | medium | defer: ladders are excluded by the intent (Story 7.10) |
| 12 | BH | `AStarPathFinder` Javadoc lists ladders as edge cells and "no ladders" | low | patch: "no ladder climbing" |
| 13 | BH | `PathLine.riseKinds` turns a level with no column into infinities | false | `covered()` then finds no column of that level and refuses the line; a missing middle level already fails the rise-order check |
| 14 | BH | `PathLine` spread and `JUMP_RISE` refusals have no direct test | low | patch: walker test of a trapdoor-next-to-full-block line at 0.6 and of a rise above `JUMP_RISE` |
| 15 | BH | Any box in a head block blocks the cell even above 1.8 (top trapdoor) | low | rejected: conservative, rare, fix adds branches |
| 16 | BH | Walker's `Clearance.read` has no shape cache | low | rejected: a few reads per tick; no measured cost |
| 17 | BH | Body half-width encoded twice (`PathWalker.BODY_HALF_WIDTH`, `BlockModel.FOOT_*`) | low | rejected: no caller diverges today |
| 18 | BH | `aStepWithinTheStepHeightCostsAWalk` hardcodes 8 + 1 | low | rejected: cosmetic |
| 19 | BH | New abstract `Body.getStepHeight()` breaks external implementers | low | rejected: nothing is published, all implementers are in these repos |
| 20 | BH | Spec untracked, pond entry not listed | false | the spec is committed with the story; the pond entry is in its Code Map |
| 21 | ECH | Walker reads raw blocks for step jumps, ignoring the rule's passage overrides | low | rejected: Vi6 overrides gates and forbidden areas, never a partial floor under a point; fix threads the rule through |
| 22 | ECH | Same-level gap jump from a slab onto a full block refused | low | rejected: the approved design (`low(landing) <= high(take-off)`) |
| 23 | ECH | NaN step height from a custom `Body` | false | the 5-arg `find` throws `IllegalArgumentException`; no `Body` here returns NaN |
| 24 | ECH | `MeleeControllerIT.CountingFinder` forwards only the 4-arg `find`, so wrapped searches use 0.6 | low | patch: forward the 5-arg overload (no behaviour change at the test host's vanilla 0.6) |

## Design Notes

Floors: `low`/`high` are the lowest and highest box tops among boxes meeting the footprint `(0.2, 0.8)²` (stairs 0.5/1, slab 0.5/0.5, closed bottom trapdoor 0.1875). Any box above 1 → BLOCKED. Boxes outside the footprint only → EDGE, `faces` = each face whose band (from the face to the footprint, the other axis within `(0.2, 0.8)`) a box meets. A move from level `y` to `ny`: `rise = (ny - y) + low(target floor) - high(source floor)`, `inner = high - low` of the target floor. Walked if `rise ≤ step` and `inner ≤ step` (walk cost, also for a level-up step); else jumped if `rise ≤ JUMP_RISE` (1.2) with source `y+2` crossable (`STEP_UP_COST`); else no move. A gap jump needs `low(landing) ≤ high(take-off)`. Doors: `Cell.DOOR` stays a kind of its own (door cost, hint, no diagonal) but carries `faces` like an edge cell; a wooden door's are those of its state with `open=true` (`BlockData#clone`, `Openable#setOpen`), an iron door (tagged `DOORS`, not `WOODEN_DOORS`) is a plain EDGE cell from its current shape. Shapes are read through `getCollisionShape(new Location(world, x, y, z))`: for non-dynamic states Paper returns the state's cached shape without touching the world.

## Verification

**Commands:**
- In `NekotineCore/`: `gradlew.bat build`, then `gradlew.bat integrationTest` 3 times -- expected: green each time
- In Vi6: `gradlew.bat`, `gradlew.bat build`, then `gradlew.bat cleanIntegrationTest integrationTest` 3 times -- expected: green each time
