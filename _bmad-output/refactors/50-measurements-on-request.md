# 50. Physics measurements run only on request

- **Status:** Ready, small job. Half done already
- **Scope:** bot branch, NekotineCore `bots-test-host`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

Some "tests" measure how Minecraft moves a body, to give the numbers in `ParkourReach` and `SwimReach`. `ParkourReachIT` (4,756 lines, 7 tests) and the table of `SneakHopIT` now run only with a switch, `-Pnekotine.measurePhysics` since Story 9.12.

`NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/SwimReachIT.java` (1,777 lines) ran every time as one test. Since Story 9.12 it has two: `theWalkerClimbsOutOfTheWater` runs every time, `measureSwimReach` only with the switch.

## What needs to change

- `SwimReachIT` does both jobs. Its `RISE*` and `BANK*` rows run the shipped walker and test climbing out of the water on a real server, for each height of bank. `PathWalkerIT` has only two other tests of it: `aBotDroppedIntoADeepPoolSearchesAgainFromTheWaterAndArrives` and `aBotFallenShortIntoAShallowPondSearchesAgainAndArrives`. Keep those in the normal run and put the others behind the switch.
- Name the switch for what it is now: it covers more than jumps.
- `AGENTS.md` says when `ParkourReachIT` runs. Add the swim measurements to that line.

While there: `ParkourReachIT` calls `structure.clear()` before a case (899, 1066, 1474, 3905), which also lets go of the loaded chunks, as its own comment at 2157 warns. `wipe` exists for this. The effect is suspected, not seen.

## Why

Measurements are needed when Minecraft or the physics changes, not on every run. They also hide the real tests by their size.

## How to check it

Time of the full suite, before and after. The measurements still run, and pass, with the switch.
