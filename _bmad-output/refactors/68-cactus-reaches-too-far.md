# 68. The Cactus hurts thieves outside the map and triggers other tools

- **Status:** Ready. Bug, and one question for the game's designer
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/cactus/CactusHandler.java` (62 to 64): when its owner hits a thief, it hurts all the other thieves.

- It takes every thief of the game, also those who have not entered the map yet.
- The damage names the guard as the attacker. If he also owns Diarrhea, one hit gives it to every thief inside (`src/main/java/fr/nekotine/vi6clean/tool/personal/diarrhea/DiarrheaHandler.java`, 63 to 78).

## What needs to change

- Use `enemyTeamInMap()`, as the other tools do.
- Ask whether combining the two tools is wanted. If not, Diarrhea ignores damage of the type `THORNS`.

## Why

A thief still choosing his entrance takes damage he cannot understand.

## How to check it

A test with one thief inside and one outside.
