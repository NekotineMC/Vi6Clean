---
title: 'The roaming brain names what it is doing'
type: 'refactor'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** What a roaming bot is doing must be read from which fields of `RoamingBrain` are set: "walking out through an exit" is `leaveOrder != null && pushTicks > 0`. Each change of activity has to reset the right fields.

**Approach:** Item [12](../refactors/12-roaming-brain-states.md). A private sealed type in `RoamingBrain` names the activities (roaming, stealing, leaving, pushing through the exit), each with only its own data. One `switch` in `tick` gives each activity its own method, which reads from top to bottom.

**Non-goals:** any change of behaviour, `ChaseBrain` and its sides, `PaceUp`, the yaw formula (Story 9.14), the failure report's rules, a class per activity outside `RoamingBrain`.

## Settled

- No behaviour changes: same order of calls on the walker, the body, the random source, the finder and the chat, same tick for each. What outlives an activity (the goal, its rule and mode, the walk's status, the skipped artefacts, the failure count) stays a field of the brain, with a word on why where it surprises.
- Public methods keep their names and answers, `leaving()` while pushing included.
- A state the old fields allowed and the new types cannot hold is listed below, with why it never happened or what the new code does. If one could happen and would now act differently, keep today's behaviour and report it.
- Comments that name a story lose the name and keep the reason.

## Tasks

- The refactor.
- Close the comment on `RoamingBrain` in Story 9.9's spec: nothing names a story in the class.
- List the open entries of `deferred-work.md` that name `RoamingBrain` as non-goals; entries that name a method that is gone name its new place.
- A check of old against new: a throwaway harness or a trace of the walker's goals, keys and brain answers in the seeded integration tests, on the old and the new code.
