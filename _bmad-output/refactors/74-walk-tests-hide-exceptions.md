# 74. Walk tests stay green when the walker throws

- **Status:** Test fault. Ready after Epic 8 (owner's decision 2026-12-25, an exception to the `AGENTS.md` rule that settles such tests when found). **Before 01**
- **Scope:** bot branch, NekotineCore `bots-test-host`
- **Effort:** small. **Risk:** very low
- **Depends on:** nothing. Blocks [01](01-path-carries-move-geometry.md)
- **Evidence:** confirmed by reading

## Context

These tests call `walker.tick()` inside an event listener. When it throws, the server writes the error to its log, and the next tick goes on. The test never looks. If the bot still arrives, the test passes.

- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathWalkerIT.java` (202): 57 of its 95 tests
- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/HopInATurnIT.java` (93), whose listener `LandingCeilingIT` also uses
- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/OneBlockLandingIT.java` (104)
- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/MeleeControllerIT.java` (122 to 133) keeps the error, but five of its tests never read it: 209, 310, 359, 637 and 699

A missing band on a single tick, the most likely mistake in 02, would go unseen.

## What needs to change

- The listener keeps the first error, and the end of the walk throws it again. One place per shared listener.
- The melee tests check it in one shared last step.
- Run the suites afterwards. If an error appears that was hidden until now, it is a finding of its own.

## Why

These tests are the safety net of the two most important refactors.

## How to check it

Make the walker throw on one tick, locally, and see the tests fail.
