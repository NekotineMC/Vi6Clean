# 71. Tools that work on every tick for nothing

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing. Same idea as [46](46-bush-rewrites-its-item.md)
- **Evidence:** confirmed by reading. The cost was not measured

## Context

- `src/main/java/fr/nekotine/vi6clean/tool/personal/omnicaptor/OmniCaptorHandler.java` (199 to 211) rewrites the item's name and icon on every tick while an enemy is in range. It also writes over the "Brouillé" look during an EMP.
- `src/main/java/fr/nekotine/vi6clean/tool/personal/scout/ScoutHandler.java` (105 to 107) does the same while the owner is revealed and still.
- `src/main/java/fr/nekotine/vi6clean/tool/personal/parabolic_mic/ParabolicMicHandler.java` (72 to 103) teleports one armour stand per player and replaces one of its attributes, on every tick, even if nobody owns a mic.

## What needs to change

- Keep the last state and change the item only when it differs.
- The mic's armour stands exist only while somebody owns the tool. That also removes the targets the Tazer hits by mistake, see [64](64-tazer-hits-armour-stands.md).

## Why

Each rewritten item is sent to the player again, and the hand visibly moves.

## How to check it

A test counts how often the item changes over 100 ticks in a stable situation: none.
