# 67. A force field removed by another guard is lost for its owner

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/forcefield/ForcefieldHandler.java`: each tool counts the fields it placed (`nbPosed`), but the gates are shared by all. When a guard removes a field, *his* count goes down (103), whoever placed it. Guard A places 3, guard B removes them, and A can place no more this round.

Also, while a guard holds the tool, `displayDoor` (221) looks for the gate he aims at once **per gate**, on every tick. The answer is the same each time.

## What needs to change

- Each field remembers which tool placed it. The count is the number of fields that belong to the tool.
- Look for the aimed gate once per player and per tick.
- Compare distances with `Double.compare`. The sort (214) turns the difference into a whole number, so two gates at nearly the same distance count as equal.

## Why

The owner loses a tool he paid for, with no message.

## How to check it

A test with two guards: one places, the other removes, the first places again.
