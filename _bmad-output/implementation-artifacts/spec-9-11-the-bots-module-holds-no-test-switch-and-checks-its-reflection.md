---
title: 'The bots module holds no test switch and checks its reflection'
type: 'refactor'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `BotBody.failNextTick` and `BotSelfTest.injectFault` ship ways to break a bot so that tests can use them. And the self-test, which exists to fail early when Minecraft changes, does not see the one field the bots reach by reflection.

**Approach:** Items [14](../refactors/14-test-switch-in-bot-body.md) and [99](../refactors/99-bots-unchecked-reflection.md), in NekotineCore `bots` and `bots-test-host`.

**Non-goals:** any change of how a bot behaves on a server where everything exists.

## Settled

- The tests cause the same failure from outside, at the same point (before the tick event). If no outside cause fails there, the switch stays, the reason is written here and in item 14, and that is an accepted outcome. The test is worth more than the cleanup. Decide the two switches apart.
- A test must still prove: a failing bot is caught, logged once and disabled (AD-11); a failing self-test turns bots off loudly.
- The self-test names `allPacketCounts` when it is missing. A server without it warns and keeps its bots: they work without it until the packet limit throws one out.
- Writing to a final field: look for a way that does not. If there is one that is as sure, use it; if not, write down what was tried.
- `bots` stays free of any use Vi6Clean alone would need (it is a library).

## Open work

List the entries of `deferred-work.md` that name `BotSelfTest`, `BotBody` or `BotConnection`, each a non-goal.
