---
title: 'The guard and the thief have their own brains'
type: 'refactor'
created: '2026-12-25'
status: 'review'
context: []
---

## Intent

**Problem:** `ChaseBrain` holds a guard that chases and a thief that flees. They never run together, share few fields, and are explained in one Javadoc.

**Approach:** Item [13](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/13-split-chase-brain.md). `GuardBrain` chases, `ThiefBrain` flees, each with its own fields, constants and Javadoc. `ChaseBrain` stays as the brain of the in-map phase: it owns the roaming brain, chooses by team on each tick and halts the side that stops.

**Non-goals:** any change of behaviour, `RoamingBrain` (Story 9.10), the yaw formula and the half width (Story 9.14).

## Settled

- No behaviour changes, down to the order of the calls on the walker, the controls and the random source. In a tick the side that stops is ended before the other acts, as today. Neither side changes when it stops for another reason than today.
- The guard's clock counts every tick of the brain, also those where the bot is no guard: a dropped thief is ignored for the same length of time as today.
- `halt` forgets the ignored thief; changing side does not.
- The exit spots both sides use (`inBoxSpots`, read once per map and only when first needed) have one source.
- `ChaseBrain` offers its two sides and its roaming brain; it does not repeat their accessors. Tests reach them through it. A test changes in how it reaches a value, never in what it expects.
- Comments that name a story in the files touched lose the name and keep the reason (item 53's rest).

## Tasks

- The split.
- A test of a bot that changes team between two rounds, both ways: the old side is halted (not fleeing; no target), and the new one works.
- A test that the guard gives up only after `LOSE_TICKS` in a row (`deferred-work.md`, 6.2): deleting the counter's reset must make it fail. Close the entry.

## Open work that names `ChaseBrain`

Non-goals, each a behaviour of its own: see the list in the implementation notes.

## Implementation Notes

- **`ChaseBrain`** (102 lines, 668 before) owns the roaming brain, chooses by team and ends the side that stops. `guard()`, `thief()` and `roaming()` are its only accessors.
- **`GuardBrain`** and **`ThiefBrain`** each hold their own fields, constants and Javadoc. Their methods are the old ones, moved; `endFlee` is now `ThiefBrain.halt`. They are no `BotBrain`: `ChaseBrain` gives them the game, the map and the world it has just checked.
- **The clock** stays in `ChaseBrain`, which counts every tick and hands it to the guard.
- **`InBoxExits`** is the one source of the exit spots, made once per `ChaseBrain` and given to both sides.
- A line by line comparison of the old class with the four new ones shows only the renames, the new constructors and the choice by team.
- The two tests of a team change end one round and start the next in a single tick. With a tick in the lobby, `PhaseBrain` would halt both sides itself and the tests would pass without the choice by team doing anything.
- README and item 9 of the refactors name the new classes.

### Open entries of `deferred-work.md`

- Closed: the guard's lost count (6.2).
- Non-goal, now named `ThiefBrain.walkFlee`: a fleeing thief stops while its next search runs (7.16).
- Non-goals that name no class of this story but its behaviour: `Vi6ChaseIT.aGuardGivesUpAThiefLostForLoseTicks` may flake (6.2, in the hands of another story); a thief at rest in the closed cell of a pane is reached to one block only (7.11).
- The other entries that name `ChaseBrain` are closed. They keep the old name, as history.

### Proofs

| Change planted | Test of `Vi6ChaseBrainIT` that fails | How |
|---|---|---|
| The reset of the guard's lost count deleted | `aGuardThatSeesItsThiefAgainCountsTheNextLossFromZero` | the thief still counts as lost after 239 ticks, though in sight |
| A bot turned thief does not end its guard side | `aGuardThatBecomesAThiefDropsItsTargetAndFlees` | it keeps its target |
| A bot turned guard does not end its thief side | `aThiefThatBecomesAGuardStopsFleeingAndChases` | it is still fleeing |

### Results, 2026-12-25

`gradlew test`: 122 tests green. Three runs in a row, all green: `Vi6ChaseBrainIT` (3), `Vi6ChaseIT` (17), `Vi6FleeIT` (12), `Vi6PaceUpIT` (18), `Vi6RunCatchIT` (1), `Vi6BotBrainIT` (7), `Vi6SoakIT` (3). On the final code, once: `gradlew build` green with 122 unit tests, and the whole integration suite green, 228 tests with 1 skipped, the full route sweep, which runs on request.

### Departures

- The spots' source is a class of its own, so `ChaseBrainTest`, which only tested them, is now `InBoxExitsTest`. Its expectations are the same.
- `RoamingBrain` keeps the one comment that names a story: it was not touched. Closed 2026-12-25 by Story 9.10: the comment names no story any more.

### Review, 2026-12-25

| Finding, all low | Verdict | Outcome |
|---|---|---|
| `Vi6ChaseBrainIT` depends on how fast the test thread wakes up | True. `PaperServer.awaitUntil` also fails after a stall without asking its condition again, so the 3 ticks to stop had the same fault | Every step and deadline runs on the server thread, in ticks; the test thread only waits for the end. The first loss counts from the test's own `hideEntity` |
| Nothing says why `ChaseBrain.tick` calls `disengage` and not `halt` | True | One comment: the thief dropped as unreachable stays ignored |
| The Javadoc of `GuardBrain` lost one reason to disengage | True | Added: no longer a guard in play, or halted |
| Item 53 still counts three comments in `ChaseBrain` | True | Its status line says they are gone |

After these fixes `Vi6ChaseBrainIT` is green 3 runs in a row, the third beside 12 busy loops, and each of the three planted changes, one at a time, fails its own test and no other.
