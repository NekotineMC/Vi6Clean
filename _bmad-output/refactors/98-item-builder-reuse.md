# 98. `ItemStackBuilder` cannot safely be used twice

- **Status:** Ready, small job. **Before [47](47-item-building.md)**, which makes it the standard
- **Scope:** older code, NekotineCore `core`
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/inventory/ItemStackBuilder.java`:

- Copying a builder (69) forgets the skull, the attack damage and the last action.
- Building twice with `oldPvp()` (197, 226) adds the same modifiers twice, which Paper refuses.
- `lore(list)` (97) keeps the caller's own list. `appendLore` then changes it, or fails if it cannot change.

## What needs to change

- Copy every field.
- Building an item changes the item, never the builder.
- Copy the list.

## Why

A builder exists to be prepared once and used many times.

## How to check it

Unit or integration tests: build twice, build from a copy, and compare the items.
