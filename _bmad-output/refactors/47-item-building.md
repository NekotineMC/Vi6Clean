# 47. Items are built in four ways

- **Status:** Parked. A rule for new code
- **Scope:** older code, Vi6Clean and NekotineCore
- **Effort:** medium. **Risk:** low
- **Depends on:** [98](98-item-builder-reuse.md)
- **Evidence:** confirmed

## Context

In Vi6Clean: `ItemStackUtil.make` 19 times, `new ItemStackBuilder` 14, `new ItemStack` 10 and `ItemStack.of` 4. In NekotineCore, `Usable` adds its own set of methods for names, lore and enchantments, a fifth way.

Behaviour differs between them, for example whether an item stacks and which flags hide its attributes.

## What needs to change

- `ItemStackBuilder` for anything with a name, lore or flags. `ItemStack.of` for a plain material.
- `ItemStackUtil.make` calls the builder, so both give the same item.
- Change the callers when their file is edited for another reason.

NekotineCore's public methods stay, because other projects may use them.

## Why

One place to follow Paper when it changes how items are described, which it has done often.

## How to check it

A unit or integration test compares the items made both ways.
