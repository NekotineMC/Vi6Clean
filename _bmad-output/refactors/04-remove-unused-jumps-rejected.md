# 04. Remove the jump types the map does not need: REJECTED

- **Status:** Rejected (human decision 2026-12-25). Do not pick up, do not propose again
- **Scope:** bot branch, NekotineCore `core`

## Context

The idea was to switch off each jump type in turn, run the route sweep on Solar Industries, and delete the types that few routes use. Swimming, for example, was 1 of the 737 special moves in the sweep of Story 7.26.

## Why it is rejected

NekotineCore is a library, not a part of Vi6Clean. A jump that Solar Industries does not use may be needed by a later map or by another project. One map is no measure of what the library should be able to do.

## What this decision means for the other refactors

- "Vi6Clean does not use it" is never a reason to delete something from NekotineCore. This reshaped [03](03-plain-paths-read-in-one-place.md), [34](34-dead-weight.md) and [39](39-asyncpipeline-sync-callback.md).
- Rules about one map belong in the host plugin, through `PathRule`. See [05](05-block-known-bad-moves.md).
- The route sweep stays a check that nothing changed. It is not a list of what is allowed to exist.
