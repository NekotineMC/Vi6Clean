# 53. Clean up the comments of `AStarSearch`

- **Status:** Covered by **Story 8.5**, in Epic 8. After it, check what is left and close this item, or keep only the rest
- **Scope:** bot branch, NekotineCore `core`
- **Effort:** medium. **Risk:** very low
- **Depends on:** nothing. Story 8.5 runs before every other item here
- **Evidence:** confirmed

## Context

1,678 of the 3,576 lines of `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/astar/AStarSearch.java` are comments, and 105 lines name a story. The first comment of the class runs over a hundred lines and explains every move at once. The Epic 7 retrospective reached the same conclusion: "the main cost is text".

`PathWalker` went through this in Story 7.27 and lost its story references.

## What needs to change

Story 8.5 in `planning-artifacts/epics.md` is the contract. These points help it:

- **Keep:** measured values and where they were measured, facts about Minecraft, and the reason behind a surprising choice.
- **Remove:** the history of reviews, story and package names, and sentences that repeat the code.
- **Move:** the rule of each move next to the method that judges it. The class comment keeps the few rules that all moves share.
- Smaller cases of the same: `ParkourReach` (9 lines), `BlockModel` (5), `PathMove` (4), and Vi6Clean's `ChaseBrain` (3).

## Why

The rule of a move is hard to find in the text, and a comment that tells the past stops being true without anyone noticing.

## How to check it

For the commits that only touch comments, compile before and after without debug information and compare the class files. They must be identical.
