# Vi6Clean

PaperMC plugin for "Voleur Industriel 6": thieves infiltrate a factory to steal artefacts while defenders stop them.

## Clone

The build compiles two git submodules, one nested in the other: [NekotineCore](https://github.com/NekotineMC/NekotineCore) at `NekotineCore/`, and the in-process Paper test harness [paper-junit-server](https://github.com/XxGoldenbluexX/paper-junit-server) at `NekotineCore/paper-junit-server/`. Clone recursively:

```sh
git clone --recursive https://github.com/NekotineMC/Vi6Clean.git
```

or, in an existing clone:

```sh
git submodule update --init --recursive
```

### Existing clones

paper-junit-server used to be a top-level submodule. After pulling this layout, run:

```sh
git submodule sync --recursive
git submodule update --init --recursive
```

then delete the leftover top-level `paper-junit-server/` folder (Git leaves it behind; the build uses `NekotineCore/paper-junit-server/` only).

## Build

Requires JDK 25. Run `gradlew` (`gradlew.bat` on Windows) to build the plugin jar; see `AGENTS.md` for the build, test and deployment details.

## Bot commands

Bots are fake players that join the lobby like humans. Every `/bot` subcommand is OP-only and works from the console and over RCON. `/bot add` and `/bot run` never take the players online past 6, humans and bots together (nothing stops more humans from joining). When the bots are unavailable (see the server log), every subcommand replies `Bots indisponibles`.

| Command | What it does |
| --- | --- |
| `/bot add <count> <guard\|thief\|any>` | Adds `count` (1 to 6) bots named `Bot_N` (the first free numbers) at the world spawn. Each joins the lobby, picks the team it was asked for (`any` joins the smaller team, guards on a tie) and readies up after `bots.lobby-ready-delay-seconds` (10 s by default), in every lobby, so the game starts once every player is ready. In the map these bots fight: a guard bot chases the thieves it sees within 12 blocks and hits them with its sword, a thief bot runs from the guards it sees toward the nearest exit and never attacks. Guard bots, and thief bots that flee, move at their fastest pace: sprinting, and sprint-jumping where it pays. While it roams or leaves, a thief bot walks, except to a goal that only its fastest pace reaches. Like a player, a bot with too little food to sprint walks. Bots climb ladders and vines, swim, open wooden doors, squeeze past thin blocks (panes, fences, lanterns), and jump gaps, corners and low ceilings as far as a player's jump was measured; they do not jump sneaking, or build. A few areas have no way in for them: they give those up. A guard that sees a thief it cannot reach or hit (on top of a pillar, say) drops it after `GuardBrain.UNREACHABLE_TICKS` ticks in sight with no way to it, even if the thief paces or steps in and out of sight, and roams, leaving that thief alone for `IGNORE_TICKS` ticks; a guard that loses sight of a thief in mid-air searches the floor below where it last saw it. The ranges are `GuardBrain.ENGAGE_RANGE` and `ThiefBrain.FLEE_RANGE`. Refused when the game would go over 6 players. |
| `/bot list` | One line per bot: its name, the team it asked for, its current team and whether it is active or failed. |
| `/bot remove <name\|all>` | Removes one bot by name (case-insensitive), or every bot. A removed bot quits like a player. |
| `/bot run <4\|6> [seed]` | Starts an unattended run; see below. |
| `/bot stop` | Ends the unattended run in progress: removes every bot, including those added with `/bot add`, and goes back to the lobby, which stays empty of bots. Humans stay, unready. The log gets `Run stopped: removed=N`. Refused, changing nothing, when no run is in progress. |

### What bots say in chat

A bot speaks, in its own chat, only when it cannot play as it should. What it recovers from by itself (a failed walk, a thief a guard gives up on) it keeps to itself. The message names no exit, entrance, artefact, room or position; the server log gets a line with those details, the bot's team and the phase.

| Message | When |
| --- | --- |
| `Une erreur m'a arrêté, je ne peux plus jouer.` | Its brain threw an exception. The bot stays connected and does nothing more until it is removed. |
| `Je n'arrive pas à entrer dans la carte, je ne peux pas jouer.` | A thief outside the map: 5 walks in a row ended short of their goal (`RoamingBrain.BLOCKED_WALKS`). |
| `Je ne trouve plus de chemin, je suis bloqué et je ne peux plus jouer.` | The same, for a guard or a thief inside. A thief that leaves first tries every exit, so more than 5 walks on a map with more exits. So does a thief that flees, and it must also still be within 6 blocks of where the first of those walks ended: every exit is closed to it until it may leave. |
| `Certaines sorties me sont inaccessibles, je risque de moins bien jouer.` | A thief that leaves finds no way to an exit, even sprinting, and tries the next one. Said for each such exit, until the thief counts as blocked. A thief too tired to sprint does not say it. An exit no bot can walk into by design of the map (Couloir on Solar Industries) does not count. |

A blocked bot says so once, and again only if it got somewhere in between. A bot that `/bot list` shows as failed (an error in the bots library itself) sends nothing any more, chat included: only the log tells. Bot messages are unsigned: a server with both `online-mode` and `enforce-secure-profile` on refuses them, and only the log tells.

## Unattended bot runs

`/bot run <4|6> [seed]` starts a game played by bots, from the lobby:

- It removes every bot, then adds `min(count, 6 - humans online)` bots. It refuses outside the lobby, and when 6 humans are online.
- Humans online stay in the game and must ready up in every game of the run.
- Games loop until `/bot stop`, the next `/bot run` or a reset. Stopping mid-game ends that game without its `Game ended` line. `/bot remove all` does not end a run: with humans online, its games keep looping.
- If a bot fails to join, the run is cancelled (`Run annulé`) and every bot is removed.
- In the map, every bot (from `/bot run` or `/bot add`) roams between the map's areas (artefacts, room captors, KoTHs) for the whole round. A thief bot walks in through its entrance, steals the first artefact it walks into when it may (it stays in the zone until the capture completes, and gives up if a guard steps in), then, once it may leave, walks out through the nearest exit. Bots buy no tools. Run bots fight like bots added with `/bot add`: a guard bot chases and hits the thieves it sees, a thief bot flees the guards it sees toward the nearest exit and never attacks. A thief killed by a guard leaves the round dead, as a human thief would.
- The server log gets `Run started: requested=..., added=..., seed=...`, then one line per game: `Game ended: game=N, reason=lost-timer|all-thieves-left, stolen=..., escaped=..., duration=Ns, seed=...`. `duration` is game time (ticks / 20), so it matches the round timers whatever the server's tick rate.

### What the seed replays

The seed (random when omitted) only replays which entrance each thief bot picks in preparation. Teams do not depend on it: a bot joins the smaller team, guards on a tie, in roster order. Everything else stays random from one run to the next, even with the same seed: KoTH placement and effects, the weather, each player's free rune, the entrance given to a thief who picked none, and the random parts of some tools (lantern, shadow, smoke pool). The areas roaming bots pick as goals in the map are not replayed either: when a bot draws its next goal depends on how its walks go. Nor are the fights: which thief a guard bot chases, and which thieves are caught or get away.

The seed is meant to drive more of a run later, KoTH map generation for one; update this section when it does.
