# 26. Three settings do nothing

- **Status:** Ready, small job
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

- `src/main/resources/tools/warner.yml` has a `warn_message`, but `src/main/java/fr/nekotine/vi6clean/tool/personal/warner/WarnerHandler.java` (line 63) uses its own copy of the text. Editing the file changes nothing.
- `src/main/resources/tools/smokepool.yml` has a `diameter`. No code reads it.
- `step-distance` in `config.yml` is not read either. That one is a bug of its own, see [61](61-invisible-footprints.md).

## What needs to change

- The Warner reads its message from the file. The text is the same today, so nothing visible changes.
- Remove `diameter`.
- The unit test from [25](25-code-defaults-differ-from-yaml.md) can also check the reverse: every key in a file is read by something.

## Why

A setting that does nothing wastes the time of whoever tunes the game.

## How to check it

Change the Warner's message in the file and see it in the game.
