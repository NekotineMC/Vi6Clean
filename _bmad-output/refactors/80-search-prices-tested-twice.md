# 80. The search's prices are tested in two suites

- **Status:** Done 2026-12-25, Story 9.3
- **Scope:** bot branch, NekotineCore, tests
- **Effort:** small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by the reviewer

## Context

`NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathFinderIT.java` checks the cost of paths in 13 places, for example at 931, 2261, 2384 and 2564, with copied numbers such as 2.8054. `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/astar/AStarSearchTest.java` already checks the same lanes (5360, 5380, 5413, 5573).

## What needs to change

- Prices are checked in the unit tests, written with the constants they come from.
- The server tests check points and moves on real blocks, which is what only they can do.

## Why

Changing one price breaks two suites, and a number like 2.8054 does not say what it stands for.

## How to check it

Change one price locally. Only unit tests fail.
