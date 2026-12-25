# 79. Split the largest test files

- **Status:** Ready. **Best done just before 01**, as a move with no other change
- **Scope:** bot branch, NekotineCore, tests
- **Effort:** medium. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

- `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/PathWalkerTest.java` has over 8,000 lines. Its fake world and body come first (36 to 530), then every subject one after the other.
- `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/astar/AStarSearchTest.java` has over 6,000 lines, with its grids and helpers inside.
- `HopInATurnIT`, `OneBlockLandingIT` and `LandingCeilingIT` in `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it` each hold a copy of the same runner.

## What needs to change

- The fake world, the fake body and the grids become shared test classes.
- `PathWalkerTest`: hops (4034 to 5980) and water (5981 to 7440) become classes of their own.
- `AStarSearchTest`: hops (3175 to 5255) the same way.
- One runner for the three hop tests on a server.

A pure move: not one expectation changes, and the number of tests stays the same.

## Why

01 then edits one file of about 2,000 lines. Its reviewer sees what changed instead of 8,000 lines.

## How to check it

Same number of tests, all green, and a diff that only shows moved lines.
