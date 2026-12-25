# 55. A player who dies, escapes or disconnects keeps his tools working

- **Status:** Ready. Bug, one of the most visible
- **Scope:** older game code, Vi6Clean
- **Effort:** small to medium. **Risk:** medium: three tools fail when detached at death
- **Depends on:** fix [65](65-selling-pants-while-crawling.md) first
- **Evidence:** confirmed by reading

## Context

**Death.** `src/main/java/fr/nekotine/vi6clean/tool/ToolHandler.java` (line 404) has an `onPlayerDeath` that takes the tools away. It never runs. The method is `private` in the abstract parent, and Bukkit registers a listener's public methods plus the ones its own class declares, not the private ones of its parent.

So a dead thief keeps his tools, and so does one who escapes. The worst case is the Lantern: a living thief touches a dead ally's lantern and is teleported to that spectator, wherever he is flying, walls included.

**Disconnection.** Nothing takes the tools of a player who quits. The tool keeps its owner, but the owner's `PlayerWrapper` is gone, so `getWrapper` returns nothing and the tool's loop throws on every tick or move. Other players' copies later in the loop stop working. Tools concerned: OmniCaptor (149), SixthSense (49), Scout (90), Watcher (151), BearTrap (140), Shadow (154), SmokePool (95) and ParabolicMic (168, after an EMP). TrapWire fails without an error: its wires stay visible and do nothing.

## What needs to change

- Take a thief's tools in `thiefLeaveMap` (`src/main/java/fr/nekotine/vi6clean/wrapper/InMapPhasePlayerWrapper.java`, 253), the one place every way of leaving goes through. Delete the handler that never runs.
- **Do not just make that handler public.** Three tools break when detached at the moment of death: Minifier sets the health to 0 (line 85), which kills again; Pants fail (see 65); HotPotato reads an owner who is gone (69).
- `ToolHandler` takes the tools of a player who quits.
- Decide what happens to things already placed, such as wires, traps and force fields. A guard who disconnects should perhaps not disarm the map.

## Why

Players see tools of dead people act, and one disconnection floods the log and breaks the tools of others.

## How to check it

Integration tests: kill, let escape and disconnect the owner of each tool in turn. No error in the log, and a second player's copy still works. The list comes from `ToolHandlerContainer`, so new tools are covered.
