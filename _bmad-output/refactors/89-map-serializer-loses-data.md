# 89. The map serializer loses data without a word

- **Status:** Ready. **Before any new field in `Koth`, `Artefact` or a map**
- **Scope:** older code, NekotineCore `core`
- **Effort:** medium. **Risk:** medium: production maps are saved with it
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/serialization/configurationserializable/` turns objects into YAML and back.

- **A field missing from an old file becomes null**, instead of keeping the value the class gives it. Adding a field to `Koth` or `Artefact` would hit this with every existing map.
- **A main class loses what it loaded** if its fields have starting values. The parent's constructor fills them, then Java runs the starting values (`ConfigurationSerializableAdapted.java`, 10).
- **Unknown types are saved as `{}`:** `Integer`, enums, lists.
- **`int`, `double` and `boolean` fields** are saved but always fail to load.
- **An error in a constructor becomes null** (`ConfigurationSerializableAdapterSerializer.java`, 65 to 88, and `NekotineCore/core/src/main/java/fr/nekotine/core/defaut/DefaultProvider.java`, 24). The real cause is lost.

## What needs to change

- Create the object first, then fill the fields the file contains.
- Refuse an unknown type when the class is first used, not when a file is saved.
- Keep the cause of every error.

Files written today must still load, and be saved the same way.

## Why

The next person who adds a setting to a map will lose data and not know why.

## How to check it

Unit tests for each point. Load every production map, save it and compare the files. [81](81-core-tests-commented-out.md) plans these tests too.
