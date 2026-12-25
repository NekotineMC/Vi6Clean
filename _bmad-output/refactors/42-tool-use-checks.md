# 42. One entry point when a tool is used

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** medium. **Risk:** medium
- **Depends on:** easier after [22](22-emp-code-in-every-tool.md)
- **Evidence:** confirmed for the repetition

## Context

About 20 of the 37 tools start their click handler with the same questions: is it the right hand, is it the right kind of click, which tool is this item, is the player jammed by an EMP? The order and the details vary. Some check the hand *and* the click, others one *or* the other. In `MurmurHandler` (60), `TrackerHandler` (92) and `WarnerHandler` (79) this looks like a mistake: a right click uses the tool too.

Tools concerned: AbyssalRelic, BearTrap, Delimiter, Diarrhea, Emp, Forcefield, HogRider, Lantern, Murmur, OmniCaptor, Pants, PortableTeleporter, Radar, Recall, SculkSensor, Shadow, Tazer, Tracker, TrapWire, Warner, Watcher.

## What needs to change

- First write down, per tool, which clicks it accepts and whether an EMP or a cooldown stops it. The wrong ones will stand out.
- `src/main/java/fr/nekotine/vi6clean/tool/ToolHandler.java` then listens for the click once, asks the common questions and calls one method with the player, the tool and the event.
- Tools with special needs, such as Lantern, which reacts to clicks without the item, keep their own listener.

## Why

- A new tool starts at what it does, not at 15 lines of checks.
- An EMP cannot be forgotten in one tool.

## How to check it

The table from the first step becomes a test that clicks with each tool, jammed and not.
