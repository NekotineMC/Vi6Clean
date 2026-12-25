# 41. The automatic restart may be too quick

- **Status:** Ready, small job
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** suspected

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/autorestart/UpdateFolderRestart.java` watches `plugins/update/` and restarts the server half a second after the *first* change (line 43). Copying a file sends that first change when it starts. A large jar, or one sent over the network, may still be on its way when the server stops, and would be installed cut short.

## What needs to change

- Wait until the folder has been quiet for a moment, or until the jar's size has stopped changing and the file opens as a jar.
- Say in the log which file caused the restart.

## Why

A half-copied jar means a server that starts without its plugin.

## How to check it

Copy a jar slowly into the folder, in pieces. The server restarts once, after the last piece.
