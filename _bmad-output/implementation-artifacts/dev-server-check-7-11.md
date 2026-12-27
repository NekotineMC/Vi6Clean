# Story 7.11 dev-server check: bots on the code that ends Epic 7

Date: 2026-12-24. Dev server, map Solar Industries, default timers, nobody online. Driven over RCON; position, health, food and sprint of every bot sampled about 4 times a second. No raw log committed (`AGENTS.md`).

## Status: the movement gains show, with one fault fixed on the way and one left open

- **Thieves** leave soon after a capture when no guard catches them.
- **Guards** sprint nearly all the time and kill most thieves.
- **Fixed in this story:** a guard could stand still for the rest of a round. Not seen again on the final jar.
- **Left open:** a hit can throw a thief out through a closed exit. It then never gets back in.

## Runs

| Run | Jar | Complete games | Captures | Out with the artefact | Out without one | Killed | Lost outside |
|---|---|---|---|---|---|---|---|
| `bot run 4 42`, 15 min | before the pane fix | 12 | 6 | 4 | 0 | 20 | 0 |
| `bot run 6 7`, 30 min | the same | 23 | 8 | 2 | 11 | 56 | 0 |
| `bot run 6 11`, 22 min | final code | 12 | 4 | 2 | 5 | 28 | 1 |
| **Total** | | **47** | **18** | **8** | **16** | **104** | **1** |

- 46 games ended `all-thieves-left`, one `lost-timer` (the lost thief). They last 32 to 129 s, that one 325 s.
- The log has no ERROR, no exception and no "moved wrongly" line. Its warnings come from the server's start and restart.
- After each deployment the jar on the server was the one built, by checksum.
- A game that a run's end cut off is not counted.

## The questions of the story

**Do thieves leave soon after a capture?** Yes. A thief may leave 30 s after a capture; the 8 that got out did so 34 to 56 s after it, 5 by Livraison and 3 by Camion. The other 10 were killed 4 to 37 s after their capture. The 16 thieves out without an artefact, by Hangar, Livraison, Jardin and Camion, took an exit as they fled. None left by Couloir or Secretariat.

**Do guards run and land hits?** Yes. Median share of samples in which a guard sprints: 95%. They killed 104 thieves of 129.

**Did a living bot get stuck?** Yes, in two ways, below. Every other stand of 4 s or more is a thief in a capture zone: 10 or 11 s for a capture, about 20 s for a thief of half size (`minifier` captures at half speed), 5 to 9 s when a guard interrupts it. The unexplained 11 s stop near `144 9 144` of the 7.26 check is in the `Specimen` zone too.

**Do doors still open late in a long run (Story 7.28)?** Yes, as far as positions tell. In the 30-minute run four bots went through a doorway 13 to 16 times each, up to its last minute, and none stood in front of a door. The check reads positions, not clicks: a bot may have walked through a door another one had opened.

## Fault 1, fixed: a guard at rest beside a glass pane

Games 9 and 22 of the first 6-bot run. A guard sprinted to the area `113 12 186`, coasted to `113.44 12 185.96`, into the cell of a glass pane, and stood there 37 s and 40 s, until the round ended. No search found a way out of that cell. Placed there by hand it stayed, 2 times of 2.

With the fix a guard placed there walks off at once, 4 times of 4, 2 of them on the final jar. No guard stood still for 4 s in that jar's 12 games. Cause and fix are in the story's spec.

## Fault 2, open: a thief knocked out through a closed exit

Game 3 of the last run. A thief fled to the Jardin exit 11 s after it got in, when it could not leave yet. A guard hit it there, and the blow threw it from z 100.7 to z 94.5, past the exit's box (z 99 to 100). It was outside, still counted as inside, with every entrance and exit closed to it. It walked the same way to and fro on the roofs and in the garden for 5 minutes, until the timer ended the round.

The game keeps a thief in with blocks that only its client sees, and by refusing a move that ends in the box. A bot has no client, and one fast step jumps a box one block thick. Older than this story; recorded in `deferred-work.md`.

## Hangar crate (154 9 111) and end rod (106 10 175)

**Both still fine**, on the first jar and on the final one. A normal-size thief was held at the crate, a guard placed on each side in turn, for 9 s:

| Guard from | Closest, first jar | Closest, final jar | Longest stand out of reach |
|---|---|---|---|
| 154 9 107 (north) | 1.0 block | 0.9 | 0.3 s |
| 150 9 111 (west) | 0.1 | 0.1 | 0 s |
| 158 9 108 (north-east) | 0.8 | 0.9 | 0.3 s |
| 154 9 116 (south) | 0.8 | 0.9 | 0.9 s |

A bot put in the end rod's block was 1.5 blocks away after 1.0 to 1.4 s, 8 times of 8, all of normal size.

## Deferred failures

| Failure | Seen? |
|---|---|
| Leap `100 18 154 -> 102 18 154` towards Couloir | No. No bot came within 2.5 blocks of it: thieves got out by nearer exits or died first |
| Ledge at `112 14 142` near the Camion exit | No fall. 8 thieves and 6 guards crossed it, all on their feet |
| Coast after an arrival (Story 7.23) | **Yes**, the start of fault 1 |
| A guard that never drops a thief it cannot reach (Story 7.7) | No |
| Bots that stand still while a search runs (Story 7.16) | No stand of 4 s; shorter ones were not looked for |
| Exceptions of FAWE when a bot joins (Story 7.13) | No, but bots joined three times only |

## Compared with `dev-server-check-7-26.md`

| | 7.26 | 7.11 |
|---|---|---|
| Games | 3 | 47 |
| Thieves out with an artefact | 0 | 8 |
| Guards that roam | walk | sprint |
| Doors late in a run | not covered | bots still go through |
| Living bot stuck | none | two guards (fixed), one thief outside (open) |

The 7.26 games were too few to find such faults: the guards' came twice in 23 games.

## Not covered

- Games with a human: `epic-4-retro-item-8` gets no evidence from these runs.
- The exits Couloir and Secretariat.
