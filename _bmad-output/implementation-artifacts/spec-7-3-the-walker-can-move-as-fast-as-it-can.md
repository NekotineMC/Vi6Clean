---
title: 'Story 7.3: The walker can move as fast as it can'
type: 'feature'
created: '2026-12-06'
status: 'done'
baseline_commit: '5cb1b1ba4b536bd065102fc7e0873df88db3ce67'
nekotinecore_baseline_commit: '362ef89fa765ce471081cdae46e3304b35c241b1'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The walker only walks or sprints. A sprint-jumping player outruns a sprinting bot (about 0.32 against 0.28 blocks per tick), and a hungry bot at `SPRINT` pace still sprints, because its first sprint press ignores food (deferred from Story 7.1).

**Approach:** Add `Pace.FASTEST`. At this pace the walker decides on every tick how to move: it sprint-jumps on straight flat stretches with headroom where the jump lands before the stretch ends, sprints elsewhere, and walks when the body cannot sprint. It only holds keys (sprint, jump); the bot's own physics give the jump boost. `Body` gains `canSprint()` (the client's food rule), and a bot's first sprint press follows the same rule.

## Boundaries & Constraints

**Always:** `WALK` and `SPRINT` keep their behaviour, except that a hungry bot no longer sends START_SPRINTING on a press. Every movement is a real key held through the control port, with no velocity set (NFR1). A stretch is a run of consecutive path points on one level, each one step in the same axis or diagonal direction, with no door in any point's feet or head block. The walker jumps only when the body stands on the ground on that stretch's level, near its line, with at least `SPRINT_JUMP_REACH` blocks horizontally to the stretch's last point, and the block above head height (y+2) is passable in every column from the body to that point, both side columns included on a diagonal. The jump key is held while those conditions hold, so the body jumps again as soon as it lands. The walker decides inside, through a private movement choice, so callers never change when a movement is added. A body in the air over a flat point it passes counts as having reached that point.

**Never:** No gap jumps (7.4), no any-angle stretches (7.5; the stretch scan extends to them then), no sneak points (7.9 adds them to the stretch end rules), no path cost by pace (7.4), no Vi6 changes (7.6). No head-hitter jumps. Path search and `PathRule` stay as they are.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Open corridor | FASTEST, food > 6, straight flat run with headroom | Sprint held, jumps repeated until within reach of the end, then sprints to it; fewer ticks than SPRINT |
| Low ceiling | Same run, ceiling at y+2 | Never jumps; same as SPRINT |
| Turn, step, drop or door ahead | Stretch ends within `SPRINT_JUMP_REACH` | No new jump; the body lands before the stretch end and takes the next move normally |
| Diagonal run | Diagonal flat stretch, sides open at y+2 | Sprint-jumps along it; with a side's y+2 solid, no jump |
| Hungry | FASTEST, food <= 6, no mayfly | Walks: sprint and jump released, except to climb a step |
| Hungry at SPRINT | SPRINT, food <= 6 | Key held, no START_SPRINTING sent; the bot walks; once food > 6 the resync starts sprinting |
| Short stretch | Fewer than `SPRINT_JUMP_REACH` blocks left | Sprints, no jump |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java` -- `drive()` writes heading, forward, step jump (`STEP_REACH`); `writeMovement()` sets sprint as `forward && pace == SPRINT`; `reached()`/`arrived()` need `level == ys[i]`; `Doors` seam and `WORLD_DOORS` read the live world, with a test seam in the package-private constructor. The class Javadoc "Pace" section says no hungry fallback.
- `.../navigation/Pace.java` -- add `FASTEST`; fix the `SPRINT` doc about food.
- `.../navigation/Body.java` -- add `boolean canSprint()`. Implemented by `bots/.../internal/BotControlPort.java` and by `core/src/test/.../PathWalkerTest.java` `FakeBody`.
- `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotBody.java` -- `apply()` sends START/STOP on every sprint key change; `hasEnoughFoodToSprint()` (food > `SPRINT_FOOD_LEVEL` or mayfly) and `shouldResyncSprint`. `BotPlayer.jump()` already adds the 0.2 sprint boost and re-jumps on landing when jump is held (`JUMP_DELAY`).
- `bots/.../Bot.java` `setSprint` Javadoc and `NekotineCore/README.md` lines 87 and 99 (French) -- describe the press gate and `FASTEST`.
- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathWalkerIT.java` -- `runway(Pace, before)`, `PacedRun`, `RUNWAY_TO`, `spawn`, `Walk`, `MoveEvents.fails`, `structure()`/`clear`; `BotMovementIT` holds the sprint resync ITs (`aSneakingBotDoesNotResendTheSprint`, hungry cases).
- Deferred entry closed: Story 7.1, "A bot's first sprint press sends START_SPRINTING even when a vanilla client could not sprint". Remove it from `deferred-work.md`.

## Tasks & Acceptance

**Execution:**
- [x] `bots/.../internal/BotBody.java`, `Bot.java` -- on a sprint press, send START_SPRINTING only when a client could sprint (forward held, sneak released, enough food or mayfly); a release still sends STOP. Expose the food rule as the body's `canSprint()`.
- [x] `core/.../navigation/Body.java`, `bots/.../internal/BotControlPort.java` -- add and implement `canSprint()`.
- [x] `core/.../navigation/Pace.java`, `PathWalker.java` -- `FASTEST`, the private movement choice, stretch scan, headroom seam beside `Doors`, airborne reach of flat points, `SPRINT_JUMP_REACH` measured in the IT (about one sprint-jump plus a stride to settle); update the Javadoc.
- [x] `core/src/test/.../PathWalkerTest.java` -- unit tests for the matrix: jump held on a long stretch, not within reach, not under y+2, not past a turn, step, drop or door, not beside a blocked diagonal side, not when `canSprint()` is false; airborne flat points reached.
- [x] `bots-test-host/.../PathWalkerIT.java` -- an open corridor and the same corridor with a ceiling at y+2: SPRINT, then FASTEST on each; FASTEST takes fewer ticks than SPRINT in the open corridor and jumps (feet above the floor) there, but never jumps under the ceiling. A corridor with a turn ending in a 1-block drop and a step: FASTEST arrives with no STUCK and no `PlayerFailMoveEvent`. A hungry bot at FASTEST: no sprinting, no jump on the flat.
- [x] `bots-test-host/.../BotMovementIT.java` -- a hungry bot pressing sprint sends no START_SPRINTING and the server does not sprint it.
- [x] `NekotineCore/README.md`, `deferred-work.md` -- docs; close the 7.1 entry.
- [x] NekotineCore gitlink in Vi6Clean -- commit on a NekotineCore branch, then `git add NekotineCore` in the Vi6 story branch.

**Acceptance Criteria:**
- Given a walker at FASTEST pace on a straight open corridor in `bots-test-host`, when it walks it, then it arrives in fewer ticks than at SPRINT pace, with no STUCK report and no `PlayerFailMoveEvent`.
- Given the same corridor with a ceiling at y+2, when a bot walks it at FASTEST pace, then it never jumps.
- Given a turn, step, drop or door ahead, when the walker approaches it at FASTEST pace, then it lands before it and takes it as a normal move, with no overshoot, STUCK or `PlayerFailMoveEvent`.
- Given these tests, when they run 3 times in a row, then they give the same result each time.

## Implementation Notes

- `SPRINT_JUMP_REACH` = 5.0: measured in `PathWalkerIT` on the open runway, a bot's sprint-jump covers 3.7 to 4 blocks (take-off -> landing distances to the end: 24.00->21.38, 21.12->17.42, 17.12->13.21, 12.90->8.94, 8.63->4.67); FASTEST took 74 ticks against 86 at SPRINT.
- The headroom and door reads go through a new `PathWalker.Clearance` seam (`passable`, `door` for any door in `Tag.DOORS`) beside `Doors`; the package-private constructor takes it.
- The airborne reach of a flat point excludes a flat point right after a drop, so a fast fall past a drop point never skips its landing check.
- A press that could not sprint sends nothing and does not reset the resync delay, so the resync starts sprinting as soon as the bot can (forward added later, food restored).
- `BotMovementIT.sneakAndSprintSendOnePacketPerChange` now holds forward with sprint, since a press without forward no longer sends START_SPRINTING.
- Post-review: a bot the server sprints without the food to sprint sends STOP_SPRINTING (key still held), throttled to one every `SPRINT_RESYNC_TICKS` like the resync; a release sends STOP only while the server sprints the bot; `LINE_TOLERANCE` is 0.2.

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | VG | Ceiling IT threshold (0.2) equals the most a head-bump can lift the feet, and the jump key is not recorded | medium | patch: record the jump key in `Walk`, assert it is never held under the ceiling |
| 2 | VG, BH | No IT runs `WORLD_CLEARANCE.door` at FASTEST (AC 3 names a door) | medium | patch: FASTEST runway with a door near its end; arrival, no fail event, no jump held within reach of the door |
| 3 | BH, ECH | `LINE_TOLERANCE` 0.25 + half width 0.3 puts the box 0.05 into side columns the headroom scan never reads | medium | patch: tolerance 0.2 (0.5 - 0.3), so the box stays inside the stretch's columns, as the Design Notes intend |
| 4 | BH, ECH (x2) | A bot already sprinting when its food drops to 6 or below keeps sprinting (a client sends STOP); contradicts the matrix "Hungry at SPRINT ... the bot walks" and the new docs | medium | patch: `BotBody` sends STOP_SPRINTING once when the server sprints a bot holding sprint without enough food, as a client; IT. Vi6 asthma (7.6) hits this case |
| 5 | ECH | A release after a press that sent no START still sends STOP_SPRINTING (spurious toggle event, a client sends nothing) | low | patch: send STOP on a release only while the server sprints the bot; one-line condition, introduced by the press gate |
| 6 | BH | Javadoc says jump is held through the air; the code releases it in the air and presses it on the first grounded tick | low | patch docs: same jump timing (`BotPlayer.jump()` runs before `travel`, so the re-jump lands on the next tick either way); direct wording fix |
| 7 | BH | Turn/drop/step IT never checks overshoot (AC 3) | low | patch: assert the body never passes the strip's end before the turn |
| 8 | BH | `Body.canSprint()` is a new abstract method on a public interface; commit not marked breaking | low | patch: reword the NekotineCore commit as `feat(navigation)!` with a BREAKING CHANGE footer (not pushed yet) |
| 9 | BH | A low ceiling anywhere on a stretch cancels every jump on it, unlike a door, which shortens it | low | rejected: the frozen Always rule asks for y+2 passable in every column to the stretch's last point; changing it edits frozen intent (raise in 7.5/7.6 if chases show it) |
| 10 | BH | Per-tick headroom scan unbounded; `getBlockAt` could load chunks | low | rejected: a few dozen reads per bot tick on long stretches, only after the geometry checks pass; paths come from A* over loaded chunks; no chunk load shown |
| 11 | BH | `couldStartSprinting` lacks `isAlive()` | low | rejected: a dead bot pressing sprint is not an everyday case and the fix adds a guard |
| 12 | BH, ECH | Airborne reach of flat points also applies at WALK and SPRINT | false | the frozen Always states it without a pace qualifier; at WALK/SPRINT it only advances the cursor over a point the body is above (knockback), which is right |
| 13 | BH | No diagonal IT at FASTEST | low | rejected: unit-tested; A* guarantees diagonal sides open at feet and head, and the spec's IT task does not ask for it |
| 14 | BH | Unit gaps: door in a feet block, door at `from`, diagonal tolerance, body behind `from` | low | rejected: feet and head share one door check; a door at `from` delays jumping by one point; no defect shown |
| 15 | ECH | Body behind `from` (after adopt) jumps under a column never scanned | low | rejected: `adopt` sets `from` to the point nearest the body, so the body stands in or beside its column; the path start is the body's position |
| 16 | ECH | A refused press within 10 ticks of a STOP delays the sprint start up to 10 ticks | low | rejected: hungry/no-forward presses are rare and the fix adds state |
| 17 | BH | Spec and sprint-status still `in-progress` | false | spec moved to `in-review` at step 4; sprint-status moves to `review` at step 5 |
| 18 | BH | Verification results not recorded in the spec | false | recorded at step 5 (Verification Result), as in Story 7.2 |

## Design Notes

Only y+2 must be open: a full jump lifts the head to y+3.05, so a ceiling at y+3 clips the top of the arc and lands the body a little early, which is safe. The "near its line" check (lateral offset within about 0.25 block) keeps the body's box inside the stretch's columns. Landing speed is above sprint speed, so `SPRINT_JUMP_REACH` leaves a stride of ground before the stretch's end for the body to settle at sprint speed. That way a turn at FASTEST overshoots no more than one at SPRINT.

## Verification

**Commands:**
- `cd NekotineCore && gradlew.bat build` -- expected: green
- `cd NekotineCore && gradlew.bat integrationTest --rerun-tasks` 3 times -- expected: green each time
- `gradlew.bat` then `gradlew.bat build` in Vi6Clean -- expected: green; `gradlew.bat integrationTest` green (soak test unaffected)

## Verification Result

- NekotineCore: `gradlew build` green; `gradlew integrationTest --rerun-tasks` green 3 times in a row (after the review patches).
- Vi6Clean: `gradlew` and `gradlew build` green. `gradlew integrationTest` failed twice on `Vi6FleeIT.aThiefKeepsRoamingWithAnInvisibleGuardInSight` ("only 9 ticks with the invisible guard in sight and range", needs 10), the pre-existing flake deferred under Story 7.1 (Vi6 never sets a pace); the test passed 3 isolated runs in a row. Every other Vi6 integration test passed.
