# Story 8.1 dev-server check: bots play with real players

Dev server, map Solar Industries, default timers. Vi6Clean `bot` as of 2026-12-27 with NekotineCore `0422566`. Three commits came to `bot` after that build (`07d1c73`, `9d4bbb1`, `76ad2ea`); they remove code that only tests used. No raw log committed (`AGENTS.md`).

## Status: closed on 2026-12-28, on the rounds with one human

| Round | Set-up | Date | Result |
|---|---|---|---|
| 1 | 1 human, 3 bots (`/bot add 3 any`) | 2026-12-28 | `all-thieves-left`, nothing stolen, about 1 min 54 s |
| 1b | The same, human 1 a thief | 2026-12-28 | `all-thieves-left`, 3 stolen, none taken out, about 3 min 4 s |
| 2 | 2 humans, 2 bots | dropped | |
| 3 | 3 humans, 1 bot | dropped | |
| 4 | `/bot run 6` with 1 human online | 2026-12-28 | `all-thieves-left`, 1 stolen, 0 escaped, 78 s |

**Rounds 2 and 3 are dropped** (human decision, 2026-12-28): the game sees bots and humans as the same players, so more humans would run the same code. Not seen because of that: several human clients next to bots.

The SPEC success signal is met for Vi6: bots filled a 2v2 in front of a real player twice, on both sides. The part with a second minigame stays deferred. `epic-4-retro-item-8` and `epic-7-retro-item-24` are closed; the refusal of `/bot run` with no room goes to Story 8.7.

Faults 1 and 3 are Story 8.7, fault 2 is Story 8.8.

## Round 1: 1 human and 3 bots

- **Teams:** 2 against 2. Human 1 and one bot guarded, two bots were thieves.
- **Preparation:** the thieves picked Jardin and Couloir, and all three bots got ready at once.
- **Round:** human 1 killed both thieves, 47 s and 106 s after the infiltration started.
- **Log:** no exception, no error, no warning that names a bot, no line of a blocked bot.
- **Not seen:** a capture, or a bot leaving through an exit. The log does not tell whether a thief fled or the bot guard chased.

### What human 1 reported

- A thief bot was stuck at `146 10 156`. It was fleeing human 1 and kept walking against the wall, toward the south-east: fault 1 below.
- The other thief had the `minifier` rune (half size). It stole nothing though it had plenty of time, and seemed unable to move at full speed: fault 2 below.

### After the round

- The server was restarted from the game before the bots were removed, so `/bot remove all` was not tested then; round 4 did it.
- After the restart's shutdown, no player file of a bot is on disk. The game's own scoreboard lives in memory only and went with the restart. `usercache.json` keeps the bots' names, as it does for every player who ever joined.
- The server did not come back from that restart because human 1 tried to cancel it. It was started again by hand at 22:09, with a clean log.

## Round 1b: 1 human and 3 bots, human 1 a thief

- **Teams:** 2 against 2. Human 1 joined the thieves first; one bot joined them, two bots guarded.
- **Human 1 saw nothing odd.** The log has no exception, no warning that names a bot and no line of a blocked bot.
- **The bot thief** came in by Jardin and roamed. It turned back when a bot guard came near, sprinted away for about 11 s with both guards behind it, and was killed 31 s after the start, high up beside the Secretariat exit.
- **Human 1** stole 3 artefacts, got away from guards twice, once with 3 hearts left, and was killed by a bot guard while stealing a fourth, 3 min 4 s after the start.
- **Positions:** each bot guard walked about 1,000 blocks. The only stop of 2.5 s or more by a living bot is a guard's, 3.2 s by the first measure, right after it hit human 1 twice. It had lost sight of human 1, went to where it last saw them, and roamed again after `GuardBrain.LOSE_TICKS` (3 s): as designed.
- **After it:** `/bot remove all` removed the 3 bots; none is listed or online, and no player file of a bot is left.

With rounds 1, 1b and 4, everything the first criterion asks of bots was seen: balanced teams, entrances and ready in preparation, roaming, a steal, a flight and chases.

## Round 4: `/bot run 6` with 1 human online

- **The human stays:** human 1 was kept in the game and 5 bots were added (`requested=6, added=5`). 3 against 3, human 1 a guard.
- **The game waits for the human:** the bots were ready 10 s after they joined, and the game started 5 s later.
- **Round:** the thieves picked Secretariat, Livraison and Hangar. Human 1 killed one thief, a bot guard the two others. One thief stole the Specimen and was killed about 4 s after it left the spot.
- **Result:** `Round ended` and `Game ended` are both in the log, no exception, no warning that names a bot, no line of a blocked bot.
- **Human 1 saw nothing odd.**
- **Positions, recorded about 9 times a second:** no bot stood still for 2.5 s or more while it was alive, except the thief that stole, for 10.7 s. The two bot guards walked about 285 blocks each in 52 s.
- **The next game did not start** without the human: the bots got ready again, human 1 did not, until the run was stopped.

**Not tried: the refusal when there is no room.** It needs 6 humans online. Moved to Story 8.7, as a test.

### Removing the bots

| Command | Reply | After it |
|---|---|---|
| `/bot stop`, 5 bots, in the lobby after the game | 5 removed, back to the lobby | Human 1 stays, no bot listed or online, no player file of a bot |
| `/bot add 2 any` then `/bot remove all`, in the lobby | 2 removed | The same |

The game's scoreboard cannot be read over RCON. The lobby's side panel shows it: after round 1b and its `/bot remove all`, human 1 saw only their own name there.

## Fault 1: a fleeing thief stays stuck on a counter

**Seen:** the thief stayed on the counter of the Specimen room, walking against the wall toward the south-east, until it was killed, at least 15 s after human 1 wrote that it was stuck. It said nothing in chat.

**Where:** the top of the counter is a closed trapdoor (`146 10 156`, feet at 10.1875), with walls to the south and the east. In front of it, at z 155, stands an open trapdoor whose top edge is at y 10. The way down goes over that edge.

**Partly explained.** What happened in the game was not reproduced exactly. Tried on the test map with the real brain, a guard in sight:

| Trial | Result |
|---|---|
| Thief set on the counter, 15 starts, 600 ticks each | It always got off in the end. It took 58 to 161 ticks (3 to 8 s) from 5 starts, 8 to 17 ticks from the other 10. It fled the whole time in those 5, turned about in every direction, south-east included, and said nothing in chat |
| Thief chased and hit around the room, 31 starts, 400 ticks each | It got onto the counter once, for 7 ticks |
| Paths from the room to the exits and 7 areas, 1,464 searches | None goes over the counter |

- So the fault below does hold a fleeing thief on the counter, but for 8 s at most in these trials, and human 1 saw at least 15 s.
- A chase can throw a thief onto the counter; no path leads there.
- **Ruled out:** that the thief ran to the counter as the nearest point to an exit it may not take. From 33 of 35 spots of the room, those searches end right in front of the exit.
- **Still open:** why it pushed toward the south-east for so long. To settle it, record the position, heading and speed of each bot during the next games.

**Why it said nothing:** only `RoamingBrain` counts failed walks. A fleeing thief is driven by `ThiefBrain`, which goes from exit to exit and reports nothing, however many walks fail (read in the code; the trials above agree).

### A fault found on the way: a bot often cannot get off that counter

On the test map, which has the same blocks there, with a bare walker and the rule of a thief inside:

| Pace | Starts on the counter | Ended `STUCK` | Got away |
|---|---|---|---|
| `WALK` | 16 | 15 | 1 |
| `FASTEST` | 16 | 8 | 8 |

- The search finds a way down from every start. The body rocks on the edge, between z 155.79 and 155.97 in the start that was read tick by tick, until the walker gives up.
- **Cause:** `PathWalker.dropOntoPlate` holds the body over the middle of the plate (z 155.9) and waits for it to fall. The body is 0.6 wide, so its back still rests on the lid, 0.19 higher, and it cannot fall until it is past z 155.7. The method allows for something that holds the body up, but only when the body is at rest, and here it never comes to rest.
- **Corrected 2026-12-29 (Story 8.7):** `dropOntoPlate` never runs there. The walker does not see a drop, and it aims over the lid. See `spec-8-7-a-bot-gets-off-a-covered-counter-and-a-stuck-thief-says-so.md`.

## Fault 2: sprint-jumping slows a half-size thief down

**Seen:** the half-size thief lived 106 s and stole nothing. Human 1 thought that sprint-jumping at half size is slower than sprinting.

**Measured, and human 1 is right.** The same 60 routes between areas of the test map, walked by one bot at each pace, food kept full. Times compare the routes that both ways finished:

| Compared | Time |
|---|---|
| Half size: `FASTEST` (sprint-jumps) against `SPRINT` | **6.7% longer**, slower on 51 routes of 57 |
| Full size: `FASTEST` against `SPRINT` | 3.7% shorter |
| Half size against full size, `FASTEST` | 10.9% longer |
| Half size against full size, `SPRINT` and `WALK` | the same (0.2%) |

- **Failed walks:** at half size, 2 routes of 60 were not finished at `SPRINT` and 2 at `FASTEST`; none at `WALK`, and none at full size.
- **Likely cause (not traced):** the rune halves gravity too, so a jump lasts longer. `PathWalker` jumps when `ParkourReach.SPRINT_JUMP_STRETCH`, 5 blocks measured at full size, is left ahead.
- **This does not explain why it stole nothing.** A thief that roams walks, and at that pace half size costs nothing. It picks its areas at random, so it may simply not have come to an artefact.

## Watch list (Epic 7 retrospective, question 3, B)

| What | Round 1 | Round 4 | Round 1b |
|---|---|---|---|
| A thief that freezes for a moment when it starts to flee | Not reported | Not reported | No: it slowed for less than half a second as it turned back |
| A guard that overshoots its goal and stops in an odd place | Not reported | Not reported; no long stop recorded | No: one stop of 3 s, as designed |
| A fall from the ledge near the Camion exit | Not reported | Not reported | Not reported |
| A thief out of food that falls short of a jump | Not reported | Not reported | Not reported |
| A thief that turns in circles between exits | Not reported; in fault 1 the body stays on one block | No: no thief lived long enough to leave | No: it ran to one exit |
| Bots that set off for a place they cannot reach | Not reported | No long stop recorded | No long stop recorded |
| A guard that stops one block from a thief against a pane | Not reported | Not reported | Not reported |
| A guard that ignores a second thief in plain sight | Not reported | Not reported | Not told: the guards chased the two thieves at different times |
| Half-size thieves (F6) | One played: sprint-jumps slow it down, fault 2 | None reported | None |
| Bot guards beat bot thieves (F8) | No bot guard made a kill | A bot guard killed 2 of 3 thieves | Bot guards killed both thieves, human 1 included |
| Messages of a blocked or degraded bot (Story 8.3) | None sent, though a bot was stuck | None sent, none needed | None sent, none needed |

## Tuning

None.
