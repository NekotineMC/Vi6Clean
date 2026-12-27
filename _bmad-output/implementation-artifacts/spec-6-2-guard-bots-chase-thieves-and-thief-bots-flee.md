---
title: 'Story 6.2: Guard bots chase thieves'
type: 'feature'
created: '2026-12-01'
status: 'done'
baseline_commit: 'a9300921787197d18ea560aeda2d475e846790d0'
nekotinecore_baseline_commit: '7443d62c5d22b64bdec4a3c96e6c08c36a8c580d'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-6-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Bots roam and steal (Epic 5) and a melee controller exists (6.1), but a guard bot walks past the thieves it meets (FR12, AD-12).

**Approach:** A new in-map brain, `ChaseBrain`, wraps one `RoamingBrain` per bot. A guard that sees an inside thief within range engages a `MeleeController` on it ("cut retreat" toward the thief's nearest exit, standoff 0) with its sword slot selected, and roams again when the fight is over. Thieves just roam.

## Boundaries & Constraints

**Always:**
- Decisions (human, 2026-12-01): the thief-flee half is split into its own story (`deferred-work.md`). The retreat point is always the thief's nearest exit, never its entrance. `/bot add` and `/bot run` keep their brains: 6.4 wires `ChaseBrain` in. The spec is regenerated for the guard half.
- The brain reads only Vi6's public API (teams, phase, wrappers, map exits) and acts only through the bot's walker, `MeleeController` and `BRAIN` controls. No bot branch in game logic, no test-hook call.
- One walker per bot: `ChaseBrain` drives `RoamingBrain`'s walker. On engage it halts the roaming brain once; after disengaging, roaming picks a fresh goal.
- A guard engages a thief that is `INSIDE`, not in spectator mode, has not left, is in the guard's world, within `ENGAGE_RANGE` and in line of sight (`Body#hasLineOfSight`). Candidates are sorted by name and one is drawn from the roaming random source. On engage it selects hotbar slot 0 (the guard kit's sword) at `BRAIN` priority.
- Retreat point: the standable spot (`RoamAreas.standableSpot`, box centre as fallback) of the exit nearest the thief by straight distance (ties by name), re-picked each tick; the positioning is replaced only when that spot changes. The controller uses `Vi6PathRules.guard(map)`.
- The guard disengages and roams again when the target dies, turns spectator, has left, quits, or stays out of range or sight for `LOSE_TICKS` ticks in a row, and when the brain is halted (phase end). A thief bot's `ChaseBrain` only delegates to its roaming brain.
- Ranges and times are public constants of `ChaseBrain`, no config keys. Exceptions propagate to `Vi6Bots.onBotTick`, which already logs once with team and phase and drops the brain.

**Never:**
- No NekotineCore change, no sprint, no tool use, no thief flee, no change to `Vi6Bots.setIntent`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Sees a thief | inside thief 8 blocks away, in sight | engaged, slot 0, cut retreat to nearest exit | N/A |
| Two thieves | both in range and sight | one drawn by the seeded source | N/A |
| Thief entering | thief `ENTERING` in range | ignored | N/A |
| Behind a wall | thief in range, no sight | not engaged | N/A |
| Target dies | thief killed (spectator, `LEFT`) | disengaged, roaming next tick | N/A |
| Lost | out of range or sight `LOSE_TICKS` | disengaged, roaming | N/A |
| Phase ends | in-map slot halted | disengaged, walker stopped | N/A |
| Brain throws | any exception | logged once with team and phase, brain dropped, bot stays | `Vi6Bots` |

</frozen-after-approval>

## Code Map

- `src/main/java/fr/nekotine/vi6clean/bot/RoamingBrain.java` -- lazy per-bot walker; `halt` → `idle()` clears goal, steal, leave. Add `walker(Bot)` returning that walker, creating it if needed. Its exit-spot code shows the nearest-exit pattern.
- `.../bot/RoamAreas.java:40` -- `standableSpot(World, BoundingBox)`.
- `.../bot/Vi6Bots.java` -- `roamRandom`, shared `finder`, `roamingBrain()`. Add `chaseBrain()`.
- `.../bot/PhaseBrain.java` -- halts the in-map slot when the phase changes.
- `.../bot/Vi6PathRules.java` -- `guard(map)`.
- `.../wrapper/InMapPhasePlayerWrapper.java` -- `getState()`, `hasLeft()`. `Vi6Map#getExits()` (`Map<String, BoundingBox>`, may be `null`).
- `.../game/phase/Vi6PhaseInMap.java:550` -- a thief's death → `thiefLeaveMap(DEAD)`: spectator, `LEFT`. `MeleeController` does not see spectator mode.
- `.../game/phase/Vi6PhasePreparation.java:200` -- guard kit: sword slot 0, gun slot 1, menu slot 8.
- `NekotineCore/core/.../combat/MeleeController.java` -- `(Body, PathWalker, PathFinder, PathRule)`; `engage`, `disengage`, `isEngaged`, `setPositioning`, `tick()` before the walker's tick. `MeleePositioning.cutRetreat(Location)`. `BodyControls#setSlot(int)`.
- `src/integrationTest/.../it/Vi6StealIT.java` -- round setup: `spawnBots`, `putOnTeams`, config delays, `goToInfiltration(spawnWithEntranceAndExit())`, `enterMap`, `setBrain(bot, new PhaseBrain(IDLE, IDLE, brain))`; `Vi6TestHooks.place`, `LogCapture`, `assertCleanLog`. The test map's finder often finds only partial paths.

## Tasks & Acceptance

**Execution:**
- [x] `src/main/java/fr/nekotine/vi6clean/bot/RoamingBrain.java` -- `walker(Bot)`.
- [x] `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` -- the brain; test getter `target()` (engaged player or `null`).
- [x] `src/main/java/fr/nekotine/vi6clean/bot/Vi6Bots.java` -- `chaseBrain()`.
- [x] `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6ChaseIT.java` -- every matrix row but "Brain throws" (covered by existing brain-failure tests). Do not grow `Vi6PhaseMachineBotIT`.

**Acceptance Criteria:**
- Given a guard bot with `ChaseBrain` placed about 8 blocks from an inside thief bot (roaming) in sight, when 600 ticks run, then the guard engages it, at least one `EntityDamageByEntityEvent` comes from the guard to the thief, none from the thief to the guard, and the log is clean.
- Given the same seed twice, when two thieves are visible, then the guard picks the same one.
- Given `gradlew.bat`, `gradlew.bat build` and `gradlew.bat integrationTest` (3 runs in a row), then all are green.

## Implementation Notes

- Constants picked by the implementer: `ENGAGE_RANGE = 12`, `LOSE_TICKS = 60`, `WEAPON_SLOT = 0`. A map with no exit falls back to `MeleePositioning.closeIn()`. A target is drawn from the roaming source even when only one thief qualifies.
- The hit test seeds the roaming source (`seedRandom(1)`): guard and thief walk at the same speed (no sprint), so an unseeded thief outran the guard in about 1 run in 5. A guard catches a thief only when it pauses (arrives, gets stuck, steals) until the sprint story lands; 6.3 and 6.4 will show it.
- ITs skip preparation: the test guard has no sword, hits are bare-handed, and slot 0 is only checked as selected.

## Spec Change Log

## Review Triage Log

| # | Layer | Finding | Verdict | Route | Evidence |
|---|-------|---------|---------|-------|----------|
| 1 | blind | Spec file untracked while `deferred-work.md` names it | false | reject | The spec is committed with the story's PR; untracked only before the commit step. |
| 2 | blind | Sprint status `in-progress` vs spec `in-review` | false | reject | The present step syncs sprint status; mid-review the two are expected to differ. |
| 3 | blind | Thief-flee half has no sprint-status key; 6.3 depends on it | low | reject | Already in `deferred-work.md` and surfaced to the human at the split; scheduling it is a planning call, not a code fix. |
| 4 | blind | An unseen guard keeps pathing to the thief's live position for up to `LOSE_TICKS` | low | reject | Real but 3 s at most; a last-seen-position mode adds state and branches. |
| 5 | blind, edge-case | Lost test: a pursuing guard may regain sight within 60 ticks and drop late | maybe-false | defer | Green on 4 full runs; would be medium (flaky IT). Settle by asserting the far spot is out of sight and unreachable within `LOSE_TICKS` at walk speed, or by tracing the guard during the test. |
| 6 | blind | `Hits` MONITOR listener counts cancelled damage | low | patch | No `ignoreCancelled`; a cancelled hit would pass the AC check. One-attribute fix. |
| 7 | blind | Same-seed test passes if `pick` ignores the seed | low | reject | AC asks for repeatability only; pinning the draw needs a seed-specific expectation tied to name order. |
| 8 | blind | Disengage triggers beyond the matrix (quit, team change, guard leaves play, wall-in-range loss) untested | low | reject | Outside the matrix; each needs its own staged scenario. |
| 9 | blind, verification | Nearest-exit retreat and its re-pick unpinned: any exit passes | medium | patch | Pre-verified: first-exit, from-guard or never-re-picked all keep the hit test green. |
| 10 | blind | Thief-side `ChaseBrain` behaviour not asserted | low | reject | It only delegates to `RoamingBrain` (two lines); the hit test runs it. |
| 11 | blind, edge-case | `BRAIN` slot 0 persists after a fight | low | reject | Intended: a guard keeps its weapon selected while roaming; no other slot writer exists yet. |
| 12 | blind | `exitSpots` Javadoc says "by exit name" for a list | low | patch | Direct Javadoc correction. |
| 13 | blind | Exit-spot cache keyed on map only, not world | maybe-false | reject | Would need a reused `Vi6Map` instance across game worlds; low if true. |
| 14 | blind | Line-of-sight ray traces every tick per guard per thief | low | reject | A few thieves per game; revisit if 6.4's soak shows cost. |
| 15 | verification | `ENGAGE_RANGE` never exercised with a thief in sight | medium | patch | Pre-verified: deleting the range clause keeps every test green. |
| 16 | verification | "`LOSE_TICKS` in a row" reset unpinned | medium | defer | Pre-verified gap; a repeatable out-in-out sight sequence on the test map is costly. |
| 17 | edge-case | Target in sight but unreachable: walker `STUCK`, `lostTicks` keeps resetting, guard stands still | maybe-false | defer | Unverified medium. The controller restarts once the goal moves 1 block, so only a still, unreachable, visible thief pins the guard. Settle with a thief on an unreachable ledge in sight. Related to 6.1's deferred stuck-walker entry. |
| 18 | edge-case | Lost test NPEs on an artefact with a null box or no standable spot | low | reject | Test-map assumption, as in `Vi6StealIT`; fails loudly. |

## Verification

**Commands:**
- `gradlew.bat` then `gradlew.bat build` -- expected: green.
- `gradlew.bat integrationTest` ×3 -- expected: green each time, `Vi6ChaseIT` passing.
