# 65. Selling the Pants while crawling fails, and can block the next game

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing. Blocks [55](55-tools-of-a-player-who-left.md)
- **Evidence:** confirmed by reading

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/pants/PantsHandler.java`: `onDetachFromPlayer` removes the leggings (87), then calls `stand()`, which reads them (218) and throws.

- In the shop: crawl, then sell the Pants. Error, and no refund.
- When a round is stopped while a thief crawls, the error leaves `Vi6PhaseInMap.globalTearDown` in the middle. Its scoreboard teams stay registered, and the next game cannot start. [31](31-phase-setup-failure-blocks-the-game.md) explains why.

## What needs to change

- Stand up first, then remove the leggings.
- In `globalTearDown`, an error in one tool must not stop the rest. See also [24](24-one-broken-tool-stops-the-others.md).

## Why

One crawling player can force a restart of the server.

## How to check it

Two tests: sell while crawling and get the money back; stop a round while crawling and start another.
