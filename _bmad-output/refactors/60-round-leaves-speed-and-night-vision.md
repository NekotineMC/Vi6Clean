# 60. A round leaves its speed and night vision on players

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

- **Speed.** The light KoTH slows guards by multiplying their walk speed, and divides it back when they retake it (`src/main/java/fr/nekotine/vi6clean/map/koth/effect/LightKothEffect.java`, 58 and 74). If thieves hold it when the round ends, nothing divides. The guards keep 80% of their speed, and it is multiplied again next time. `clean()` (96) removes two effects that are never given.
- **Night vision.** Thieves get it without end when they enter the map (`src/main/java/fr/nekotine/vi6clean/wrapper/InMapPhasePlayerWrapper.java`, 103). The teardown (126 to 145) does not remove it. Next round they are guards who see in the dark.

Potion effects are only cleared when a player joins the game, not between rounds.

## What needs to change

- The slowness is an attribute modifier with a key, as the wrapper does for step height. It can be removed without knowing the value.
- `clean()` removes it from every player, and the wrapper's teardown removes night vision.
- Safer still: the end of a round puts every player back to a known state, whatever the tools did.

## Why

Both change the balance of the next round, more each time.

## How to check it

A test ends a round while thieves hold the light KoTH, starts another, and compares every player's speed and effects with a first round.
