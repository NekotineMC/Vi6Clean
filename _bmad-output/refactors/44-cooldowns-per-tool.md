# 44. A cooldown belongs to a tool, not to a material

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** medium. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed for the code. No clash between two tools was looked for

## Context

Nine tools put their cooldown on a material, for example `setCooldown(Material.CLOCK, ...)`: Bush, Dephaser, HogRider, PortableTeleporter, Recall, Scanner, Scout, SmokePool and Sonar. Minecraft then blocks *every* item of that material for the player. Two tools with the same material, or two copies of one tool, share one cooldown.

Only `src/main/java/fr/nekotine/vi6clean/tool/personal/radar/RadarHandler.java` does it well: a cooldown group per tool, on the item itself.

## What needs to change

- `ToolHandler` gives each tool's item its cooldown group, and offers "start the cooldown" and "is it ready?".
- The nine tools, and the others that put a cooldown on an item, use them.
- Decide per tool whether two copies share their cooldown. Today they do, and it may be wanted.

## Why

A tool's icon can change without changing how the game plays.

## How to check it

For each tool: use it, then check that only its own item is on cooldown.
