# 70. `StatusEffectModule` can lose an effect or fail while looping

- **Status:** Ready. Bug
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/status/effect/StatusEffectModule.java`:

- **An effect that is never applied.** `removeAllEffectsOfType` (79 to 90) empties the list and leaves it in the map. An effect of the same type added in the same tick finds a list, so the module believes the type is already active and does not apply it. The Dead Ringer removes effects this way.
- **A loop that changes under itself.** `onTick` (94 to 109) goes through the effects and calls their "removed" code. That code may add or remove effects on the same player. An InviSneak thief who starts sneaking while jammed does exactly that when the EMP ends. The loop can then throw, and the other effects are skipped for that tick.

## What needs to change

- Remove the entry instead of emptying it.
- In `onTick`, first collect what has ended, then call their code.
- Do the same check in `StatusFlagModule`, which calls code while it changes its own set.

## Why

It is library code that every timed effect goes through.

## How to check it

Unit tests: remove then add in one tick, and an effect whose removal adds another one.
