# 77. Tests whose result depends on the speed of the machine

- **Status:** Test fault. Ready after Epic 8 (owner's decision 2026-12-25, an exception to the `AGENTS.md` rule that settles such tests when found)
- **Scope:** bot branch, both repositories, tests
- **Effort:** medium. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** the mechanism is confirmed by reading. No failure was traced to it

## Context

The test server runs 1000 ticks per second, so one tick lasts a millisecond.

- **Searches.** The walker gives up after 40 ticks without a path (`NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java`, 146). In these tests that is 40 milliseconds. Tests that wait for a real search fail if it takes longer: `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathWalkerIT.java` (650, 666, 1240, 1448, 4239, 4869), and in Vi6Clean `Vi6ClimbIT` (625), `Vi6ParkourIT` (593), `Vi6PostLedgeIT` (222) and `Vi6ForcefieldWalkIT` (184). `Vi6SpawnEntranceIT` and `Vi6PaceUpIT` already work around it.
- **Keys.** Some tests press a key, wait and release it from the test's own thread. If that thread pauses for 30 milliseconds, the bot walks 30 ticks more: `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/BotMovementIT.java` (331, 364, 396, 427, 469, 489, 578), `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6MapSpots.java` (70), and phase lengths in `Vi6PhaseMachineBotIT`, `Vi6PhaseDurationsIT` and `Vi6BotRunIT`. The comment at line 527 of `BotMovementIT` explains the trap, but only that test was changed.

## What needs to change

- One shared finder that answers at once, as `ParkourReachIT` has, for tests that are not about searching.
- Keys are pressed and released from a tick listener, which counts ticks itself.

## Why

Such a test fails on a busy day and passes when run again. `AGENTS.md` asks for each failure to be explained, so each one costs an investigation.

## How to check it

Run these classes while the machine is under load, three times.
