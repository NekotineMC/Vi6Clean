# 51. The route sweep is the reference for every movement refactor

- **Status:** Habit. Applies to 01, 02, 03, 07, 09, 10 and 11
- **Scope:** bot branch, both repositories
- **Effort:** none, or small for a script
- **Evidence:** confirmed. Story 7.27 was proven this way

## Context

`src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6RouteSweepIT.java` searches and walks routes over all of Solar Industries. With `-Pvi6.fullSweep` it covers every pair, and writes to `build/reports/route-sweep/`:

- `*-traces.txt`: every tick of every walk, with the exact position, the keys, the heading and the look;
- `*-moves.txt`: every special move and how it ended;
- `*.txt`: the failures, compared with the known ones in `src/integrationTest/resources/route-sweep/`.

Two runs on the same code give the same files, byte for byte. Story 7.27 compared 368 walks and 92,573 ticks that way.

## Why

These refactors must not change what a bot does. The unit tests check single cases; the sweep checks thousands of real routes and shows the exact tick where something differs.

## How to use it

1. On the code before the change, run the full sweep and copy the reports to `build/refactor-baseline/`. Do not run `gradlew clean` until the comparison is done.
2. Make the change.
3. Run it again and compare the files. No difference, or each one explained in the spec.
4. For a change in the walker, add the lockstep harness of the 7.27 spec: the traces miss a walk's last keys, door clicks and paths adopted mid-walk.

## Two limits

- It is one map. It proves that nothing changed *there*. The unit tests and NekotineCore's own integration tests cover the moves this map does not have.
- It never decides what the library may do. See [04](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/04-remove-unused-jumps-rejected.md).

## Worth adding

The search's answers for every pair (points, moves, cost, expanded nodes) in a file as well. 01 needs exactly that comparison. Story 8.5 needs it too and runs first, so reuse what it built.
