# 81. Five test files of Core are commented out

- **Status:** Ready
- **Scope:** older code, NekotineCore `core`, tests
- **Effort:** medium. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

Every line of these files is a comment, in `NekotineCore/core/src/test/java/fr/nekotine/core/`:

- `ioc/IocProviderTest.java`
- `map/MapTest.java` and its helper `map/MapTestComposite.java`
- `map/save/config/ConfigurationSerializableMapConfigSaverTest.java`
- `map/save/metadata/ConfigurationSerializableMapMetadataSaverTest.java`

Outside navigation, that leaves Core with almost no unit tests. NekotineCore's `AGENTS.md` mentions the files and asks to bring one back rather than believe the area is covered.

## What needs to change

- `IocProviderTest`: bring it back. The class is small, needs no server, and everything depends on it.
- Loading and saving a map: write a new test for what exists today. Production maps are saved this way.
- Delete the rest.

## Why

A library needs tests more than a game does: its users are other projects.

## How to check it

No test file is left commented out, and `gradlew test` runs the new ones.
