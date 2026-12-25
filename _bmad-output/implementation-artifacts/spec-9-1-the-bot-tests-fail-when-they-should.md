---
title: 'The bot tests fail when they should'
type: 'test'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** Some bot tests stay green when the bot is wrong, and some turn red when the machine is slow. Refactors 01 and 02 rebuild the walker on top of them.

**Approach:** Items [74](../refactors/74-walk-tests-hide-exceptions.md), [78](../refactors/78-checks-that-can-be-skipped.md), [75](../refactors/75-keep-alive-test.md) and [77](../refactors/77-tests-that-depend-on-speed.md), in that order, one or more commits each. Only tests change.

**Non-goals:** splitting test files (Story 9.2), any change in shipped code except the visibility named below, any change of what a test expects of a bot.

## Tasks

### 74

- A listener that ticks a walker or a controller keeps the first `Throwable`, stops ticking, and counts as finished. The step that ends the walk throws it again: one place per shared listener, never a check each test must remember.
- Every listener of this kind in both repositories, not only the four files the item names. List those found.

### 78

- `LandingCeilingIT`: the offered courses are compared with a file in the test resources, both ways (one missing, one new). The nine pinned courses stay.
- `Vi6PhaseMachineBotIT`: "no thief entered" is checked on every tick from the start of the infiltration, on the server thread.
- `Vi6ChaseIT`: another fixed seed picks the other thief.
- `Vi6Fights`: exits come from the game's own list (`RoamAreas`, filtered as `ChaseBrain` does). Making those methods public is allowed; the plugin and the tests may be in two class loaders, where package-private access fails.

### 75

- Both tests check the answer to a keep-alive itself, with no wait on the real clock.

### 77

- Tests that are not about searching use one shared finder that answers before `find` returns. Tests about searching keep `AStarPathFinder` and a wait with room for a slow search.
- A key held for N ticks is pressed and released on the server thread by something that counts ticks: one shared helper per repository.
- Phase lengths are counted on the server thread too.

### Open work that names these tests

- Task: `Vi6SoakIT`'s "no stale scoreboard entry" check cannot fail for the first run's bots (`deferred-work.md`, 4.5). Record the first run's entries and check them before the new bots join.
- Task: `Vi6ChaseIT.aGuardGivesUpAThiefLostForLoseTicks` may flake (`deferred-work.md`, 6.2). Make the far spot surely out of sight and reach for `LOSE_TICKS`.
- Non-goal: the give-up counter's reset has no test (`deferred-work.md`, 6.2). Story 9.9 adds it.
- Non-goal: private copies of `run(String)` (`deferred-work.md`, 4.5).

## How it is proven

Each guard is shown to work: the behaviour is broken locally, the test fails, the break is undone. The table below says what was broken and which tests failed.
