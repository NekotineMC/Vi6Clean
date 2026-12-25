---
title: 'Physics measurements run only on request'
type: 'test'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `SwimReachIT` measures how Minecraft moves a swimming body on every run, beside the only server tests of climbing out of the water.

**Approach:** Item [50](../refactors/50-measurements-on-request.md), in NekotineCore `bots-test-host`.

## Settled

- The rows that run the shipped walker (`RISE*`, `BANK*`) stay in the normal run, as a test of their own. The others run with the switch.
- The switch becomes `-Pnekotine.measurePhysics`. It covers `ParkourReachIT`, the table of `SneakHopIT` and the swim measurements. The old name goes: nobody outside these two repositories uses it.
- `ParkourReachIT` clears its structures with `wipe` where `clear` would let go of chunks still in use.
- No expectation changes, and no row is lost: the rows with and without the switch add up to today's.
- `AGENTS.md` of both repositories, `bots-test-host/test-bundle/README.md` if it names the switch, and the item files that name it (01, 50) give the new name and add the swim measurements to the list of what runs when bot physics or the Paper version changes.

## Proof

Time of the suite before and after; the measurements run once with the switch, all green.
