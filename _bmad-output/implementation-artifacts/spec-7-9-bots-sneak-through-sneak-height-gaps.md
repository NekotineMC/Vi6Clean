---
title: 'Story 7.9: Bots sneak through sneak-height gaps'
type: 'feature'
created: '2026-12-10'
status: 'in-progress'
baseline_commit: '1ae0e33507679d8e158a09dd705f08abd23d2fd1'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A* needs both blocks above a floor passable, so a gap only a sneaking player fits under (a top slab 1.5 blocks up, a full block over a slab floor: Livraison exit on solar_industries) has no path, and the walker never sneaks.

**Approach:** A* gains sneak cells: a floor, open feet, and a head block whose lowest collision box leaves the body 1.5 blocks or more over the floor's high top. Sneak cells are entered and left only by straight, walked (no jump) moves on the same level, hinted with a new `PathMove.SNEAK` and costed at sneaking speed. The walker sneaks from before the first sneak point until its box has left the last one, never sprinting or jumping meanwhile.

## Boundaries & Constraints

**Always:** `core` Paper-API only; real inputs only (the sneak key), no velocity; ticks, never wall clock (NFR10): each new IT green 3 runs in a row in `bots-test-host`, Vi6 `integrationTest` (with `Vi6SoakIT`) green 3 runs. Walkers still work without hints: the walker also sneaks for a point whose head block reads `FLOOR`. Lines (`PathLine`) and sprint-jump stretches never pass a sneak point. NekotineCore ships with its gitlink in the same Vi6 PR, which targets `bot`. Any head block with a box counts as a sneak cell when the room is ≥ 1.5, even if a standing body would fit (conservative).

**Never:** No ladders, swimming, parkour (Story 7.10, non-goals). No diagonal, drop, step-up of a level, gap jump or door into or out of a sneak cell. No sneak resync in `BotBody` (deferred-work entry from Story 1.6, stays deferred: nothing in Vi6 clears sneaking). No `ClientTrackModule` fix. The Story 5.6 exit-probe entry (Livraison) stays open: Story 7.10 reruns that probe. No Vi6 game-logic change.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Slab ceiling | Full floor, top slab in the head block over a 3-block run of a 1-wide corridor | Path crosses it; each point inside has `PathMove.SNEAK`; bot ARRIVED, no STUCK, no `PlayerFailMoveEvent`, ≥1 sneak toggle, standing (not sneaking) at the goal |
| Slab floor under full block | Bottom-slab floor, full block in the head block | Sneak cell (room 1.5) |
| Too low | Full floor, head-block box bottom 0.4 (room 1.4) | No path through |
| Sneak exits | Sneak cell with a drop, a step up, a gap or a diagonal neighbour | Only straight same-level walked moves leave it |
| Walker keys | Hinted path, FASTEST pace | Sneak held from when the cursor is the first sneak point until the box leaves the last; sprint and jump released while sneak is held |
| Plain path | Same corridor, `PathResult` with no hints | Walker sneaks from the head-block geometry; ARRIVED |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/.../navigation/PathMove.java` -- add `SNEAK` (a straight walk on one level, within step height, into or inside a block only a sneaking body fits under). Vi6 only compares with `GAP_JUMP` (`Vi6NodeBudgetIT:192`).
- `.../astar/BlockModel.java` -- `Reading` gains `bottom` (lowest box bottom of a `FLOOR`, whole block, degenerate boxes skipped; 0 otherwise) with a 4-arg constructor kept (19 `new Reading(` call sites); `ofShape` computes it; public constant `SNEAK_ROOM` 1.5.
- `.../astar/CellGrid.java`, `SnapshotView.java` -- `default double bottom(x,y,z)` 0; snapshot delegates to its cached reading.
- `.../astar/AStarSearch.java` -- `PassageGrid` packs `bottom` at bits 21-27 (FLOOR override → 0). `sneakable(x,y,z)`: floor SOLID, feet `OPEN`, head SOLID, `2 + bottom(head) - high(floor) >= 1.5 - EPSILON`. In `expand`: a sneak current node only takes straight moves to a standable or sneakable same-level neighbour whose feet are not `DOOR`, rise WALKED and ≥ `-step`, `crosses(..., y, y + 1)`, then returns (no gaps, diagonals, drops, step-ups). From a standing node, a straight neighbour that is sneakable gets the same check. Every such move: `PathMove.SNEAK` if the target is sneakable, else `WALK`; cost `WALK_COST / SNEAK_SPEED` (0.3), not scaled by pace. Start/goal `settle` unchanged (feet passable, floor SOLID).
- `.../astar/AStarPathFinder.java`, `PathFinder.java` -- Javadoc walking model: sneak cells.
- `.../navigation/PathWalker.java` -- `Track` gains `boolean[] sneaks` (hint `SNEAK` from a `HintedPathResult`, or the point's head block reads `FLOOR`). `drive`: sneak when `sneaks[cursor]` or the body's box overlaps a sneak point in `cursor-2..cursor` at its level; then `Movement.WALK`, jump false. `writeMovement` takes `sneak`. `sprintJumps`: a sneak point ends the stretch (as a door). `lookAhead`: no line toward or past a sneak point (as `hasDoor`). Class Javadoc ("never sneaks", Paths).
- Tests: `core/src/test/.../astar/BlockModelTest`, `AStarSearchTest` (`Grid` fake needs `bottom`), `PathWalkerTest` (`FakeBody` records sneak; `clearance` fake); `bots-test-host/.../PathWalkerIT` (shape-course helper near line 1200-1330 as template; count `PlayerToggleSneakEvent`), `PathFinderIT` (hints).
- `deferred-work.md` -- annotate the Story 5.6 exit entry (~131): sneak-height gaps now pathed, recheck with 7.10.

## Tasks & Acceptance

**Execution:**
- [x] `PathMove.java`, `BlockModel.java`, `CellGrid.java`, `SnapshotView.java` -- sneak hint and ceiling bottom.
- [x] `AStarSearch.java`, `AStarPathFinder.java`, `PathFinder.java` -- sneak cells, moves, cost, Javadoc.
- [x] `PathWalker.java` -- sneak keys, no sprint/jump while sneaking, stretches and lines stop at sneak points.
- [x] `BlockModelTest`, `AStarSearchTest`, `PathWalkerTest` -- matrix rows at unit level.
- [x] `PathWalkerIT` -- slab-ceiling corridor, hinted (A*, FASTEST) and plain; `PathFinderIT` -- hints inside the gap.
- [x] NekotineCore commit on a story branch off its `bot` (PR to `bot`); `git add NekotineCore` here; `deferred-work.md`.

**Acceptance Criteria:**
- Given the matrix rows, when the tests run, then each behaves as stated.
- Given `gradlew integrationTest` in `NekotineCore` and in Vi6, 3 runs in a row, then all green each time.

## Implementation Notes

- Test corridors are closed at both ends: open, the cheaper path at sprint pace goes round the slab ceiling (4 sneak moves cost about 13.3 walk units).
- A move out of a door cell into a sneak cell is allowed (only the target's feet are checked for a door, as the Code Map says); a move from a sneak cell into a door is not.
- Vi6 `integrationTest`: run 1 had one `Vi6BotRunIT` failure (details lost to `cleanIntegrationTest`); runs 2-6 green in a row, `Vi6SoakIT` included.

## Spec Change Log

## Review Triage Log

## Design Notes

Room over a floor at level y: body feet at `y - 1 + high(y-1)`, head block bottom at `y + 1 + bottom(y+1)`, so room = `2 + bottom - high`. Top slab over a full floor: 1.5; full block over a bottom slab: 1.5; top trapdoor (bottom 0.8125) over a full floor: 1.8125, still a sneak cell (any box). Sneak moves are straight and walked because a sneaking body backs off edges (`Player#maybeBackOffFromEdge`): a drop out of a sneak cell would never be left. The walker starts sneaking when the cursor reaches the first sneak point, i.e. once the body reached the point before it (~0.7 block before its box meets the ceiling).

## Verification

**Commands:**
- In `NekotineCore/`: `gradlew.bat build`, then `gradlew.bat integrationTest` 3 times -- expected: green each time
- In Vi6: `gradlew.bat`, `gradlew.bat build`, then `gradlew.bat cleanIntegrationTest integrationTest` 3 times -- expected: green each time
