---
title: 'Story 7.10: Paths start from ladders, and thief bots reach the exits'
type: 'feature'
created: '2026-12-12'
status: 'in-progress'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '3eb0e440edd9922dd355186e58f6acd1c7cf1f71'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A body on a ladder or vine more than `MAX_DROP` (3) blocks above a floor has no standable start, so A* returns a 1-point partial path and the walker goes STUCK. That happens to a thief that ends a failed exit walk pressed into Camion's vines. And a walker that steps off a ladder falls, or climbs it by pressing into the leaf.

**Approach:** A* settles a start or goal whose feet block is climbable (`Tag.CLIMBABLE`, passable) down the climbable column to the first block with a solid floor below, then applies the usual ≤ `MAX_DROP` drop from there. The walker releases its keys while the body is off the ground, in a climbable feet block, and above a path point (the cursor or the one before it) in its own column, so the body slides down the ladder before walking. Rerun the Story 5.6 exit probe (`Vi6StealIT`) and record the exits.

## Boundaries & Constraints

**Always:** `core` uses the Paper API only. Real inputs only: releasing keys, never velocity. Time is measured in ticks (NFR10). Each new IT is green 3 runs in a row in `bots-test-host`, and Vi6 `integrationTest` (with `Vi6SoakIT`) is green 3 runs. Walkers still work without hints. The NekotineCore commit goes on a story branch off its `bot`, with its gitlink in the same Vi6 PR to `bot`.

**Never:** No ladder or vine climbing (Camion's exit needs it). No parkour (Jardin and Secretariat need it). No swimming. No goal-in-edge-cell change: the Story 7.8 deferred entry stays open. Walking into a ladder's leaf climbs it, and no Vi6 exit or roam spot is a ladder cell. No change to Vi6 game logic or brains.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Ladder start | Feet in a ladder 5 above a full floor | Path starts on the floor at the ladder's foot; reached |
| Vine start | Feet in a vine 6 above a floor | Same |
| Short column | Ladder ends 2 above the floor, start 3 higher | Settles down the ladder, then drops 2; reached |
| No climbable | Feet in air 5 above a floor | Unchanged: no settle, partial path |
| Goal on ladder | Goal in a ladder 5 up | Settled to the ladder's foot |
| Walker descent | Body off the ground, in a ladder above point 0 in its column | No forward, jump or sneak until on the ground; then walks; ARRIVED, no fall damage |
| Not above | Body on a ladder at or below the cursor's level | Drives as before |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/.../navigation/astar/CellGrid.java` -- adds `default boolean climbable(x,y,z)`, false by default.
- `.../astar/SnapshotView.java` -- `climbable` returns `Tag.CLIMBABLE.isTagged(data.getMaterial())`, false where the data is null. Keep `Tag` out of `BlockModel.read`, because unit tests run with no server.
- `.../astar/AStarSearch.java` -- `settle` (line 322): before the existing logic, while `climbable` and `cell(..).passable()` at y and `cell(y-1) != SOLID`, step y down, then fall through to the existing checks. It ends where the column stops: blocks outside the snapshot read as BLOCKED and not climbable. `PassageGrid` (~1000+) delegates `climbable`, false where the rule's passage overrides the block. Walking-model Javadoc (line 85, "a start or goal ...") describes the new settle; same for `search` (284).
- `.../astar/AStarPathFinder.java` -- Javadoc (lines 35-57): starts on ladders. The snapshot reaches `max(margin, 4)` below the lower end, so a ladder taller than that stays partial.
- `.../navigation/PathWalker.java` -- `Clearance` (line 305) gains `default boolean climbable(World,x,y,z)` false. `WORLD_CLEARANCE` uses `Tag.CLIMBABLE`, chunk loaded. In `tick` after the stall bookkeeping, before `drive` (~677): if descending, `writeMovement(null, false, false, false, false)` and skip `drive` and `openDoor`. Descending means: not on the ground, feet block climbable, and point j in {cursor-1, cursor}, j ≥ 0, shares the body's block column with `ys[j] < level`. Class Javadoc (line 46): "never ... climbs" now adds "slides down a ladder it starts on".
- Tests: `core/src/test/.../astar/AStarSearchTest` (`Grid` fake at line 70: add climbable cells), `PathWalkerTest` (`clearance` fake at line 318, `FakeBody.onGround`). `bots-test-host/.../PathWalkerIT` uses the `sneakWalk` structure helpers (lines 1350-1415) as its template. `PathFinderIT` covers a real `SnapshotView` on a ladder.
- `src/integrationTest/.../it/Vi6StealIT.java` -- case (a): log the artefact, the exit left by and the exits tried. Assert that it left through the first exit it picked (`history.size() == 1`). Lower `LEAVE_TIMEOUT_TICKS` from 3600 to 1200 and fix its Javadoc (it now cites partial paths).
- `Vi6ExitProbeIT.java` -- a temporary investigation probe. Delete it; never commit it.
- `deferred-work.md` -- delete the Story 5.6 partial-path entry (~129) and the Story 7.2 Jardin-pond entry (~159). The climbing / parkour entry for Camion, Jardin and Secretariat is already written (2026-12-12, end of file): do not add another. Annotate the Story 7.8 edge-cell entry (~188): 7.10 kept it deferred.

## Tasks & Acceptance

**Execution:**
- [x] `CellGrid.java`, `SnapshotView.java`, `AStarSearch.java`, `AStarPathFinder.java` -- climbable cells, settle, Javadoc.
- [x] `PathWalker.java` -- `Clearance.climbable`, the descent rule, Javadoc.
- [x] `AStarSearchTest`, `PathWalkerTest` -- the matrix rows.
- [x] `PathWalkerIT` -- a 1-wide shaft against a wall with a 6-high ladder (and a vine variant): the bot is spawned in the top ladder block, walks 6 blocks along the floor at FASTEST, and arrives with no STUCK, no `PlayerFailMoveEvent` and its health unchanged. `PathFinderIT` -- a ladder start reaches, and its first point is the ladder's foot.
- [x] `Vi6StealIT.java` -- first-exit assert, exit log, timeout. Delete `Vi6ExitProbeIT.java`.
- [x] NekotineCore commit, then `git add NekotineCore`. Edit `deferred-work.md` as above.

**Acceptance Criteria:**
- Given the matrix rows, when the tests run, then each behaves as stated.
- Given `Vi6StealIT` with Stories 7.8-7.10, when it runs 3 times, then the thief leaves through the first exit it picks each time, and the exits are recorded in the Implementation Notes.
- Given `gradlew integrationTest` in NekotineCore and in Vi6, run 3 times in a row, then everything is green each time.

## Implementation Notes

- `AStarSearch.settle` now walks a climbable, passable column down to the first cell whose floor is solid, then takes the usual ≤ `MAX_DROP` drop from there. Same rule for the start and the goal. A path rule that overrides the cell stops the descent (a ladder under a `NO_*` rule is not climbed down).
- `PassageGrid` gained a `CLIMBABLE` bit, read through `CellGrid.climbable` (`Tag.CLIMBABLE` in `SnapshotView`); the fake grid in `AStarSearchTest` marks cells climbable for the 5 new matrix tests.
- `PathWalker` releases its keys (via `neutral()`) while the body is off the ground inside a climbable block whose column has a lower path point below the cursor, so a bot spawned on a ladder slides down instead of climbing the leaf or falling. `Clearance.climbable` added for it, same tag check.
- New ITs: `PathFinderIT.aStartOnALadderIsSettledToItsFoot`, `aGoalOnALadderIsSettledToItsFoot`; `PathWalkerIT.theBotSlidesDownALadderItStartsOn`, `theBotSlidesDownVinesItStartsOn`. Both walker ITs assert WALKING -> ARRIVED, goal within 0.5, unchanged health (20.0 -> 20.0: the slide takes no fall damage) and no `PlayerFailMoveEvent`.
- `Vi6StealIT` exits recorded over the 3 green runs (artefact, exit, first pick each time):
  - run 1: `Cargaison`, left via `Hangar`, exits tried `[26827: to 107.5,9.0,99.5 from 131.5,14.0,104.3]`
  - run 2: `Cargaison`, left via `Hangar`, exits tried `[26813: to 107.5,9.0,99.5 from 119.4,12.0,102.3]`
  - run 3: `Cargaison`, left via `Hangar`, exits tried `[26834: to 107.5,9.0,99.5 from 131.5,14.0,104.3]`
  `LEAVE_TIMEOUT_TICKS` lowered 3600 -> 1200 with the first-exit assert; all three runs left well inside it.
- Verification: NekotineCore `build` green, `bots-test-host` `integrationTest` 3x green (164 tests, 0 failures each). Vi6 `gradlew`, `build` green, `cleanIntegrationTest integrationTest` 3x green (153 tests, 0 failures each).
## Spec Change Log

## Review Triage Log

## Design Notes

A probe (A* at FASTEST, `thiefInside(map, true)`, every artefact spot ↔ every exit spot on the test map, after 7.8/7.9) found:

- Hangar and Livraison are reached from every artefact.
- Camion's spot is on a wall top that only vines at x 103-104, y 14-15 reach.
- Jardin needs a crossing of the pond past open trapdoor leaves (z 101).
- Secretariat needs a 2-block climb onto mycelium past open trapdoor leaves.

A thief that fails Camion stalls pressing into its vines, so its next search starts mid-vine. `Vi6StealIT` (a) left through Hangar, its first pick, in 3 of 3 pre-change runs. Vanilla: a body in a climbable block with no input slides down at 0.15 blocks per tick, and its fall distance resets on the climbable. Pressing into the leaf climbs it, so the walker releases its keys.

## Verification

**Commands:**
- In `NekotineCore/`: `gradlew.bat build`, then `gradlew.bat integrationTest` 3 times -- expected: green each time
- In Vi6: `gradlew.bat`, `gradlew.bat build`, then `gradlew.bat cleanIntegrationTest integrationTest` 3 times -- expected: green each time
