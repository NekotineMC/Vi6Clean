---
title: 'Path prices are tested once'
type: 'test'
created: '2026-12-25'
status: 'review'
context: []
---

## Intent

**Problem:** `PathFinderIT` checks the cost of paths in 13 places with copied numbers such as 2.8054, which the unit tests of the search check too. One price changed breaks two suites, and the number does not say what it stands for.

**Approach:** item [80](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/80-search-prices-tested-twice.md). Prices are checked in the unit tests, written with the constants they come from. The server tests check points and moves on real blocks.

## Settled

- A price check leaves `PathFinderIT` only when a unit test prices the same lane. Where none does, the unit test comes first. A table here says where each one is covered.
- If a price was the only thing a server test checked, it checks points and moves instead: it must still fail when the real blocks are read wrongly.
- New unit tests go to a class of their own beside `AStarSearchTest`. `AStarSearchHopTest`, `AStarSearchFixture` and every shipped file are not edited: Story 9.4 works on them now.

## Proof

One price changed locally: only unit tests fail. One block kind read wrongly locally: the server test that lost its price check still fails.

## Done

`PathFinderIT` reads no cost any more. The missing prices are in the new `AStarSearchPriceTest`, written with the constants of `AStarSearch` and `SwimReach`.

| `PathFinderIT` test (price check removed) | Unit test that prices the lane | What the server test checks now |
| --- | --- | --- |
| `aStepWithinTheStepHeightCostsAWalk`, 2 checks | `AStarSearchTest.aFullBlockStepIsWalkedWithinTheStepHeightAndJumpedAbove` | Replaced, see the departures |
| `aBodyWalksPastAThinWallPost` | `AStarSearchPostTest.aBodyPassesWallPostsLeaningOverTheVoid` | Points, and 10 walks |
| `aTwoDeepPoolIsSwumThroughAndWalkedOutOf` | `AStarSearchWaterTest.aTwoDeepPoolIsEnteredSwumAndWalkedOutOfAtEveryPace` | Points and moves, as before |
| `aLaneOneBlockDeepIsWaded` (was `...AtTheWadingSpeed`) | `AStarSearchWaterTest.aLaneOneBlockDeepIsWadedAtTheWadingSpeed` | Points and moves, as before |
| `aWaterPlantSurfaceIsSwumLikeWater` | The two-deep pool: the search sees a plant and water as the same cell | Moves, as before |
| `theSunkPoolIsDroppedIntoSwumAndClimbedOutOf` | `AStarSearchWaterTest.aSurfaceOneLevelUnderTheBanksIsReachedByADropAndAClimb` | Points and moves, as before |
| `aBodyStandingInWaterRisesToItsSurfaceAndSwimsOut` | New: `theRiseFromThePoolsFloorToItsSurfaceIsFree` | Points and moves, as before |
| `theLakeIsWalkedRoundAtWalkingPaceAndSwumAtASprint`, walked | `AStarSearchWaterTest.aCheapDryDetourGoesRoundThePoolInsteadOfSwimmingIt` | 7 walks, none in the lake |
| The same, swum | New: `aLakeIsCutAcrossOnADiagonalSwim` | 5 points, 2 swims, one of them diagonal |
| `aBankHalfABlockAboveTheWaterIsClimbedOutOf` | New: `aBankCostsTheSameClimbHalfABlockOrOneAndAHalfAboveTheWater` | Points and moves, as before |
| `aBankOneLevelAboveTheWaterIsClimbedOutOf` | `AStarSearchWaterTest`, same name | Points and moves, as before |
| `aBankOneAndAHalfAboveTheWaterIsClimbedOutOf` | New, with the half block one (it was priced at one pace only) | Points and moves, as before |
| `theHighBankIsClimbedRoundByTheLowOne` | New: `aStepBeyondTheBankIsPricedAsADryStep` | Points and moves, as before |

## Proofs

Each change was made locally, run with `:core:test` and `PathFinderIT`, and undone.

| Change | Unit tests failed | `PathFinderIT` failed |
| --- | --- | --- |
| A jumped step costs one tick more in `stepUp` | 3 | 0 |
| The climb out of the water costs one tick more | 6 | 0 |
| Swimming and wading cost 2% more | 10 | 0 |
| The constant `RISE_TICKS` is 9 instead of 8, before the measured values were pinned | 0 | 0 |
| The same, with them pinned | 1 (`thePricesAreBuiltFromTheMeasuredValues`) | Not run |
| `STEP_UP_COST` built from `HOP_TICKS`, before the costs were pinned | 0 | Not run |
| The same, with them pinned | 1 (`thePricesAreBuiltFromTheMeasuredValues`) | Not run |
| `DOOR_COST` at 3; then `CLIMB_UP_COST` built from the speed down | 1 each (the same test) | Not run |
| Oak trapdoors read as full floors, andesite walls and stone slabs as blocked, kelp as open | 1 (`BlockModelTest`) | 11 |
| Water read as blocked | 1 (`BlockModelTest`) | 14 |

The last two rows together fail all 12 server tests that lost a price check.

## Departures

- **A changed constant went unseen, so the measured values are pinned.** Prices written with their constants follow the constant: `RISE_TICKS` at 9 failed nothing, where the copied 1.7264 would have. `AStarSearchPriceTest.thePricesAreBuiltFromTheMeasuredValues` holds the speeds, the tick counts and the costs built from them as plain numbers. All of them are visible to the test's package, and no shipped code changed. `DROP_TICKS` was already pinned by `AStarSearchTest.theDropPricesAreTheMeasuredFallPlusEight`, and stays there only.
- `DOOR_COST` (2) is in that table too, marked as chosen and not measured. No unit test saw it change to 3 before.
- **The step height test has another lane.** At both step heights the old lane gave the same points and moves: only the price differed. `aRiseUnderALowCeilingIsPassedOnlyByABodyThatWalksItUp` uses a floor of closed trapdoors under a low ceiling: a body with a step height of 1.1 passes, one with 0.6 is refused the jump by the search and stops there. The rise is on the same level, so this test goes through `AStarSearch.walk`, where the old one went through `stepUp`. Steps up on real blocks are still walked by `stepDropAndDoorAreReachedAndHinted`, at the vanilla step height only.
- **The lake is swum at `SPRINT`, no longer at `FASTEST`.** At `FASTEST` the way round on open ground is in fact cheaper (4.20 against 4.38), and only the weighted search took the water. A small price change could have turned that test. At `SPRINT` the crossing is the cheapest way (4.55 against 5.38), but still within the search's weight of 1.2: the way round would be a legal answer too. The new unit test prices the crossing at both paces, on a lake with no way round.
- **The server tests no longer tell swum from waded water by themselves.** Both are hinted `SWIM` on the same points, and only the price differed. The unit tests of the two lanes tell them apart, on cells and not on real blocks.
- `AStarSearchPriceTest` has its own copy of the small `swim(pace)` helper of `AStarSearchWaterTest`: its place is `AStarSearchFixture`, which this story does not edit.

## Runs

`spotlessCheck`, `:core:test` and `PathFinderIT`, 3 times in a row on the final code: green each time, 642 unit tests and 69 server tests, none skipped. With the pinned values added after that, `spotlessCheck` and `:core:test` 3 more times: green, 643 tests, none skipped. After the review fixes, all three 3 more times: green, 643 unit tests and 69 server tests, none skipped.

## Review, 2026-12-25

An independent review found every removed price still covered.

| Finding | Severity | Outcome |
| --- | --- | --- |
| A wrong formula for a cost passes: every unit test expects the constant itself | Medium | Fixed: the step, climb, diagonal and door costs are pinned |
| `PathFinderIT` says a rise of 0.8125 leaves no room to jump, but a body has 1.0125 to spare | Wording | Fixed: the comment names the search's rule. The limit is in `deferred-work.md`, by arithmetic |
| The departures leave out that the step test goes through `walk`, that swum and waded water look alike to the server tests, and that the lake at `SPRINT` is within the weight | Wording | Fixed above |
| The Javadoc of `AStarSearchPriceTest` calls `DROP_TICKS` and `EXIT_STAND_TICKS` measures, and does not say "at every pace" | Wording | Fixed |
| `DROP_TICKS` is pinned twice | Wording | Fixed: only `AStarSearchTest` pins it, and the new test points there |
| Two badly wrapped comments in `PathFinderIT` | Wording | Fixed |

## Full checks, once, on the final code

2026-12-25. NekotineCore: `gradlew build` green, 643 unit tests; whole integration suite green, 303 tests with 9 skipped, the measurements, which run on request. Vi6Clean: `gradlew build` green, 122 unit tests; whole integration suite green, 228 tests with 1 skipped, the full route sweep, which runs on request.
