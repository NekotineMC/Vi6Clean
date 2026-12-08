---
title: 'Story 7.7: Stuck bots recover'
type: 'feature'
created: '2026-12-08'
status: 'done'
baseline_commit: '0bb841c1be8588e303b42fdc0e7e64bf682ff086'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A guard bot can stand still for the rest of a chase: `MeleeController` retries a stuck walker only while the target is out of reach, so a guard within reach of a thief it cannot see (behind a crate) never re-searches; a searching guard walks to the raw last seen point, which may be mid-air; and a guard that sees a thief it cannot reach stays stuck at its partial path's end, as `lostTicks` resets every tick in sight. No test covers a guard walking through an active forcefield.

**Approach:** `MeleeController` retries while the body cannot hit (out of reach or out of sight). `ChaseBrain` snaps its search goal to the standable block below the last seen point, and drops a target it sees but stays stuck on for `UNREACHABLE_TICKS`, ignoring that thief for `IGNORE_TICKS` while it roams. A Vi6 IT proves a guard walks through a field placed with `ForcefieldHandler#placeField`.

## Boundaries & Constraints

**Always:** Real inputs only (NFR1); `core` stays Paper-API only. Ticks, never wall clock (NFR10): each new test green 3 runs in a row, `Vi6SoakIT` stays green. `lastSeen()` keeps returning the raw point; only the search walk's goal is snapped. The unreachable count needs the target in sight: out-of-sight losses stay on `LOSE_TICKS`. NekotineCore changes ship with their gitlink commit in the same Vi6 PR, which targets `bot`.

**Never:** No A* or walker change (collision shapes, partial exit paths and the Hangar crate are Stories 7.8-7.11). No target switching while fighting or searching (epic non-goal). No change to `ForcefieldHandler` unless the forcefield IT fails, then only to open the field for a guard bot as it does for a human guard. No Vi6 game-logic file special-cases bots.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Stuck, target behind a wall in reach | Walker STUCK, target within reach, no line of sight | Restarts about every `RETRY_TICKS`, at most once per `RETRY_TICKS` |
| Stuck, can hit | Walker STUCK, target in reach and sight | No restart (as today) |
| Lost mid-air | Thief seen 2 blocks above a floor, then out of sight | Guard walks to the standable feet block below the point, ARRIVED, never STUCK on that walk |
| Ledge edge | Seen point's own column has no floor within `SNAP_DEPTH`, an overlapped column (±0.3) does | Snaps to the highest standable block among the overlapped columns, the point's own column first on a tie |
| No standable block | Nothing within `SNAP_DEPTH` in any overlapped column | Walks to the raw point (as today) |
| Unreachable thief in sight | Still thief on a 5-high pillar, in range and sight, out of reach from the ground | Guard drops it after `UNREACHABLE_TICKS` stuck ticks, pace WALK, roams; does not re-engage it for `IGNORE_TICKS` |
| Forcefield | Field placed on a Solar Industries gate, guard walks across it under `Vi6PathRules.guard` | Field opens, walker ARRIVED on the far side, no STUCK, no `PlayerFailMoveEvent` refusal |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/.../combat/MeleeController.java` -- `tick()` computes `inReach`, attacks if also `body.hasLineOfSight(target)`; `position(self, inReach)` counts `stuckTicks` only when `!inReach`. Pass `canHit = inReach && sight` instead (one sight call per tick); update class Javadoc ("Reach is distance only…" paragraph) and `RETRY_TICKS` doc.
- `NekotineCore/bots-test-host/src/integrationTest/.../MeleeControllerIT.java` -- `aStuckWalkerRestartsOnTheSameGoalWhileTheTargetIsOutOfReach` (CountingFinder, mid-air goal, restart bound) and `noHitThroughAWallThenAHitOnceItIsGone` (wall fill at dz 1) are the two templates; `aStuckWalkerDoesNotRestartWhileTheTargetIsInReach` stays valid (in reach and sight).
- `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` -- `search` (`walker.walkTo(seen, …)` → snapped goal), `tick` in-sight branch (`lostTicks = 0`), `pick` (skip the ignored thief), `disengage(Bot)`, `halt`. Class Javadoc gains both rules.
- `src/main/java/fr/nekotine/vi6clean/bot/RoamAreas.java` -- `standable(Block)` / `passable` are the floor rule to reuse for the snap (package-private helper `standableBelow(Location, double halfWidth)`).
- `src/main/java/fr/nekotine/vi6clean/tool/personal/forcefield/ForcefieldHandler.java` -- `placeField(gate)` fills `FIELD_MATERIAL`; `onTick` opens it while a guard's location is in the gate box expanded by 1. Handlers start in `Vi6PhaseInMap` (`ToolHandlerContainer.getHandlers()`).
- `src/integrationTest/.../it/Vi6Fights.java` -- `round`, `install`, `placeThief`, `spots`, `blocked`, `watch`/`cancel` for the chase ITs. `Vi6ChaseIT.aGuardSearchesALostThiefWhereItLastSawIt` and `aGuardGivesUpAThiefLostForLoseTicks` are the search templates.
- `src/integrationTest/.../it/Vi6PathRulesIT.java` -- `gateWithStandableSides`, `cells`, `hold`/`release`, block save/restore: reuse for the forcefield walk.
- `README.md:40` -- "a guard can stay stuck behind a crate until it loses its target": replace with the drop rule.
- Deferred work closed: `deferred-work.md` entries from Story 5.4 (forcefield, line ~129), 6.2 (unreachable thief, ~151), 6.3 (MeleeController retry, ~160) and the Epic 6 retro bot-sight spec (raw last seen, ~166). Left open as non-goals: 6.3 Hangar crate and end rod (7.8/7.11), 5.6 partial exit paths (7.10), target switching. No open action item names 7.7.

## Tasks & Acceptance

**Execution:**
- [x] `NekotineCore/core/.../MeleeController.java` -- count stuck ticks while the body cannot hit; Javadoc.
- [x] `NekotineCore/bots-test-host/.../MeleeControllerIT.java` -- add `aStuckWalkerRestartsWhileTheTargetIsBehindAWallInReach` (≥2 restarts, ≤ one per `RETRY_TICKS`, target in reach and out of sight asserted); rename the in-reach test to `...WhileItCanHitTheTarget`.
- [x] NekotineCore -- commit on a story branch off its `bot` (PR to `bot`), then `git add NekotineCore` here.
- [x] `RoamAreas.java` -- `standableBelow`: scan y from the point's block down `SNAP_DEPTH` (4) blocks; at each y, the point's column then the other columns its ±halfWidth footprint overlaps (by x, then z); first `standable` wins; `null` if none.
- [x] `ChaseBrain.java` -- search walks to `standableBelow(lastSeen, 0.3)` or the raw point; `UNREACHABLE_TICKS` (100): consecutive in-sight fight ticks whose walker status after its tick is STUCK, held (not reset) while it waits for a path (WALKING with `getPath() == null`), reset otherwise; at the limit `disengage(bot)` and ignore that thief in `pick` for `IGNORE_TICKS` (200), cleared by `halt`.
- [x] `src/integrationTest/.../it/Vi6ChaseIT.java` -- `aSearchingGuardWalksToTheFloorBelowAThiefLostMidAir`, `aGuardDropsAStillThiefItSeesButCannotReach` (builds and restores a 5-high pillar).
- [x] `src/integrationTest/.../it/Vi6ForcefieldWalkIT.java` (new) -- guard bot, no brain, walker ticked by a listener, `walkTo` across a placed field.
- [x] `README.md`, `deferred-work.md` -- per the Code Map.

**Acceptance Criteria:**
- Given the matrix rows, when the tests run, then each behaves as stated with a clean log.
- Given `gradlew integrationTest` in Vi6 and in NekotineCore's `bots-test-host` run 3 times in a row, then every new test and `Vi6SoakIT` are green each time.

## Implementation Notes

- `RoamAreas.standableBelow` delegates to a world-free overload (`standableBelow(x, y, z, halfWidth, Cells)`) so the plain suite (`RoamAreasTest`) pins the ledge-edge, tie, footprint-edge and depth rows of the matrix; the ITs cover the wiring.
- `AStarPathFinder` already counts a goal in the air from the first floor up to 3 blocks below it, in its own column, so `aSearchingGuardWalksToTheFloorBelowAThiefLostMidAir` raises the thief 4 blocks (within `SNAP_DEPTH`): with `search` walking to the raw point the test fails (checked by reverting the snap).
- The two chase ITs build their shapes on a rimmed stone platform above the map (`platform`), restored after the test: no spot near the guard spawns on solar_industries has the headroom and flat floor for a pillar or a raised thief. The pillar test adds a 2-high ring around the pillar so the guard stops 2 blocks out: from the pillar's foot the pillar itself hides the thief. The mid-air test cancels damage to the raised thief (a hit's knockback would drop it) and hides it once the guard's walker stopped short of it, so the search walk starts at once.
- The forcefield walk needed no `ForcefieldHandler` change.

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | BH, ECH | The unreachable count grows on STUCK ticks while the guard is in reach and sight, hitting: it drops a thief it is hitting | medium | patch: `MeleeControllerIT.aStuckWalkerDoesNotRestartWhileItCanHitTheTarget` shows a walker STUCK while the body hits; count only while the body cannot hit (MeleeController's rule, `REACH_MARGIN`) |
| 2 | ECH | Snap is not stopped by a solid floor: a point on a slab platform over a room snaps to the room below | medium | patch: `standableBelow` scans past non-passable cells in a column; stop a column at its first non-passable cell |
| 3 | VG, BH | Mid-air IT passes without the snap (A* projects goals up to 3 blocks down) | medium | patch (VG pre-verified): raise the thief 4 blocks |
| 4 | VG, BH | Nothing tests the ignored thief is picked again after `IGNORE_TICKS` (nor `halt` clearing it) | medium | patch (VG pre-verified): extend the drop test to a re-engage once the window ends |
| 5 | ECH | `ignoreTicks` decremented before `pick`: the thief is skipped 199 ticks, not 200 | low | patch: direct correction |
| 6 | BH, ECH | README dropped the still-open crate/thin-block caveat and hard-codes 100/200 | low | patch: restore the caveat, name the constants |
| 7 | BH, ECH | Count resets on any WALKING-with-path tick, not on body movement: a retry path that lands just off its end, or a thief pacing a roof, may keep resetting it | maybe-false | defer (medium if true): green 3 runs on the pillar; settle with a trace of a retry landing off its end, or a pacing unreachable thief |
| 8 | ECH, VG | `search` zeroes the count on one out-of-sight tick: an alternate-tick sight flicker stops both `LOSE_TICKS` and `UNREACHABLE_TICKS`; untested | maybe-false | defer (medium if true): a still guard and still thief give deterministic sight; settle with a repeatable flicker on the platform |
| 9 | ECH | Snap to an overlapped column behind a wall | false | a column the player's box overlaps is passable at the point's height, so a lower cell in it is under the player's own footprint |
| 10 | BH | Flat ignore window can be gamed by a thief stepping down | low | rejected: time-based ignore is the approved design (Design Notes) |
| 11 | BH | Only one thief can be ignored | low | rejected: two thieves on two unreachable perches is rare; fix adds state |
| 12 | BH | Drop test counts all STUCK ticks, not the streak; times out without a trace when stuck is 0 | low | rejected: sight and on-pillar asserted at the drop; fix more than a correction |
| 13 | BH | Debug trace scaffolding left in the mid-air IT | low | rejected: the trace feeds the failure messages |
| 14 | BH | `Vi6ForcefieldWalkIT` run-up fallback and `PlayerFailMoveEvent` for bots may mislead | low | rejected: deterministic gate pick, green 3 runs; the fail-move check is the epic-wide convention |
| 15 | BH | `platform` has no build-height check | low | rejected: unlikely on the test map; fix adds guards |

## Design Notes

The AC allows "drops the target or moves to a reachable spot near it". The walker already follows a partial path to the reachable spot nearest the thief and stands there STUCK, which is the bug; so the guard drops the thief, and ignores it for `IGNORE_TICKS` so `pick` does not re-engage it the next tick. With the controller's retry every `RETRY_TICKS`, the walker briefly waits for a path; the count holds through that wait (at 1000 TPS a search spans many ticks) and resets only when a path actually moves the body. `SNAP_DEPTH` 4 covers a jump (1.25) and a short fall; scanning by height across the footprint puts a ledge the thief stood on before the drop beside it.

## Verification

**Commands:**
- `gradlew.bat` then `gradlew.bat build` -- expected: green
- `gradlew.bat cleanIntegrationTest integrationTest` 3 times -- expected: green each time
- In `NekotineCore/`, `gradlew.bat integrationTest` 3 times -- expected: green each time
