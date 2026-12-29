# Bot branch refactors: brief for the orchestrator

You coordinate the refactors of the bots' code, on the `bot` branch of Vi6Clean and NekotineCore. This file gives the order, the rules and what to hand to each worker. Each item has its own file with the details. The full list, older code included, is in [README.md](README.md).

**Goal:** the same bots, in code that a person can read and other projects can reuse. No item here changes what a bot does.

## Before anything else

1. Read `AGENTS.md`, `NekotineCore/AGENTS.md`, and the item's own file.
2. Check what is true now. This was written on 2026-12-25 at Vi6Clean `c45d154`, NekotineCore `8dc950c`. Look at `sprint-status.yaml`, the open pull requests and `git worktree list`.
3. **Check that Story 8.5 is `done`** in `sprint-status.yaml`. The queue runs between Stories 8.5 and 8.2, inside Epic 8's time (human decision 2026-12-25, later than the first one, which said after Epic 8).
4. Compare the item with the code again. Story 8.5 reorganised `AStarSearch`, and Story 8.3 changed `RoamingBrain`. Correct the item's file before you write a spec.

## Decisions already made

Do not reopen these. If one blocks you, ask the human.

- **All of this comes after Story 8.5 and before Story 8.2, the adopter guide. 01 first, and 02 second** (2026-12-25).
- **The test faults of lane T come before everything else here** (2026-12-25).
- **NekotineCore is a library.** Do not remove an ability because Vi6Clean or Solar Industries does not use it. Item 04 is rejected for that reason.
- **A walker follows any Paper `PathResult`,** with or without hints (architecture decision AD-6).
- **One method per kind of move** in the walker and the search. No class or interface per move (Stories 7.27 and 8.5). The move *description* of item 01 is data, not behaviour, so it does not break this rule.
- **These refactors run on `bot`** (2026-12-25). `bot` goes back to `main` after them, see [33](33-merge-bot-into-main.md).

## The queue

A lane is a set of files that only one worker edits at a time. Inside a lane, finish and merge an item before starting the next.

### Lane T: the tests, before lane A

The safety net has holes. Close them before you change the walker.

| Order | Item | Start when | Done |
|---|---|---|---|
| 1 | [74](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/74-walk-tests-hide-exceptions.md) Walk tests stay green when the walker throws | Story 8.5 done | [x] |
| 2 | [78](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/78-checks-that-can-be-skipped.md) Tests that can pass without checking anything | Same | [x] |
| 3 | [75](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/75-keep-alive-test.md) The keep-alive test, and [77](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/77-tests-that-depend-on-speed.md) tests that depend on speed | Same | [x] |
| 4 | [79](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/79-split-the-large-tests.md) Split the largest test files | 74, 77 and 78 merged | [x] |
| 5 | [80](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/80-search-prices-tested-twice.md) Search prices tested twice | 79 merged. Can also wait | [x] |

### Lane A: navigation in NekotineCore, strictly one after the other

| Order | Item | Start when | Done |
|---|---|---|---|
| 1 | [01](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/01-path-carries-move-geometry.md) The path carries the geometry of its moves (with [76](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/76-pin-the-hop-records.md) first, and [49](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/49-walker-tests-with-real-moves.md)) | 74, 78 and 79 merged | [x] |
| 2 | [02](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/02-track-as-a-list-of-points.md) `Track` becomes a list of points | 01 merged | [x] |
| 3 | [03](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/03-plain-paths-read-in-one-place.md) Plain paths are read in one place | 02 merged | [x] |
| 4 | [10](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/10-one-search-entry-point.md) One way to start a search | 03 merged | [x] |
| 5 | [07](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/07-physics-package.md) Physics in its own package | 10 merged | [x] |
| 6 | [11](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/11-keys-for-this-tick.md) One "keys for this tick" record | 07 and lane B merged | [x] |
| 7 | [09](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/09-shared-body-constants.md) Shared body size and heading formula | 11 merged | [x] |

### Lane B: the brains in Vi6Clean, one after the other

| Order | Item | Start when | Done |
|---|---|---|---|
| 1 | [13](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/13-split-chase-brain.md) Split `ChaseBrain` | Story 8.5 done | [x] |
| 2 | [12](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/12-roaming-brain-states.md) `RoamingBrain` names its states | 13 merged | [x] |

Lane B may run beside lane A: they edit different files. The full checks of the two lanes never run at the same time.

### Lane C: small jobs, in any order

| Item | Start when | Done |
|---|---|---|
| [14](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/14-test-switch-in-bot-body.md) Test switch out of `BotBody` | Story 8.5 done | [x] |
| [99](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/99-bots-unchecked-reflection.md) The self-test checks the reflective access | Story 8.5 done | [x] |
| [50](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/50-measurements-on-request.md) Measurements only on request | Story 8.5 done | [x] |

### Not in the queue

- **Habits, for every worker:** [51](51-route-sweep-as-reference.md) and [52](52-test-names-and-helpers.md).
- **Parked, needs the human:** [05](05-block-known-bad-moves.md), [06](06-cache-the-block-grid.md), [08](08-navigation-module.md).
- **Covered by Story 8.5:** [53](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/53-astarsearch-comments.md) and [54](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/54-expand-by-standing-place.md). Closed 2026-12-25: the few story names left in comments go with 01, 07 and 13.
- **After the queue:** [33](33-merge-bot-into-main.md).
- **Rejected:** [04](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/04-remove-unused-jumps-rejected.md).

## For each item

1. **Story.** The stories are in Epic 9 of `epics.md`, which runs between Stories 8.5 and 8.2. A story may cover several items.
2. **Deferred work.** Search `deferred-work.md` for `PathWalker`, `AStarSearch` or the class you touch. List each hit in the spec as a task or an explicit non-goal.
3. **Spec.** Short, from the item's file. The `bmad-build` skill fits. Settle the open questions the file names before any code.
4. **Baseline.** For lane A, run the full route sweep on the code before the change and keep its reports, as [51](51-route-sweep-as-reference.md) explains. One baseline serves until something else changes how bots move.
5. **Work** in a new worktree from `bot`, with a branch in NekotineCore as well when it changes. One worker edits. Commit in small steps that each leave the tests green.
6. **Review** by an agent that did not write the code. Give it the item's file and the diff.
7. **Full checks,** once, on the final code. `AGENTS.md`, "How often to run the tests", says which ones. Never run Gradle in two sessions at once.
8. **Pull requests** into `bot`, NekotineCore first, then Vi6Clean with the new submodule commit. Do not merge: the session that coordinates the sprint reviews and merges them, as the human asked.
9. **Close.** Tick the row here, update the status in the item's file and in [README.md](README.md), and write deferred findings to `deferred-work.md`.

Use Opus for the agents that write or review code.

## What to give a worker

Copy this and fill in the item:

> Do item NN of `_bmad-output/refactors/`. Read `AGENTS.md`, `NekotineCore/AGENTS.md`, `_bmad-output/refactors/NN-....md` and the story's spec. Behaviour must not change. Only edit the files the spec names. If you find a bug, write it down and leave it. Keep temporary files under the worktree's `build/`. When you finish, report the commits, the tests you ran with their results, and every place where you did not follow the spec.

For item 01, add: do steps 0 (pin), 1 (carry) and 2 (compare) first, then stop and report the list of differences. The switch starts only when each difference has an answer.

## Stop and ask the human when

- a trace or a search answer changes and you cannot explain it;
- the list of known failures of the route sweep would grow;
- an expectation in an existing test would have to change, apart from the fixtures that 01 and 49 name;
- an architecture decision needs new words: AD-6 for 01, AD-4 for 11, AD-1 for 08;
- a public method of NekotineCore would disappear and the item's file does not say so;
- another session is editing the same files.

## Finished when

- Lanes T, A, B and C are ticked.
- Each item that changes the API (01, 07, 10 and 11) lists the change in its story, for Story 8.2, which rewrites the adopter guide after this queue.
- The full sweep gives the same traces as the first baseline, or each difference is written down.
- A person who has never seen the walker can explain, from the code alone, how a bot makes one jump.
