# 30. Item tags are compared with `==`

- **Status:** Ready. Bug waiting to happen
- **Scope:** older code, both repositories
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing. [82](82-items-not-removed-from-off-hand.md) covers the other faults of `InventoryUtil`
- **Evidence:** confirmed by reading. Not seen failing in a game

## Context

A tool's item carries its type as text. The code compares that text with `==`, which asks "is it the same object?" and not "is it the same text?":

- `src/main/java/fr/nekotine/vi6clean/tool/ToolHandler.java`, lines 258, 338 and 437
- `src/main/java/fr/nekotine/vi6clean/tool/personal/deadringer/DeadRingerHandler.java`, lines 72 and 74
- `NekotineCore/core/src/main/java/fr/nekotine/core/util/InventoryUtil.java`, lines 205 and 221

It works while the item stays in memory, because the text object is passed along. Once an item is saved and loaded again, the text is a new object and the tool is no longer recognised. Inventories are cleared when a player leaves, which hides it today.

The number next to it (`TOOL_ID_KEY`) is compared with a plain `int`. That is correct, but it fails with a null error on an item that has the type and no number.

## What needs to change

Use `equals`, with the known text first so that a missing tag is simply "no".

## Why

`InventoryUtil` belongs to a library. Another project that keeps its items between sessions would hit this at once.

## How to check it

A test turns an item into bytes and back (`ItemStack.serializeAsBytes`), then asks `getToolFromItem` for its tool. It must fail before the fix.
