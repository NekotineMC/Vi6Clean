# 92. Menus: items can be taken, and clicks go by the look of an item

- **Status:** Ready. Bug that can affect the shop
- **Scope:** older code, NekotineCore `core`
- **Effort:** medium. **Risk:** medium: every menu goes through it
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/inventory/menu/MenuModule.java` and its elements:

- **The click is cancelled after the menu's action** (33 to 47). If the action fails, it is not cancelled, and the player takes the item. In Vi6Clean, that is any error while buying.
- **Menus are only remembered weakly.** If nobody keeps a menu in a variable, Java may forget it while it is open. Its items can then be taken.
- **An element reacts to any item that looks like its own** (`element/ClickableMenuElement.java`, 9; `element/ClickableDisplayMenuItem.java`, 39). Two switches with the same "On" and "Off" items both react to one click. So does an item of the player's own inventory that looks like a button.

## What needs to change

- `MenuInventory` becomes the holder of its inventory (`InventoryHolder`). The module finds it from the event, and no list is needed.
- Cancel first, act after.
- The menu remembers which element was drawn in which slot, and ignores clicks outside itself.

## Why

A menu must be safe by itself, whatever the action does.

## How to check it

Tests: an action that throws, a menu nobody keeps, two identical switches, and a click on a look-alike in the player's inventory. Then the shop, by hand.
