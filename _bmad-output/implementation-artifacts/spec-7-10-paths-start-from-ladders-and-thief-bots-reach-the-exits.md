---
title: 'Story 7.10: Paths start from ladders, and thief bots reach the exits'
type: 'feature'
created: '2026-12-12'
status: 'in-progress'
route: 'dispatch'
review_loop_iteration: 1
baseline_commit: '3eb0e440edd9922dd355186e58f6acd1c7cf1f71'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A body on a ladder or vine more than `MAX_DROP` (3) blocks above a floor has no standable start, so A* returns a 1-point partial path and the walker goes STUCK. That happens to a thief that ends a failed exit walk pressed into Camion's vines. And a walker that steps off a ladder falls, or climbs it by pressing into the leaf.

**Approach:** A* settles a start or goal whose feet block is climbable (`Tag.CLIMBABLE`, passable) down the climbable column to the first block with a solid floor below, then applies the usual ≤ `MAX_DROP` drop from there. The walker releases its keys while the body is off the ground, in a climbable feet block, and above a path point (the cursor or the one before it) in its own column, and has not touched the ground since the walk started, so the body slides down the ladder before walking. Decision (2026-12-12, review pass 1): slide until landing — once the body has been on the ground in a walk, the rule never fires again in that walk, so a jump that rises through a ladder or vine never releases the keys. Rerun the Story 5.6 exit probe (`Vi6StealIT`) and record the exits.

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
| Jump through a ladder | Body landed earlier in this walk, rises off the ground into a ladder block above a path point in its column | Drives as before: forward and jump held |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/.../navigation/astar/CellGrid.java` -- adds `default boolean climbable(x,y,z)`, false by default.
- `.../astar/SnapshotView.java` -- `climbable` returns `Tag.CLIMBABLE.isTagged(data.getMaterial())`, false where the data is null. Keep `Tag` out of `BlockModel.read`, because unit tests run with no server.
- `.../astar/AStarSearch.java` -- `settle` (line 322): before the existing logic, while `climbable` and `cell(..).passable()` at y and `cell(y-1) != SOLID`, step y down, then fall through to the existing checks. It ends where the column stops: blocks outside the snapshot read as BLOCKED and not climbable. `PassageGrid` (~1000+) delegates `climbable`, false where the rule's passage overrides the block. Walking-model Javadoc (line 85, "a start or goal ...") describes the new settle — a ladder reads `EDGE`, a vine `OPEN`, so do not call climbable cells edge cells; same for `search` (284).
- `.../astar/AStarPathFinder.java` -- Javadoc (lines 35-57): starts on ladders. The snapshot reaches `max(margin, 4)` below the lower end, so a ladder taller than that stays partial.
- `.../navigation/PathWalker.java` -- `Clearance` (line 305) gains `default boolean climbable(World,x,y,z)` false. `WORLD_CLEARANCE` uses `Tag.CLIMBABLE`, chunk loaded. In `tick` after the stall bookkeeping, before `drive` (~677): if descending, `writeMovement(null, false, false, false, false)` and skip `drive` and `openDoor`. Descending means: the walk has not landed yet, not on the ground, feet block climbable, and point j in {cursor-1, cursor}, j ≥ 0, shares the body's block column with `ys[j] < level`. Landed: a new `boolean landed` field, set false where a walk starts (in `follow` when the status was not WALKING, and in `walkTo`'s `fresh` branch, ~582), set true on any tick the body is on the ground, before the descent check. Class Javadoc (line 46): "never ... climbs" now adds "slides down a ladder it starts a walk on, until it first lands".
- Tests: `core/src/test/.../astar/AStarSearchTest` (`Grid` fake at line 70: add climbable cells), `PathWalkerTest` (`clearance` fake at line 318, `FakeBody.onGround`): compare exact movements (`NEUTRAL`, `walking(...)`), never `contains`. Cases: the slide at cursor 0; the slide with the cursor advanced past point 0 (cursor-1); Not above (climbable at the cursor's level, and a climbable block off the path's column, both drive); Jump through a ladder (landed, then airborne in a climbable block above point j, drives). `bots-test-host/.../PathWalkerIT` uses the `sneakWalk` structure helpers (lines 1350-1415) as its template; the slide ITs assert the walk's first recorded feet are above `FEET_Y + 1` and that `forwardHeld` was false on every tick before the bot first landed, so the walk must start while the body is still up the column (follow a path found from the spawn point in the same main-thread step as the spawn, or another way that starts the walk before it lands). Add the Story 7.10 tests to both IT class headers' per-story lists. Leave `sneakHeightGapsArePathedWithSneakHints`'s comment on its own line (pass 1 moved it by accident). `PathFinderIT` covers a real `SnapshotView` on a ladder.
- `src/integrationTest/.../it/Vi6StealIT.java` -- case (a): log the artefact, the exit left by and the exits tried. Assert that it left through the first exit it picked (`history.size() == 1`). Seed the roam with `vi6Bots().seedRandom(...)` before the brain runs, as `Vi6ChaseIT` and `Vi6FleeIT` do, and log the ticks from may-leave to left so the timeout's headroom is recorded. Lower `LEAVE_TIMEOUT_TICKS` from 3600 to 1200 and fix its Javadoc (it now cites partial paths).
- `Vi6ExitProbeIT.java` -- a temporary investigation probe. Delete it; never commit it.
- `deferred-work.md` -- delete the Story 5.6 partial-path entry (~129). Keep the Story 7.2 Jardin-pond entry (no run reaches Jardin), annotated that Story 7.10 did not recheck it. The climbing / parkour entry for Camion, Jardin and Secretariat is already written (2026-12-12, end of file): do not add another. Annotate the Story 7.8 edge-cell entry (~188): 7.10 kept it deferred.

## Tasks & Acceptance

**Execution:**
- [x] `CellGrid.java`, `SnapshotView.java`, `AStarSearch.java`, `AStarPathFinder.java` -- climbable cells, settle, Javadoc.
- [x] `PathWalker.java` -- `Clearance.climbable`, the descent rule, Javadoc.
- [x] `AStarSearchTest`, `PathWalkerTest` -- the matrix rows.
- [x] `PathWalkerIT` -- a 1-wide shaft against a wall with a 6-high ladder (and a vine variant): the bot is spawned in the top ladder block, walks 6 blocks along the floor at FASTEST, and arrives with no STUCK, no `PlayerFailMoveEvent` and its health unchanged. `PathFinderIT` -- a ladder start reaches, and its first point is the ladder's foot.
- [x] `Vi6StealIT.java` -- first-exit assert, exit log, timeout. Delete `Vi6ExitProbeIT.java`.
- [x] Edit `deferred-work.md` as above. Pass-2 changes were initially left uncommitted (the implementer ran under a no-commit instruction); fixed in step-03: NekotineCore `81a911f4d2f8cc1b18b6546b8fd2892722b14186` on `feat/bots-7-10-ladder-starts` (branch off `bot`), gitlink staged, Vi6 commit recorded below.

**Acceptance Criteria:**
- Given the matrix rows, when the tests run, then each behaves as stated.
- Given `Vi6StealIT` with Stories 7.8-7.10, when it runs 3 times, then the thief leaves through the first exit it picks each time, and the exits are recorded in the Implementation Notes.
- Given `gradlew integrationTest` in NekotineCore and in Vi6, run 3 times in a row, then everything is green each time.

## Implementation Notes

Pass-2 notes (re-derived 2026-12-12 after review pass 1; the code builds on the pass-1 commits NekotineCore `3570db8` / Vi6 `88061d5`, whose KEEP rows are unchanged):

- `AStarSearch.settle` walks a climbable, passable column down to the first cell whose floor is solid, then takes the usual ≤ `MAX_DROP` drop from there. Same rule for the start and the goal. A path rule that overrides the cell stops the descent. The class Javadoc now says a ladder reads `Cell#EDGE` and a vine reads open (triage row 7).
- `PassageGrid` gained a `CLIMBABLE` bit, read through `CellGrid.climbable` (`Tag.CLIMBABLE` in `SnapshotView`); the fake grid in `AStarSearchTest` marks cells climbable for the 5 matrix tests.
- `PathWalker`: the `Landed` field renamed `pending` (it holds a search result waiting for the next tick); a new `boolean landed` means the body has stood on the ground since this walk started. It resets false in `follow` when the prior status was not `WALKING` and in `walkTo`'s `fresh` branch, and `tick` sets it true on the first `onGround` tick, before the descent check; `descending` returns false once landed. The walk therefore slides until landing, and a jump rising through a ladder keeps driving (the frozen decision). Class Javadoc: slides down a climbable block it starts a walk on "until it first lands".
- `PathWalkerTest` covers the matrix rows with exact `movement(...)` compares: six new tests — slide at cursor 0 (one-point path), slide above the cursor, slide to cursor-1 below an advanced cursor, drives on a ladder at the cursor's level, drives on a ladder off the path's column, drives mid-jump up through a ladder after landing — plus pass 1's slide test kept and `aBodyInAirNotOnALadderStillDrives` rewritten from `contains` to an exact compare (triage rows 2, 8). 87 tests in the class, green.
- `PathWalkerIT.ladderSlideWalk` (ladder and vine variants) now also asserts the walk's first recorded feet are above `FEET_Y + 1` (it started up the column), the forward key was released on every tick down to the foot-level block, and the bot never stood on the ground above it (triage row 3). Both IT class headers list the Story 7.10 tests (row 23); `sneakHeightGapsArePathedWithSneakHints`'s comment is back on its own line (row 6).
- `Vi6StealIT` seeds the roam with `vi6Bots().seedRandom(1)` before installing the brain (row 19) and logs the may-leave→left ticks in the exit line (row 9). `LEAVE_TIMEOUT_TICKS` 3600 → 1200 with the first-exit assert `history.size() == 1`. Recorded over green runs — artefact `Cargaison`, left via `Hangar`, its first and only pick, in 206, 206, 210 and 221 ticks after it may (start spots `131.5,14.5,101.4` / `131.5,14.1,101.3` / `131.5,14.8,101.6` / `131.5,14.0,103.0`): over 5x headroom inside 1200 on this host.
- `deferred-work.md`: the Story 5.6 partial-path entry stays deleted (settled: seeded runs take the first exit in ~210 ticks); the Story 7.2 Jardin-pond entry is restored, annotated that Story 7.10 did not recheck it — no seeded run crossed the pond (row 5); the 7.8 edge-cell annotation and the climbing/parkour entry stand as written. `Vi6ExitProbeIT.java` was never committed and is absent.
- Verification: NekotineCore `build` green (189 core unit tests), `integrationTest` green 3x (164 tests, 0 failures each). Vi6 `gradlew` and `build` green, `cleanIntegrationTest integrationTest` green 3x on the final tree (153 tests, `Vi6StealIT` 2/2, 0 failures each); the slide ITs and the seeded leave also held over five earlier runs while the assertions were strengthened.
- Pass-2 commits (end of step-03, after orchestrator diff verification): NekotineCore `81a911f4d2f8cc1b18b6546b8fd2892722b14186` on `feat/bots-7-10-ladder-starts` (the five files that changed vs pass-1 `3570db8`; the four KEEP files restored byte-identical), its gitlink staged here, and a Vi6 commit on the same-named branch carrying the code, docs and this spec (its id recorded at the `in-review` update).
## Spec Change Log

- Review pass 1 (2026-12-12), intent_gap (triage row 1): the descent rule released keys on a jump rising through a ladder column. Human decision: slide until landing, written into the frozen Approach with a "Jump through a ladder" matrix row. Code Map amended with the pass-1 patch findings (rows 2, 3, 5-8, 19, 23). Known-bad state avoided: neutral keys mid-jump beside or through a ladder. KEEP: the settle loop and `PassageGrid` `CLIMBABLE` bit, `SnapshotView`/`WORLD_CLEARANCE` tag checks, the five `AStarSearchTest` matrix tests, both `PathFinderIT` ladder tests, the `ladderSlideWalk` structure, the Vi6StealIT log line and first-exit assert, the new climbing deferred entry and the 7.8 annotation.

## Review Triage Log

Review pass 1 (2026-12-12; blind, edge-case, verification-gap layers on Vi6 `3eb0e440..` + NekotineCore `ef95bcd..`).

| # | Layer | Finding | Verdict | Evidence | Route |
|---|---|---|---|---|---|
| 1 | edge-case | `PathWalker.descending` releases the keys mid-jump when the body rises through a climbable block above the cursor or the point before it in its column (a step-up or gap jump taken from a path point at a ladder's foot) | medium | `level` is `floor(y + eps)`, so at a jump's peak (1.25) it is `ys[j] + 1` while the body's centre is still in point j's column; `reached` advances the cursor so j = cursor-1 matches; a 2-high ladder makes `climbable(level)` true and `neutral()` drops forward and jump. The rule is the frozen Approach's own ("above a path point (the cursor or the one before it) in its own column"), which has no way to tell a slide from a jump | intent_gap |
| 2 | verification-gap, blind, edge-case | The "Not above" matrix row and the `cursor - 1` branch have no test; `ys[j] <= level`, a dropped column check, or `j = cursor` only all stay green | medium | Pre-verified gap; `PathWalkerTest` has only the above/cursor-0 case and a non-climbable case | patch (moot: loopback) |
| 3 | verification-gap, edge-case | `PathWalkerIT.ladderSlideWalk` never checks the walker ticked while the body was still up the column; the 10-tick wait plus the async search can outlast the ~34-tick slide, so removing the descent rule may stay green | medium | Pre-verified gap; no assert reads `w.feet` / `forwardHeld` before landing | patch (moot: loopback) |
| 4 | blind, edge-case | `Tag.CLIMBABLE` includes scaffolding, where a neutral body does not slide; the walker would hold neutral until STUCK | maybe-false | Needs: how `BlockModel` reads scaffolding (passable or not) and whether a non-sneaking body inside scaffolding stays off the ground; and whether any Vi6 map has scaffolding. Medium if true | defer |
| 5 | blind | The Story 7.2 Jardin-pond entry (a thief stuck in the pond for good) was deleted, but no run reached Jardin and the new climbing entry covers only the hop, not the trap | low | All three runs left via Hangar; the new entry names "a hop across the pond", not the fall-through trap | patch (moot: loopback) |
| 6 | blind | Comment moved onto `sneakHeightGapsArePathedWithSneakHints`'s signature line, an unrelated reformat | low | Hunk at `PathFinderIT.java:876`; direct correction | patch (moot: loopback) |
| 7 | blind | `AStarSearch` class Javadoc calls a climbable cell "a `Cell#EDGE`"; a vine has no collision box and reads open | low | `BlockModel.read` classifies by collision shape; the loop checks only `passable()`, so code is right and the comment wrong | patch (moot: loopback) |
| 8 | blind | `aBodyInAirNotOnALadderStillDrives` asserts `contains("forward true")` where the class compares exact movements | low | Direct correction to an exact `walking(...)` compare | patch (moot: loopback) |
| 9 | blind, edge-case | `LEAVE_TIMEOUT_TICKS = 1200` against "a little over 1000" observed may flake on a slower host | maybe-false | Leave durations are not logged; async search spans vary with host speed at 1000 TPS. Settle by logging leave ticks over runs on a slower machine. Medium if true | defer |
| 10 | verification-gap | No Vi6-level test starts a thief's search mid-vine (the motivating Camion case) | medium | Pre-verified gap; Camion needs climbing, a non-goal; filed disposition defer | defer |
| 11 | edge-case | The settle drops up to `MAX_DROP` from the cell below the ladder's last block, so a settled start can need a 4-block, damaging fall | false | The settle only picks where the path starts; the body falls the same distance with or without it, and refusing would leave the path partial (the bug this story fixes) | reject |
| 12 | edge-case | A thief that leaves through an exit other than its single goal passes the first-exit assert | low | Possible only if the walk to Hangar crosses another exit area; unlikely and the fix adds a cross-check | reject |
| 13 | blind | `history.size() == 1` depends on the test map's exits | low | The whole IT depends on `test-bundle/`; unlikely to bite and nothing to correct directly | reject |
| 14 | edge-case | The walker IT builds one wall, not the spec's "1-wide shaft" | low | No named harm: the slide and walk are exercised either way; fix adds structure | reject |
| 15 | blind | Spec and `sprint-status.yaml` disagree on status | false | The workflow moves the spec to `in-review` before review and updates sprint-status when the story is presented | reject |
| 16 | blind | NekotineCore gitlink points at an unpushed commit | false | Push and PRs come after review, per AGENTS.md | reject |
| 17 | blind | Implementation Notes' tick ids are unexplained; missing blank line before `## Spec Change Log` | low | Fix edits this build's spec | reject |
| 18 | blind | Story 5.6 entry deleted though Livraison was not rechecked | false | The Design Notes probe ran A* from every artefact to every exit and found Livraison reached from all of them | reject |
| 19 | verification-gap (opencode run) | `Vi6StealIT` never seeds the roam, so the thief's position when it starts leaving, and its first exit pick, vary by run; the first-exit assert and the 1200-tick budget rest on an unseeded draw | medium | Pre-verified gap; `Vi6ChaseIT`, `Vi6FleeIT` and `Vi6BotPreparationIT` call `seedRandom`, `Vi6StealIT` does not; the recorded runs left from two different spots | patch (moot: loopback) |
| 20 | edge-case (opencode run) | Keys come back while the body still falls through the ladder's lowest cell (`ys[j] < level`), not only once on the ground | false | The frozen matrix's "Not above" row says a body at the cursor's level drives as before; the code does what the matrix states | reject |
| 21 | edge-case (opencode run) | Twisting or cave vines make a body with no input rise, so it never slides | false | With no input every climbable lowers a body; only up input climbs | reject |
| 22 | edge-case (opencode run) | A waterlogged ladder reads BLOCKED, so the settle loop stops there | low | Not caused by this change: the cell read the same before, and the loop leaves it as the old settle did | reject |
| 23 | verification-gap (opencode run) | `PathFinderIT` and `PathWalkerIT` class headers list each story's tests but not Story 7.10's | low | Convention drift; direct correction | patch (moot: loopback) |

Row 7 resolved: `BlockModel.ofShape` reads a ladder's thin box as `EDGE` and a vine's empty shape as `OPEN`, so the Javadoc is wrong for vines only. The opencode run's reviewers read a mojibake diff on a weaker model; rows 19-23 are its findings not raised by pass 1's own layers.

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
