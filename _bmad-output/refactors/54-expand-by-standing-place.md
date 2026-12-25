# 54. Split `expand` by where the body stands

- **Status:** **Closed** 2026-12-25 by Story 8.5. `expand` is 96 lines and only chooses; each move out of a column has its own method (`climbInPlace`, `climbOffRungs`, `climbDownAside`). The ground and a column still share the choice, because they share most moves and the order they are offered in: two methods would copy that chain
- **Scope:** bot branch, NekotineCore `core`
- **Effort:** medium. **Risk:** medium
- **Depends on:** nothing. Story 8.5 runs before every other item here
- **Evidence:** confirmed

## Context

`expand` in `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/astar/AStarSearch.java` (line 1104, about 260 lines) lists every move out of a cell. It already treats three places first and returns: a sneak cell, a cell with a post, the surface of water. The rest of the method handles the ground *and* a climbable column together, with `climbing` tested again in most branches.

## What needs to change

- The moves out of a column get their own method, as the other three places have. The moves from the ground stay.
- A move that both share is written so that both can call it, not copied.
- The order in which moves are offered must stay the same: with equal costs, the first one wins, and paths would change.

The code style allows this split: one tick, or one cell, choosing between distinct behaviours gives each its own method. Story 8.5 rules out new classes or interfaces for the moves.

## Why

"What can a body do from a ladder?" has its answer in one method.

## How to check it

Same points, moves, cost and expanded nodes for every pair of the full sweep, as Story 8.5 asks. `AStarSearchTest` and `Vi6NodeBudgetIT` are green with no expectation changed.
