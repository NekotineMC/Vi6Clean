# 08. Make navigation its own Gradle module

- **Status:** Parked. Needs a human decision
- **Scope:** bot branch, NekotineCore
- **Effort:** medium. **Risk:** low
- **Depends on:** [07](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/07-physics-package.md)
- **Evidence:** confirmed size, open question about the need

## Context

Navigation is 10,390 of the 23,326 lines of `core`, about 45%. Every plugin that uses NekotineCore compiles and ships it, bots or not. At least three other projects next to this one import Core packages: `MobaKotlinWorkspace`, `Prelude` and `NekotineCoreTest`.

## What needs to change

- A `navigation` module next to `core` and `bots`, holding `navigation` and `combat`. `bots` depends on it.
- Architecture decision AD-1 names the modules, so it changes too.
- Vi6Clean adds one dependency and shades one more jar.

## Why

- Projects that only want Core's utilities do not carry the bots' engine.
- The boundary would stop `core` from depending on navigation by accident.

## Why it is parked

More modules mean more build files, more lock files and one more jar to shade. It pays off only if another project updates to this version of Core without wanting bots. That is the question to answer first.
