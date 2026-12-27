# 14. Take the test switch out of `BotBody`

- **Status:** Done 2026-12-25, Story 9.11
- **Scope:** bot branch, NekotineCore `bots`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

`NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotBody.java` ships `failNextTick(RuntimeException)` (line 558) and a `fault` field that is checked on every tick (568). Only `BotTickIT` calls it, to prove that a failing bot is caught, logged once and disabled (AD-11).

There is a second one: `injectFault` in `NekotineCore/bots/src/main/java/fr/nekotine/core/bot/internal/BotSelfTest.java` (97) is public and lets `BotSelfTestIT` make the self-test fail.

## What needs to change

- `BotTickIT` causes a failure from outside, for example with a broken packet handler or connection on that bot.
- The method and the field go.
- `injectFault` goes the same way, for example by giving the self-test a wrong class to check.

If no outside cause fails at the same point, before the tick event, keep the switch and close this item with that reason. The test is worth more than the cleanup.

## Why

Shipped code should not hold a way to break itself, nor check for it on every tick.

## How to check it

`BotTickIT` still proves the same thing. To be sure, remove the guard locally and see the test fail.
