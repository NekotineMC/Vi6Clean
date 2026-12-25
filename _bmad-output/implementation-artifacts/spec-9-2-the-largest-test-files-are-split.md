---
title: 'The largest test files are split'
type: 'test'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `PathWalkerTest` has over 8,000 lines and `AStarSearchTest` over 6,800, each with its fakes inside. Stories 9.4 and 9.5 edit both, and a reviewer could not see what changed. Three hop tests on a server hold a copy of the same runner.

**Approach:** Item [79](../refactors/79-split-the-large-tests.md), in NekotineCore. A move with no other change.

**Non-goals:** renaming tests, rewriting comments, changing an expectation, removing a test, the prices tested twice (Story 9.3), any shipped code.

## Settled

- The fakes of each big test (world, body, grids, path fixtures and their helpers) become shared test classes of the same package. A fixture used by one subject only stays with it.
- `PathWalkerTest`: hops and water become classes of their own. `AStarSearchTest`: hops. More classes where a file would still hold several large subjects; a class of about 2,000 lines is fine.
- `HopInATurnIT`, `OneBlockLandingIT` and `LandingCeilingIT` share one runner. This part is not a pure move: each keeps its courses, starts, step height, limits and failure messages, and `landing-ceiling/offered.txt` does not change.
- What `Vi6Clean` or another test imports keeps working.

## Proof

- The list of test names (method and row) before and after is the same set, class names aside, all green.
- A script shows that every line of the old unit test files is in one of the new ones, and that the new ones add only package, import, class and visibility lines. What it finds beyond that is listed here.
- For the hop runner: the walks, tick by tick, are the same before and after on a temporary trace.
