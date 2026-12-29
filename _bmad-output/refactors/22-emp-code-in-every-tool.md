# 22. Move the EMP code into `ToolHandler`

- **Status:** Ready. One of the best returns in the older code
- **Scope:** older game code, Vi6Clean
- **Effort:** medium. **Risk:** low
- **Depends on:** [58](58-emp-side-effects.md), which fixes bugs in that code
- **Evidence:** confirmed

## Context

All 37 tool handlers have their own `onEmpStart` and `onEmpStop`. Nearly all do the same thing: find the tool in the player's inventory, change its icon, cross out its name and add "Brouillé", then undo it. The icon is almost the only difference. About a third do more. Radar starts its cooldown, Delimiter restores its mode, Bush does it during its tick, and AbyssalRelic, Dephaser, DoubleJump, HogRider, InviSneak, Minifier, OmniCaptor, Pants, ParabolicMic, Speed, Tracker and Watcher switch something off and on.

`_bmad-output/refactoring-tasks.md`, task 2, saw it when it listed 15 tools.

## What needs to change

- `src/main/java/fr/nekotine/vi6clean/tool/ToolHandler.java` listens for the start and end of an EMP once and handles the item.
- The jammed icon is a setting in the tool's YAML, next to `shop_icon`.
- A tool that does more overrides one method, called after the common part.
- The end of an EMP restores the item to its *current* look, not its first one. Several tools change their icon while in use.

## Why

- About 20 lines less in each of 37 files.
- A new tool gets the behaviour for free, and it cannot be forgotten.
- Changing the jammed look means one edit.

## How to check it

An integration test that jams a player holding every tool, checks each name and icon, then ends the EMP and checks them again. The list of tools comes from `ToolHandlerContainer`, so new tools are covered.
