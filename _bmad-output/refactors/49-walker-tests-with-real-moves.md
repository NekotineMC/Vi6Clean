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

**Watch out:**

- 66 of the 67 rows record no charge, which the search never does for a hop.
- **Four rows change result with the true charge:** 4501, 4537, 5174 and 5784. A hop round a pillar is charged its whole length, 2.236, and a walking body reaches 1.85. They end STUCK instead of WALKING. Run them at a sprint.
- **4537 and 4831 describe hops the search never offers.** Keep them as hops described by hand, or delete them.
- **Six cases must exist in `AStarSearchTest` before their row goes:** two pillars in the row (4694), a side column blocked at head height only (4710), a leaf, a post or a door in the pillar's place (4731), a pillar opened by the rule (4760), a rung at ceiling height (4340), and a ceiling over a climb jump (4920).

## Why

Otherwise 01 either breaks 67 rows at once or keeps the guessing alive for the tests' sake.

## How to check it

No row disappears without a line in the spec saying where its case is covered now.
