---
title: 'Story 7.9: Bots sneak through sneak-height gaps'
type: 'feature'
created: '2026-12-10'
status: 'done'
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
- A sneak move also needs a sneaking body on the higher of the two floors to fit under the lower of the ends' sneak ceilings (it straddles both): a full floor next to a bottom-slab sneak cell under a full block is no move. Neither end's feet may be a door.
- Vi6 `integrationTest`: run 1 had one `Vi6BotRunIT` failure (details lost to `cleanIntegrationTest`); runs 2-6 green in a row, `Vi6SoakIT` included.

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | ECH, VG, BH | A sneak move checks only the target's room, not the higher of the two floors against the lower ceiling: full floor → bottom slab under a full block puts the crouched box (feet +1, top +2.5) into the ceiling; walked step up out of a 1.5-room cell clips it too | high | patch: a move between cells needs `max(high(src floor), high(tgt floor)) + SNEAK_ROOM <= min(ceiling of each sneak cell)`; the `PathFinderIT` `overSlabs` case is such an unfollowable path |
| 2 | VG, BH, ECH | No walker test on the slab-floor sneak gap (full block over bottom slabs) | medium | patch (VG pre-verified): `PathWalkerIT` variant on a bottom-slab corridor with full blocks over part of it |
| 3 | BH, VG | Door → sneak cell allowed, which the frozen Never forbids | medium | patch: also reject a move whose source cell is a `DOOR`; test it |
| 4 | BH | Vi6 run-1 `Vi6BotRunIT` failure unexplained, report wiped | medium | patch: after the fixes, Vi6 ITs rerun 3 times keeping each report: 153 tests green each run, no `Vi6BotRunIT` failure; not reproduced |
| 5 | BH | Livraison annotation asserts its geometry without evidence | low | patch: word the deferred-work annotation neutrally |
| 6 | BH | `PathFinderIT` `indexOf` -1 gives a bare exception; `overSlabs` asserts little | low | patch: assert the index first; rebuilt with #1 |
| 7 | BH | Cells with standing room (top trapdoor, 1.81) become slow forced sneak cells | false | the frozen intent chose this (conservative) |
| 8 | BH | Spec `in-review` vs sprint-status `in-progress` | false | the workflow syncs sprint-status at its end |
| 9 | BH, ECH | Sneak flags read once at `follow`, ignoring later ceilings and rule overrides | low | rejected: A* paths carry hints; a later ceiling stalls into the 7.7 recovery; per-tick reads add state. `WORLD_CLEARANCE` never loads chunks (checks `isChunkLoaded`) |
| 10 | ECH | Plain path point in an unloaded chunk never marked sneak | low | rejected: rare (plain paths, unloaded), fix adds re-reads |
| 11 | ECH | Gap take-off right after a sneak exit: sprint suppressed on the run-up | low | rejected: standing-start take-offs are supported (Story 7.12), geometry rare |
| 12 | ECH | 1/64 rounding may admit room just under 1.5 | false | vanilla shapes are 1/16 multiples, exact in 1/64 |
| 13 | ECH | A start with SOLID head and EDGE/DOOR feet expands normal moves | low | rejected: rare start, fix adds a branch |
| 14 | BH | Untested: pushed back under the ceiling past cursor-2, stall writes sneak false, re-path from a sneak cell | low | rejected: server keeps the crouching pose where standing does not fit; re-path uses the head-FLOOR fallback |

## Design Notes

Room over a floor at level y: body feet at `y - 1 + high(y-1)`, head block bottom at `y + 1 + bottom(y+1)`, so room = `2 + bottom - high`. Top slab over a full floor: 1.5; full block over a bottom slab: 1.5; top trapdoor (bottom 0.8125) over a full floor: 1.8125, still a sneak cell (any box). Sneak moves are straight and walked because a sneaking body backs off edges (`Player#maybeBackOffFromEdge`): a drop out of a sneak cell would never be left. The walker starts sneaking when the cursor reaches the first sneak point, i.e. once the body reached the point before it (~0.7 block before its box meets the ceiling).

## Verification

**Commands:**
- In `NekotineCore/`: `gradlew.bat build`, then `gradlew.bat integrationTest` 3 times -- expected: green each time
- In Vi6: `gradlew.bat`, `gradlew.bat build`, then `gradlew.bat cleanIntegrationTest integrationTest` 3 times -- expected: green each time
