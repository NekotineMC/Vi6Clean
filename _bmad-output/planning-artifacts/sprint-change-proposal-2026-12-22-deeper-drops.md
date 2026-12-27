# Sprint Change Proposal: deeper drops (Story 7.19) before Story 7.22 closes (2026-12-22)

- **Status:** approved 2026-12-22, applied to `epics.md`, `sprint-status.yaml`, `deferred-work.md`, `epic-7-context.md` and the 7.22 spec.
- **Trigger:** Story 7.22 (every thief spawn reaches its entrance), the Prototype diagnosis.
- **Mode:** batch. The direction was given in conversation: "Propose 7.19".
- **Scope:** minor. Story 7.19 already exists in the backlog; it moves ahead and gains three criteria. Nothing is rolled back and the MVP is unchanged.

## 1. Issue summary

A thief bot that picks the Prototype spawn of Solar Industries (162.5 16 167.5) never gets in. Measured on 2026-12-22 at NekotineCore `b345008`:

- **The way in is a fall.** The Prototype entrance is a roof hatch (trigger box 171 14 157 to 174 15 160). From its rim at y 15 the floor is 6 blocks down, or 5 on the edge of an open trapdoor.
- **One rule refuses it.** `AStarSearch.MAX_DROP` is 3. The search reads the hatch columns as open down to a floor that holds, and stops counting at 3. The spawn's roof region has 466 cells and no way off with drops of 3 or less.
- **The fall works for a body.** Driven by raw keys, a bot fell through, was inside at y 14.92 and landed unhurt in 11 of 12 tries. The other was exactly flush with a glass corner and the server refused the move.
- **The cap is the whole cause.** With it raised to 6 in a throwaway build, 91 of 103 areas are reached at `WALK` and 94 at `FASTEST` (0 today), as from the best other spawns, and the real thief got in.
- **Issue type:** a technical limitation, already planned as Story 7.19.

## 2. Impact analysis

- **Epic 7.** Same stories, new order: 7.19 before 7.22 closes. No other epic is affected.
- **Story 7.22.** Its Prototype rows stay red until 7.19 lands. Its other work goes on: Secretariat (found failing on 2026-12-22), and the entrance box entered in mid-jump.
- **Camion.** With deeper drops its spawn gets in at `WALK` (0 areas today, 91 then), and 204 of its 206 measured paths change. The deferred Camion overshoot (to 126 16 105) must therefore be walked after 7.19, not before.
- **FabLab.** A hatch nearer the Prototype spawn, with the same fall. 76 of the 91 areas reached at `WALK` would be entered by it, 15 by Prototype's own hatch. 7.22 today asks each thief to cross the entrance of its own spawn.
- **Other spawns.** No area is lost. The worst search stays at about 18 900 nodes, for a budget of 100 000. Guards and inside thieves were not measured.
- **SPEC, architecture, UX.** No conflict.
- **Code.** NekotineCore `core`: `AStarSearch` (`MAX_DROP`, and `DROP_TICKS`, a table of 3 entries indexed by the drop), and `PathWalker` (`OFF_PATH_DISTANCE` is 4, so a 6-block fall may read as straying; by reading only).

## 3. Recommended approach

**Direct adjustment:** build Story 7.19 next, then finish 7.22 on it.

- **Not chosen, a deeper cap only for thieves still outside:** smaller, but a special case 7.19 would remove, and a thief is inside as soon as it starts to fall.
- **Not chosen, a block or ladder in the hatch:** changes the map for players, on every copy of it.
- **Rollback, MVP review:** not needed.
- **Effort:** one core story, search and walker, about the size of 7.23. **Risk:** medium: it changes Camion's routes, and every existing drop, hop and swim row must stay green.

## 4. Detailed change proposals

### `planning-artifacts/epics.md`: Story 7.19

Moved before Story 7.22. Its four criteria are kept as they are. Added after them:

```
**Given** a thief bot on the Prototype spawn of Solar Industries (162.5 16 167.5), whose only ways in are roof hatches with a fall of 5 to 6 blocks
**When** infiltration starts
**Then** it drops through a hatch, is inside, lands unhurt and walks on to its goal with no STUCK report and no `PlayerFailMoveEvent` refusal, on 3 consecutive runs (NFR10)

**Given** a fall of 4 blocks or more
**When** the search prices it
**Then** its ticks are measured on a server, as the drops of 1 to 3 are

**Given** a jump over a gap
**When** its landing is lower than its take-off
**Then** it still lands at most 3 lower: only walked drops get deeper in this story

**Needed by:** Story 7.22 (the Prototype spawn), see `sprint-change-proposal-2026-12-22-deeper-drops.md`.
```

### `planning-artifacts/epics.md`: Story 7.22

```
OLD:
**Depends on:** Story 7.17 (swimming) and Story 7.21 (pace-up).
NEW:
**Depends on:** Story 7.17 (swimming), Story 7.21 (pace-up) and Story 7.19 (deeper drops, for the Prototype spawn).
```

Added criterion:

```
**Given** a thief on the Prototype spawn, for which the FabLab hatch is nearer than its own
**When** it gets in by either hatch
**Then** it counts as in; from every other spawn, the thief gets in by the entrance of its spawn
```

### `implementation-artifacts/sprint-status.yaml`

The `7-19-…` key moves above `7-22-…`. Both statuses stay as they are until 7.19 starts.

### `implementation-artifacts/spec-7-22-…md`

- The FabLab rule above joins the frozen block as a human decision.
- The Camion overshoot task waits for 7.19.

### `implementation-artifacts/deferred-work.md`

- Prototype entry: cause found, fixed by Story 7.19, closed when 7.22's Prototype rows pass.
- Camion overshoot entry: to be walked after 7.19, which changes the route.

## 5. Implementation handoff

- **Classification:** minor. Developer (Claude, driving Opus subagents).
- **Order:** 7.22's Secretariat and mid-jump work, then 7.19, then the rest of 7.22 (Prototype rows, Camion overshoot, final suites).
- **Success criteria:** 7.19's courses and both full suites green 3 runs in a row, then all 14 rows of `Vi6SpawnEntranceIT` green.
