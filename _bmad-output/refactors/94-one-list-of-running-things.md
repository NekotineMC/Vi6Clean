# 94. The same double list, written four times

- **Status:** Ready
- **Scope:** older code, NekotineCore `core`
- **Effort:** medium. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading. Vi6Clean does not use these modules

## Context

`ChargeModule`, `BowChargeModule`, `ItemChargeModule` and `ProjectileModule` in `NekotineCore/core/src/main/java/fr/nekotine/core/charge/`, `bowcharge/`, `itemcharge/` and `projectile/` each keep what is running in one list and what was just added in a second one. All four have the same two faults:

- Adding something that already runs answers "true" and plays the start sound, then the new one is dropped.
- The second list exists so that nothing is added during the loop. But the event handlers empty it into the first, also during the loop. A projectile that spawns another and kills its target breaks the tick.

Also: `BowCharge` (82) fails on a spectral arrow, and a paused `Charge` (48) ignores its cancellation.

## What needs to change

- One small class for "things that run and may add others", used by the four modules. It loops over a copy.
- Adding answers "false" if the thing already runs.
- Repair the two small faults.

## Why

One fix instead of four, in modules that other projects use.

## How to check it

Unit tests of the small class. No server needed.
