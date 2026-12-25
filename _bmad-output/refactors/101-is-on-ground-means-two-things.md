# 101. `IsOnGround` means two different things

- **Status:** Ready, small job
- **Scope:** older code, NekotineCore `core`, and Vi6Clean's tools
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/util/EntityUtil.java` (51 to 57) has two methods with one name:

- for an `Entity`, it asks the server whether it stands on something;
- for a `Player`, it checks whether the block under the middle of his feet is solid. At the edge of a block or on a fence, the answer is no.

The type of the variable decides which one runs, and nothing says so. In Vi6Clean, the double jump needs a cast to get the right one. OmniCaptor, Radar, SculkSensor and Shadow cannot be placed by a player who stands at an edge.

## What needs to change

- Two names, for example `isOnGround` and `hasSolidBlockBelow`. The old one stays for a while, marked as deprecated.
- For each tool, decide which question it means to ask. A player's own claim to be on the ground can be faked, which may be the reason for the second one.

## Why

A tool refuses to work, and the player standing on solid ground does not know why.

## How to check it

Place each of the four tools from the edge of a block.
