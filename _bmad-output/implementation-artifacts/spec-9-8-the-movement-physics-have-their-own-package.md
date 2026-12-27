---
title: 'The movement physics have their own package'
type: 'refactor'
created: '2026-12-27'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `navigation` and `navigation.astar` import each other. `BlockModel`, `ParkourReach` and `SwimReach` say what a block is to a body and what a body can do: nothing in them is about A*.

**Approach:** item [07](../refactors/07-physics-package.md). They move to `fr.nekotine.core.navigation.physics`.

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

**Moved constant:** `PathWalker.SPRINT_JUMP_REACH` is `ParkourReach.SPRINT_JUMP_REACH`.

## Done

- Nothing in `navigation` or `navigation.physics` imports `navigation.astar`, tests aside. `AStarSearch` still imports `PathWalker`, for links in its Javadoc only.
- `SwimReach.MAX_RISE` was worked out from `AStarPathFinder.DEFAULT_MARGIN`. It now writes its 15, so that the physics do not import the search. The new test `aDefaultSearchSeesTheSurfaceOfTheDeepestRise` fails if the finder's margin gets too small for it.
- The comments of the moved files name no story, review or work package. Numbers that a later measurement had replaced, and links to reports that were never committed, are gone with them.
- `NekotineCore/README.md` names the new package. The adopter guide and both `AGENTS.md` never named the old one.

| Commit in NekotineCore | |
|---|---|
| Open what the search asks of the physics | The members above, the two numbers |
| The movement physics have their own package | Four renames; else imports and names of the package |
| The physics say what is measured, not in which story | Comments only |

## Checks, on the final code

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
