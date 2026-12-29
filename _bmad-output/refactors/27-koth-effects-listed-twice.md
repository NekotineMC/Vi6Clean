# 27. KoTH effects are listed by hand, twice

- **Status:** Ready, small job
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java` creates the three effects for the random draw (line 250) and lists them again by code for forced KoTHs (lines 339 to 341). Tools are found by their annotation, and effects have one too, `@KothCode`, but nothing looks for it.

A new effect added to one list only would be drawn but never forced, or the reverse.

## What needs to change

One list, used by both. A constant list of the effects is enough for three of them. Looking for the annotation, as tools do, is worth it only if effects become many.

## Why

Adding an effect should be one edit.

## How to check it

`Vi6TestHooksIT` covers forced KoTHs. Add a check that every effect in the draw can be forced.
