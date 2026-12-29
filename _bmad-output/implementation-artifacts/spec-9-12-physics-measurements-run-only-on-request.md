---
title: 'Physics measurements run only on request'
type: 'test'
created: '2026-12-25'
status: 'review'
context: []
---

## Intent

**Problem:** `SwimReachIT` measures how Minecraft moves a swimming body on every run, beside the only server tests of climbing out of the water.

**Approach:** Item [50](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/50-measurements-on-request.md), in NekotineCore `bots-test-host`.

## Settled

- The rows that run the shipped walker (`RISE*`, `BANK*`) stay in the normal run, as a test of their own. The others run with the switch.
- The switch becomes `-Pnekotine.measurePhysics`. It covers `ParkourReachIT`, the table of `SneakHopIT` and the swim measurements. The old name goes: nobody outside these two repositories uses it.
- `ParkourReachIT` clears its structures with `wipe` where `clear` would let go of chunks still in use.
- No expectation changes, and no row is lost: the rows with and without the switch add up to today's.
- `AGENTS.md` of both repositories, `bots-test-host/test-bundle/README.md` if it names the switch, and the item files that name it (01, 50) give the new name and add the swim measurements to the list of what runs when bot physics or the Paper version changes.

## Proof

Time of the suite before and after; the measurements run once with the switch, all green.

## Open work

No entry of `deferred-work.md` names the switch or `SwimReachIT`.

## What was done

- `SwimReachIT` has two tests. `theWalkerClimbsOutOfTheWater` runs the `RISE*` and `BANK*` rows every time. `measureSwimReach` runs the five others (`SURFACE`, `POND_1`, `WADE`, `BREATH`, `FALL_IN`) with the switch.
- The switch is `-Pnekotine.measurePhysics`. The old name is left only in the specs of 8.4 and 9.1, which say what was run then.
- `ParkourReachIT` uses `wipe` at the four places that called `clear` before a case. The chunks are let go at the end of each test, as before.
- Both `AGENTS.md`, items 01 and 50 and the Javadoc of `SwimReach` are up to date. The test bundle's `README.md` does not name the switch.

## Proofs

| What | Result |
|---|---|
| Rows, from the two CSV reports | 36 rounds without the switch and 30 with it: the 66 of before (11 rows, 2 paces, 3 rounds) |
| The walker gives up a bank after 5 ticks (broken locally, undone) | `theWalkerClimbsOutOfTheWater` fails |
| `SwimReachIT`, `SneakHopIT`, `ParkourReachIT` without the switch, 3 runs in a row | green, 9 measurements skipped |
| The same with the switch, once | 12 tests green in 6 minutes: `ParkourReachIT` 209 s, `SneakHopIT` 123 s, `SwimReachIT` 14 s |

Time: `SwimReachIT` goes from 14.5 s (its two tests together) to about 9 s in the normal run. The other measurements were already out of it. The full suite was not timed.

## Departures

- The two bounds read over all rows need the climbing rows to be reached, so they stay with them, unchanged. `measureSwimReach` checks that none of its rows goes over them.
- Each test writes its own report: `swim-climbs` and `swim-reach`.
- `POND_1` and `BREATH` also climb a bank with the shipped walker. They run with the switch, as settled above.

## Review

An independent review found nothing blocking.

| Finding | Severity | Outcome |
|---|---|---|
| Both swim reports print conclusions on rows they do not hold | low | Fixed: each says at the top which rows it holds and where the others are |
| Item 50 is out of date, and calls `RISE*` and `BANK*` the only server tests of climbing out of the water | low | Fixed: `PathWalkerIT` has two others |

After the review and the merge of Story 9.1's final commits: `SwimReachIT` without the switch, 3 runs in a row, green.

## Full checks, once, on the final code

Stories 9.11 and 9.12 together, 2026-12-25. NekotineCore: `gradlew build` green, 638 unit tests; whole integration suite with `-Pnekotine.measurePhysics` green, 303 tests, none skipped. Vi6Clean: `gradlew build` green, 122 unit tests; whole integration suite green, 228 tests with 1 skipped, the full route sweep, which runs on request.
