---
title: 'The path search reads from top to bottom'
type: 'refactor'
created: '2026-12-25'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `AStarSearch` is 3,576 lines, nearly half of them comments, and each move is spread over `expand` and several small methods: a fix to one move needs the whole class in mind.

**Approach:** Story 8.5 of `epics.md`, whose acceptance criteria are the contract. `expand` chooses the moves, each kind of move is judged in one method that reads top to bottom, guard clauses first. Single-use helpers that do not meet the Code style of `NekotineCore/AGENTS.md` are inlined, comments that repeat the code or tell story and review history are deleted, measured values and the reasons behind surprising choices stay. No answer may change: the search's answer for every pair of the route sweep is recorded before the first edit and compared on the final code. The order in which moves are offered stays, and the code run for each candidate creates no more objects.

**Non-goals:** any fix or new move (a bug found goes to `deferred-work.md`), new classes or interfaces for the moves, `PathWalker`, what a path carries.

</frozen-after-approval>

## Implementation Notes

Open work that names this story or `AStarSearch`:

- `epic-7-retro-item-25` (done): it asked for this story. Its criterion, answers compared for every pair in one run, is met below.
- Non-goal, still open: a goal in the closed cell of a pane (7.11), a hop whose landing's ceiling is taken for the whole arc's (8.4), a leap off a ladder judged by the stairs' lowest top (8.4), and the entries on movement limits. Each is a fix. The two of 8.4 name methods that are gone; they now name `parkourJumps`.
- The other entries that name `AStarSearch` are closed.

### How it reads now

- `expand` is the whole choice, in labelled sections: cells with moves of their own (sneaking, posts, water), up and down, straight, diagonal.
- One method a move: `walk`, `stepUp`, `drop`, their three diagonals, `climbInPlace`, `climbOntoRungs`, `climbOffRungs`, `climbDownAside`, `jumpIntoRungs`, `sneak`, `passPost`, `swim`, `swimDiagonally`, `climbBank`, `gapJumps`, `parkourJumps`, `diagonalHop`.
- Below them, by theme: where a body can be, floors, ways through, hops, costs, nodes.
- The class Javadoc no longer tells each move (320 lines): it says where a body can be, what the rule is asked, and why the order of offers is part of the answer.

Private methods still called once, and why:

| Method | Why |
|---|---|
| the moves | the exception for behaviours one step chooses between |
| `diagonalHop` | judged for each of 8 landings in 4 directions; its guards leave the loop over the columns between |
| `heuristic` | the search's bound, which other comments refer to |
| `pop` | with `push`, the heap |
| `grow`, `PassageGrid.read`, `IdTable.rehash` | the rare half of three methods called for every block: kept apart so those stay small enough for the JIT to inline |

`CLOSED`, a flag that was written and never read, is gone.

### How the answers were held

1. **Every pair of the sweep.** A throwaway test (not committed) asked `AStarPathFinder` for all 45,320 routes of `Vi6RouteSweepIT` and wrote points, moves, cost, expanded nodes and the hops' charge, apex and take-off. Two runs on the old code gave the same file byte for byte.
2. **Random worlds.** The sweep has few ladders, posts and pools. A second throwaway test ran the old and the new class on the same random worlds (13×12×13 cells of every kind, all paces, step heights 0 to 1.1, both drop limits, rules that refuse, charge and override), and compared the same values and the order in which `allows` is asked, which fixes the nodes' ids and so the ties. It fails on each of 41 changes planted one at a time in the rare branches.

What may differ: `settle` reads a start's blocks in another order, so `PathRule.passage` is asked in another order. It is asked once per block and must be pure, so no answer depends on it.

### Size of `AStarSearch.java`

| | Before | After |
|---|---|---|
| Lines | 3,576 | 2,322 |
| Comment lines | 1,678 | 573 |
| Methods, nested types included | 125 | 110 |
| Private methods called once | 31 | 21 |
| Longest methods | `expand` 260, `diagonalHop` 137, `parkourLanding` 80 | `diagonalHop` 116, `expand` 96, `parkourJumps` 87 |

### Results, 2026-12-25

| Old against new | Compared | Differences |
|---|---|---|
| Every pair of the route sweep, final code, one run | 45,320 answers | none, byte for byte |
| Random worlds, after the review fixes | 400,000 searches | none |
| Random worlds, before them | 560,000 searches | none |

The random runs also took the same time on both classes, within 7 %. One comment changed after the last of them.

Once on the final code:

- `gradlew build` green in both repositories.
- NekotineCore: the whole integration suite green, 298 tests, `ParkourReachIT` and the table of `SneakHopIT` included.
- Vi6Clean: the whole integration suite with the full sweep green, 225 tests; 4,925 pairs not reached, as before, and the list of known failures unchanged.

No test expectation changed: only comments did, where they named a method that is gone. No bug was found.

## Review Triage Log

One reviewer (blind hunter), 2026-12-25. By reading, it found no input that changes a path, a cost, an expanded node count or the order in which the rule is asked.

| Finding | Verdict | Evidence and outcome |
|---|---|---|
| `sidesOpen` reads more blocks, `settle` reads in another order | low | True. `sidesOpen` reads as before; `settle` kept, explained above |
| The bound "never 3 on both axes" is only implied by the reach | low | True. The guard is back |
| Lost: why `DROP_TICKS` adds 8 | medium | True. Restored |
| Lost: sneaking and climbing cost the same at every pace | medium | True. Restored |
| Lost: why a `BLOCKED` cell is no neo pillar | medium | True. Restored |
| Lost: why a diagonal landing must be plain air | medium | True. Restored |
| Lost: a hop up onto a near panel is refused on purpose | medium | True. Restored |
| `ceilingRise` does not say it refuses capped jumps at a walk, nor why water stops the arc | low | True. Fixed |
| Lost: why water speeds are in the heuristic's bound | medium | True. Restored |
| Lost: why both seam checks are needed | low | True. Restored |
| "`ParkourReachIT`'s sill rows" do not exist | low | True, older than the story. Fixed |
| `parkourJumps` offers plain gaps too, after `gapJumps`, and the order matters | medium | True. Said at the call |
| `recordHop`'s charge is not always `ParkourReach.charged` | low | True. Fixed |
| `WEIGHT` states its bound without the exception | low | True. Fixed |
| The class Javadoc promises that `allows` is asked about every block passed | medium | True: some climbs do not ask, as before the story. The Javadoc says which |
| `betweenPanels` misleads | low | True. Renamed and reworded |
| `dryHead`'s Javadoc does not say what it answers | low | True. Fixed |
| Javadocs that start with "The same" | low | True. Each names itself; one overload of `search` still refers to the one above it |
| A test comment refers to the class Javadoc | low | True. Fixed |
| Panel, plate and leaf name one thing | low | True. "Leaf" is defined with "panel"; the names stay, other files use them |
| The walk into water is judged in `expand` | medium | True. In `swim` |
| `climbAside` holds four moves and steers `expand` | medium | True. Split into `climbOntoRungs` and `climbOffRungs`; both still answer whether another move may go there, which depends on their guards |
| A silent `continue` for rungs at the head's height | low | True. Comment added |
| Locals shadow `gx`, `gz` and `before` | low | True. Renamed |
