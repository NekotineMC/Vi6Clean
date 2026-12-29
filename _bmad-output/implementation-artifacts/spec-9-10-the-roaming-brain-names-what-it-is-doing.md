---
title: 'The roaming brain names what it is doing'
type: 'refactor'
created: '2026-12-25'
status: 'review'
context: []
---

## Intent

**Problem:** What a roaming bot is doing must be read from which fields of `RoamingBrain` are set: "walking out through an exit" is `leaveOrder != null && pushTicks > 0`. Each change of activity has to reset the right fields.

**Approach:** Item [12](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/12-roaming-brain-states.md). A private sealed type in `RoamingBrain` names the activities (roaming, stealing, leaving, pushing through the exit), each with only its own data. One `switch` in `tick` gives each activity its own method, which reads from top to bottom.

**Non-goals:** any change of behaviour, `ChaseBrain` and its sides, `PaceUp`, the yaw formula (Story 9.14), the failure report's rules, a class per activity outside `RoamingBrain`.

## Settled

- No behaviour changes: same order of calls on the walker, the body, the random source, the finder and the chat, same tick for each. What outlives an activity (the goal, its rule and mode, the walk's status, the skipped artefacts, the failure count) stays a field of the brain, with a word on why where it surprises.
- Public methods keep their names and answers, `leaving()` while pushing included.
- A state the old fields allowed and the new types cannot hold is listed below, with why it never happened or what the new code does. If one could happen and would now act differently, keep today's behaviour and report it.
- Comments that name a story lose the name and keep the reason.

## Tasks

- The refactor.
- Close the comment on `RoamingBrain` in Story 9.9's spec: nothing names a story in the class.
- List the open entries of `deferred-work.md` that name `RoamingBrain` as non-goals; entries that name a method that is gone name its new place.
- A check of old against new: a throwaway harness or a trace of the walker's goals, keys and brain answers in the seeded integration tests, on the old and the new code.

## Implementation Notes

- **`Activity`**, a private sealed type of `RoamingBrain`, has four records: `Roaming`, `Stealing(artefact)`, `Leaving(order, index)` and `Pushing(leaving, ticksLeft)`. One field, `activity`, replaces `stealing`, `leaveOrder`, `exitIndex` and `pushTicks`.
- **`tick`** keeps its guards, the change of role and the section on the walk that ended, then has one `switch`: `roam`, `steal`, `leave`, `push`. A steal that ends calls `roam`, so the new goal still comes on the same tick.
- `thiefInside`, `resumeRoaming`, `startLeaving`, `nextExit` and `pickArea` are gone, written where they were used. `walkToExit` stays, with three callers.
- What outlives an activity stays a field: the goal, its mode and rule, the status, the skipped artefacts, the failure count, the round's areas and exit spots.
- `skipped` is swept once per tick, before the `switch`. Swept again after a steal ends, it would forget an artefact given up because the thief stepped out of its zone, one tick too early.

### States the old fields allowed

| Old state | New code |
|---|---|
| Stealing while leaving or pushing | Cannot be written. It never happened: a leaving thief returned before the steal, and leaving began only with no steal under way |
| `pushTicks > 0` with no `leaveOrder` | Cannot be written. It never happened: only a leaving thief pushed, and `idle` cleared both |
| `exitIndex` left over with no `leaveOrder` | Gone. It was set to 0 before each use |
| A guard, or a thief outside, with a steal, a walk out or a push | **Can happen**, when a bot changes team in mid-round: `/game team` does not refuse it, and the bot keeps its in-map wrapper. Kept as it was: the activity waits and is taken up again when the bot is a thief inside once more, and `leaving()`, `stealing()` and the failure limit answer meanwhile as before |
| `skipped` swept while leaving | New, without effect: a leaving thief steals no more until `idle` empties the set |

### Bugs found, left as they are

By reading, only after a change of team in mid-round:

- A thief made a guard while it leaves, then a thief again, stands still until it is next idle or halted: `goalMode` stays `GUARD`, so each tick counts as a change of role, which stops the walker and forgets the goal.

It has its entry in `deferred-work.md`. A thief made a guard while it pushes does no harm: the guard's walker releases the keys on that tick. Made a thief again, it stands still for the ticks left of the push, 40 at most, then walks to the next exit.

### Open entries of `deferred-work.md`

Non-goals, both watched in Story 8.1:

- Vi6 leave robustness (7.16): the push loops on a single exit, a leave never checks `canLeaveMap()` again, and the rest of that entry. It said that no live path reaches the change of role without `releasePush`; corrected.
- A bot whose searches all fail says nothing (8.3).

### Proofs

A throwaway harness, not committed, ran the old and the new class side by side on stubs of the game, the walker, the finder and the bot, with the real `PaceUp`. It compared, in order, each call on the walker, the keys, the finder, the random source and the chat, and the brain's four answers after each tick. The rounds are random: roles, zones, captures, phases, spectator mode, stamina, paths, and in one round of three changes of team.

| Code | Rounds | Rounds that differ |
|---|---|---|
| Old against new, 21 million lines of trace | 20,000 | 0 |

Those rounds held 81,780 steals begun, 26,873 pushes (11,834 out of ticks, 12,803 ended by `idle`), 23,180 entries, 51,930 chat messages and 26,095 changes of team while leaving or stealing.

The harness sees each change planted in the new code, over 5,000 rounds:

| Change planted | Rounds that differ |
|---|---|
| `skipped` swept again after a steal | 335 |
| A steal ends without `ARRIVED` | 4,076 |
| A steal ends without the artefact's area as the goal | 2,755 |
| `idle` does not release the push's keys | 2,092 |
| A change of role resets the activity | 1,406 |
| One more tick of push | 1,465 |
| The failure limit does not grow with the exits | 375 |
| Leaving does not tick the walker on its first tick | 3,854 |
| `leaving()` is false while pushing | 2,545 |
| Leaving does not reset the failure count | 1,595 |
| Leaving does not set the goal's mode | 1,077 |
| `skipped` swept for a guard too | 15 |

### Results, 2026-12-25

On the final code, once: `gradlew spotlessCheck test`, 122 tests green, and 86 integration tests green, none skipped: `Vi6StealIT` (2), `Vi6PaceUpIT` (18), `Vi6FleeIT` (12), `Vi6SpawnEntranceIT` (19), `Vi6RoamingIT` (3), `Vi6BotReportIT` (9), `Vi6SoakIT` (3), `Vi6ChaseBrainIT` (3), `Vi6ChaseIT` (17). No test was changed or added.

### Departures

None from what is settled. `stealable` and `headingTo`, each called once, stay as they were: neither was rewritten here.

### Review, 2026-12-25

One independent reviewer found no behaviour change.

| Finding | Severity | Outcome |
|---|---|---|
| A thief made a guard while it pushes does not keep its keys: the guard's walker writes them on the same tick | medium, a false note | Checked in `PathWalker.coastToFirstPath`. The note and the `deferred-work.md` entry are corrected |
| A comment said that an interrupted activity goes on, which a walk out does not | low | Reworded |
| The Javadoc of `push` left out what follows its last tick | low | Added |

### Full checks, once, on the final code

`gradlew build` green, 122 unit tests. Whole integration suite green, 228 tests with 1 skipped: the full route sweep, which runs on request.
