# 75. The keep-alive test no longer tests keep-alives

- **Status:** Test fault. Ready after Epic 8 (owner's decision 2026-12-25, an exception to the `AGENTS.md` rule that settles such tests when found)
- **Scope:** bot branch, NekotineCore `bots-test-host`
- **Effort:** small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading the tests. The server's use of the real clock was read by the reviewer in the server jar

## Context

A server disconnects a player who does not answer its keep-alive messages for 30 seconds. `idleBotIsLoadedAndNotKicked` (`NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/BotLifecycleIT.java`, from 314) and a test in `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/BotTickIT.java` (443) wait 700 ticks to go past that limit.

The server counts it in real time. The test server now runs at 1000 ticks per second, so 700 ticks are less than a second. If bots stopped answering, every bot would be thrown out after 30 seconds on a real server, and both tests would stay green.

## What needs to change

- Check the answer itself: listen for the bot's keep-alive packet.
- For the failed bot, do the same, or lower the server's limit for the test (`paper.playerconnection.keepalive`).

## Why

It is one of the first things a fake player must do, and nothing watches it any more.

## How to check it

Stop the bot from answering, locally. Both tests must fail.
