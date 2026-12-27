---
title: 'Epic 6 retro items 1-4: bot sight respects hiding, a lost target is searched at its last seen point'
type: 'bugfix'
created: '2026-12-02'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The Epic 6 retrospective (`epic-6-retro-2026-12-02.md`, F4, F5, F6, F8) found that `ChaseBrain` sees players Vi6 hides from it (invisibility uses `hideEntity`), that a guard tracks a thief it lost through walls for `LOSE_TICKS` because `MeleeController` positions and aims on the live target, that the guard half and the flee half of `ChaseBrain` use different exit sets, and that `Vi6ChaseIT`'s hit test no longer tests a non-fleeing moving thief.

**Approach:** (1) Both sight checks (`inSight`, `guardInSight`) also require `player.canSee(target)`; a test shows an invisible thief in sight and range is not engaged. (2) Vi6-side: while the target is out of sight, the brain stops ticking the melee controller (disengages it), walks the guard to the target's last seen location and looks at it at BRAIN priority; once it sees the target again it re-engages the same controller; it gives up after `LOSE_TICKS` as before. A test hides the thief behind a wall and checks the guard looks at the last seen point, not the live one. (3) `nearestExitSpot` uses `RoamAreas.exitSpots`, one cache shared with the flee half; `Vi6Bots.seedRandom`'s Javadoc says target picks share the roaming source and are not replayed. (4) `aGuardEngagesAnInsideThiefInSightAndHitsIt` gives its thief a roaming brain and fixes its comments. No NekotineCore change. Branch off `bot`, PR into `bot`.

</frozen-after-approval>

## Implementation Notes

- Last seen point: the target's location on the last tick the brain saw it (set at engage, refreshed each tick in sight). The look aims at it plus `BOX_CENTRE` (0.9 block, a standing player's box centre), written each lost tick at BRAIN priority so it wins over the walker's look.
- Searching does not tick the controller (it aims and positions on the live target) and does not disengage it. A first version disengaged it and sent the walker to the last seen point on every loss: line of sight flickers often in a chase, and the stop and re-goal churn left the guard unable to catch a thief walking at its speed (`aGuardEngagesAnInsideThiefInSightAndHitsIt` failed 3/3, the old brain passed). Now a walking guard keeps the goal the controller gave on the last seen tick (derived from the last seen position), and once its walker stops it walks to the last seen point itself, once per loss. Seen again, `controller.engage` resets the controller's goal without stopping the walker.
- No NekotineCore change.
- New read-only getters on `ChaseBrain` for the tests: `lastSeen()` and `targetLost()`.
- F6: one exit cache (`exitSpots`) now serves both halves; the box-centre fallback is gone. The IT helper `Vi6ChaseIT.exitSpot` returns `null` without a standable spot, `nearestExit` skips those, `Vi6FleeIT.exitSpots` dropped its own standability re-check.
- Tests added: `Vi6ChaseIT.aGuardIgnoresAnInvisibleThiefInSightAndRange`, `Vi6ChaseIT.aGuardSearchesALostThiefWhereItLastSawIt`, `Vi6FleeIT.aThiefKeepsRoamingWithAnInvisibleGuardInSight`.
- Surprise: `Vi6FleeIT.aGuardChasesAFleeingThiefThatNeverHitsBack` passed only through wall tracking: the fleeing thief runs along the far side of a solid wall (bookshelves, planks, concrete, found with a ray trace). Story 6.5 requires a hit there, so the test now lets the thief start fleeing and teleports the guard onto the thief's walk path 4 to 8 blocks ahead, in its sight. Deferred: guards cannot outpace a thief without sprint.
- `retreat` re-pick test: the retreat is only re-picked while the guard sees the thief, so `theRetreatIsTheExitNearestTheThiefRePickedAsItMoves` now also moves the guard into sight of the thief's new spot.

## Review Triage Log

Blind Hunter (one layer; edge-case and acceptance layers skipped: one-shot route).

- Brief sight loss starts a search at once, thrashing the walker — medium, real (confirmed by the hit test failing 3/3). Patched: the walker keeps its goal; it is re-goaled only once stopped.
- `lastSeen` is not snapped to a standable block — maybe-false (medium if true). Deferred with what would prove it.
- After arriving, the guard keeps looking down at the point — low, cosmetic, rare for more than a second; rejected.
- A searching guard ignores other thieves — real, predates this change (`pick` only with no target). Deferred.
- Re-engage after a search has no dedicated test — low: the hit tests go through it (traces show lost then seen again, then hits). Rejected.
- The flee half's `canSee` is untested — real gap. Patched: `aThiefKeepsRoamingWithAnInvisibleGuardInSight`. A thief turning invisible mid-fight goes through the same loss path as a wall; rejected as low.
- The invisibility flag could leak to later tests if the precondition fails — low, real. Patched: set-up inside the `try`, removal through the flag's own `removeFlag`.
- The search test does not prove the look is not at the live thief — real. Patched: counts ticks looking at the last seen point while the live thief is more than 30° away, at least 3.
- The search test's timing is tight — real (it failed). Patched: waits `LOSE_TICKS - 10`, arrival within 2.5 blocks (the controller's goal is a block from the thief).
- `look()` copies the aim math of `MeleeController.aim`; `BOX_CENTRE` assumes a standing player — low; a shared helper would touch NekotineCore. Rejected.
