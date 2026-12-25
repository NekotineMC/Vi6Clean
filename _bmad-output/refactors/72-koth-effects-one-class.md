# 72. The three KoTH effects are one class copied three times

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing. Goes well with [27](27-koth-effects-listed-twice.md)
- **Evidence:** confirmed by reading. The "revive" case is suspected

## Context

`EmpKothEffect`, `LightKothEffect` and `RegenKothEffect` in `src/main/java/fr/nekotine/vi6clean/map/koth/effect/` have the same settings, the same text, the same progress and the same messages. Only the words and the action differ.

Two faults showed up while reading them:

- A KoTH where both teams stand (`src/main/java/fr/nekotine/vi6clean/map/koth/Koth.java`, 219) returns before `effect.tick()`. It stops healing, and its text freezes.
- `RegenKothEffect` (45) sets the health directly. It might bring back a thief who is dead and has not respawned yet. `heal` would not.

## What needs to change

- The common part moves to `AbstractKothEffect`. Each effect keeps its words and what it does.
- A contested KoTH stops the *capture*, not the effect. Check with the game's designer.
- Use `heal`.

## Why

A fourth effect would be a fourth copy.

## How to check it

`Vi6TestHooksIT` forces each effect. Add a contested KoTH.
