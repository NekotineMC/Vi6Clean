# 11. One "keys for this tick" record

- **Status:** Ready after 02, 12 and 13. It changes the public API, so list the change for Story 8.2, which rewrites the adopter guide afterwards
- **Scope:** bot branch, NekotineCore `core` and `bots`, and Vi6Clean's brains
- **Effort:** medium. **Risk:** medium
- **Depends on:** [02](02-track-as-a-list-of-points.md), to avoid conflicts in `PathWalker`; [12](12-roaming-brain-states.md) and [13](13-split-chase-brain.md), because it edits the brains
- **Evidence:** confirmed

## Context

Every control of a bot is written in five places. For `setForward`:

- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/BodyControls.java` (33): the port
- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/ControlArbiter.java` (145): records it with a priority
- `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/Bot.java` (112): the public bot API
- `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotControlPort.java` (160): passes it on
- `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotBody.java` (250): stores it

Eight of these controls are one thing, the movement keys: forward, backward, left, right, jump, sneak, sprint and heading. The arbiter already treats them as one group, where one priority wins the whole group.

There is also a trap. Keys are kept from tick to tick, so a caller that writes only `setForward(true)` keeps whatever was held before for the other keys.

## What needs to change

- One immutable record holds the movement keys of a tick, with "no key held" as a constant.
- The port, the arbiter and the body take that record in one call.
- `PathWalker`, `MeleeController` and the brains write it whole.
- Decide in the spec whether `Bot` keeps its single setters for simple scripts and tests. If it does, they are a thin layer on top, in one place.

This changes architecture decision AD-4 (the control surface). Update it in the same pull request.

## Why

- Adding a control changes two places instead of five.
- A tick's keys are always complete, so nothing stays held by accident.

## How to check it

- First, in `PathWalkerTest` (517 to 530), let the helper compare the keys held at the end of the tick. Today about 296 checks compare the *order* in which keys are written, which no bot depends on, and this refactor would break them all.
- Same sweep traces: they record the keys held on each tick.
- `BotMovementIT`, `BotControlPortIT` and the brains' tests are green.
- A test shows that writing a new record releases the keys it does not hold.
