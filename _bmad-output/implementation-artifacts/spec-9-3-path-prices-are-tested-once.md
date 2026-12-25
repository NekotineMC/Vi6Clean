---
title: 'Path prices are tested once'
type: 'test'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `PathFinderIT` checks the cost of paths in 13 places with copied numbers such as 2.8054, which the unit tests of the search check too. One price changed breaks two suites, and the number does not say what it stands for.

**Approach:** item [80](../refactors/80-search-prices-tested-twice.md). Prices are checked in the unit tests, written with the constants they come from. The server tests check points and moves on real blocks.

## Settled

- A price check leaves `PathFinderIT` only when a unit test prices the same lane. Where none does, the unit test comes first. A table here says where each one is covered.
- If a price was the only thing a server test checked, it checks points and moves instead: it must still fail when the real blocks are read wrongly.
- New unit tests go to a class of their own beside `AStarSearchTest`. `AStarSearchHopTest`, `AStarSearchFixture` and every shipped file are not edited: Story 9.4 works on them now.

## Proof

One price changed locally: only unit tests fail. One block kind read wrongly locally: the server test that lost its price check still fails.
