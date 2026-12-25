# 52. Tests that can be read without the story

- **Status:** Habit, when a test file is edited for another reason
- **Scope:** bot branch, both repositories
- **Effort:** spread out. **Risk:** very low
- **Evidence:** confirmed

## Context

- 366 lines of the test code name a story ("Story 7.16's review, W5"). Without that story's documents, the reader does not know what is being protected.
- Helpers are copied between classes. `standable` exists in five: `Vi6ClimbIT`, `Vi6ParkourIT`, `Vi6PathRulesIT`, `Vi6PostLedgeIT` and `Vi6SpawnEntranceIT`. So do small records such as `Route`, `Sample` and `Seen`.

`deferred-work.md` already lists shared support for some helpers.

## What needs to change

- Say what goes wrong for a player if the test fails, instead of the story's number. Git remembers the story.
- When a second class needs a helper, move it to the shared support class of that suite.
- No large rename of its own. It would hide real changes in a big diff.

## Why

Someone who breaks a test in a year must understand it from the test.

## How to check it

In review.
