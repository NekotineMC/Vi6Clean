# 90. The damage module can loop forever and heal its target

- **Status:** Ready. Bugs waiting for a project that uses it
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading. Vi6Clean does not use this module

## Context

- **Thorns.** `NekotineCore/core/src/main/java/fr/nekotine/core/damage/DamageFunction.java` (243): Thorns answers a hit with a hit, which Thorns can answer. Two players who wear it hit each other until the server runs out of stack, on the main thread.
- **Resistance.** Line 283 uses the level as Minecraft counts it, from 0. Resistance I does nothing. From level VII, damage is negative and heals.
- **Absorption** hearts are ignored (`NekotineCore/core/src/main/java/fr/nekotine/core/damage/DamageModule.java`, 229).
- **Hurt sound.** `NekotineCore/core/src/main/java/fr/nekotine/core/util/EntityUtil.java` (110) builds the name `entity.ZOMBIE.hurt`. Capital letters are refused, so every hit logs an error and plays the player's sound.

## What needs to change

- Damage of the kind `THORNS` never triggers Thorns.
- Level plus one, and never more than 100%.
- Absorption is used up first.
- Use Paper's `getHurtSound()`.

## Why

`MobaKotlinWorkspace` and others import this package. The first bug can stop a server.

## How to check it

Tests: two entities with Thorns, each level of Resistance, a player with golden hearts.
