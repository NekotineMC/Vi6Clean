# 35. Three ways to read settings

- **Status:** Parked. A direction for new code, not a project
- **Scope:** older code, both repositories
- **Effort:** large. **Risk:** medium
- **Depends on:** [25](25-code-defaults-differ-from-yaml.md)
- **Evidence:** confirmed

## Context

| What | How | Checked when loaded? |
|---|---|---|
| `config.yml` | Records loaded by Configurate (`src/main/java/fr/nekotine/vi6clean/configuration/`) | Yes |
| Tools and KoTHs | Bukkit's YAML, read key by key (`NekotineCore/core/src/main/java/fr/nekotine/core/configuration/ConfigurationUtil.java`) | No |
| Maps | Bukkit serialization with annotations (`NekotineCore/core/src/main/java/fr/nekotine/core/serialization/configurationserializable/`) | Partly |

## What needs to change

- Choose Configurate records for every new setting.
- Move the tools when 25 is done: one record per tool, checked when loaded.
- Leave the maps as they are. Their files exist in production and their commands are built on the annotations.

## Why

One way to write, check and document a setting. Errors show at startup instead of in a match.

## How to check it

The shipped files and a copy of the production files load with the same values as before.
