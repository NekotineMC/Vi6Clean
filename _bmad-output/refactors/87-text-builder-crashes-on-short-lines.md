# 87. The text builder crashes on a line shorter than its placeholders

- **Status:** Ready. Bug that one edit of a YAML file can trigger
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/util/TextUtil.java` (40, 110) searches for placeholders with a hand-written algorithm. It starts by reading as many characters as the shortest placeholder has, even if the line is shorter, and fails.

In Vi6Clean, a `display_text` of fewer than 7 characters in `koths/*.yml` throws on every tick.

`NekotineCore/core/src/main/java/fr/nekotine/core/text/tree/Node.java` (80) also hands its styles and placeholders to its children again each time it is built. A text that is built more than once keeps growing.

## What needs to change

- One simple loop with `indexOf` replaces both copies of the search, about 60 lines each.
- Styles and placeholders are passed down as parameters while building. The tree does not change.

## Why

A short or empty line in a text file should not be able to break a game.

## How to check it

Unit tests: an empty line, a line shorter than the placeholder, a line that is the placeholder, and the same tree built twice.
