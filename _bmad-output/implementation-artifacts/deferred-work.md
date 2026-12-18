# Deferred work

- source_spec: `paper-junit-server/DESIGN.md`
  summary: paper-junit-server leaves a half-booted server unstopped when PaperServer.start() fails after launch (boot timeout or agent-unpatched check).
  evidence: maybe-false (medium if true). started stays false, so stop() does nothing. The worker's System.exit then runs Paper's shutdown hook, where an unpatched System.exit inside the hook may deadlock the worker. Settle it by booting with the agent patch disabled and watching whether the Gradle worker exits.
- source_spec: `paper-junit-server/DESIGN.md`
  summary: No check covers paper-junit-server staging (rcon/query rewrite, plugins/update and session.lock excluded, stale target jar excluded).
  evidence: A boot smoke test passes even if these regress. Add a unit test for rewriteProperty and the exclude rules, or a story-2 check on build/it-server/ after preparePaperTestServer.
- source_spec: `paper-junit-server/DESIGN.md`
  summary: No test runs the shutdown=hook fallback that the harness recommends when the agent breaks.
  evidence: All planned suites use agent mode; run the story-2 suite once with shutdown=hook and confirm the results reach the Gradle report.
- source_spec: `paper-junit-server/DESIGN.md`
  summary: The no-exit agent's fail-on-upgrade guard is not exercised by any test.
  evidence: A unit test in agent/ that builds a synthetic DedicatedServer class with the ClassFile API (onServerExit with and without System.exit) would pin both the patched flag and stack balance without a server.
- source_spec: `_bmad-output/specs/spec-bots/SPEC.md`
  summary: NekotineCore ClientTrackModule never records sneak changes on 26.2, so a player who starts or stops sneaking while untracked (Vi6 Recall) comes back in the wrong sneak state. Affects humans today.
  evidence: The module reads sneak only from ENTITY_ACTION (`getPlayerActions()` START/STOP_SNEAKING). On 26.2, `ServerboundPlayerCommandPacket.Action` has no sneak actions (sprint, sleep, riding jump, inventory, elytra only); sneak travels as `Input.shift` in `ServerboundPlayerInputPacket` (javap on the 26.2.build.65-beta dev bundle). Sprint recording still works. Untracked players' PLAYER_INPUT packets are also not cancelled. User decision (2026-11-05): fix after the bots work is complete, in a NekotineCore PR to dev, then a Vi6 gitlink bump. Bot-side checks on this module (bot identity in the `HashMap<Player, …>` lookup, `PacketContainer` reads) wait with it.

- source_spec: `_bmad-output/implementation-artifacts/spec-1-1-nekotinecore-splits-into-core-and-bots-modules.md`
  summary: Add a Vi6 verification task that fails when Vi6's resolved paperweight dev bundle differs from NekotineCore's `paper-devbundle` catalog pin.
  evidence: Story 1.1 review (Blind Hunter, Edge Case Hunter and Verification Gap all flagged it). The pin match is prose-only; a full `gradlew --write-locks` in Vi6 moves the dev bundle silently. It has no effect while `bots` is a placeholder; add the check with Story 1.3's first NMS code.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-1-nekotinecore-splits-into-core-and-bots-modules.md`
  summary: Keep the paperweight userdev plugin version in one place, or document bumping it in both NekotineCore's catalog and Vi6's `plugins {}` block.
  evidence: Story 1.1 review: `2.0.0-beta.21` is now written in both builds, and the AGENTS.md bump note covers only the dev bundle.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-1-nekotinecore-splits-into-core-and-bots-modules.md`
  summary: Make Vi6's `out` task run `verifyShadowJarLayout` before copying the jar to `Vi6CleanJarOutputPath`.
  evidence: Story 1.1 review: the layout check runs only under `check`, so a broken layout can reach a server's `plugins/update/` through bare `gradlew`. This predates the story.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-1-nekotinecore-splits-into-core-and-bots-modules.md`
  summary: Record in Vi6 AGENTS.md that compile resolves CommandAPI 11.2.1-SNAPSHOT only from the local Gradle cache (codemc no longer lists it), so a fresh machine fails.
  evidence: Story 1.1 implementation notes: re-resolving `11.2.+` dropped compile to 11.2.0. This predates the story.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-1-nekotinecore-splits-into-core-and-bots-modules.md`
  summary: Make Vi6 AGENTS.md name the concrete locked dev bundle (26.2.build.65-beta, see gradle.lockfile) instead of the `26.2.build.+` selector when comparing with `paper-devbundle`.
  evidence: Story 1.1 review: the new AGENTS.md line points at a range, not the version to compare.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-2-nekotinecore-owns-paper-junit-server-and-boots-its-own-test-host.md`
  summary: Vi6 AGENTS.md's gitlink order (harness, then NekotineCore, then Vi6) should say each inner commit is pushed, with its own PR, before the outer gitlink points at it.
  evidence: Story 1.2 review (Blind Hunter): a gitlink to an unpushed commit breaks every recursive clone; the line omits the push step.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-2-nekotinecore-owns-paper-junit-server-and-boots-its-own-test-host.md`
  summary: Pin the shadow plugin to an exact version in both NekotineCore's and Vi6's catalogs (both say `9.4.+`).
  evidence: Story 1.2 review (Blind Hunter): plugin classpaths aren't covered by dependency locking, so the two builds in the composite can load different shadow versions over time.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-5-a-startup-self-test-turns-bots-off-loudly-when-nms-breaks.md`
  summary: Test the self-test's class-initialization step (`Class.forName(name, true, loader)` reporting "initialization failed").
  evidence: Review pass 1 (B8/G2): deleting that loop keeps every `BotSelfTestIT` test green; a real test needs a synthesized internal class with a throwing `<clinit>` and a custom class loader.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-5-a-startup-self-test-turns-bots-off-loudly-when-nms-breaks.md`
  summary: Assert in a test that BotsTestHost runs the bots self-test at enable (pass line in the boot log), not lazily on first `roster()` call.
  evidence: Review pass 2 (G2-3): removing `Ioc.resolve(BotRoster.class)` from `BotsTestHost.onEnable` keeps every IT green; pin it when Vi6 adopts the roster (Story 2.1).
- source_spec: `_bmad-output/implementation-artifacts/spec-1-5-a-startup-self-test-turns-bots-off-loudly-when-nms-breaks.md`
  summary: Make the bots self-test check that every overriding method in `bot.internal` still overrides a method of its external supertype.
  evidence: Review pass 2 (B2-1), medium, unverified for future code: an override without a `super` call (e.g. a new `BotConnection` override in 1.6/1.7) would silently stop being called after a Paper re-signature, and the self-test would pass.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-6-bots-walk-look-jump-sneak-and-sprint-through-real-packets.md`
  summary: Bots apply server-sent knockback: record `ClientboundSetEntityMotionPacket` for the bot's own entity (and explosion knockback) in `BotConnection#send` and start the next physics step from that velocity.
  evidence: User decision (2026-11-10) while planning Story 1.6: deferred, likely to Epic 5 melee; until then bots ignore hits and explosions. Retargeted to Story 6.1 by Story 5.1 (Epic 4 retro item 10): melee moved to Epic 6.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-6-bots-walk-look-jump-sneak-and-sprint-through-real-packets.md`
  summary: Resync a bot's sneak with the server: when the sneak key is held but the server cleared sneaking (a plugin's `setSneaking(false)`, a cancelled `PlayerToggleSneakEvent`), resend the input as a client does.
  evidence: Review pass 1 (B2/E2), medium: `apply()` compares only with the last sent input. The sprint part of this entry shipped in Story 7.1 (`BotBody` resends START_SPRINTING); sneak resync was a Story 7.1 non-goal.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-7-bots-use-their-hands-send-commands-and-respawn.md`
  summary: Add a release-use-item control (`ServerboundPlayerActionPacket` RELEASE_USE_ITEM) so bots can draw and loose bows, crossbows and tridents, eat on demand and stop blocking.
  evidence: Story 1.7 scope (Never list): `useItem` only starts using an item; stopping early needs the release packet.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-7-bots-use-their-hands-send-commands-and-respawn.md`
  summary: Continue block breaking: client-side break progress, then STOP_DESTROY_BLOCK (or ABORT_DESTROY_BLOCK), so bots break blocks that are not instant.
  evidence: Story 1.7 scope (Never list): `startBreaking` sends only START_DESTROY_BLOCK, which breaks only instant blocks (creative, soft blocks).
- source_spec: `_bmad-output/implementation-artifacts/spec-1-7-bots-use-their-hands-send-commands-and-respawn.md`
  summary: Signed commands: `sendCommand` sends `ServerboundChatCommandPacket` (unsigned), so a command with signed arguments (`/msg`, `/say`...) is refused when the server enforces secure profiles; bots would need a chat session and `ServerboundChatCommandSignedPacket`.
  evidence: Story 1.7 scope (Never list).
- source_spec: `_bmad-output/implementation-artifacts/spec-2-1-a-bot-joins-the-vi6-lobby-like-a-player.md`
  summary: Core's `ModuleManager.load` logs a module constructor exception and `Ioc.resolve` then returns a cached `null`, so Story 2.2's bot commands must treat a null `BotRoster` like an unavailable one ("bots unavailable"), or Core should stop caching null.
  evidence: Review pass 1 (B2): `ModuleManager.load` catches `Exception` and never puts the type; `Vi6Main` now logs a French error when the resolve returns null.
- source_spec: `_bmad-output/implementation-artifacts/spec-2-1-a-bot-joins-the-vi6-lobby-like-a-player.md`
  summary: No integration test covers Vi6 enabling with bots unavailable (failed self-test or unbuildable roster): the game must still start and humans play.
  evidence: Review pass 1 (B4), medium unverified: needs a way to make the self-test fail inside the IT server (a fault-injection hook in `bots` or a broken staged jar).
- source_spec: `_bmad-output/implementation-artifacts/spec-2-1-a-bot-joins-the-vi6-lobby-like-a-player.md`
  summary: Guard AD-12 automatically: a plain test that fails when a file in `src/main/java` outside `fr.nekotine.vi6clean.bot` (and `Vi6Main`) references `fr.nekotine.core.bot`.
  evidence: Review pass 1 (B6): the rule is checked only at review time; Stories 2.2-2.4 add the bot package.
- source_spec: `_bmad-output/implementation-artifacts/spec-2-1-a-bot-joins-the-vi6-lobby-like-a-player.md`
  summary: On server stop with bots online, `Vi6Main.onDisable` closes the game before `super.onDisable()` unloads the roster, so bots quit after the game is torn down; check the log stays clean, or remove bots before `game.close()`.
  evidence: Review pass 1 (B7), medium unverified: stop the IT server with a bot online and look for exceptions after "Bot_x left the game".
- source_spec: `_bmad-output/implementation-artifacts/spec-3-1-phase-durations-can-be-shortened-without-changing-the-game-for-humans.md`
  summary: No test shows that shortened delay-between-capture and delay-before-escape values reach InMapPhasePlayerWrapper's capture and escape unlock timers.
  evidence: Vi6PhaseDurationsIT's round has no thief inside the map, so thiefScheduleCanCaptureArtefact / thiefScheduleCanLeaveMap never run; Story 3.4 should assert canCaptureArtefact and canLeaveMap turn true after the shortened ticks.
- source_spec: `_bmad-output/implementation-artifacts/spec-3-2-vi6-test-hooks-set-a-game-up-and-reset-it-between-tests.md`
  summary: No test checks that the random KoTH roll still spawns KoTHs when no override is set (it now sits in the else branch of the forced-KoTH check).
  evidence: Review pass 1 (verification-gap): no IT reads Koth.getEffect() on a normal round; a deterministic test needs the koths/*.yml probabilities pinned to 1 (default 0.8).
- source_spec: `_bmad-output/implementation-artifacts/spec-3-2-vi6-test-hooks-set-a-game-up-and-reset-it-between-tests.md`
  summary: A phase setup that throws leaves PhaseMachine wedged (old phase still current but torn down, new phases registered), so Vi6GameReset's goTo(Vi6PhaseLobby) returns early and the test hooks' "did not start" checks never fire.
  evidence: Review pass 1 (edge-case E1, E2): NekotineCore PhaseMachine.goTo registers phases in makePhase before setup and does not roll back on a setup exception; Story 3.2 sidesteps it for forced KoTHs by validating in Vi6PhaseInMap's constructor. Fix belongs in NekotineCore.
- source_spec: `_bmad-output/implementation-artifacts/spec-3-3-bots-drive-a-representative-tool-the-portable-teleporter.md`
  summary: `SharedActionBar` may register a `TickElapsedEvent` listener per game and never unregister it.
  evidence: while debugging Story 3.3, `TickElapsedEvent` had 6 `SharedActionBar` listeners in one integrationTest run and 8 in the next; not investigated. Settle by counting the event's `HandlerList` registrations before and after two consecutive games.
- source_spec: `_bmad-output/implementation-artifacts/spec-3-4-bots-drive-the-phase-machine-koth-capture-and-scoring.md`
  summary: Assert the `stolen` and `lost` artefact states of the round result line (a thief bot dies carrying an artefact; the lost timer ends the round while a thief inside holds one).
  evidence: Story 3.4's tests only produce `safe` and `escaped`; swapping the `case 2`/`case 0` mapping in `Vi6PhaseInfiltration.artefactState` passes every test. Story 4.4 extends this line and needs these scenarios.
- source_spec: none
  summary: Epic 3 retro items 5–6 (integration-test hygiene): assert the capture and escape gates are closed at first and open within the shortened delay in `Vi6PhaseMachineBotIT` and close the Story 3.1 entry above; move `awaitPhase`, `assertAround`, `game()` and one pair of `assertNear` variants into shared IT support, migrate `Vi6PhaseDurationsIT` to `Vi6TestHooks.reset()` and forced KoTHs, delete the stale "only reach the log" comments in `Vi6TestHooksIT`.
  evidence: Split from the Epic 3 retro action-items build (2026-11-17); the user chose to do items 1–4 (pre-Story 4.4 game-code fixes) first. Item 5's asserts depend on the round timing item 2 changes. Due before Story 4.5's soak test.
- source_spec: `_bmad-output/implementation-artifacts/spec-epic-3-retro-1-4-harden-rounds-before-story-4-4.md`
  summary: A `config.yml` that sets `game`, `game.preparation` or `game.infiltration` to null may make `DurationSnapshot.of` throw an NPE that escapes `ConfigManager.tryLoad` (it catches only `ConfigurateException`).
  evidence: Review pass 1 (B6, E5), medium unverified. `DurationRules.resetInvalidDurations` null-checks these sections but the snapshot does not. To settle, load a `config.yml` with `infiltration: ~` in an IT and see whether Configurate keeps the field defaults.
- source_spec: `_bmad-output/implementation-artifacts/spec-epic-3-retro-1-4-harden-rounds-before-story-4-4.md`
  summary: The `AGENTS.md` Tests bullet says plain tests need "no Bukkit or Ioc", but plain tests may load classes that import Bukkit/Paper types (they need no running server and no Ioc).
  evidence: Review pass 1 (B13). Agent-context files are deferred by the build workflow.
- source_spec: `_bmad-output/implementation-artifacts/spec-epic-3-retro-1-4-harden-rounds-before-story-4-4.md`
  summary: `Vi6Main` still registers a module with `get` plus `registerSingleton`, which NPEs if the module failed to load (Story 3.1 triage row 4, superseded by the rework, not reinstated).
  evidence: Review pass 1 (B14). The Story 3.1 spec's "Superseded by the rework" note records it; nothing tracked it.
- source_spec: `_bmad-output/implementation-artifacts/spec-epic-3-retro-1-4-harden-rounds-before-story-4-4.md`
  summary: A non-numeric duration in `config.yml` (a Configurate type error) still resets the whole config to defaults, unlike the per-key fallback for out-of-range values.
  evidence: Review pass 1 (E6), pre-existing: `tryLoad` catches `ConfigurateException` and uses `new Vi6Config()`. A fix needs a lenient per-key read, and the same applies to every non-duration key.
- source_spec: `_bmad-output/implementation-artifacts/spec-epic-3-retro-1-4-harden-rounds-before-story-4-4.md`
  summary: No test drives the round's completion task through `Vi6PhaseInfiltration.logThenComplete`; reverting the call site to `logRoundResult(...); complete();` keeps every test green.
  evidence: Review pass 2 (verification gap). `RoundCompletionTest` covers the helper alone. A covering IT needs a hook that makes `logRoundResult` throw inside a real round.
- source_spec: `_bmad-output/implementation-artifacts/spec-4-1-players-can-pick-a-thief-entrance-with-a-command.md`
  summary: No test checks the chat messages `/game entrance` sends (the "Entrée X sélectionnée" confirmation and the red refusals), so the refusal tests for an outsider and for infiltration pass even if the command never ran.
  evidence: Review pass 1 (verification gap, blind and edge-case layers). The `Bot` interface exposes no received chat and nothing hooks `Player.sendMessage`. A fix needs a received-chat capture in NekotineCore `bots` or the test harness; until then, check the messages by hand on the dev server.
- source_spec: `_bmad-output/implementation-artifacts/spec-4-2-players-can-mark-themselves-ready-in-preparation-with-a-command.md`
  summary: No test checks the chat messages `/game prepready` sends (the "Prêt" / "En attente" confirmations and the red refusal), so the infiltration refusal test only fails on a logged exception.
  evidence: Review pass 1 (verification gap, blind and edge-case layers). Same cause as the Story 4.1 entry: the `Bot` interface exposes no received chat. One received-chat capture in NekotineCore `bots` or the harness would settle both.
- source_spec: `_bmad-output/implementation-artifacts/spec-4-4-the-operator-starts-an-unattended-run-with-one-command.md`
  summary: The humans-online paths of `bot run` (humans kept, `6 - humans` bots added, refusal when no room) and the partial-spawn rollback never run in a test.
  evidence: Review pass 1 (verification gap). The harness has no human player; check them on the dev server in Story 4.6.
- source_spec: `_bmad-output/implementation-artifacts/spec-4-5-a-soak-test-runs-4-bot-and-6-bot-games-to-a-result.md`
  summary: IT helper copies remain after the Story 4.5 consolidation: `Vi6BotMixedLobbyIT`, `Vi6BotBrainIT` and `Vi6BotCommandsIT` keep private `run(String)` copies.
  evidence: Review pass 1 (blind). Pre-existing copies; `Vi6TestHooks.run` now exists to replace them.
- source_spec: `_bmad-output/implementation-artifacts/spec-4-5-a-soak-test-runs-4-bot-and-6-bot-games-to-a-result.md`
  summary: The soak test's "no stale `Bot_` scoreboard entry" check cannot fail for first-run bots, because the 6-bot run reuses `Bot_1`..`Bot_4` and all are online again when it runs.
  evidence: Review pass 1 (edge-case, verification-gap). The check moved verbatim from `Vi6BotRunIT`, which had the same weakness. `Vi6TestHooksIT` already pins per-name scoreboard cleanup after `reset()`. A real check would record the first run's scores and teams per name and assert them reset before the new bots join.

- source_spec: `_bmad-output/implementation-artifacts/spec-epic-4-retro-1-make-a-stalled-run-visible.md`
  summary: Add a regression test for `Vi6GameReset.clearBots()` leaving the remaining lobby players unready, so a `/bot run` rollback cannot start a game for a ready human alone.
  evidence: The IT harness cannot put a non-bot player online and `clearBots()` removes every bot, so the step is untested; extracting it into a `Vi6PhaseLobby` method would make it testable with ready bots.

- source_spec: `_bmad-output/implementation-artifacts/spec-5-6-the-unattended-run-uses-roaming-bots.md`
  summary: No test checks that a thief bot waits for `canLeaveMap()` before heading to an exit, or keeps roaming on a map with no standable exit spot.
  evidence: Review pass 1 (verification gap). Low: `Vi6PhaseInMap` already refuses an early exit; the empty case needs a dedicated test map.
- source_spec: `_bmad-output/implementation-artifacts/spec-6-1-a-melee-controller-fights-through-the-control-port.md`
  summary: Keep a bot's velocity across a relative teleport (ClientboundPlayerPositionPacket delta flags) instead of always zeroing it, as a client does.
  evidence: Review (edge-case), low, pre-existing: BotBody.sendAcks already reset the client velocity on every teleport before Story 6.1.
- source_spec: `_bmad-output/implementation-artifacts/spec-load-config-before-tool-handlers.md`
  summary: No test pins that `Vi6Main.onEnable` calls `ConfigManager.setup()` before `ToolHandlerContainer.discoverHandlers()`; moving it back below keeps every test green.
  evidence: Review (blind). The staged bundle says `override-config: true`, the in-memory default too, so the order only shows with `override-config: false` at boot. `Vi6ConfigIT.setupWithOverrideFalseKeepsServerValues` builds a handler after `setup()` by hand. A covering test needs a second server boot staged with `override-config: false`.
- source_spec: `_bmad-output/implementation-artifacts/spec-6-2-guard-bots-chase-thieves-and-thief-bots-flee.md`
  summary: `Vi6ChaseIT.aGuardGivesUpAThiefLostForLoseTicks` may flake: the guard keeps pathing to the teleported thief and could regain sight before `LOSE_TICKS`, dropping it late.
  evidence: Review (blind, edge-case), unverified medium; green on 4 full runs. Settle by asserting the far spot is out of sight and unreachable within `LOSE_TICKS` at walk speed, or by tracing the guard during the test.
- source_spec: `_bmad-output/implementation-artifacts/spec-6-2-guard-bots-chase-thieves-and-thief-bots-flee.md`
  summary: No test pins that `ChaseBrain` gives up only after `LOSE_TICKS` ticks out of range or sight in a row (the counter reset when the thief is seen again).
  evidence: Review (verification gap), pre-verified: deleting `lostTicks = 0` in the in-sight branch keeps every test green. Needs a repeatable out-of-sight, back, out-again sequence on the test map.
- source_spec: `_bmad-output/implementation-artifacts/spec-6-3-a-guard-bot-chases-a-human-thief-and-a-thief-bot-flees-a-human-guard.md`
  summary: A guard bot chasing near a crate by the Hangar gets stuck: even with the 6.3 retry (a new search every 20 ticks), the path finder finds no way around, so the bot waits until it loses its target.
  evidence: Story 6.3 rerun of check 1 (`dev-server-check-6-3.md`), about 154 9 111 on solar_industries. Path-finding limit, accepted for now by the operator; the controller-side stall itself was fixed in 6.3.
- source_spec: `_bmad-output/implementation-artifacts/epic-6-retro-2026-12-02.md`
  summary: No test checks the `duration=` value of `Vi6Run`'s `Game ended` line (game ticks / 20), only its shape.
  evidence: Epic 6 retro F9 (verification-gap lens). `Vi6TestHooks.GAME_ENDED` is used only as a well-formedness filter; a wrong divisor or a start tick not reset between looping games stays green. Assert it in `Vi6BotRunIT.runsLoop` from the known start and end ticks.
- source_spec: `_bmad-output/implementation-artifacts/spec-epic-6-retro-bot-sight-and-lost-target.md`
  summary: A guard that is fighting or searching never picks another thief, even one in plain sight and range, until it drops its target (up to `LOSE_TICKS` while searching).
  evidence: Review finding (blind). The rule predates the retro fixes (`pick` runs only with no target), but a blind search now makes it visible. Consider switching to a thief in sight while the target is lost, with a test of two thieves, one hidden.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-1-the-walker-can-sprint-and-a-bot-keeps-sprinting-after-a-hit.md`
  summary: No test pins that the sprint resync also fires on a tick where another key (a jump) changed.
  evidence: Story 7.1 review (verification gap), low. Reverting `!sprintChanged` to `input.equals(sentInput)` delays the resync one tick and stays green; an exact-tick assert would couple to the 1000-TPS harness.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-2-diagonal-step-ups-and-drops-octile-paths.md`
  summary: A leaving thief bot can end up for good in the Jardin pond at 187 8 102 (water and seagrass under the spruce trapdoors at y 9) and never leave; `Vi6StealIT.aRoamingThiefStaysUntilTheCaptureThenLeavesThroughAnExit` then fails with "the thief did not leave".
  evidence: Seen once in 3 Vi6 integration runs while verifying Story 7.2 (2 isolated reruns green). A probe of the map showed the pond under the trapdoor layer. A* reads every trapdoor as a solid floor (`SnapshotView`: `material.isSolid()`) and every liquid as blocked, so no path leads into the water; the body fell through the trapdoor layer, and bots cannot swim. Story 7.8: A* now reads blocks by their collision shape, so open trapdoors are edge cells, no longer floors, and closed ones are partial floors. Story 7.10 (2026-12-12): not rechecked — its seeded `Vi6StealIT` runs left via Hangar and never crossed the pond; the recheck stays open until a run visits Jardin. Scheduled 2026-12-13 in Story 7.17 (bots swim).

- source_spec: `_bmad-output/implementation-artifacts/spec-7-12-gap-jumps-hold-up-on-a-server.md`
  summary: A bot that stands already past `GAP_TAKEOFF` on a take-off (after a halt or a new search next to the edge) jumps a wide gap from zero speed; untested.
  evidence: Story 7.12 review (blind), maybe-false, medium if true. The standing-start ITs spawn at the take-off centre, 0.2 block before the jump point. Settle with a `PathWalkerIT` start at take-off + 0.35 for the 3-block flat gap.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-13-node-budget-at-sprint-paces.md`
  summary: A Vi6 `gradlew integrationTest` run sometimes fails before any test at `:paperweightUserdevSetup` with `FileAlreadyExistsException` on an `applyDevBundlePatches_...\lock` file, or "Lock file ... is currently held by this process".
  evidence: Seen 3 times while verifying Story 7.13; an immediate rerun passes. Vi6's and `NekotineCore:bots`' paperweight userdev setups appear to race for the same dev-bundle lock in one build; pre-existing, not investigated. Human decision 2026-12-08: ignored for now; tackle it only if it becomes frequent (rerun the task when it hits and count it as a failed run, not a green one).
- source_spec: `_bmad-output/implementation-artifacts/spec-7-13-node-budget-at-sprint-paces.md`
  summary: The FAWE metadata race that `BotRoster.exit()` now waits out can also hit a joining bot: Paper starts its command-tree build inside `placeNewPlayer`, before FAWE's MONITOR `PlayerJoinEvent` handler sets the `WE` metadata.
  evidence: Story 7.13 review, maybe-false, medium if true. Never seen in 1200 stress joins; real players are exposed the same way. Settle with a join stress (spawn many bots while command trees build) watching for `ConcurrentModificationException` on `Async Command Builder Thread Pool`. FAWE PR #3660 (below) removes this race too.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-13-node-budget-at-sprint-paces.md`
  summary: Remove the FAWE command-tree workaround once FastAsyncWorldEdit ships its own fix: `BotBody.awaitCommandTrees()`, `COMMAND_TREES_TIMEOUT_MS`, its call in `BotRoster.exit()` and `BotCommandTreesIT` (NekotineCore `bots`).
  evidence: Human decision 2026-12-08: keep the workaround only until upstream fixes the race. https://github.com/IntellectualSites/FastAsyncWorldEdit/pull/3660 replaces FAWE's `"WE"` player metadata with a `ConcurrentHashMap`, which removes the `ConcurrentModificationException` at its source (open, not in any release as of 2.16.3; servers run 2.15.3). When a FAWE release includes it: upgrade `test-bundle/`, the dev and production servers, delete the workaround, and check that `Vi6BotRunIT` stays clean over 3 runs.

- source_spec: `_bmad-output/implementation-artifacts/spec-7-5-any-angle-euclidean-paths.md`
  summary: A walker line may accept two rises almost at the same distance (spacing only > 1e-6), which is a near 2-block climb the body cannot make.
  evidence: Story 7.5 review (edge case), maybe-false, medium if true. Settle with a `PathWalkerIT` diagonal staircase of full blocks: check whether `PathLine.check` returns a line whose consecutive rises are under about 0.7 block apart, and whether the bot stalls on it.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-6-chasing-guards-and-fleeing-thieves-move-as-fast-as-they-can.md`
  summary: An assertion that fails inside a value-returning `PaperServer.onMain` lambda may not fail the test: in Story 7.6 one such assert surfaced as a `NullPointerException` from the null it seemed to return.
  evidence: Unverified, medium if true (asserts inside `onMain` across the ITs could pass silently). `PaperServer.onMain` rethrows the `ExecutionException` cause, Error included, so the loss would be in Paper's `CraftFuture`/scheduler handling of an `Error`. Settle with a harness test: `onMain(() -> { fail("x"); return 1; })` must throw `AssertionError`.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-7-stuck-bots-recover.md`
  summary: `ChaseBrain`'s unreachable count resets on any tick the walker is WALKING with a path, not on body movement, so a retry path that lands just off its end, or a thief pacing an unreachable roof, may keep resetting it and the guard never drops the thief.
  evidence: Review finding (blind, edge-case), maybe-false, medium if true. `aGuardDropsAStillThiefItSeesButCannotReach` was green 3 runs on the pillar. Settle with a trace of the walker status across controller retries for a thief pacing a roof the guard cannot reach.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-7-stuck-bots-recover.md`
  summary: `ChaseBrain.search` zeroes the unreachable count on a single out-of-sight tick, so a thief flickering in and out of sight on alternate ticks resets both `LOSE_TICKS` and `UNREACHABLE_TICKS` and the guard stands stuck; no test breaks sight mid-count.
  evidence: Review finding (edge-case, verification gap), maybe-false, medium if true: a still guard and a still thief give deterministic sight. Settle with a repeatable sight flicker on the test platform, the same setup the deferred `lostTicks = 0` reset test needs; a fix would hold the count on out-of-sight ticks instead of zeroing it.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-8-a-star-reads-blocks-by-their-collision-shape.md`
  summary: A* never enters an edge cell heading toward its leaf, so a goal or dead end inside one (a ladder at the end of a 1-wide corridor) is reachable only from the side, or not at all.
  evidence: Story 7.8 review (blind), medium. `AStarSearch.crosses` refuses the face ahead as well as the entry face, added after a thief carried by its momentum climbed an open trapdoor's leaf at step height 1.1. Settle in Story 7.10 (ladders): exempt the goal cell, or a ladder approach rule, with a corridor-end ladder test. Story 7.10 (2026-12-12): kept this deferred — it settled ladder *starts* instead, and no exit or roam spot is a goal inside an edge cell, so the goal-in-edge-cell case is unchanged and still open. Scheduled 2026-12-13 in Story 7.14 (bots climb ladders and vines). Closed 2026-12-13 in Story 7.14: `crosses` now skips the face-ahead refusal over a climbable target (the entry face stays checked), and `AStarSearchTest` and `PathFinderIT` pin the corridor-end ladder goal.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-10-paths-start-from-ladders-and-thief-bots-reach-the-exits.md`
  summary: Bots need ladder and vine climbing (A* climb moves up and down a climbable column, the walker pressing into the leaf to climb and releasing to descend), and later the basic parkour some exits need; human decision 2026-12-12: climbing will be needed later.
  evidence: Story 7.10 probe on the test map: the Camion exit spot sits on a wall top reached only by the vines at x 103-104, y 14-15, then along the top-slab ledge at y 13, z 142 (standing at y 14) past 2-high andesite wall columns at x 109, 111 and 118, joined north to the building, that a body only passes over the drop side, off the block centre (Story 7.18, added 2026-12-13); Jardin needs a hop across the pond past open trapdoor leaves (z 101); Secretariat a 2-block climb onto mycelium past open trapdoor leaves. A thief whose nearest exit is one of them cycles to the next, so it escapes later. Epic 7 lists ladder climbing and parkour as non-goals: schedule it as its own story (or epic) after Epic 7, with `bots-test-host` ladder and vine courses, and tie in the Story 7.8 edge-cell goal entry (a goal in a ladder cell). Scheduled 2026-12-13: ladder and vine climbing is Story 7.14 (Epic 7, before 7.11); parkour for Jardin and Secretariat is Story 7.16 (scheduled 2026-12-13). Story 7.18 (2026-12-13): `Vi6PostLedgeIT` now walks that ledge west past the three columns, off the block centre over the drop side, so only the climbing to and from it stays open here. Story 7.14 (2026-12-13): the climbing half is closed — A* climb moves along a column, the walker presses into a face to climb and releases to slide, and `Vi6CamionIT` (now `Vi6ClimbIT`) walks the Camion route on the real map; the basic parkour Jardin and Secretariat need stays open for Story 7.16. Story 7.14 Package D (2026-12-14): the same class now walks the two real SolarIndustries ladder routes too — the Hangar leap from the wall top into the column over the open-trapdoor shaft, and the Camion ladder jumped into from below and climbed out onto its slab roof — so no climb move is proven only on synthetic structures.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-10-paths-start-from-ladders-and-thief-bots-reach-the-exits.md`
  summary: `Tag.CLIMBABLE` also matches scaffolding and glow lichen; if a no-input body does not slide down those (or A* reads them differently), the descent rule could hold keys neutral there until STUCK.
  evidence: Story 7.10 review pass 1 row 4, carried pass 2 row 36 (blind, edge-case), maybe-false, medium if true. Settle by checking, in-game or in docs, whether a body with no input sinks through scaffolding and slides down glow lichen like a vine, how `BlockModel.read` classifies each, and whether any Vi6 map places either block where a bot walks. The 7.10 tests cover only ladder and vine. PR review (2026-12-13): scaffolding is now excluded from `climbable` in `PathWalker.WORLD_CLEARANCE` and `SnapshotView` (a body only descends it while sneaking); glow lichen and the other tagged blocks stay open. Scheduled 2026-12-13 in Story 7.15 (bots climb scaffolding). Closed 2026-12-15 in Story 7.15: `ClimbableSlideIT` measured every `Tag.CLIMBABLE` block on a running server -- all slide like vines at 0.15 blocks/tick except scaffolding, which holds a no-input body, and glow lichen is not tagged at all -- `BlockModel` now reads a non-bottom scaffold as a SCAFFOLD cell the body hangs in, the walker drives it with jump up and sneak down, the search may drop the body off a column instead of descending it, and `Vi6ClimbIT` walks the SolarIndustries column at 143 9..11 184 up and down on the real map.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-10-paths-start-from-ladders-and-thief-bots-reach-the-exits.md`
  summary: `Vi6StealIT`'s `LEAVE_TIMEOUT_TICKS = 1200` is validated only on this host's 1000-TPS harness (seeded runs left 206-221 ticks after they may); a loaded machine stretches async search spans.
  evidence: Story 7.10 review pass 1 row 9, pass 2 row 34 (blind, edge-case), maybe-false, medium if true. Settle by running the seeded IT on a slower machine — the exit log line now prints the may-leave to left ticks — and raising the budget or the row's Javadoc if the headroom shrinks. PR review (2026-12-13): the first-exit assert is replaced by a reachable-exit one (Hangar or Livraison) and the budget is back to 3600 ticks to cover one failed exit, since the seed does not fix where the thief stands when it may leave.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-10-paths-start-from-ladders-and-thief-bots-reach-the-exits.md`
  summary: No Vi6-level test starts a thief's search mid-vine (the motivating Camion case); the settle and slide are pinned only at the library level.
  evidence: Story 7.10 review pass 1 row 10 (verification gap), medium, disposition defer: Camion's spot needs climbing, this story's non-goal (see the climbing entry above), and no seeded `Vi6StealIT` run leaves mid-vine. Settle with the climbing story, or a dedicated Vi6 harness that presses a thief into Camion's vines and reruns the search. Scheduled 2026-12-13 in Story 7.14. Closed 2026-12-13 in Story 7.14: `Vi6ClimbIT.aBotClimbsToTheCamionFromTheVinesItStartsPressedIn` places the bot in the vine at 104 15 142, off the ground, and walks it to the Camion goal on the real map.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-18-bots-walk-past-thin-posts-off-the-block-centre.md`
  summary: A search started while the body stands in a post gap (centre over the side column) settles its start in the side column, not the post cell.
  evidence: Story 7.18, from writing `Vi6PostLedgeIT`: `AStarSearch.settle` looks only at the cell the body's centre is in, and a body in the gap is centred over the side column beside the post, never over the POST cell itself. Where that column has a floor the start is a harmless neighbouring cell; over a drop (the Camion ledge's gap is on the drop side) it has none, so the drop clause settles the start up to `MAX_DROP` below the ledge and the path begins there. The IT sidesteps it by starting from a standable cell east of the x 118 column, never mid-gap; a walker re-search during a post move would hit it. Settle with a library test (`AStarSearchTest` or `PathFinderIT`) starting a search from a body centred in a gap beside a post over a drop: the first path point must stay on the ledge. Closed 2026-12-13 in Story 7.18 review pass 2 (row 36): a start or goal standing on a neighbouring floor or post cell its box overlaps moves there before settling.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-18-bots-walk-past-thin-posts-off-the-block-centre.md`
  summary: Two posts two blocks apart passed on opposite sides: the shared middle point takes the later post's band, and the drive from the earlier post's point to it clips the earlier post's corner.
  evidence: Story 7.18 review pass 2 row 37 (blind, edge-case, opencode), low. `PathWalker.aimPosts` replaces a too-narrow merged band with the later post's; `aBandTooNarrowToPassIsReplacedByTheLaterPost` asserts only the yaw. The body has room to sidestep inside the middle cell (x 4.925-6.075 for fences at 4 and 6), but the walker drives straight. No map in use has the geometry: Camion and `postLedgeWalk` pass every post on one side. Settle with a `PathWalkerIT` course with opposite-side posts two apart, then either a sidestep aim (hold the earlier band until the body clears the earlier post, then the later band) or an A* refusal.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-18-bots-walk-past-thin-posts-off-the-block-centre.md`
  summary: A post cell expanded along one axis is closed, so a route that must cross it along the other axis is never found.
  evidence: Story 7.18 review pass 2 row 38 (blind, edge-case), low. `AStarSearch.keepsTheParentAxis` restricts the moves out of a post cell by `parent[current]`, but the node is the position only. Needs two 1-wide ledges crossing at a post cell; no map in use has one. Settle by keying post-cell nodes by (cell, axis), with an `AStarSearchTest` crossing.

- source_spec: dev-server run of 2026-12-12 (4 bots added with `/bot add 4 any`, game started from the lobby), investigated 2026-12-13
  summary: Thief bots that pick the Hangar entrance on Solar Industries never enter the map: they stay on their spawn for the whole infiltration, with no exception and no log line.
  evidence: Both thieves sent `/game entrance Hangar` and `/game prepready`; infiltration started; the brains ran. Reproduced with `/bot run 4 102` (seed 102 makes both thieves pick Hangar; seed 1 picks Livraison and they get in). The Hangar spawn (107.5 9 96.5) is a bottom slab on a double slab in a pool; the nearest floor towards the trigger box (x 107-109, z 101-102) is 107 9 99, past 2 water blocks (z 97-98). A* blocks liquids and jumps only 1-block gaps at walking pace, the walker's default and the roaming thief's pace, so every goal `RoamingBrain` picks fails and it picks again. Manual and unattended starts install the same `ChaseBrain`, so the start path is not the cause. No IT walks a thief from its own spawn through each entrance (`Vi6RoamingIT` uses one spawn, the others teleport into the trigger box). Scheduled 2026-12-13 in Story 7.17 (Hangar spawn, thief pace-up, per-spawn IT).
- source_spec: human request 2026-12-13, after the Hangar spawn entry above
  summary: Bots should say in chat when something stops them from playing, and when they play in a degraded way, so players know the bots are not in an optimal environment; nothing in chat for what recovers by itself.
  evidence: The Hangar thieves stood still for a whole infiltration and nothing told the players or the log why. Wanted: a bot posts one chat message (bot name and what is wrong) when it is blocked for good, such as a thief that cannot reach any way into the map from its spawn, or a bot whose brain stopped after an error; and one when it keeps playing but degraded, such as a thief that finds some entrances or exits unreachable and falls back to others. No message for what recovers on its own (a failed search that a retry or a new goal fixes, a STUCK walk followed by a new goal): only a persistent failure past a set threshold counts. No cap on messages (human correction 2026-12-13: an earlier draft of this entry said one per problem per round). Messages must not reveal game-critical information: a thief that cannot use an exit says that some exits are unreachable and that it may play worse, never which one (human correction 2026-12-13); the log carries the details. Scheduled 2026-12-13 as Story 8.3, before Story 8.1.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-14-bots-climb-ladders-and-vines.md`
  summary: A* never routes a fall through open air onto a column's rungs: the straight drop stops at the first climb cell and nothing lands there.
  evidence: Story 7.14 review pass 1 row 10 (edge-case, opencode), low. A body walking off a floor above a column whose top rung is a few blocks below slides down it in vanilla (no fall damage), but the search drops no body into the column, so such a route is missing (never wrong). No map case known. Settle with a DROP that lands in the first climb cell (the walker already slides down a climb point below it) and an `AStarSearchTest` plus a `PathWalkerIT` course.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-14-bots-climb-ladders-and-vines.md`
  summary: The Hangar shaft ladder (`129 14..15 106`) is climbed up only: a bot coming down it from Cargaison has no way off its foot, hung over the open-trapdoor shaft.
  evidence: Story 7.14 review pass 1 row 11 (blind), low. A body leaves rungs sideways only from the ground (human, 2026-12-13: no jump from mid-ladder), so the leap back to the wall top `130 14 105` is not a move, and the slide down ends in the shaft. A* routes the bot another way, if any. Settle only if a Vi6 route needs the descent: probe what a body sliding off that foot does, then add the matching move.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-14-bots-climb-ladders-and-vines.md`
  summary: Climbing coverage gaps: a re-plan while the body is mid-column, waterlogged ladders and vines, and a vine with two press faces.
  evidence: Story 7.14 review pass 1 row 12 (blind, Claude and opencode), low. The walker picks the first press face in N, E, S, W order and the search reads faces from the block data, so neither case is expected to differ, but no test pins them. Settle with `PathWalkerIT` cases: a goal moved while the bot is on the rungs, a waterlogged ladder column, and a corner vine with two faces.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-16-bots-take-parkour-jumps.md`
  summary: Parkour post-band landings and platform heights are under-offered in a few shapes (post-band axis symmetry, stairs read at their low half).
  evidence: Story 7.16 search review rows T11 and T12 (Claude and OpenCode), low. An equal diagonal asks only the x-axis band or strip and an unequal one only its dominant axis, so a window rotated 90 degrees from the Secretariat's is under-offered; the walker (B6a) aims at one axis too, so a fix spans both. Landing and platform heights use `low` (Story 7.4's convention), so a stair's high half near the take-off is under-read. Both only refuse moves, never offer unsafe ones. Settle if a map shows a refused human jump.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-16-bots-take-parkour-jumps.md`
  summary: A diagonal hop charges its whole bounding rectangle, and a ladder rung hung alone at y+2 in a swept column reads as free sky.
  evidence: Story 7.16 search review rows T23 and T32, low. The rectangle rule (pinned deliberately in A1) refuses some hops whose body never enters the charged cells; the rung case needs a rung over air in the flight, rare, and diagonals never face-check it. Revisit with a map case.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-16-bots-take-parkour-jumps.md`
  summary: No unit test pins `BlockModel.read()` (WATER to LIQUID, LAVA to BLOCKED, the post tags).
  evidence: Story 7.16 search review row T25, low. `org.bukkit.Tag` cannot initialise without a server, so `read()` coverage is integration-only (`PathFinderIT`); add a unit seam on the next `BlockModel` change.
- source_spec: `_bmad-output/implementation-artifacts/spec-7-16-bots-take-parkour-jumps.md`
  summary: Vi6 leave robustness: the push-through loops on a single exit, a leave never re-checks `canLeaveMap()` or bounds its cycles, Bukkit `isPassable` lets hazard cells be exit spots, and exit spots are scanned per brain per round on the main thread.
  evidence: Story 7.16 search review rows T16, T28, T29 and T30 (Claude edges and OpenCode), low. All but the push-through predate 7.16 and are documented in `RoamingBrain`; `RoamAreas.passable` accepts fire, cobweb and berry bushes where A* reads BLOCKED; the `goalMode != mode` branch stops the walker without `releasePush` (no live path today). Measure a Go tick on the dev server before optimising the scan.
