# 82. Items in the off hand are never removed

- **Status:** Ready. Bug that affects the game today
- **Scope:** older code, NekotineCore `core`
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing. Same class as [30](30-item-tags-compared-by-identity.md)
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/util/InventoryUtil.java`, `removeIf` (193) looks at every slot, then calls `removeItem`, which only touches the 36 storage slots. An item in the off hand or worn as armour is found and stays.

`src/main/java/fr/nekotine/vi6clean/tool/ToolHandler.java` (256) removes tools this way, and the Dead Ringer works from the off hand. Held there, it is never used up: every later hit makes its owner invisible and invulnerable again.

In the same class:

- The number versions of `containTaggedItem` and `taggedItems` (208, 225) fail with a null error on any item without the tag.
- `taggedItems` returns a set, so two identical stacks count as one. The limits on how many tools a player may own use it.
- `replaceItem` (184) adds a second item when the old one is in the off hand.

## What needs to change

- Remove and replace by slot.
- Compare numbers so that a missing tag means "no".
- Return a list.

## Why

A tool that never runs out breaks a round, and any project that uses the class has the same trap.

## How to check it

Tests with the item in the storage, the off hand and an armour slot. In Vi6Clean, use a Dead Ringer from the off hand and check that it is gone.
