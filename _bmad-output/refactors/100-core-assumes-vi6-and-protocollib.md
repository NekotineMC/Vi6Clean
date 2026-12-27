# 100. Core still assumes Vi6 and ProtocolLib

- **Status:** Ready
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading. Starting `bots-test-host` without ProtocolLib would show the second point

## Context

NekotineCore is a library for any project. Two things go against that:

- **The command namespace is `"vi6"` for everybody.** `NekotineCore/core/src/main/java/fr/nekotine/core/NekotinePlugin.java` (32) sets it for every plugin that extends the class. Another game's commands would be named `vi6:...`.
- **Every project needs ProtocolLib,** even if it uses nothing from it. Finding the modules loads every class of Core (`NekotineCore/core/src/main/java/fr/nekotine/core/reflexion/ReflexionUtil.java`, 10). Some extend a ProtocolLib class. The error for a missing class is not caught, so the plugin does not load. The three charge modules even use ProtocolLib's `Pair`, although Core has its own. The README does not mention it.

## What needs to change

- The namespace comes from the plugin, for example its name in lower case. Vi6Clean sets `vi6` itself, so nothing changes for its players.
- A class that cannot be loaded is skipped, with one line in the log that says what is missing.
- Use Core's own `Pair`.
- Search Core for other traces of Vi6: names, keys, messages.

## Why

It is the owner's rule for this library, and the next project would meet both on its first day.

## How to check it

An empty plugin that uses Core starts without ProtocolLib, with commands under its own name.
