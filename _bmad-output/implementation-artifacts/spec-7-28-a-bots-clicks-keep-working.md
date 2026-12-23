---
title: "A bot's clicks keep working"
type: 'bugfix'
created: '2026-12-23'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Paper drops every click of a bot after its ninth on one connection, so a bot opens no door for the rest of a run (cause A of `route-sweep-7-26.md`).

**Approach:** Story 7.28 of `epics.md`, whose acceptance criteria are the contract. The use-item and use-item-on packets a bot builds carry the time they are sent, as a decoded one does, so Paper limits a bot as it limits a player. `Vi6RouteSweepIT` stops resetting the limiter.

**Non-goals:** turning Paper's limiter off; any other control.

</frozen-after-approval>

## Implementation Notes

Open work that names this story: none in `deferred-work.md`, none in the open action items of `sprint-status.yaml`.

Cause, read in the server source: `ServerGamePacketListenerImpl.checkLimit(packet.timestamp)` guards `handleUseItemOn` and `handleUseItem` alone, with one count for both. Only the decoding constructors of the two packets set `timestamp`. No other packet the bot builds holds a time; the two chat packets that do are not used by a bot.

Decisions:

- `BotBody` (NekotineCore `bots`) stamps both packets when it sends them, not when the control is called.
- The limiter reads the wall clock (9 clicks per 300 ms by default). At 1000 TPS that is 300 ticks, so a test bot is limited sooner in game time than on a real server. It is left so: the story asks for the limit a player has. `Bot` says it.
- Criteria 1 and 2 are tested by `BotHandsIT`; the pauses there are wall clock, because the limiter is.

Results, 2026-12-23:

- Before the fix both new tests failed: 9 clicks heard, then none, even after a pause.
- `Vi6RouteSweepIT` with `-Pvi6.fullSweep`, 3 runs without the reset: the known list is unchanged and every report file is the same byte for byte.
- `BotHandsIT` green 3 runs in a row; the full suites and `gradlew build` green in both repositories.

## Review Triage Log

One reviewer (blind hunter), 2026-12-23.

| Finding | Verdict | Evidence and outcome |
|---|---|---|
| The wall-clock limit against 1000 TPS is written nowhere | medium | True: `PathWalker` clicks a door again after 10 ticks, about 10 ms there. Written in `Bot` and above |
| `Bot.useItem` and `useItemOn` do not say clicks can be dropped | medium | Same cause. Javadoc added |
| "Exactly 9 of 20" depends on wall time | low | A stall of 300 ms inside the burst would let more through. Fixed: at least 9, fewer than 20 |
| The tests assume Paper's 300 ms default | low | Rejected: the test host runs on Paper's defaults, and the constant names the setting |
| No test shows that both clicks share one limit | low | Rejected: that is Paper's behaviour, one `checkLimit` for both |
| Totals are checked only after all bursts | low | Rejected: the message lists every click heard, in order |
| `// As in useItem.` is a pointer | low | Rejected: the reason is in the method just above |
| The 7.26 report says the sweep resets the limiter | low | Dated note added under cause A |
| The spec holds no results; the gitlink is dirty | false | The review ran before the runs ended and before the commit |
