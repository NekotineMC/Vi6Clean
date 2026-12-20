# Sprint Change Proposal: the Jardin hedge stall becomes its own story (2026-12-21)

- **Status:** approved 2026-12-21, applied to `epics.md`, `sprint-status.yaml` and the 7.17 spec.
- **Trigger:** Story 7.17 (Bots swim), whose finish-line IT `Vi6SwimIT` is still red.
- **Mode:** batch. The scope decision was already taken in conversation: "New story".
- **Scope:** minor, one new story added to the backlog. Nothing is rolled back and the MVP is unchanged.

## 1. Issue summary

`Vi6SwimIT` drops a leaving thief into the Jardin pond at 187 8 102. The run was made at NekotineCore `8c09f21` (the 7.17 story branch, after W3) on the Solar Industries IT map, with a temporary probe.

- **Swimming works.** The walker searched again from the pond 2 ticks after the drop and swam to 187 8 103. It climbed out onto 187 9 104 about 45 ticks after the drop.
- **The stall is on dry ground.** The new path leaves the Jardin west, over the hedge on open-trapdoor leaf tops: `187,10,103 → 186,11,103 → 185,11,102 → 184,9,102`.
  - `186,11,103` is a moss carpet on azalea leaves at 186 10 103.
  - `185,11,102` is the top of `spruce_trapdoor[facing=west,half=top,open=true]` at 185 10 102.

  The body stops on the carpet at 187.2 11.06 103.5. After 40 ticks the walker reports STUCK; the body is not in liquid. `RoamingBrain` then picks another exit (Hangar → Camion), so the test's assertion that the thief leaves through the exit of its first path cannot pass.
- **A second failure is in 7.17's scope.** Later the brain aims at the Jardin exit. The path hops from 189 9 103 across the pond cell 189 8 102 onto the leaf top of `spruce_trapdoor[facing=south,half=bottom,open=true]` at 189 9 101. The jump falls short into the kelp at 189 8 101, and the walker keeps aiming at the leaf top from the water: STUCK in liquid. Re-searching from water the path did not plan for is a 7.17 package, W3b, not this change.
- **Issue type:** a technical limitation found during implementation. Walking onto a leaf top from carpet on leaves stalls. Story 7.16 reaches the Jardin and Secretariat exits over leaf tops, but no test leaves the Jardin west over its hedge. Whether this is a gap left by 7.16 or a regression from 7.17's walker changes is not yet known.

## 2. Impact analysis

- **Epic 7.** It can still finish as planned, with one more story, 7.23. No other epic is affected.
- **Story 7.17.** Its scope is unchanged. Its close-out (task C1: `Vi6SwimIT` green 3 runs in a row) now depends on Story 7.23, so 7.17 stays `in-progress` until 7.23 lands. The 7.17 spec records this dependency.
- **Story 7.16.** It stays `done`. Its acceptance criteria name the Jardin exit hop and the Secretariat mycelium hop, both of which `Vi6StealIT` still passes in the same run. 7.23 checks first whether this is a regression.
- **SPEC, architecture, UX.** No conflict. FR10 and FR11 (amended) already cover parkour onto leaves.
- **Code.** NekotineCore `core`: `PathWalker` (the leaf-top approach and `aimLeaves`), and possibly `AStarSearch` if the hedge crossing is not walkable as hinted. The tests are `PathWalkerIT` and `PathFinderIT` in `bots-test-host`, plus a Vi6 IT row.

## 3. Recommended approach

**Direct adjustment:** a new Story 7.23 in Epic 7, ordered before 7.17's close-out.
- **Not rolled back:** the 7.17 work is sound and swims the bot out as asked.
- **No MVP review:** the MVP is unaffected.
- **Effort:** one walker story, about the size of 7.18. It starts with a reproduction on the `bot` tip without 7.17, to tell a regression from a gap.
- **Risk:** low. The rest of the Vi6 suite (167 of 168) stays green.

## 4. Detailed change proposals

### `planning-artifacts/epics.md`: new Story 7.23, after Story 7.22

```
### Story 7.23: Bots cross the Jardin's west hedge over trapdoor leaf tops

**Implements:** FR10, FR11 (amended), NFR10

As a Vi6 player,
I want a thief bot leaving the Jardin westward to cross the hedge the way a player does,
So that a thief in the Jardin reaches any exit, not just the one past the pond.

**Acceptance Criteria:**

**Given** a thief bot on the Jardin's west side (from 187 9 104, after climbing out of the pond) whose path crosses the hedge over the open trapdoor leaf tops (187,10,103 → 186,11,103 on the moss carpet → 185,11,102 on the top of the open trapdoor at 185 10 102 → 184,9,102)
**When** the walker follows it at walking and at fastest pace
**Then** it steps or hops from the carpet onto the leaf top and down to 184 9 102 with no STUCK report and no `PlayerFailMoveEvent` refusal, or the search no longer offers a crossing the walker cannot take

**Given** the same course built in `bots-test-host` (carpet on leaves, an open trapdoor leaf top a block lower and offset, a drop beyond)
**When** a bot walks it
**Then** it arrives on 3 consecutive runs (NFR10)

**Given** `Vi6SwimIT` (Story 7.17's finish line)
**When** it runs after this story
**Then** the thief that climbed out of the pond leaves through the exit of its first path

**First task:** reproduce the stall on NekotineCore `bot` without Story 7.17, to record whether it is a Story 7.16 gap or a Story 7.17 regression.

**Origin:** human decision 2026-12-21, during Story 7.17 (the Vi6SwimIT probe at NekotineCore 8c09f21).
```

### `implementation-artifacts/sprint-status.yaml`

```
OLD:
  7-22-every-solar-industries-thief-spawn-reaches-its-entrance: backlog
NEW:
  7-22-every-solar-industries-thief-spawn-reaches-its-entrance: backlog
  7-23-bots-cross-the-jardins-west-hedge-over-trapdoor-leaf-tops: backlog
```

### `implementation-artifacts/spec-7-17-bots-swim.md`

- **Task C1** gains: "Depends on Story 7.23. `Vi6SwimIT`'s exit assertion passes only once the hedge crossing works."
- **New task W3b:** `PathWalker`: a body in water its path did not plan for (the current point is not a water point) searches again from where it is, even within `OFF_PATH_DISTANCE`, with a test for a hop that falls short into water.
- **Implementation Notes** record the probe evidence above.

## 5. Implementation handoff

- **Classification:** minor. Developer (Claude, driving OpenCode packages).
- **Order:**
  1. Finish 7.17's W3b and W4 on its branch.
  2. Start 7.23 from the 7.17 story branch, or from `bot` if the reproduction shows a 7.16 gap.
  3. Run 7.17's C1 and its PRs after 7.23 lands.
- **Success criteria:** `Vi6SwimIT` green 3 runs in a row, and 7.23's course IT green 3 runs in a row.
