---
title: 'The movement physics have their own package'
type: 'refactor'
created: '2026-12-27'
status: 'review'
context: []
---

## Intent

**Problem:** `navigation` and `navigation.astar` import each other. `BlockModel`, `ParkourReach` and `SwimReach` say what a block is to a body and what a body can do: nothing in them is about A*.

**Approach:** item [07](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/07-physics-package.md). They move to `fr.nekotine.core.navigation.physics`.

## Settled

- Nothing in `navigation` imports `navigation.astar`, tests aside. `AStarSearch` no longer imports `PathWalker` for a number: what both need (`SPRINT_JUMP_REACH`) lives with the physics.
- A member becomes public only if another package calls it, and then has a Javadoc that says what it answers. The list is here, for the adopter guide.
- The move is one commit in which files only move and imports change. What becomes public, and comments that name a story (the rest of item 53), come in commits of their own.
- `BlockModelTest` moves with its class.
- Vi6Clean's imports, the adopter guide, `NekotineCore/README.md` and `AGENTS.md` follow where they name the old package.
- No behaviour changes: no number changes.

## For Story 8.2

API change: the package of the three classes, and what became public.

**Moved** from `fr.nekotine.core.navigation.astar` to `fr.nekotine.core.navigation.physics`: `BlockModel`, `ParkourReach`, `SwimReach`.

**Became public**, all in `ParkourReach`, all because `AStarSearch` calls them:

| Member | What it answers |
|---|---|
| `shelf` | How much of the fall a raised landing takes off the flight |
| `comesDownUnder` | Whether the body gets under a ceiling over its landing |
| `seamReaches` | Whether a jump under a ceiling still reaches, from where the walker presses the key |
| `arcCoversLip` | Whether such a jump is still high enough at the landing's edge |
| `lands` | Whether the landing is low enough below the top of the jump |

**Moved constant:** `PathWalker.SPRINT_JUMP_REACH` is `ParkourReach.SPRINT_JUMP_STRETCH`, 5.0 as before. Beside `REACH` and `WALK_REACH`, the old name would have said how far a jump carries; it is how much of a stretch must be left.

## Done

- Nothing in `navigation` or `navigation.physics` imports `navigation.astar`, tests aside. `AStarSearch` still imports `PathWalker`, for links in its Javadoc only.
- Only `astar` is one way now: it needs the two others, and neither needs it. `navigation` and `navigation.physics` still need each other: the walker uses the physics, and `BlockModel` uses `BlockView`.
- `SwimReach.MAX_RISE` was worked out from `AStarPathFinder.DEFAULT_MARGIN`. It now writes its 15, so that the physics do not import the search. The new test `aDefaultSearchSeesTheSurfaceOfTheDeepestRise` fails if the finder's margin gets too small for it.
- The comments of the moved files name no story, review or work package. Numbers that a later measurement had replaced, and names of reports, are gone with them: two reports of `SwimReachIT` that were never committed, and `measure-7-16-move-times.md`, which is in git at `7316072`.
- `NekotineCore/README.md` names the new package. The adopter guide and both `AGENTS.md` never named the old one.

| Commit in NekotineCore | |
|---|---|
| Open what the search asks of the physics | The members above, the two numbers |
| The movement physics have their own package | Four renames; else imports and names of the package |
| The physics say what is measured, not in which story | Comments only |
| `SPRINT_JUMP_STRETCH` says what it measures | The new name |
| The physics' comments say what is true, after review | Comments, and the assertion of Story 9.7 |

## Checks, on the final code

Run before the review, whose fixes change one name, comments and tests, and before the fix of `find` told in the spec of Story 9.7. The orchestrator runs the full checks after them.

| Check | Result |
|---|---|
| Class files of `navigation`, before the move and after | 55 classes, the same but for the package name |
| Class files before Story 9.6 and after 9.8 | Four differ: `PathWalker`, `AStarPathFinder`, `AStarSearch`, `ParkourReach` |
| NekotineCore `:core:test` | Green 3 times, 662 tests |
| `gradlew build compileIntegrationTestJava`, both repositories | Green; 122 unit tests in Vi6Clean |
| `PathFinderIT`, `PathWalkerIT` | Green, 69 and 96 tests |
| `Vi6NodeBudgetIT` | Green |
| Sample of the route sweep against Story 9.5 | All five reports the same, byte for byte |
| The search's answers for the 45,320 pairs | The same as Story 9.4's, md5 `24665f41...` |

Not run: the full sweep, `ParkourReachIT` and the rest of the integration suites. No timing was taken: the bytecode of the search itself did not change.

## Departures

- `BlockModelTest` and its block shapes are public: the search's tests use them from the other package.
- Older specs and refactoring items keep the old package name: they tell what was true then.

## Review

An independent review of Stories 9.6 to 9.8 found no change of behaviour. Its points on this story, all fixed:

| Finding | Fix |
|---|---|
| `ParkourReach.shelf`: false for a jump lower than the rise, no summary, no `apex` | Rewritten |
| `SwimReach`: `STEP_KICK` said that a float kicks and that it does not; `FLOAT_HIGH` cited rounds older than the walker's way out | The first says when; the clause is gone from the second |
| `SPRINT_JUMP_REACH` is no reach | `SPRINT_JUMP_STRETCH` |
| `seamReaches` linked to a member that is not public | Said in words, in `arcCoversLip` too |
| `MAX_RISE`: what to do when the finder's margin changes | Said, for a smaller and a larger one |
| `W5M` names nothing | `measureLeafTakeoffs`, in `PathWalker` too |
| Item 09 named the old path of `BlockModel` | The new path |
| This spec: the committed report, and which packages need each other | Above |

## Full checks, once, on the final code

Stories 9.6, 9.7 and 9.8 together, 2026-12-27, on freshly staged servers. NekotineCore: `gradlew build` green, 662 unit tests; whole integration suite with `-Pnekotine.measurePhysics` green, 309 tests, none skipped. Vi6Clean: `gradlew build` green, 122 unit tests; whole integration suite with the full sweep green, 228 tests, none skipped. All ten reports of the sweep are the same as Story 9.5's, byte for byte, and so are the search's answers for the 45,320 pairs (md5 `24665f41...`).
