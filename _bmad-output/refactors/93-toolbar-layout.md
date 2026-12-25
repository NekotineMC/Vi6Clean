# 93. The toolbar layout draws outside its area

- **Status:** Ready, small job. Vi6Clean's use of it is safe
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/inventory/menu/layout/ToolbarMenuLayout.java` (49 to 67) draws a row of tools, a separator and the content.

- The separator is one slot too wide. With the toolbar at the bottom (`DOWN`), it covers the first tool.
- With `DOWN`, the content also starts too low and runs past the end of a six-row chest.
- With `UP`, a tenth tool is painted over.

## What needs to change

Work out the three areas first, then draw each inside its own. Refuse more tools than fit.

## Why

The option exists and does not work.

## How to check it

Unit tests that draw into a fake inventory, for both directions and several sizes.
