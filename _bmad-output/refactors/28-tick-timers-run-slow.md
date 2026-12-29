# 28. Tick timers fire one tick late, every time

- **Status:** Ready. Bug
- **Scope:** older code, NekotineCore `core`. Affects every project that uses it
- **Effort:** very small. **Risk:** low in the code, medium for the balance of the game
- **Depends on:** nothing
- **Evidence:** confirmed. The counting code, run alone, gives periods of 6, 11 and 21 ticks

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/ticking/TickingModule.java` (line 46) counts up from 0 and fires when the count is *greater than* the number of ticks, then goes back to 0. So:

| Stamp | Expected | Real |
|---|---|---|
| `QuartSecond` | 5 | 6 |
| `HalfSecond` | 10 | 11 |
| `Second` | 20 | 21 |

16 files of Vi6Clean use these stamps, for healing, detection, effects and particles. A "second" is 5% too long, and a quarter of a second 20%.

## What needs to change

Fire when the count *reaches* the number of ticks. Add a unit test for the three periods.

## Why

Durations in the YAML files are in seconds, and players see them. Tools that mix a stamp and a plain tick count drift apart.

## Watch out

Everything built on a stamp becomes 5 to 20% faster. Tools were tuned with the slow timers. Tell the person who balances the game, and look at the healing and detection tools after the change.

## How to check it

The new unit test, then the integration suites of both repositories. Some tests may have been written around the wrong period.
