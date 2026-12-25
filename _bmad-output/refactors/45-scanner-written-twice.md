# 45. `ScannerHandler` is written twice

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** easier after [23](23-tasks-that-outlive-the-round.md)
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/scanner/ScannerHandler.java`, `performScan`: one half shows the thieves to the guards who own a scanner, the other half shows the guards to the thieves. The two halves are the same code with the teams swapped (lines 102 and 128). `GuardScanner`, which nothing uses, is a third version.

- The scanned shapes are built from raw network packets (line 153), whose layout can change with each Minecraft version.
- The scan sound is played to everyone on each scan, even if nobody owns a scanner. That may or may not be wanted.

## What needs to change

- One method: these owners see those players.
- Real entities that are hidden by default and shown to the owners, as `Artefact` does for its waypoints. No packets, and the server cleans up.
- Ask whether the sound should play when nobody has the tool.

## Why

Half the code, and one thing less to repair at each Minecraft update.

## How to check it

An integration test: the owner sees the shapes, the other team does not, and they are gone after the delay.
