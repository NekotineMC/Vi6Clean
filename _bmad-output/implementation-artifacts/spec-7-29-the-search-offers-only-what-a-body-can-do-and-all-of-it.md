---
title: 'The search offers only what a body can do, and all of it'
type: 'bugfix'
created: '2026-12-23'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** On Solar Industries A* sends bots under carpets, up rises and past trapdoor panels no body fits, and never offers one step a body can take, so some goals and two exits are never reached (causes C, E, F and G of `route-sweep-7-26.md`).

**Approach:** Story 7.29 of `epics.md`, whose acceptance criteria are the contract. Each cause is fixed in NekotineCore `core` (`navigation.astar`), one at a time, with a failing test first; then `Vi6RouteSweepIT` runs in full and its known failures are updated.

**Non-goals:** the walker (`PathWalker`); what the 7.26 triage deferred (search box margin, unreachable area spots, two `FASTEST` leaps); closing a trapdoor.

</frozen-after-approval>

## Implementation Notes

Open work that names this story in `deferred-work.md` (none in the open action items of `sprint-status.yaml`):

- [x] The hop `116 10 178 <-> 116 10 180`: cause F here. Closed.
- [x] The leaps `104 13 195 -> 104 13 197` and `100 18 154 -> 102 18 154`, "look again after Story 7.29": looked at, not fixed (non-goal). The entry says what was seen.
- Closing an open trapdoor: non-goal. The entry only says the Secretariat exit waits on cause G.

### The four causes, as found in the code

- **C.** `BlockModel` reads a carpet as open, whatever is under it. `SnapshotView` now reads it with the block under it: on scaffolding or an open trapdoor the two are one full floor; on anything else that is no floor the carpet blocks. The bot reaches `104 10 186` over the carpet on the scaffolding.
- **E.** Not the slab, whose real top was already used: the landing. The search took the low half of the stairs, and a body that meets them from the side has to clear the high half. Hops now count to the highest top.
- **F.** A panel's top is no place to stand when another panel stands on it on the same face. A straight hop off or onto a panel beside its line needs the room the body hangs over, unless a wall beside the panel holds it off.
- **G.** Two branches of one `else if`: the step up is now asked for as well as the walk. On the server a bot takes it from all four sides, walked at step height 1.1 and jumped at 0.6.

### What G opened

G lets bots onto panels they never got on, and the first sweep showed moves the search had always offered from there and no body can make. Fixed here, since this story exposed them:

- a diagonal over the open half of a panel's cell (`104 10 162 -> 105 11 161`, `109 10 178 -> 108 11 177`, `188 9 104 -> 187 10 103`);
- a step walked off a panel behind the body (`122 11 158 -> 122 12 157`): it leaves the ground first, and only a body on the ground is lifted;
- a plain hop off a near panel, not charged for its short run-up (`189 10 101 -> 189 9 103`): closes a Story 7.22 deferred entry;
- a ladder entered from a panel on its own face (`121 10 106 -> 120 10 106`);
- a hop onto a block narrower than its cell, a flower pot (`105 11 169 -> 108 12 169`).

### Sweep

Unreached pairs: 6,242 before, 4,875 after. Known list: 165 lines before, 123 after. No move that arrived before is refused now: the ones no longer walked were asked for one by one and are still offered. The 9 new lines:

| Line | Why |
|---|---|
| `LEAVING FASTEST to 107 13 197` | The Couloir way of cause E is refused. What is left goes over the roofs, by the deferred leap `100 18 154 -> 102 18 154`, which falls |
| `LEAVING FASTEST to 200 13 146` | Replaces a longer line: only 3 garden areas do not reach the Secretariat (cause H), where only 19 areas did |
| `DROP 139 11 186 -> 140 10 186`, both paces | An area reached for the first time. Its spot is over an open trapdoor: cause I |
| `PARKOUR FASTEST 109 10 175 -> 107 10 176 by 112 10 174` | Cause D, from one more side. Story 7.30 |
| `PARKOUR FASTEST 161 6 163 -> 161 6 161` | Falls a block and climbs back, as Story 7.22 accepts where a floor is one step under a far panel |
| `PARKOUR WALK 108 10 179` and `109 10 179 -> 107 10 178` | The same |
| `POINT WALK 185 10 119 -> 186 11 119` | No fall: the body crosses the cell at floor level for a tick before it climbs the panel (G) |

### Decisions

- The Secretariat is reached at `FASTEST` from every area but those 3 and the 3 closed ones. `Vi6PaceUpIT.aThiefLeavesByTheSecretariat` steals, paces up and leaves by it.
- The Jardin spawn has a way in at a walk now (G). The two tests that need it to have none (`Vi6PaceUpIT`, `Vi6SpawnEntranceIT`) close that step in the rule they search under. `154 10 130` is reached at a walk too, so the tests of a goal only a sprint reaches use `130 15 151`, and the one that differed only by that goal is gone.
- Two unit tests asked that a goal beside a panel is not reached at all; they now ask that the panel's face is not crossed, or not hopped onto.

### Results, 2026-12-23, on the final code

- `Vi6RouteSweepIT` with `-Pvi6.fullSweep`: 3 runs, green, every report file the same byte for byte.
- `Vi6NodeBudgetIT`: 38,200 nodes at most, for a threshold of 50,000.
- `gradlew build` and the whole integration suites green in both repositories: 209 tests in Vi6Clean, 282 in `bots-test-host`.

## Review Triage Log

One reviewer (blind hunter), 2026-12-23.

| Finding | Verdict | Evidence and outcome |
|---|---|---|
| A block beside the gap two levels up refuses the plain jump, not the parkour one | medium | True. The parkour check now goes as high as its arc. Test extended |
| Levels under the take-off are not checked when the landing is lower | medium | True. Checked from the landing's level for a panel landed on. Test added |
| The side growth of a pale moss carpet blocks | medium | True: it is not solid. Test added |
| A carpeted panel or door top at head height closes a passage | low | True, no map case. Deferred: it needs a new notion, a cell closed to a head only |
| A carpet on a slab is still read as open | low | Rejected: the body stands on the slab and its step height lifts it over the carpet, 0.56 higher. The criterion is about blocks that are no floor |
| `footprint` ignores the carpet, and hops onto a carpeted far panel are overcharged | medium | True. Fixed, test added |
| Hops onto the low side of stairs are over-refused | low | True, no map case and no hop lost. Deferred with the opposite case |
| A ladder with a floor under it is still entered from a panel on its face | false | There the body steps onto that floor, level with the panel's top: nothing lets it fall |
| Narrow blocks are not charged as take-offs | low | True, older than the story. Deferred |
| No evidence for the node budget and the 3 runs | medium | The runs were not over. Results below |
| The Couloir leap has no owner | medium | Non-goal. The deferred entry now asks for a decision before the retrospective |
| The exit test lets any short leg go anywhere | low | True. Only the last leg is let off |
| A comment in `gapJumps` is no longer true | low | Deleted |
