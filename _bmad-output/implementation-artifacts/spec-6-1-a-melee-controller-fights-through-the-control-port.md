---
title: 'Story 6.1: A melee controller fights through the control port'
type: 'feature'
created: '2026-12-01'
status: 'done'
baseline_commit: '099da490a47427e183efd5e339c46c4ecd938f0f'
nekotinecore_baseline_commit: '4745ae6b8a329318723dcb1c5831b3163f1748a5'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-6-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Bots can walk anywhere (Epic 5) but cannot fight: no strategy aims at an entity, times attacks to the cooldown and reach, or positions the body against a moving target (FR12, AD-5, AD-8, NFR10).

**Approach:** A generic `MeleeController` in NekotineCore `core` (`fr.nekotine.core.combat`). The caller engages it on a target, with a standoff distance and a positioning policy. Each tick it aims and attacks at `ControlPriority.MELEE`, and moves the walker's goal through `PathWalker#walkTo`. `Body` gains the reads it needs (eye location, reach, attack cooldown, line of sight), using Paper API types only. Bots start applying server knockback. A `bots-test-host` IT proves a "cut retreat" chase.

## Boundaries & Constraints

**Always:**
- `core` stays Paper API only. `BotControlPort` maps the new reads 1:1 onto the bot's player (no extra behaviour).
- The controller never writes movement keys. It writes aim every engaged tick, and hands only to attack. It never ticks the walker: the caller ticks both, from the body's tick event.
- An attack needs all of: an engaged, valid target in the body's world; the target's bounding box within reach of the eye; the cooldown ready (`getAttackCooldown() >= 1`); and line of sight.
- Disengage (by call, or when the target dies, is invalid or leaves the world) stops the walker. From the next tick the controller writes nothing.
- Policies: "close in" puts the goal on the target→body line, `standoff` from the target (0 = the target's position). "Cut retreat" puts it on the target→retreat line, `max(standoff, 1)` from the target, or at the retreat point when that is closer. Policy is an interface, so keep-distance and strafe can come later.
- NekotineCore changes go on a branch from NekotineCore `bot`, PR into `bot`. The Vi6 PR into Vi6 `bot` bumps the gitlink.
- Decisions (human, 2026-12-01): **knockback is in 6.1.** `BotConnection` records `ClientboundSetEntityMotionPacket` for the bot's own entity id, plus the explosion packet's player knockback (added). The next client physics step starts from that velocity, so hit bots fly back like players. **Sprint goes to a new dedicated Epic 6 story**: walker sprint and sprint resync after an attack. The controller moves at walking speed. The spec is kept whole above the token target.

**Never:**
- No Vi6 change beyond the gitlink. No Vi6 brains (6.2), no weapon or slot choice (the caller selects the slot), no blocking, bows or crits.
- No new tick listener in `core`. No teleports and no `setVelocity` from the controller.
- No sprint: no `PathWalker` sprint option and no sprint resync (the new sprint story).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| In reach, ready | target 2 blocks away, cooldown 1 | look at target, `attack(target)` this tick | N/A |
| Cooldown not ready | cooldown < 1 | aims, no attack | N/A |
| Out of reach | target 6 blocks away | aims, moves walker goal, no attack | N/A |
| Behind a wall | in reach, no line of sight | no attack | N/A |
| Target dies or quits | `isDead()` / `!isValid()` / other world | disengaged, walker stopped, no writes from the next tick | N/A |
| Brain overrides | BRAIN writes aim the same tick | brain's aim wins (port rule) | N/A |
| Bad arguments | null target or policy, negative or non-finite standoff | — | `IllegalArgumentException` |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/Body.java` -- add `getEyeLocation()`, `getEntityReach()` (`Attribute.ENTITY_INTERACTION_RANGE`), `getAttackCooldown()` (0-1, as `HumanEntity#getAttackCooldown`), `hasLineOfSight(Entity)`.
- `.../navigation/BodyControls.java`, `ControlArbiter.java` -- unchanged. Aim and hands groups already arbitrate MELEE over WALKER.
- `.../navigation/PathWalker.java` -- `walkTo(goal, finder, rule)` re-searches after the goal moves ≥1 block. `stop()`. Unchanged.
- `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/PathWalkerTest.java:121` -- `FakeBody` implements `Body`: add the new reads.
- `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotControlPort.java` -- implement the reads from `bot.player()`.
- `.../bot/internal/BotConnection.java` (`record`), `BotPlayer.java` (`clientVelocity`, `resetClientVelocity`), `BotBody.java` (`apply`, `attack` at :377) -- knockback: take the recorded motion on the main thread before `simulate`. A teleport still resets the velocity.
- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathWalkerIT.java` -- `Walk` listener pattern, `events.fails` `PlayerFailMoveEvent` check, `FLOOR_Y` platform from `BotMovementIT`.
- `NekotineCore/README.md` -- module inventory (French): add the combat entry.

## Tasks & Acceptance

**Execution:**
- [x] `core/.../navigation/Body.java`, `BotControlPort.java`, `PathWalkerTest.java` FakeBody -- new reads.
- [x] `core/.../combat/MeleeController.java` -- `engage(LivingEntity)`, `disengage()`, `isEngaged()`, `setStandoff(double)`, `setPositioning(MeleePositioning)`, `tick()`. Constructor takes `Body`, `PathWalker`, `PathFinder`, `PathRule`. Aim at the target's bounding-box centre.
- [x] `core/.../combat/MeleePositioning.java` -- interface `goal(Location self, LivingEntity target, double standoff)`, with `closeIn()` and `cutRetreat(Location)` factories.
- [x] `core/src/test/.../combat/MeleePositioningTest.java` -- policy geometry, standoff clamps, argument checks.
- [x] `BotConnection.java`, `BotPlayer.java`, `BotBody.java` -- knockback. `BotMovementIT` case: a standing bot given `player.setVelocity` (horizontal 0.8) moves at least 1 block along it within 20 ticks, with no `PlayerFailMoveEvent`.
- [x] `bots-test-host/.../it/MeleeControllerIT.java` -- `@RepeatedTest(3)`: a melee bot with an iron sword ("cut retreat", standoff 0) against a scripted bot walking to a fixed retreat point 20 blocks away. The melee bot starts offset beside the retreat side, since both walk at the same speed. The target is healed after each hit. Assertions are in the ACs.
- [x] `_bmad-output/implementation-artifacts/deferred-work.md` -- new entry: the dedicated sprint story (walker sprint + sprint resync), per the human decision.
- [x] `NekotineCore/README.md` -- combat entry. Vi6 `NekotineCore` gitlink -- bump.

**Acceptance Criteria:**
- Given the IT, when it runs 300 ticks, then the melee bot is at some tick within 1.5 blocks of the target→retreat segment and closer to the retreat point than the target, and at least 3 `EntityDamageByEntityEvent` fire from it.
- Given each recorded hit, then the eye-to-target-box distance is ≤ reach, consecutive hits are ≥ `floor(20 / attackSpeed)` ticks apart, and neither bot fires `PlayerFailMoveEvent`.
- Given a disengaged controller, when the walker runs, then the bot's look follows the walker from the next tick.
- Given `gradlew.bat integrationTest` in NekotineCore 3 runs in a row, and `gradlew.bat build` in both repos, then all are green (NFR10).

## Implementation Notes

- Reach margin: the controller attacks only when the target's box is within `getEntityReach() - MeleeController.REACH_MARGIN` (0.5) of the eye. The decision is taken in the tick event, before both bots' moves of that tick reach the server; the margin keeps the server-side hit (and the AC's eye-to-box check, measured at `EntityDamageByEntityEvent`) within reach. Matrix rows (2 blocks in, 6 blocks out) are unaffected.
- Walker restarts: while the walker is `WALKING` the controller calls `walkTo` every tick (it only moves the goal). Once the walker `ARRIVED` or got `STUCK`, the controller restarts it only after the goal moved `PathWalker.RESEARCH_DISTANCE` from the last goal it gave, so an arrived bot next to a still target does not start a search every tick.
- Positioning geometry is 3D along the stated lines (not flattened); goals are in the target's world. `cutRetreat` throws `IllegalArgumentException` from `goal` for a target in another world than the retreat point.
- Matrix coverage added after the audit: `MeleeControllerIT.noHitThroughAWallThenAHitOnceItIsGone` (a 2-high stone wall between bots in reach with the cooldown ready: no hit over 60 ticks, then a hit within 40 ticks of removing the wall) and `aBrainsAimWinsOverTheController` (a `BRAIN` `setLook` each tick wins over the controller's aim, which returns to the target within 2 ticks once the brain stops).
- Knockback: `BotConnection` records the latest own-entity `ClientboundSetEntityMotionPacket` (replaces) and explosion `playerKnockback` (adds, in arrival order); a recorded teleport clears what came before it. `BotBody.apply` takes it right before `simulate`.
- Resumed 2026-12-01: final verification green: NekotineCore build, integrationTest 3 runs in a row (105 tests, 0 failures, MeleeControllerIT 11/11), Vi6 `gradlew.bat` and `build`. The teleport test may not pin the "teleport clears pending motion" step in `BotConnection.record` (implementer's note).

## Spec Change Log

## Review Triage Log

| # | Layer | Finding | Verdict | Route | Evidence |
|---|-------|---------|---------|-------|----------|
| 1 | verification | Foreign entity-motion packets never tested (`ownEntityId` guard) | medium | patch | Pre-verified: dropping the guard passes every test; bots would take tracked entities' knockback. |
| 2 | verification, blind | Explosion knockback, teleport reset of pending motion, motion-then-push order untested | medium | patch | Pre-verified: deleting either branch keeps all tests green; README/Javadoc promise both. |
| 3 | verification, blind | Disengage on an invalid target or one in another world untested | medium | patch | Pre-verified: `walkTo` throws for an other-world goal, so a dropped check throws every tick with no test failing. |
| 4 | verification | Restart-only-after-goal-moved rule not pinned | medium | patch | Pre-verified: "always re-walk" (A* every tick) or "never restart" both pass all tests. |
| 5 | blind | No unit test for cooldown < 1, out-of-reach, "never writes movement keys" | low | reject | Cooldown and reach are asserted on every hit of the chase IT; the controller has no movement-key call to test. |
| 6 | blind | Respawn does not reset client velocity | maybe-false | reject | A respawn is followed by a position packet, which clears pending motion and resets velocity via the teleport ack; would need a respawn trace showing motion after it. Low if true. |
| 7 | blind | Goals off the ground; a stuck walker next to a still target is never retried | maybe-false | defer | Unverified medium: needs a finder probe with a mid-air goal and a target that stays put out of reach. 6.2's real maps will show it. |
| 8 | blind, edge-case | Retreat point in another world throws every tick | false | reject | Loud failure on a caller error, as documented; no reachable path shown. |
| 9 | blind | `MeleePositioning.goal` Javadoc puts `@throws` on every implementation, contradicting "called with valid arguments" | low | patch | Direct Javadoc correction: move the `@throws` to the shipped factories. |
| 10 | blind | `noHitThroughAWall…` reads `hits` (ArrayList) off the main thread in `awaitUntil` | low | patch | Real data race in the test; direct correction (read via `onMain` or a thread-safe list). |
| 11 | blind | BRAIN winning over the controller's hands untested | false | reject | The port's per-group priority for hands is pinned by `BotControlPortIT` (Story 5.1); the controller adds no hands logic of its own. |
| 12 | blind | Vi6 planning files missing from the diff | false | reject | The review diff excluded BMad artefacts on purpose; `deferred-work.md` holds the sprint-story entry in the working tree. |
| 13 | blind, edge-case | Engaging the body itself or an undamageable target | low | reject | Caller error, unlikely in practice; a guard needs a new `Body` identity read (public surface). |
| 14 | blind | Disengage tests check state, not silence; side tests skip the fail-move check | low | reject | `aDisengagedControllerLeavesTheLookToTheWalker` shows the look returns to the walker from the next tick; the chase IT checks fail-moves. |
| 15 | edge-case | Standoff beyond reach never attacks | false | reject | Intended: the caller sets the standoff (keep-distance stays possible as a policy). |
| 16 | edge-case | A custom policy returning `null` gives an NPE instead of an IAE | low | reject | Caller error; it still fails loudly. |
| 17 | edge-case | A dead body keeps aiming and attacking until respawn | maybe-false | reject | The server ignores a dead player's attacks; would need a log of a dead bot's interact packets causing a kick. Low if true. |
| 18 | edge-case | A relative teleport (delta flags) should keep velocity, not reset it | low | defer | Pre-existing: `sendAcks` already reset the client velocity on every teleport before this story. |
| 19 | verification | `NekotineCore/AGENTS.md` says `core/src/test` is all commented out | low | defer | Agent-context file; `PathWalkerTest` and `MeleePositioningTest` now run. |

## Verification

**Commands:**
- `NekotineCore`: `gradlew.bat build integrationTest` (3 consecutive runs) -- expected: green, `MeleeControllerIT` passes each time.
- Vi6Clean: `gradlew.bat` then `gradlew.bat build` -- expected: green with the bumped gitlink.
