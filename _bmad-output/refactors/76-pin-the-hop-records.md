# 76. Pin what a hop records, before changing it

- **Status:** First commits of [01](01-path-carries-move-geometry.md)
- **Scope:** bot branch, NekotineCore `core`, tests
- **Effort:** medium. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

Refactor 01 turns the numbers a hop records into a description. Today they are hardly tested:

- `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/astar/AStarSearchTest.java` checks exact numbers in six places (3547, 3549, 3637, 3645, 4455, 4457), all on simple hops. Elsewhere it only asks for "more than zero" or "less than the maximum" (3335, 3554, 3555, 3561, 3562).
  Since Story 9.2 they are in `AStarSearchHopTest`: `aParkourHopRecordsItsChargeAndApex` (3547 to 3562), `aParkourHopRecordsItsTakeOffPlateWithItsCharge` (3637, 3645), `aFarPlateRecordsItsExtraCharge` (4455, 4457) and `aCappedArcStillCarriesTheDiagonalCornersItsSeamLeavesRoomFor` (3335). `assertWalkerMakesHop` is there too, and the walker's hop tests are in `PathWalkerHopTest`.
- Nothing pins the charge of a hop round a pillar, the charge of a landing beside a post, or the height under a ceiling.
- No unit test gives a path made by the search to the walker. `assertWalkerMakesHop` (5118) copies the walker's rule instead, and the copy already differs: the walker also refuses a hop under a ceiling at a walk.

## What needs to change

1. Exact values for the three missing cases.
2. A small helper in the test package `astar` gives a searched path as a `HintedPathResult`. `PathWalkerTest` then walks it: search and walker, together, without a server.

## Why

Without these, 01 could record a wrong number and only a long walk on a server might show it.

## How to check it

Change one recorded number, locally. A unit test must fail.
