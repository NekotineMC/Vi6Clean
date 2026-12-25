# 39. `AsyncPipeline.sync` with an error callback is not sync

- **Status:** Ready, small job. Bug with no known victim
- **Scope:** older code, NekotineCore `core`
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/util/AsyncUtil.java`, line 213: `sync(Runnable, Consumer<Exception>)` calls `thenAsync`. The step then runs on another thread, while its name promises the main one. Most of Bukkit fails, or misbehaves without a word, away from the main thread.

In this repository only `MapCommandGenerator` uses `AsyncUtil`, and not this method.

## What needs to change

- Call `thenSync`.
- An earlier version of this idea was to remove most of `AsyncUtil` because Vi6Clean does not use it. Core is a library, so it stays.

## Why

A project that trusts the name would get a threading bug that is very hard to find.

## How to check it

An integration test checks which thread each kind of step runs on.
