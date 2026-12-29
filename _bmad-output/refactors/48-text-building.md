# 48. Texts are built in three ways

- **Status:** Parked. A rule for new code
- **Scope:** older code, Vi6Clean
- **Effort:** large if done at once. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

Vi6Clean calls `Component.text(...)` 330 times, often six or seven in a row for one sentence. It also uses MiniMessage in 9 places and Core's `TextModule`, with its styles, in others. The Warner's message shows the difference: one readable line of MiniMessage, where a similar message elsewhere takes eight lines of code.

## What needs to change

- New messages are written as one MiniMessage line with named values and the shared styles.
- Messages a game designer may want to edit go to the YAML files, next to the tool or phase they belong to.
- The style tags (`<important>`, `<variable>`) are already used in the tools' descriptions. Use the same ones.

French and English both stay, as `AGENTS.md` says. This is not a translation project.

## Why

A sentence can be read and corrected as a sentence, by someone who does not write Java.

## How to check it

By eye, when a message changes.
