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

### Tasks

- [x] A guard with no target moves at `FASTEST`; tests and README follow.
- [ ] 4-bot and 6-bot games on the dev server; the Hangar crate (154 9 111) and the end rod (106 10 175) again.
- [ ] `dev-server-check-7-11.md`, compared with `dev-server-check-7-26.md`.
- [ ] Everything 3 times in a row on the final code, the soak test, the full sweep (identical reports) and `ParkourReachIT` included.

The NekotineCore branch starts from the merge commit of its PR 48 (Story 7.27), whose content is the same as the commit pinned before.

### Open work that names this story, Epic 7 or its stories

Tasks, from `deferred-work.md`:

- [ ] Story 6.3, the Hangar crate at 154 9 111: check on the dev server, then close or retarget. `dev-server-check-7-26.md` saw it fixed with a guard that chases; what is new is a guard that also roams at `FASTEST`.
- [ ] Story 7.26, the leap `100 18 154 -> 102 18 154` towards Couloir: say whether a game shows it. The fix or refusal is decided at the retrospective.
- [ ] Story 7.30, the ledge at `112 14 142` near the Camion exit: say whether a game shows it.

Looked for in the games, not fixed here: 7.7 (the two entries on the count of a guard that cannot reach its thief), 7.16 (a leaving thief that cycles exits; bots that stand still while a search runs), 7.26 (routes out of the search box; areas nobody can walk to), 7.13 (exceptions of FAWE when a bot joins).

Not done here; they stay open. Guards now sprint all round, so they meet the `FASTEST` shapes more often. The full sweep covers that: it walks the special moves of the guards' routes at `FASTEST` between all roam areas, and its known failures are listed. The games are watched for any other fall or stop.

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
- `Vi6PaceUpIT.aGuardDoesNotPaceUpToAGoalOnlyASprintJumpReaches` is now `aRoamingGuardIsAlwaysAtFastest`: the guard reaches the goal that only a sprint jump reaches, at `FASTEST` on every tick and in every search, and is back at `WALK` once halted. `aRoamingGuardGivesUpAGoalNoPaceReaches` keeps the case the old test had, a partial path then another goal.

### A guard that stood still for the rest of the round

The first 6-bot run on the dev server (24 games) showed it twice, in games 9 and 22: a guard sprinted into the roam area `113 12 186`, stopped at `113.44 12 185.96` and never moved again, 37 s and 40 s until the game ended. Placed there by hand, a guard stayed, 2 times of 2.

- **Cause.** The walker reports `ARRIVED` in the goal's cell and lets go of its keys, and at a sprint the body coasts on for about 0.4 of a block (known since Story 7.23, `deferred-work.md`). Here its centre crosses into the cell of the glass pane behind the goal. The search takes that cell for a post cell, which a body leaves only along the pane, and a log on one side and stairs beside the next pane close both ways. Every search from there gives a path of one point: to three goals out of three, at both paces, from z 185.99 down to 185.8, while all are reached from 186.02.
- **This story brings it out.** The coast is about 0.2 at a walk, and until now only a guard in a chase sprinted. So it is fixed here, though the fault in the search is older.
- **Fix, in NekotineCore.** `AStarSearch.search` starts again from the floor beside the body, the one its box stands on, when no move at all leaves its own cell. Every other search runs once and answers as before, one whose body is already nearest an unreachable goal included. The coast itself is unchanged and its entry stays open.
- **Tests, red on the old search:** `AStarSearchTest.aBodyWhoseCentreRestsInAPanesCellStartsOnTheFloorBesideIt` (with `aBodyAlreadyNearestAnUnreachableGoalStaysInItsOwnCell` for the searches left alone), and on the real map `Vi6PaceUpIT.aGuardAtRestInTheCellOfAPaneWalksOn`.
