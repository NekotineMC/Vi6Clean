---
title: 'Story 7.12: Gap jumps hold up on a server: lower landings, standing starts and turns'
type: 'chore'
created: '2026-12-06'
status: 'done'
baseline_commit: 'a14587eaf45e9b8df6d96c63be061e58e9ca6008'
nekotinecore_baseline_commit: 'c0b7246c9e9e8d17477b23e6752acc7a92c81ffa'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Story 7.4's gap jumps onto a lower landing were tested only on a grid and a fake body, and every walker IT gives the bot an 8-block straight run-up, so a wide jump from a standing start or right after a 90° turn may fall short (deferred, maybe-false).

**Approach:** Add bots-test-host ITs only: lower-landing lanes in `PathFinderIT` and `PathWalkerIT`, and walks that start on the take-off or turn onto it. No library change. If a run-up case falls short, record it and stop for the human; its fix is a separate story.

## Boundaries & Constraints

**Always:** Tests in `bots-test-host` with purpose-built structures; game time in ticks, results independent of how long async searches take; no `PlayerFailMoveEvent`, no STUCK, feet never below the landing level. Keep the 7.4 decision: a search offers only moves usable at its pace. Deterministic on 3 consecutive `integrationTest --rerun-tasks` runs; Vi6 soak stays green. Closed deferred entries are deleted from `deferred-work.md` in the Vi6 story commit.

**Never:** No change to `AStarSearch`, `PathWalker` or any `core`/`bots` main code. No `@Disabled` test or loosened assertion to get green; a failing run-up case halts implementation for the human. No Vi6 code change (the Vi6 PR carries the gitlink and planning files only).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Lower landing | gap 1-3 blocks, landing 1-3 levels down, FASTEST | One `GAP_JUMP`, its point on the lower landing, from the take-off edge; bot lands at the landing level |
| Lower, walk pace | 1-block gap, 1 level down, WALK | Same, no sprint needed |
| Standing start | bot spawned still on the take-off; 3-block flat, 2-block up gap; FASTEST | Bot clears the gap |
| Turn onto take-off | 1-wide approach row along +X, gap along +Z; 3 flat, 2 up; FASTEST | Path turns at the take-off; bot clears the gap |
| Falls short | any run-up case lands below the landing level | Implementation stops: record tick, positions, gap; human decides |

</frozen-after-approval>

## Code Map

- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathFinderIT.java` -- `gapLane(structure, gap, up)` (line ~492): lane dx -1..1, take-off floor `FLOOR_Y` dz -10..-1, gap dz 0..gap-1, landing dz gap..10. Generalise to a landing level offset (rise -3..+1), keep the `up` overload for callers. `gapsAreJumpedAndHintedUpToTheirWidestAtTheFastestPace` is the hint-assert model (take-off at `cz - 1`, landing at `cz + gap`); `findAt`, `moves`, `points` reuse.
- `.../PathWalkerIT.java` -- `gapWalk(build, startDz, goalY, goalDz, searchPace, walkPace, hungry)` (~854) spawns at dx 0 only and records `lowestFeet` relative to `FEET_Y`; extend for a start dx and a lowest-allowed level (the landing's). `assertGapCleared` (~916) checks phases `[WALKING, ARRIVED]`, lowest feet, goal distance, end y. `spawn` puts the bot at the block centre, yaw 0 (facing +Z) and waits 10 ticks.
- `.../BotMovementIT.java` -- `Structure.fill`, `RADIUS = 10`, `FLOOR_Y = 199`; `clear()` removes only placed blocks, so lower floors down to `FLOOR_Y - 3` are cleaned up.
- `NekotineCore/core/.../navigation/astar/AStarSearch.java` -- read only: `MAX_DROP = 3`; a lower gap jump needs no `SOLID` floor at the landing level in the gap columns. `PathWalker.GAP_TAKEOFF = 0.3` -- read only.
- `_bmad-output/implementation-artifacts/deferred-work.md` -- the two Story 7.4 entries this story names.

## Tasks & Acceptance

**Execution:**
- [x] `PathFinderIT.java` -- level-offset `gapLane`; a test that for gaps 1-3 and landings 1-3 levels down at FASTEST the path has exactly one `GAP_JUMP`, from `(x, FEET_Y, cz - 1)` onto `(x, FEET_Y - drop, cz + gap)`; and a 1-block gap 1 down at WALK the same. A `turnLane(structure, gap, up)` builder: 1-wide approach row at dz -1 from dx -8 to 0, landing dx -1..1 from dz gap to 10 (one level up if `up`); a test that its FASTEST path's take-off comes from the -X side (the point before it has the same z, x one less).
- [x] `PathWalkerIT.java` -- generalise `gapWalk`/`assertGapCleared` (start dx, lowest-allowed level); tests: the 9 lower landings at FASTEST plus the walk-pace one; standing start on the take-off (dz -1) for the 3-block flat and 2-block up gaps; turn lanes for the same two gaps starting at dx -8.
- [x] `_bmad-output/implementation-artifacts/deferred-work.md` -- delete the lower-landing entry; delete the run-up entry if the run-up tests pass, else leave it for the human's call.
- [x] Vi6 gitlink -- NekotineCore commit on `feat/bots-7-12-gap-jumps-on-a-server`, then `git add NekotineCore` on the Vi6 branch of the same name.

**Acceptance Criteria:**
- Given the lower-landing lanes, when a bot walks each at FASTEST (and the 1-block, 1-down lane at WALK), then it ends on the landing with phases `[WALKING, ARRIVED]`, feet never below the landing level, and no `PlayerFailMoveEvent`.
- Given a bot standing still on the take-off, or turning onto it from a 1-wide row, when it walks a 3-block flat or 2-block up gap at FASTEST, then it clears the gap the same way.
- Given these ITs and the Vi6 soak, when run 3 times in a row, then every run is green.

## Design Notes

A standing start leaves the bot `GAP_TAKEOFF` (0.3 block) of acceleration before it jumps; the 7.3 sprint-jump figure (about 3.85 blocks per 12-tick jump) assumes full speed, so the 3-block flat gap (4 blocks to cover) is the case most likely to fail. A turn starts the new axis from near zero speed on it, much like a standing start.

## Verification

**Commands:**
- `cd NekotineCore && gradlew.bat build` -- expected: green
- `cd NekotineCore && gradlew.bat integrationTest --rerun-tasks` 3 times -- expected: green each time
- `gradlew.bat`, then `gradlew.bat build` and `gradlew.bat integrationTest` in Vi6Clean -- expected: green, soak included

## Implementation Notes

- No run-up case fell short: the standing-start and turn walks of the 3-block flat and 2-block up gaps arrive with feet never below the landing level, so the run-up deferred entry is closed along with the lower-landing one.
- `assertGapCleared` takes the lowest allowed level as the lower of the take-off's and the goal's (the landing's for a lower landing), so existing callers keep their check.
- In the turn lane, A* may take off from dx -1 or 0 (both reach the 3-wide landing); the test asserts only that the point before the take-off is one block -X of it.
- Verification: NekotineCore `build` green; `integrationTest --rerun-tasks` 7 runs, 6 green in a row; the one failure was `BotMovementIT.sneakSlowsAndSprintSpeedsWalking` (a file this story does not touch, no library change), not seen again.
- The gate's first `integrationTest` run failed `BotMovementIT.sneakSlowsAndSprintSpeedsWalking` (pre-existing since the 1000-TPS switch, `20c6729`): it read positions from the test thread around `awaitTicks(15)`, so each window lasted 15 ticks plus a wall-clock dependent number of round-trip ticks (walking 3.63 blocks "in 15 ticks" is above walking top speed). Human decision 2026-12-07: fix it here. `forwardDistance` now reads the start, presses the keys and reads the end exactly 15 ticks later on the main thread (NekotineCore `7a94278`, test only); 5 isolated runs green.

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | BH, ECH, VG | `sprint-status.yaml` sets the story `in-progress` while the spec is `in-review` | low | patch: story set to `review`, as the file's workflow notes say |
| 2 | BH, ECH, VG | `last_updated` changed format (`MM-DD-YYYY HH:mm` to ISO, no time) | low | patch: restored to the file's format |
| 3 | BH | `assertGapCleared` says "below the landing level" for flat and up gaps, whose bound is the take-off level | low | patch: message names the lowest allowed level |
| 4 | BH | One NekotineCore IT run in 7 failed in `BotMovementIT.sneakSlowsAndSprintSpeedsWalking`, not recorded | medium | pre-existing; fixed in this story (human decision 2026-12-07): it failed again in the gate with sprint 4.15 vs walk 3.63 blocks (ratio 1.145 < 1.15), the windows spanning 15 ticks plus test-thread round trips at 1000 TPS; see Implementation Notes |
| 5 | BH | A bot standing already past `GAP_TAKEOFF` (after a halt or replan next to the edge) jumps from zero speed; untested | maybe-false (medium) | defer: the standing start spawns at the take-off centre (0.2 block to the jump); settle with a start at take-off + 0.35 |
| 6 | BH | Design Note says 0.3 block of acceleration; a centred spawn gives about 0.2 | low | rejected: the fix edits this spec |
| 7 | BH | Vi6 verification result not recorded in Implementation Notes | low | rejected: the fix edits this spec; recorded at presentation |
| 8 | BH | `get(jump - 1)`/`get(jump - 2)` can throw instead of failing with the path | low | rejected: every caller starts at least 2 points before the take-off; a guard adds code |
| 9 | BH, ECH | The walker turn test never checks the path turns at the take-off | false | the only floor reaching the take-off is the 1-wide row along +X, so any path turns there; `PathFinderIT` pins the same search |
| 10 | BH | Turns from +X and onto lower landings untested | low | rejected: not in the deferred entry; adds tests |
| 11 | BH, ECH | `gapLane(..., rise)` accepts a rise outside -3..1 | low | rejected: private test helper, misuse fails loudly as "not jumped"; a guard adds code |
| 12 | BH | 7-argument `gapWalk` overload lost its Javadoc | low | rejected: a one-line delegate to the documented overload |
| 13 | BH | Review diff headers mix repository prefixes | false | an artefact of staging two repositories' diffs into one review file; not applied anywhere |

## Verification Result

- NekotineCore (`7a94278`): `gradlew build` green; `gradlew integrationTest --rerun-tasks` green 3 times in a row (143 tests each).
- Vi6Clean: bare `gradlew`, `gradlew build` and `gradlew integrationTest` green (147 tests, `Vi6SoakIT` 3 of 3).
