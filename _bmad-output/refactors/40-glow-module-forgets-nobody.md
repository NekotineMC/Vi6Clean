# 40. `EntityGlowModule` keeps players who left

- **Status:** Ready
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing. Same family as [86](86-players-kept-after-they-leave.md)
- **Evidence:** first part confirmed by reading. Second part suspected

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/glow/EntityGlowModule.java`, line 31, keeps a plain map from each viewer to what glows for them.

1. **It never forgets a viewer.** Nothing listens for players leaving. `FakeBlockModule`, built the same way, does. The map keeps the old player object alive, and a player who comes back is a new one with no glow.
2. **It may be read from another thread.** `onPacketSending` (37) runs where the packet is sent, which with ProtocolLib may not be the main thread, while the game changes the map on the main one.

## What needs to change

- Forget a viewer when they leave.
- Check on which threads the listener runs. If it can be another one, use a map made for it, and do not hand out its inner maps.
- Look at `NekotineCore/core/src/main/java/fr/nekotine/core/block/fakeblock/FakeBlockModule.java` for the second point too. It has the same shape.

## Why

The first is a slow leak on a server that stays up. The second would show as rare, random errors.

## How to check it

A test makes something glow for a player, disconnects them and checks that the module holds nothing. For the threads, log the thread name once on the dev server.
