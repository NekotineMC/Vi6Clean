---
title: 'The bots module holds no test switch and checks its reflection'
type: 'refactor'
created: '2026-12-25'
status: 'review'
context: []
---

## Intent

**Problem:** `BotBody.failNextTick` and `BotSelfTest.injectFault` ship ways to break a bot so that tests can use them. And the self-test, which exists to fail early when Minecraft changes, does not see the one field the bots reach by reflection.

**Approach:** Items [14](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/14-test-switch-in-bot-body.md) and [99](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/99-bots-unchecked-reflection.md), in NekotineCore `bots` and `bots-test-host`.

**Non-goals:** any change of how a bot behaves on a server where everything exists.

## Settled

- The tests cause the same failure from outside, at the same point (before the tick event). If no outside cause fails there, the switch stays, the reason is written here and in item 14, and that is an accepted outcome. The test is worth more than the cleanup. Decide the two switches apart.
- A test must still prove: a failing bot is caught, logged once and disabled (AD-11); a failing self-test turns bots off loudly.
- The self-test names `allPacketCounts` when it is missing. A server without it warns and keeps its bots: they work without it until the packet limit throws one out.
- Writing to a final field: look for a way that does not. If there is one that is as sure, use it; if not, write down what was tried.
- `bots` stays free of any use Vi6Clean alone would need (it is a library).

## Open work

Entries of `deferred-work.md` that name the self-test, `BotBody` or `BotConnection`. Each is a non-goal:

- A test of the self-test's class initialization (1.5). `CopiedRoster` in `BotSelfTestIT` now has the class loader it asks for.
- A test that the test host runs the self-test at enable (1.5).
- The self-test checks that an override still overrides something (1.5). The new `BotConnection.channelRead0` calls `super`, so the self-test sees it if Minecraft changes it.
- Vi6 enabling with bots unavailable (1.5's review).
- Server-sent knockback (1.6), sneak resync (1.6), velocity across a relative teleport (6.1).
- The FAWE command tree workaround (7.13).

## What was done

- **`failNextTick` is gone.** The tests give the bot's connection a bandwidth logger that throws (`Connection.setBandwidthLogger`, public in Minecraft). `Connection.tick` calls it last, so the failure comes out of the bot's connection tick, before the acks and the tick event.
- **`injectFault` is gone.** `BotSelfTestIT` copies the library's bots classes to a folder, changes the copy, and loads a roster from it with its own class loader. One more class there, calling a method this server does not have, makes the self-test fail as after a Minecraft update.
- **The self-test checks `allPacketCounts`**, by name and type. When it is missing, the roster logs a warning which names the field and the effect, and the bots stay. `Result` has a list of warnings for this.
- **No write to a final field.** `BotConnection` reads Paper's counter once, and takes one back from it just before Paper counts each packet. The counter stays near 0. The limits per kind of packet still apply, as before.
- New test `BotTickIT.manyPacketsInOneTickDoNotKick`: twice as many packets as the limit allows, in one tick. Nothing tested this directly.

Not used against the final field: turning the limiter off in Paper's configuration while the connection is built. Paper builds the connections of real players on other threads, and one of them could go without its limit.

## Proofs

Each was broken locally, seen to fail, then undone.

| Broken locally | Tests that failed |
|---|---|
| The roster does not catch a bot's failure | `BotTickIT`: `libraryFailureFailsOnlyThatBot`, `kickedFailedBotLeaves`, `unloadRemovesEveryBot` |
| The roster catches it but does not disable the bot | the same three |
| The first half of the bot's tick runs after the tick event | `BotTickIT`: `libraryFailureFailsOnlyThatBot`, `tickEventsFireInSpawnOrderAfterAcks` |
| A failed self-test leaves the roster available | `BotSelfTestIT.missingServerMemberDisablesOnlyThatRoster` |
| The roster does not log the self-test's warning | `BotSelfTestIT.missingPacketCounterWarnsAndKeepsTheBots` |
| The bot does not take its packets back from the counter | `BotTickIT.manyPacketsInOneTickDoNotKick` |
| `BotConnection` asks for the field by another name (item 99's check) | `BotSelfTestIT`: `healthyRosterPasses`, `missingPacketCounterWarnsAndKeepsTheBots`, `packetCounterOfAnotherTypeWarnsAndKeepsTheBots`; `BotTickIT.manyPacketsInOneTickDoNotKick` |
| The field's type is not checked | `BotSelfTestIT.packetCounterOfAnotherTypeWarnsAndKeepsTheBots` |

`BotTickIT` (11), `BotSelfTestIT` (10) and `BotLifecycleIT` (10): 3 runs in a row, green. `gradlew build` of NekotineCore: green.

## Departures

- The fault stays on the bot, where the switch threw once. The test is stricter: a bot that is not disabled logs it again.
- All bots now need three more things of the server: Paper's class `IntervalledCounter`, its method `updateAndAdd(long)`, and the signature of Minecraft's `Connection.channelRead0`. If one goes or changes, the self-test turns the bots off, loudly. If only the field goes or changes its type, it warns.

## Review

An independent review found nothing blocking.

| Finding | Severity | Outcome |
|---|---|---|
| `CopiedRoster` leaks its folder and class loader when its constructor fails | low | Fixed: both are cleaned, and the folder is in the server's `build/`. None is left after the broken runs above |
| The departures name only `IntervalledCounter` | low | Fixed |
| The check of the field's type has no test | low | Fixed: `packetCounterOfAnotherTypeWarnsAndKeepsTheBots` |
| The proof of the renamed field misses a test | low | Fixed after breaking it again |

After the review and the merge of Story 9.1's final commits: `BotSelfTestIT` (11) and `BotTickIT` (11), 3 runs in a row, green.

## Full checks, once, on the final code

Stories 9.11 and 9.12 together, 2026-12-25. NekotineCore: `gradlew build` green, 638 unit tests; whole integration suite with `-Pnekotine.measurePhysics` green, 303 tests, none skipped. Vi6Clean: `gradlew build` green, 122 unit tests; whole integration suite green, 228 tests with 1 skipped, the full route sweep, which runs on request.
