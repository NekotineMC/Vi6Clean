---
title: 'The unattended run shows the movement gains'
type: 'feature'
created: '2026-12-24'
status: 'in-progress'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A guard sprints only while it fights or searches a thief, and walks the rest of the round. Nobody has watched whole games since the clicks, the search, the landings and the hops were fixed (Stories 7.28, 7.29, 7.25, 7.30).

**Approach:** Story 7.11 of `epics.md`, whose acceptance criteria are the contract. A guard with no target walks and searches at `Pace.FASTEST`, also when it goes back to roaming. Unattended 4-bot and 6-bot games are then played on the dev server with the new jar and summarized, good or bad, in `dev-server-check-7-11.md`. Every suite of both repositories runs 3 times in a row on the final code.

**Non-goals:** the thieves' pace rules (Story 7.21), any fix of a failure this story did not cause (it goes to `deferred-work.md`), the roof leap towards Couloir (decided at the retrospective), `epic-3-retro-item-5` and `epic-4-retro-item-8`.

</frozen-after-approval>

## Implementation Notes

### Open work that names this story, Epic 7 or its stories

Tasks, from `deferred-work.md`:

- [ ] Story 6.3, the Hangar crate at 154 9 111: check on the dev server, then close or retarget.
- [ ] Story 7.26, the leap `100 18 154 -> 102 18 154` towards Couloir: say whether a game shows it. The fix or refusal is decided at the retrospective.
- [ ] Story 7.30, the ledge at `112 14 142` near the Camion exit: say whether a game shows it.

Looked for in the games, not fixed here: 7.7 (the two entries on the count of a guard that cannot reach its thief), 7.16 (a leaving thief that cycles exits; bots that stand still while a search runs), 7.26 (routes out of the search box; areas nobody can walk to), 7.13 (exceptions of FAWE when a bot joins).

Not done here, no game is expected to show them; they stay open:

| Stories | Entries |
|---|---|
| 7.1 (and 1.6) | sprint resync with another key; sneak resync |
| 7.5, 7.18 | two rises almost together; posts on opposite sides; crossing post cells |
| 7.6 | an assertion inside `onMain` that may not fail its test |
| 7.10, 7.13 | the leave timeout of `Vi6StealIT`; the paperweight lock; the FAWE workaround |
| 7.14, 7.24 | falls onto rungs; the Hangar shaft ladder downwards; climbing coverage; a ladder's open side |
| 7.16, 7.22, 7.23, 7.25, 7.29, 7.30 | shapes of leaps and landings with no known map case |
| 7.20 | closing a trapdoor to stand on it: after Epic 8 |

Open action items of `sprint-status.yaml`: `epic-3-retro-item-5` and `epic-4-retro-item-8` are non-goals; the items that name Epic 7 (`epic-6-retro-item-11`, `-12`) are done.

### The guard's pace

`RoamingBrain` sets `Pace.FASTEST` on a guard's walker each time it picks a goal, before the walk starts, so its first search is already at that pace. It is there and not in `ChaseBrain` because every way back to roaming (a dead, lost or unreachable thief, a new round) goes through a new goal. A halted guard is still back at `WALK`. The thief's code is unchanged.

Tests that expected a walking guard, changed because of the human decision of 2026-12-13:

- `Vi6ChaseIT`: `FASTEST` once the guard roams again, after its thief is dropped, dies or is lost.
- `Vi6PaceUpIT.aGuardDoesNotPaceUpToAGoalOnlyASprintJumpReaches` is now `aRoamingGuardIsAtFastestFromTheStart`: the guard reaches the goal that only a sprint jump reaches, and every search of it is at `FASTEST`.
