# 43. One helper to preview a tool's range

- **Status:** Ready, small job
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed for four tools. An earlier count of seven was too high

## Context

Four tools show their range in particles while the owner sneaks with the tool in hand:

- `src/main/java/fr/nekotine/vi6clean/tool/personal/radar/RadarHandler.java` (line 140)
- `src/main/java/fr/nekotine/vi6clean/tool/personal/sculk_sensor/SculkSensorHandler.java` (148)
- `src/main/java/fr/nekotine/vi6clean/tool/personal/warner/WarnerHandler.java` (160)
- `src/main/java/fr/nekotine/vi6clean/tool/personal/watcher/WatcherHandler.java` (136)

Each repeats the same test, the same loop over positions and its own particle settings.

## What needs to change

A helper in `ToolHandler` answers "is the owner previewing?" and draws a circle or a sphere of a given radius for the owner only. Tools with a range that cannot be previewed today could then offer it for one line.

## Why

Players get the same gesture and the same look for every tool that has a range.

## How to check it

By eye on the dev server, for the four tools.
