# 05. Block the moves known to fail on a map

- **Status:** Parked. Look at it again after 01
- **Scope:** bot branch, **Vi6Clean only**, never NekotineCore
- **Effort:** small to medium. **Risk:** low
- **Depends on:** [01](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/01-path-carries-move-geometry.md)
- **Evidence:** proposal

## Context

`Vi6RouteSweepIT` walks routes over the whole map and lists those that fail (`src/integrationTest/resources/route-sweep/full.txt`, 112 lines). A bot in a game does not know this list. It can try a route the search believes in and fail each time.

## What needs to change

- Vi6Clean's `PathRule` (`src/main/java/fr/nekotine/vi6clean/bot/Vi6PathRules.java`) refuses the landings known to fail on the current map.
- The list is data kept with the map, not code.

## Why it is parked

- It hides faults of the search instead of fixing them, and it must be rebuilt when the map or the physics changes.
- 01 may remove some of these failures, because the search and the walker will share one answer.

Pick it up only if failures that matter in a real game remain after 01.

## How to check it

The blocked moves no longer appear in any path of the sweep, and no pair that was reached becomes unreachable without a note saying so.
