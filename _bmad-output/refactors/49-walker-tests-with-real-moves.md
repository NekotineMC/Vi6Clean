# 49. Walker tests describe real moves

- **Status:** Part of [01](01-path-carries-move-geometry.md). Do not start it alone
- **Scope:** bot branch, NekotineCore `core`, tests
- **Effort:** medium. **Risk:** low
- **Depends on:** the new move description of 01
- **Evidence:** confirmed

## Context

`NekotineCore/core/src/test/java/fr/nekotine/core/navigation/PathWalkerTest.java` follows a path 187 times. Three kinds of paths are used:

- **plain points** (`Path`, line 251): the walker works out everything;
- **`Hinted`** (2127, 25 uses): says which points are sneaked or climbed;
- **`Parkour`** (4048, 67 uses): says which points are hops, with at most a charge and an apex.

The `Parkour` paths rely on the walker finding the pillar, the ceiling and the band by itself. That is the guessing that 01 removes.

## What needs to change

- The `Parkour` fixture gives the full description of each hop. The rows change in one place, the record, wherever possible.
- A row that tested the *guessing* (which pillar is found, which ceiling counts) moves to `AStarSearchTest`, where that decision now lives, or is deleted if the same case is already there. List them in the spec.
- The plain-point rows stay as they are. They guard the library's promise to follow any path.

## The 67 `Parkour` rows, by line

Made by the test review at NekotineCore `8dc950c`. Check the lines again if the file has been split ([79](79-split-the-large-tests.md)).

**29 rows rely on the guessing:**

- **Pillar, found or found absent (14):** 4442, 4501, 4537, 4558, 4589, 4694, 4710, 4731, 4760, 4774, 4806, 4831, 5174, 5784
- **Ceiling (8, two of them also above):** 4251, 4268, 4303, 4340, 4442, 4449, 4806, 4920
- **Band beside posts (9):** 5010, 5044, 5080, 5135, 5237, 5260, 5907, 5935, 5959

The other 38 need no more than a charge.

**Where they are now.** Story 9.2 split the file. The line numbers of this page are those of `PathWalkerTest.java` before it, the same from `8dc950c` to `a7d6b97`: `git show a7d6b97:core/src/test/java/fr/nekotine/core/navigation/PathWalkerTest.java` in NekotineCore shows them. The `Parkour` record and the 67 rows are all in `PathWalkerHopTest`; `Path` and `Hinted` are in `PathWalkerFixture`, the class the walker's tests extend. A helper serves several tests. The words in brackets are the guess the row relies on.

| Test | Old lines |
|---|---|
| `aHopOffAClippedLeafPlateSeamsFromThePlateStill` | 4009 |
| `aTwoOneHopIsWalkedAtWalkingPaceWithItsKeysAndYawPerPhase` | 4142 |
| `aTwoTwoAndAThreeOneHopIsStuckOnTheTakeOffAtWalkingPace` | 4186 |
| `aTwoTwoAndAThreeOneHopIsSprintJumpedFromTheSeamAtFastest` | 4202 |
| `aHopThatNeedsSprintIsStuckForABodyThatCannotSprintAndAWalkableOneIsNot` | 4221, 4230 |
| `aCappedHopIsStuckOnTheTakeOffAtWalkingPaceWhateverItsDistance` | 4251 (ceiling) |
| `aSecretariatShapedCappedStraightHopIsStuckAtWalkingPaceAndSprintJumpedFromItsSeam` | 4268 (ceiling) |
| `aCappedRiseHopIsStuckAtWalkingPaceAndSprintJumpedFromItsSeam` | 4303 (ceiling) |
| `aClimbableEdgeAtTheCeilingLevelCapsNoHop` | 4340 (ceiling) |
| `aHopIsNotLeapedUntilTheBodyStandsOnItsLine` | 4354 |
| `aRunUpToAHopNeverLinesOntoItsLanding` | 4377 |
| `aSprintJumpStopsAtTheTakeOffOfADiagonalLeap` | 4401 |
| `aLineStopsAtTheTakeOffOfAStraightRunIntoAHop` | 4417 |
| `aHopCostsItsCapReadsAndAnUnhintedPathNone` | 4442 (pillar, ceiling), 4449 (ceiling) |
| `aNeoOnTheTakeOffsRowSwingsPastThePillar` | 4501 (pillar) |
| `aNeoOnTheTakeOffsFileSwingsTheSame` | 4537 (pillar) |
| `aNeoTooFarForWalkingIsStuckOnTheTakeOffAndFliesAtSprint` | 4558 (pillar) |
| `recordedHop` (helper) | 4589 (pillar) |
| `twoCrossedPillarsAreNotASwingableNeo` | 4694 (pillar) |
| `anUnopenSideColumnIsNoNeo` | 4710 (pillar) |
| `aLeafDoorPostOrSlabIsNotAPillar` | 4731 (pillar) |
| `aRuleOpenedWallIsNoNeo` | 4760 (pillar) |
| `aStraightOrUnhintedHopIsNeverASwing` | 4774 (pillar) |
| `aNeoBesideATallPillarIsWalkedNotCapped` | 4806 (pillar, ceiling) |
| `aNeoIsReadAlongTheAimLineNotTheCellCentre` | 4831 (pillar) |
| `aClimbJumpFliesAtWalkingPaceTwoOutWithItsKeysPerPhase` | 4871 |
| `aClimbJumpThreeOutIsSprintJumpedAtSprintAndFastestPace` | 4889 |
| `aClimbJumpThreeOutIsStuckHangingAtWalkingPace` | 4900 |
| `aClimbJumpThatNeedsSprintIsStuckHangingForABodyThatCannotSprint` | 4910 |
| `aCappedClimbJumpIsStuckHangingAtWalkingPace` | 4920 (ceiling) |
| `aClimbJumpLandingOneLevelLowerIsPressedAndArrivedOnTheGround` | 4934 |
| `aHangingBodyPressesNoClimbJumpWhenNotAClimbJumpOrNotOnTheRungs` | 4955, 4963 |
| `aStraightHopOntoAPostCellIsAimedIntoTheBandFacingItsTakeOff` | 5010 (band) |
| `aHopLandingIsOnlyReachedAndArrivedAtInsideItsBand` | 5044 (band) |
| `aDiagonalHopOntoAPostCellLinesAndFliesIntoTheBandFacingItsTakeOff` | 5080 (band) |
| `aHopOntoAPostCellTooWideForItsPaceIsStuckOnTheTakeOffAtWalkingPace` | 5119 |
| `aDiagonalHopOntoAZsPostCellBandsAcrossZWhereTheFlightDominates` | 5135 (band) |
| `aSearchThatLandsInTheAirOverAHopWaitsForTheLanding` | 5174 (pillar) |
| `aHopLandingKeepsItsBandWhenTheNextStripsSideCellIsBlocked` | 5237 (band) |
| `aHopOntoAPostCellUnbandableOnItsTakeOffSideIsRefusedStuck` | 5260 (band) |
| `aHopOntoStairsBrakesForTheirHighestTopAsTheSearchCounts` | 5293 |
| `plateHopWalker` (helper) | 5315 |
| `aBrakingHopKeepsTheHeadingOfItsLine` | 5388 |
| `aRunUpAcrossThePlateWaitsForItsLineUp` | 5425 |
| `anAlignedRunUpPressesThePlateSeamUnchanged` | 5455 |
| `aRunUpAcrossThePlateJumpsOnceItsStepIsShed` | 5478 |
| `aPathAdoptedPastThePlateSeamWaitsForAStepToRead` | 5508 |
| `aClippedPlateGatesOnItsOwnEdge` | 5529 |
| `aLeafNailedAlongTheFlightIsFlownWhole` | 5553 |
| `aHopTheGroundHoldsIsFlownWhole` | 5581 |
| `aBodyTooSlowForItsLeapRunsOnOverItsTakeOff` | 5602 |
| `aSlowBodyRunsOnForTheHighestTopOfStairs` | 5619 |
| `aBodyWithNoFloorLeftToRunOnLeaps` | 5632 |
| `aBodyOffItsRowLinesUpWhereABlockStandsBesideTheGap` | 5649 |
| `brakesOnALandingAt` (helper) | 5662 |
| `aHopOffANearLeafPlateJumpsInsideThePlate` | 5739 |
| `aStraightHopOffASideLeafPlateHoldsItsBandToTheSeam` | 5754 |
| `neoHopWalker` (helper) | 5784 (pillar) |
| `aSprintStepPastTheTakeOffsEdgeStillJumpsTheHop` | 5809 |
| `aBodyGroundedOnItsLandingWalksIntoItsBandAndNeverJumpsAgain` | 5907 (band) |
| `aBodyOnTheBandsFarEdgeIsInsideIt` | 5935 (band) |
| `aHungryBodyCarriedOntoALandingItCannotBandWalksIntoItNotStuck` | 5959 (band) |
| `aParkourLandingPastTheCursorIsNotTakenForAStray` | 7221 |
| `aBodyWhoseLastStepLeftTheTakeOffOfADiagonalHopDoesNotJump` | 8265 |

**Watch out:**

- 66 of the 67 rows record no charge, which the search never does for a hop.
- **Four rows change result with the true charge:** 4501, 4537, 5174 and 5784. A hop round a pillar is charged its whole length, 2.236, and a walking body reaches 1.85. They end STUCK instead of WALKING. Run them at a sprint.
- **4537 and 4831 describe hops the search never offers.** Keep them as hops described by hand, or delete them.
- **Six cases must exist in `AStarSearchTest` before their row goes:** two pillars in the row (4694), a side column blocked at head height only (4710), a leaf, a post or a door in the pillar's place (4731), a pillar opened by the rule (4760), a rung at ceiling height (4340), and a ceiling over a climb jump (4920).

## Why

Otherwise 01 either breaks 67 rows at once or keeps the guessing alive for the tests' sake.

## How to check it

No row disappears without a line in the spec saying where its case is covered now.
