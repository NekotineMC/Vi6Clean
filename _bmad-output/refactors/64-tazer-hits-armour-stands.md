# 64. The Tazer hits invisible armour stands

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/tazer/TazerHandler.java` (73) shoots a ray that stops at the first living entity, made one block wider on each side. Armour stands count as living, and the game uses invisible ones:

- each player always has one at his feet for the ParabolicMic, even if nobody owns that tool (`src/main/java/fr/nekotine/vi6clean/tool/personal/parabolic_mic/ParabolicMicHandler.java`, 72);
- each artefact has two, as markers for the locator bar.

A guard who aims down at a thief close to him may hit his own armour stand. A shot that passes near an artefact may hit its marker. The thief is not tazed, and the cooldown is spent.

## What needs to change

- The ray only accepts enemies who are in the map, as `TrackerHandler` (108) does.
- Decide whether a teammate should stop the shot. Today he does.

## Why

The tool misses for a reason nobody can see.

## How to check it

A test shoots a thief who stands next to an artefact, and one just below the guard.
