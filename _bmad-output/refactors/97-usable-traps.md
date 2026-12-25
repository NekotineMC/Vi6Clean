# 97. `Usable` has three traps

- **Status:** Ready, small job
- **Scope:** older code, NekotineCore `core`
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

- `NekotineCore/core/src/main/java/fr/nekotine/core/usable/UsableModule.java` (63 to 115): an item that unregisters itself when used, such as a consumable, changes the list during the loop, which throws.
- Interacting compares the item *and its amount*. Dropping compares the item only. A stack of two can be dropped and not used.
- `NekotineCore/core/src/main/java/fr/nekotine/core/usable/Usable.java` (203 to 228): `setDurability` is described as what remains, and sets the damage. 100% gives a broken item.

## What needs to change

- Loop over a copy.
- Compare the same way everywhere, without the amount.
- Turn the durability round. Check the callers in other projects first.

## Why

They are the first things a new project meets when it makes an item clickable.

## How to check it

A test per trap.
