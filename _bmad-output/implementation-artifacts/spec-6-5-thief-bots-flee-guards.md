---
title: 'Story 6.5: Thief bots flee guards'
type: 'feature'
created: '2026-12-01'
status: 'done'
baseline_commit: '8b58554ef5b3ac976777c10973734621423d1f62'
nekotinecore_baseline_commit: '7443d62c5d22b64bdec4a3c96e6c08c36a8c580d'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-6-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Since 6.2 a guard bot chases the thieves it sees, but a thief bot's `ChaseBrain` only roams: it walks on, or keeps stealing, with a guard next to it (FR12).

**Approach:** The thief side of `ChaseBrain`. An inside thief that sees a guard within range halts its roaming and walks to its nearest exit under `Vi6PathRules.thiefInside(map, canLeaveMap())`; once no guard has been in range and sight for a set time, it roams again. A thief already walking out keeps leaving.

## Boundaries & Constraints

**Always:**
- Decisions (human, 2026-12-01, at the 6.2 split): the flee goal is the thief's nearest exit, never its entrance; the rule is `thiefInside(map, canLeaveMap())`, so a thief that may leave escapes through it. `/bot add` and `/bot run` keep their brains (6.4 wires `ChaseBrain` in).
- A thief flees when it is on the thief team, not spectator, in the game's world, `INSIDE` and has not left, during a map phase, and some guard is online, not spectator, in its world, within `FLEE_RANGE` and in line of sight (`Body#hasLineOfSight`). An `ENTERING` thief only roams.
- Flee walk: the standable spots of the map's exits (`RoamAreas.standableSpot`, exits without one skipped), ordered by straight distance from the thief at flee start, ties by exit name; walk to the first; on `STUCK` or `ARRIVED` while still fleeing, the next, cycling. If `canLeaveMap()` changes while fleeing, the current spot is walked to again under the new rule. With no exit spot, the thief keeps roaming.
- One walker per bot: the flee walks `RoamingBrain`'s walker. Flee start halts the roaming brain once (its steal ends); flee end stops the walker and halts roaming, so it picks a fresh goal the same tick.
- Flee ends after `CLEAR_TICKS` ticks in a row with no guard in range and sight, and on `halt`, or when the thief is no longer in flee conditions.
- A thief whose roaming brain is `leaving()` only delegates to it: it never starts a flee.
- The brain never attacks and never writes hands. It reads only Vi6's public API and acts only through the walker. No bot branch in game logic, no test-hook call. Constants are public on `ChaseBrain`, no config keys. Exceptions propagate to `Vi6Bots.onBotTick`.

**Never:**
- No NekotineCore change, no sprint, no tool use, no change to the guard chase's behaviour, `Vi6Bots.setIntent`, `/bot add` or `/bot run`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Guard in sight | inside thief, guard 8 blocks, in sight | fleeing, walking to the nearest exit spot | N/A |
| Behind a wall | guard in range, no sight | keeps roaming | N/A |
| Beyond range | guard in sight beyond `FLEE_RANGE` | keeps roaming | N/A |
| Clear | no guard in range and sight `CLEAR_TICKS` | roams again, new goal | N/A |
| Already leaving | `roaming().leaving()`, guard in sight | keeps leaving, never flees | N/A |
| May leave | `canLeaveMap()` true, fleeing | walks out through the exit, has left | N/A |
| Phase ends | in-map slot halted | not fleeing, walker stopped | N/A |
| Both bots chase | guard and thief `ChaseBrain` | guard hits thief, thief never hits guard | N/A |

</frozen-after-approval>

## Code Map

- `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` -- add the thief branch; today a non-guard falls to `roaming.tick(bot)`. Reuse `inSight`'s shape for guards (`FLEE_RANGE`). Guard code stays as is.
- `.../bot/RoamingBrain.java` -- `walker(Bot)`, `halt` (→ `idle()`: clears goal, steal, leave), `leaving()`, `goalsPicked()`. Its `startLeaving`/`walkToExit` show the exit-order and cycling pattern (`walker.stop()` before a fresh `walkTo`, so the old rule is not kept). Move the "standable exit spots by name" list into `RoamAreas.exitSpots(map, world)` and use it from both brains' thief code.
- `.../bot/RoamAreas.java` -- `standableSpot(World, BoundingBox)`.
- `.../wrapper/InMapPhasePlayerWrapper.java` -- `getState()`, `hasLeft()`, `canLeaveMap()`, `setCanLeaveMap`. A thief cannot leave for `delay-before-escape` (30 s, read when the wrapper is built) after entering.
- `.../wrapper/InfiltrationPhasePlayerWrapper.java` -- `getStolenArtefacts()` (a list): a test may add an artefact to make roaming start leaving.
- `src/integrationTest/.../it/Vi6ChaseIT.java` -- helpers to reuse: `round`, `spots`, `placeThief`, `placeBeyondRange`, `Hits`, `install`, `watch`, `cancel`, `exitSpot`. Make the needed ones package-private rather than copying them; do not add flee tests there.

## Tasks & Acceptance

**Execution:**
- [x] `src/main/java/fr/nekotine/vi6clean/bot/RoamAreas.java` -- `exitSpots(Vi6Map, World)`.
- [x] `src/main/java/fr/nekotine/vi6clean/bot/RoamingBrain.java` -- use it; no behaviour change.
- [x] `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` -- thief flee, `FLEE_RANGE`, `CLEAR_TICKS`, test getters `fleeing()` and `fleeGoal()` (the spot walked to, or `null`); Javadoc updated.
- [x] `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6ChaseIT.java` -- open the shared helpers to the package.
- [x] `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6FleeIT.java` -- every matrix row; the guard keeps no brain except in "Both bots chase".

**Acceptance Criteria:**
- Given a guard bot and a thief bot, both with `ChaseBrain`, placed about 8 blocks apart in sight in-map, when 600 ticks run, then the thief flees, at least one `EntityDamageByEntityEvent` comes from the guard to the thief, none from the thief to the guard, and the log is clean.
- Given a fleeing thief, when it starts, then `fleeGoal()` is the standable spot of the exit nearest it.
- Given `gradlew.bat`, `gradlew.bat build` and `gradlew.bat integrationTest` (3 runs in a row), then all are green.

## Implementation Notes

- `FLEE_RANGE` = 12 blocks (as `ENGAGE_RANGE`), `CLEAR_TICKS` = 60.
- The flee caches `RoamAreas.exitSpots` per map; the guard's retreat keeps its own list (box centre fallback), unchanged.
- `Vi6FleeIT` sets `delay-before-escape` to 300 s so a thief may leave only when a test says so. "May leave" flips `setCanLeaveMap(true)` while the thief flees, and has the brainless guard trail the thief (teleported every 10 ticks to where it was 10 ticks before) so the flee does not clear before the exit. "Already leaving" starts the leave out of sight, then teleports the guard onto the thief.

- Review patches (tests only): exit cycling, re-walk on the `canLeaveMap()` flip, entering thief, and tighter wall/range oracles. On the test map the path finder cannot reach the default nearest exit spot even when the thief may leave: the thief cycles to the next exit as designed, so the may-leave test flees from near the thief's spawn exit. A real map may show the same detour; watch for it in 6.3.
- Final verification: `gradlew.bat`, `gradlew.bat build`, `gradlew.bat integrationTest --rerun` ×3 green (142 tests).

## Spec Change Log

## Review Triage Log

| # | Layer | Finding | Verdict | Route | Evidence |
|---|-------|---------|---------|-------|----------|
| 1 | verification | Exit cycling on `STUCK`/`ARRIVED` never exercised | medium | patch | Pre-verified: dropping the `fleeIndex` increment keeps every test green. |
| 2 | verification | Re-walk on a `canLeaveMap()` flip weakly verified | medium | patch | Pre-verified: without the branch the cycle still walks the thief out, through another exit. |
| 3 | verification, blind | `ENTERING` thief never fleeing untested | medium | patch | Pre-verified: dropping the `INSIDE` clause keeps every test green. |
| 4 | verification | Spectator guard not fled untested | low | reject | A spectator guard near a thief is rare; a new staged test is more than a direct fix. |
| 5 | verification, blind | "No exit spot, keeps roaming" untested | low | reject | One-line early return; needs a second map fixture. |
| 6 | edge-case, blind | Exit-spot cache keyed on the map object only | false | reject | `Vi6PhaseInMap` loads its `Vi6Map` from the map module in each phase's setup, so a new round brings a new instance. |
| 7 | edge-case, blind | One exit or failing searches: a new search almost every tick while cornered | low | reject | The finder returns partial paths on the test map; a cooldown or give-up rule adds state and branches. |
| 8 | edge-case, blind | With `canLeaveMap()` false every flee walk ends `STUCK`, so the thief cycles exits | low | reject | The spec asks for exactly this cycling; the thief keeps moving away instead of parking. |
| 9 | blind | Next exit ordered from the flee start, not the current spot | low | reject | Spec-defined order; changing it is a design change, not a fix. |
| 10 | edge-case | Nearest-exit test asserts `WALKING` 5 ticks in; a fast `STUCK` would flake | maybe-false | patch | Thief may stand 1–2 blocks from an exit box; partial path ends quickly. Trivial to assert fleeing and not `IDLE` instead. |
| 11 | edge-case | Clear test: fleeing thief walks back into the far guard's range | false | reject | `FAR` = 27 blocks; at walk speed (≈0.22 b/t) the thief covers ≈13 in `CLEAR_TICKS`, leaving ≥14 > `FLEE_RANGE`. |
| 12 | edge-case, blind | Wall test's `sightSeen` is sticky and ignores range | low | patch | Test oracle fix: check sight and range on the tick a flee starts. |
| 13 | blind | Beyond-range test never checks the guard is in sight | low | patch | Test oracle fix: count only ticks beyond range and in sight. |
| 14 | edge-case | Test helper NPEs on a null exit entry | low | reject | Test-map assumption; fails loudly (as 6.2 #18). |
| 15 | edge-case | `finally` unregister throwing leaves the tracer running | low | reject | Needs `onMain` itself to fail; same shape as `Vi6ChaseIT`. |
| 16 | blind | Two exit-spot caches with confusing names in `ChaseBrain` | low | reject | No named caller that diverges; renaming touches 6.2 code. |
| 17 | blind | Nearest-exit test does not check movement toward the goal | low | reject | The may-leave test shows the thief walks out through an exit. |
| 18 | blind | A flee ending a steal is untested | low | reject | `RoamingBrain.halt` → `idle()` clears the steal; already covered by roaming's halt. |
| 19 | blind | No unit test for `RoamAreas.exitSpots` | low | reject | Moved code, unchanged; exercised by both brains' ITs. |
| 20 | blind | Test re-implements `standableSpot` | low | reject | Existing 6.2 pattern; a production getter adds public surface. |
| 21 | blind | `Vi6FleeIT` uses `Vi6ChaseIT`'s helpers | low | reject | Spec-directed; moving them is a refactor beyond this story. |
| 22 | blind | "Thief never hits" passes by construction | low | reject | It is the story's acceptance criterion, kept as a regression guard. |
| 23 | blind | Planning files missing from the reviewed diff | false | reject | Intentional: the review diff is the code under `src`; planning files ship in the same commit. |

## Verification

**Commands:**
- `gradlew.bat` then `gradlew.bat build` -- expected: green.
- `gradlew.bat integrationTest` ×3 -- expected: green each time, `Vi6FleeIT` and `Vi6ChaseIT` passing.
