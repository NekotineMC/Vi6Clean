# 99. The bots' only reflective access is not checked at start

- **Status:** Done 2026-12-25, Story 9.11
- **Scope:** bot branch, NekotineCore `bots`
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing. Goes well with [14](14-test-switch-in-bot-body.md)
- **Evidence:** confirmed by reading

## Context

At start, `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotSelfTest.java` checks that every piece of the server the bots rely on still exists. It says that there is no reflective access.

There is one. `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotConnection.java` (62, 116) reaches into the server's connection for `allPacketCounts`, to free bots from the packet limit. If a Paper update renames that field, the code goes on without it and says nothing. The self-test passes, and bots are thrown out when the server ticks fast.

The field is also `final`, and Java plans to restrict writing to such fields.

## What needs to change

- The self-test checks this field too, and warns when it is missing.
- Look for a way that does not write to a final field, before a future Java version forces it.

## Why

The self-test exists so that a Minecraft update fails early and clearly. This is the one thing it does not see.

## How to check it

Change the field's name in the code, locally. The self-test must say so.
