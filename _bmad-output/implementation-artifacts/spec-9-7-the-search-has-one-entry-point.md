---
title: 'The search has one entry point'
type: 'refactor'
created: '2026-12-27'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `AStarSearch` has eight static `search` methods that differ by what they leave out. Shipped code calls one, from `AStarPathFinder`.

**Approach:** item [10](../refactors/10-one-search-entry-point.md). `AStarSearch` keeps the one that is called. What only tests need moves to the tests.

## Settled

- The defaults the tests rely on live in one helper of `AStarSearchFixture`, merged with those it has.
- A test may still start at a block, with another weight or budget: if that needs a way in the shipped class, it is the smallest one, and this says why.
- If the argument list of the one method stays long, the two ends and the body's abilities (pace, step height, drop) become small records, only if the call reads better.
- No answer changes, and no expectation of a test does.
