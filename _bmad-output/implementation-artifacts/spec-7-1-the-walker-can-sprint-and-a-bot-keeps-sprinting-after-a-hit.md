---
title: 'Story 7.1: The walker can sprint, and a bot keeps sprinting after a hit'
type: 'feature'
created: '2026-12-05'
status: 'done'
baseline_commit: '9f969eb961bed36be8f58fb693ec8a9fa8e3c8e5'
nekotinecore_baseline_commit: 'bcd1548132b57ae4fcb37eb20e8425630e2417d2'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `PathWalker` writes `setSprint(false)` every tick, so walking bots and the melee controller never move faster than walking. A bot holding the sprint key never resends START_SPRINTING after the server clears sprinting (a sprint hit, damage, a cancelled `PlayerToggleSprintEvent`), because `BotBody.apply()` sends the sprint command only when the key changes.

**Approach:** Add a caller-set pace (`Pace.WALK` / `Pace.SPRINT`) to `PathWalker`; `MeleeController` never sets it, its caller does (see Post-review change). Story 7.3 adds `FASTEST` to the same enum. Make `BotBody` resend START_SPRINTING on a later tick, as a client does, when the key is held and the server is not sprinting. It does so only while a vanilla client could sprint, at a bounded rate.

## Boundaries & Constraints

**Always:** Real packets only: no velocity, and no `setSprinting` from the bots library. Main thread only. `core` stays Paper-API only, with NMS in `bot.internal`. The walker releases sprint whenever it writes neutral movement, and while waiting for a first path. The key-change sprint command behaves as before: one START/STOP per key change. Vi6 game code and brains are unchanged, and Vi6 bots keep walking until Story 7.6. Ticks are measured, never wall clock.

**Never:** No FASTEST pace, sprint-jumping, or hunger fallback in the walker (Story 7.3). No sprint-aware path costs. No client-side stop-sprint rules (walls, letting go of forward). No sneak resync. No `ClientTrackModule` changes.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Walker sprint | `setPace(SPRINT)` then follow/walkTo | Each WALKING tick writes forward and sprint held; the body sprints on the server |
| Mid-walk change | `setPace` while WALKING | The next tick's write uses the new pace; no neutral tick; path and stuck timer kept |
| Stop | ARRIVED, STUCK, `stop()`, waiting for first path | Sprint written false |
| Melee | Caller sets `walker.setPace(SPRINT)`, then engages | The controller leaves the pace alone; the bot closes in sprinting |
| Server cleared sprint | Key held, forward held, not sneaking, `handle.canSprint()`, server `!isSprinting()` | One START_SPRINTING on the next apply step; the server sprints again |
| Refused again | Cancelled event keeps the server not sprinting | Retries at most once every `SPRINT_RESYNC_TICKS` (10) ticks |
| Cannot sprint | Food ≤ 6 (no mayfly), forward released, or sneaking | No resync packet |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java` -- `writeMovement` (line ~587) hard-codes `setSprint(false)`. The class Javadoc (line ~38) says "never sprints". `drive` writes forward; `neutral`/`finish` stop.
- `NekotineCore/core/src/main/java/fr/nekotine/core/combat/MeleeController.java` -- `position()` calls `walker.walkTo`. The Javadoc says it "moves at the walker's walking speed". `setStandoff`/`setPositioning` are the setter pattern to copy (main-thread check).
- `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotBody.java` -- `apply()` (line ~549): the sprint command is sent only on key change. `handle` is `BotPlayer` (a ServerPlayer: `isSprinting()`, `canSprint()` = enough food or mayfly). On respawn, `sendAcks` resets `sentInput`.
- `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/Bot.java` -- `setSprint` Javadoc ("client sprint rules ... not modelled") must describe the resync.
- `NekotineCore/README.md` -- lines 87, 99 and 104 (French): bot controls, walker "Ni sprint", melee "Ni sprint".
- Tests: `core/src/test/.../navigation/PathWalkerTest.java` (Recorder logs `"sprint <b>"`; expectations at lines ~244 and ~303 list `"sprint false"`). `bots-test-host/src/integrationTest/.../BotMovementIT.java` (`MoveEvents.sprints`, `Packets`, `forwardDistance`, `sneakAndSprintSendOnePacketPerChange` must stay green). `PathWalkerIT.java` and `MeleeControllerIT.java` (structures, spawn helpers).
- Server facts (javap, 26.2 dev bundle): `handlePlayerCommand` fires `PlayerToggleSprintEvent`, returns if it is cancelled, else calls `setSprinting(flag)` with no food check. Client physics in `BotPlayer.simulate` read the server's sprint flag, which is set before physics in the same `apply()`.

## Tasks & Acceptance

**Execution:**
- [x] `core/.../navigation/Pace.java` -- new public enum `WALK`, `SPRINT`, with Javadoc noting that `FASTEST` comes later -- the pace option shared by walker and melee
- [x] `core/.../navigation/PathWalker.java` -- add `setPace(Pace)` (main thread, non-null) and `getPace()`, default `WALK`, persisting across walks and applied from the next tick. Sprint is held only on WALKING ticks that drive forward. Update the class Javadoc -- AC 1
- [x] `core/.../combat/MeleeController.java` -- fix the Javadoc so the body closes in at the pace its caller set on the walker (pace setter removed after review) -- AC 1
- [x] `bots/.../internal/BotBody.java` -- in `apply()`, when the input did not change, the key is held, `!handle.isSprinting()`, forward is held, sneak is not held, `handle.canSprint()`, and ≥ `SPRINT_RESYNC_TICKS` (10) apply steps have passed since the last sprint command, write START_SPRINTING. Count steps with a bot-own counter, and record every sprint command sent (key change or resync) -- AC 2
- [x] `bots/.../Bot.java` and `NekotineCore/README.md` -- describe the walker/melee pace and the resync rule
- [x] `core/src/test/.../PathWalkerTest.java` -- pace unit tests: SPRINT writes `sprint true` while driving, false on neutral/stop/waiting; a mid-walk change; null rejected; default WALK
- [x] `bots-test-host/.../PathWalkerIT.java` -- a straight flat path of ≥ 20 blocks walked at WALK, then SPRINT: sprint takes < 0.85× the walking ticks, the server sprints during the sprint run, and nobody sprints after ARRIVED. A mid-walk switch to SPRINT makes the server sprint. No STUCK and no `PlayerFailMoveEvent`
- [x] `bots-test-host/.../MeleeControllerIT.java` -- with the walker at SPRINT, the controller keeps that pace and the bot sprints while closing in
- [x] `bots-test-host/.../BotMovementIT.java` -- resync tests: server `setSprinting(false)` while forward and sprint are held → sprinting again within a few ticks with exactly one extra ENTITY_ACTION. A sprint attack on a target → sprinting again. One cancelled event → a retry after about 10 ticks, then sprinting. Food 0, or forward released → no ENTITY_ACTION over 40 ticks
- [x] `_bmad-output/implementation-artifacts/deferred-work.md` -- remove the sprint entries of Stories 1.6 (sprint resync) and 1.7, and the Story 6.1 walker-sprint entry. Keep "Guard bots walk as fast as thieves" (Story 7.6). Keep the "(and sneak)" resync part as a non-goal
- [x] NekotineCore gitlink in Vi6Clean -- commit the NekotineCore change on its branch, then `git add NekotineCore` in the Vi6 story branch

**Acceptance Criteria:**
- Given a walker with sprint pace on flat ground, when it walks, then it holds sprint, covers the path in fewer ticks than at walking pace, and releases sprint when it stops; the melee controller closes in at the pace its caller set on the walker and never changes it.
- Given a bot holding sprint whose sprinting the server cleared, when a vanilla client could sprint, then it resends START_SPRINTING on a later tick; when it could not (hungry, not moving forward), it sends none.
- Given the new sprint tests, when run 3 times in a row, then they give the same result each time.

## Implementation Notes

- The Code Map's server fact is wrong on 26.2: `Player.canSprint()` returns `true` for every player (javap), so it cannot tell a hungry bot. `BotBody` models the client's food rule itself (`hasEnoughFoodToSprint()`: food level > 6, or `abilities.mayfly`), as the I/O matrix's "Food <= 6 (no mayfly)" row asks.
- ~~`MeleeController` sets the walker's pace on every engaged tick.~~ Removed after review: see Post-review change.
- `deferred-work.md`: the Story 1.6 resync entry is rewritten to its sneak part only (the 7.1 non-goal); the Story 1.7 and 6.1 sprint entries are removed.
- Step-03 audit (orchestrator): the resync now also runs on a tick where another key changed but sprint did not (a jump on a step no longer delays it), and `BotMovementIT.aSneakingBotDoesNotResendTheSprint` covers the matrix's sneaking row.

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | VG, BH, ECH | Food rule tested only at food 0; mayfly branch untested | medium | patch: no test pins `> 6` or `\|\| mayfly`; add food-6 no-resync and hungry+allow-flight resync ITs |
| 2 | VG | Resync on a tick where another key changed is untested | low | defer: one-tick delay at most; exact-tick assert couples to the 1000-TPS harness |
| 3 | VG, BH | Walker keeps the melee pace after `disengage()`; shared Vi6 walker would roam at SPRINT; unasserted | medium | resolved after review: `MeleeController` no longer owns a pace (see Post-review change) |
| 4 | BH, VG | NekotineCore gitlink `-dirty` in the diff | false | diff taken from the working tree mid-review; NekotineCore is committed before `git add NekotineCore` |
| 5 | BH, ECH (x4) | First sprint press ignores food/forward/sneak; `Pace`/`PathWalker` Javadoc says the server stops a hungry sprint | medium | patch docs: javap shows `handlePlayerCommand` sets sprinting with no food check, so the claim is wrong. Gating the press is pre-existing behaviour kept by the frozen "one START/STOP per key change" -> defer to Story 7.3 (hungry fallback). ECH "each walk sends a fresh START" is one per key change, as a client: false as a flood |
| 6 | BH, ECH | Resync ignores using an item, Blindness, riding, elytra, forward+backward | low | rejected as code (new guards for states not shown reachable by bots today); patch `Bot.setSprint` Javadoc to list them as not modelled |
| 7 | BH | `Bot.setSprint` Javadoc contradicts itself on forward | low | patch: direct wording fix |
| 8 | BH | "damage" listed as clearing sprint, untested | maybe-false | patch: drop "damage" from docs (no server path shown); direct correction |
| 9 | BH | Refuse-every-toggle spacing not tested | low | patch: refuse twice, assert each retry >= `SPRINT_RESYNC_TICKS` apart |
| 10 | BH | `sprintCommands` counts every ENTITY_ACTION | low | patch: count only START/STOP_SPRINTING, assert resend is START |
| 11 | BH | Guard-speed deferred entry not updated | false | it is scheduled in Story 7.6's "Deferred work closed" |
| 12 | BH | Spec missing from the diff; sprint-status still in-progress | false | spec is the claims file by design; status moves at step 5 |
| 13 | BH | Rate limit counts apply steps, docs say ticks; `lastSprintCommand` not reset on respawn | false | one apply step per tick while active; respawn resets `sentInput` so the key-change path resends |
| 14 | BH | `Pace` Javadoc describes a future constant | low | patch: "more constants may be added" |
| 15 | BH | `noResyncWhen` lacks LogCapture; food 0 may starve | low | rejected: starvation needs 80 ticks of exhaustion, test lasts 40; unlikely, fix adds plumbing |
| 16 | ECH | Dead bot holding sprint+forward resends every 10 ticks | low | patch: `handle.isAlive()` in `shouldResyncSprint`, with a no-resync IT after death |

## Design Notes

The resync throttle covers a plugin that cancels every toggle: a vanilla client would sit in a desync; the bot retries every 10 ticks instead of flooding. A first clear after a long sprint resends at once, because the last command is old. `Pace` is an enum, not a boolean, so Story 7.3 adds `FASTEST` without changing callers.

## Verification

**Commands:**
- `cd NekotineCore && gradlew.bat build` -- expected: green (Spotless, `core` unit tests)
- `cd NekotineCore && gradlew.bat integrationTest` 3 times -- expected: green each time
- `gradlew.bat` then `gradlew.bat build` in Vi6Clean -- expected: green; `gradlew.bat integrationTest` green (soak test unaffected)

## Post-review change

After the PRs opened, the user questioned why `MeleeController` held a pace. It only passed the pace through to a walker the caller already owns, and it left the pace set after `disengage()` (review finding 3). `MeleeController.setPace`/`getPace` were removed. The caller sets the pace on the walker (`PathWalker.setPace`), and the controller never touches it. `MeleeControllerIT` now sets SPRINT on the walker and checks that the pace stays SPRINT on every engaged tick and that the bot sprints while closing in. The README and the deferred-work entry for finding 3 were updated.
