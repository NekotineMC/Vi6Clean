# 31. A phase that fails to start blocks the game

- **Status:** Ready. Bug, already recorded in `deferred-work.md` ("leaves PhaseMachine wedged")
- **Scope:** older code, NekotineCore `core`
- **Effort:** medium. **Risk:** medium
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/game/phase/PhaseMachine.java`, `goTo`. When the setup of the new phase throws, the old phase is already torn down, and the method stops there (line 108):

- the old phase is still the "current" one, although it is torn down;
- the new phases are registered as running, although they are half set up;
- `goTo` back to the old phase does nothing, because it "is already there" (line 68);
- `end()` does nothing either, because `running` is false, so listeners stay registered.

In Vi6Clean it gets worse: `Vi6PhaseInMap` creates its scoreboard teams when it is constructed. If it is never torn down, the next one fails because the teams already exist. Only a restart helps.

For the very first phase, the error is only logged and the machine says it is running.

## What needs to change

- When a setup fails, tear down what was set up, in reverse order, forget the new phases, and leave the machine in a clear state: no current phase.
- Tell the caller, so that Vi6Clean can go back to the lobby and warn the players.
- `ExceptionCollector` throws only the first error it collected. Attach the others to it, or they are lost.

## Why

One bad map file or one broken tool should cost a round, not the server.

## How to check it

Unit tests of the machine with a phase that fails in setup, in teardown, and as a parent. An integration test where a game that cannot start brings the players back to the lobby.
