# 25. Tool settings: one default, not two

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** medium. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by comparing the code with the YAML files

## Context

Each tool reads its settings as `getConfiguration().getDouble("cooldown", 10)`. The second value is used when the key is missing. About 20 of these defaults differ from the YAML shipped with the plugin. For example:

| Setting | In the code | In the YAML |
|---|---|---|
| `delimiter.yml` `cooldown` | 10 | 60 |
| `scanner.yml` `duration` | 30 | 7 |
| `murmur.yml` `duration` | 10 | 25 |
| `recall.yml` `cooldown` | 1 | 6 |
| `koths/regen.yml` `delay_between_heal` | 3 | 10 |

A key that is misspelled or missing changes the balance of the game, and nothing says so. `ToolHandler` does the same for the common keys: a tool with no `price` costs 9999.

## What needs to change

- Reading a setting has no default. A missing or invalid key stops that tool with a message naming the file and the key.
- [24](24-one-broken-tool-stops-the-others.md) must be done first, or one bad key would remove other tools.
- Longer term, a record per tool, loaded with Configurate as `config.yml` is. See [35](35-three-configuration-systems.md).

## Why

The YAML is where the game is balanced. The code should not hold a second, older opinion.

## How to check it

A plain unit test loads every shipped YAML and checks that each key the code asks for is there.
