# 10. One way to start a search

- **Status:** Ready after 01. Check first what Story 8.5 left of it
- **Scope:** bot branch, NekotineCore `core`
- **Effort:** small in the code, medium in the tests. **Risk:** low
- **Depends on:** [01](01-path-carries-move-geometry.md)
- **Evidence:** confirmed

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/navigation/astar/AStarSearch.java` has eight static `search` methods (lines 784 to 920) that differ by which arguments they leave out. Shipped code calls one, from `AStarPathFinder`. The others exist for `AStarSearchTest`, and each takes up to a dozen numbers in a row, easy to swap.

## What needs to change

- `AStarSearch` keeps the method that `AStarPathFinder` calls.
- The defaults the tests rely on move to one helper in the test class. It already has several of its own `search` helpers to merge.
- If the argument list stays long, group the two ends and the body's abilities (pace, step height, drop) in small records.

## Why

- A reader of the search sees one entry point, the real one.
- Defaults meant for tests cannot be used by mistake in the library.

## How to check it

`AStarSearchTest` passes with no expectation changed.
