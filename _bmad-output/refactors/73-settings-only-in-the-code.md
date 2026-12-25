# 73. Tool settings that exist only in the code

- **Status:** Ready, small job
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

- `src/main/java/fr/nekotine/vi6clean/tool/personal/hogrider/HogRiderHandler.java` (211): speed, duration and cooldown of both mounts. `hogrider.yml` has nothing to tune.
- `src/main/java/fr/nekotine/vi6clean/tool/personal/tazer/TazerHandler.java` (72) and `src/main/java/fr/nekotine/vi6clean/tool/personal/tracker/TrackerHandler.java` (46): a range of 100 blocks.

`_bmad-output/refactoring-tasks.md`, task 8, lists others that are still true: the capture amounts, the guards' weapons and the delay after a death.

## What needs to change

Move them to the YAML of the tool, with the same values.

## Why

Balancing the game should not need a new build.

## How to check it

The unit test from [25](25-code-defaults-differ-from-yaml.md) covers the new keys.
