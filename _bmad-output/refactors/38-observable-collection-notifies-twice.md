# 38. `ObservableCollection` notifies twice for a group

- **Status:** Ready, small job. Bug with no known victim
- **Scope:** older code, NekotineCore `core`
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

In `NekotineCore/core/src/main/java/fr/nekotine/core/util/collection/ObservableCollection.java`, `addAll` (line 120) calls `add` for each item, and `add` already tells the listeners. Then `addAll` tells them again. `removeAll` (138) does the same with `remove`.

Vi6Clean's teams are such collections, and their listeners set players up and tear them down. No call to `addAll` or `removeAll` on them was found, so nothing breaks today.

`clear` loops over the items, tells the listeners and only then empties the collection. A listener that looks at the collection still sees everyone in it, unlike with `remove`.

## What needs to change

- `addAll` and `removeAll` only call `add` and `remove`.
- `clear` behaves like removing each item.

## Why

It is a library class with a silent trap in its most natural method.

## How to check it

Unit tests count the calls to a listener for each method.
