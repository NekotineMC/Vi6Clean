package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.GAME_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.SHORT_LOBBY_READY_DELAY_TICKS;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.awaitGameEnded;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.dispatch;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.run;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.shortTimersWithoutKoths;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.bot.BotRoster;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.module.ModuleManager;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.bot.BotTeamIntent;
import fr.nekotine.vi6clean.bot.Vi6Bots;
import fr.nekotine.vi6clean.bot.Vi6Run;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInfiltration;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.game.phase.Vi6PhasePreparation;
import fr.nekotine.vi6clean.wrapper.LobbyPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * {@code /bot run} starts an unattended run from a clean roster; its games loop
 * and each logs one summary line once back in the lobby, where the bots wait
 * the lobby ready delay before readying up so another run can start.
 * {@code /bot stop} ends a run and leaves an empty lobby. {@link Vi6SoakIT}
 * checks the phases of a game, a second run's clean start and seed replay.
 */
class Vi6BotRunIT {

	@BeforeAll
	static void waitForAsyncConfigLoad() throws Exception {
		// ConfigManager.setupAsync() loads config.yml off the main thread
		PaperServer.awaitTicks(40);
	}

	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	@Test
	void runsLoop() throws Exception {
		Vi6TestHooks.reset();
		shortTimersWithoutKoths();
		try (var capture = new LogCapture()) {
			var started = run("bot run 4 42");
			assertEquals(1, started.size(), "start output: " + started);
			assertTrue(started.getFirst().startsWith("Run démarré: 4 bot(s)"), started.getFirst());
			assertTrue(capture.messages().contains("Run started: requested=4, added=4, seed=42"),
					"no start line in " + capture.messages());
			PaperServer.onMain(() -> {
				var roster = Ioc.resolve(BotRoster.class).list();
				assertEquals(List.of("Bot_1", "Bot_2", "Bot_3", "Bot_4"), roster.stream().map(Bot::name).toList());
				var bots = Ioc.resolve(ModuleManager.class).get(Vi6Bots.class);
				roster.forEach(b -> assertEquals(BotTeamIntent.ANY, bots.getIntent(b), b.name() + " intent"));
				return null;
			});

			awaitGameEnded(capture, 1);
			// The games loop on their own
			awaitGameEnded(capture, 2);

			assertCleanLog(capture);
		}
	}

	private record Start(List<String> out, int tick) {
	}

	@Test
	void aRunStartsInTheLobbyWindowOfALoopingRun() throws Exception {
		Vi6TestHooks.reset();
		shortTimersWithoutKoths();
		try (var capture = new LogCapture()) {
			run("bot run 4 42");
			awaitGameEnded(capture, 1);
			// The line is logged the tick after the lobby starts
			int endedAt = PaperServer.onMain(Bukkit::getCurrentTick);
			PaperServer.awaitTicks(3);
			var started = PaperServer.onMain(() -> {
				assertTrue(Bukkit.getCurrentTick() - endedAt < SHORT_LOBBY_READY_DELAY_TICKS,
						"too late into the lobby to check the window: " + (Bukkit.getCurrentTick() - endedAt)
								+ " ticks");
				var game = game();
				assertNotNull(game.getPhaseMachine().getPhase(Vi6PhaseLobby.class), "not in the lobby");
				var wrapping = Ioc.resolve(WrappingModule.class);
				for (var bot : Ioc.resolve(BotRoster.class).list()) {
					var player = bot.player();
					assertTrue(game.getGuards().contains(player) || game.getThiefs().contains(player),
							bot.name() + " is on no team");
					var wrapper = wrapping.getWrapperOptional(player, LobbyPhasePlayerWrapper.class).orElseThrow();
					assertFalse(wrapper.isReadyForNextPhase(), bot.name() + " readied before the delay");
				}
				assertCleanLog(capture);
				capture.clear();
				return new Start(dispatch("bot run 6 7"), Bukkit.getCurrentTick());
			});
			var out = started.out();
			int startedAt = started.tick();
			assertEquals(1, out.size(), "start output: " + out);
			assertTrue(out.getFirst().startsWith("Run démarré: 6 bot(s)"), out.getFirst());
			assertTrue(capture.messages().contains("Run started: requested=6, added=6, seed=7"),
					"no start line in " + capture.messages());

			// The new run's bots also wait for the delay before readying up
			int preparationAt = Vi6TestHooks.awaitPhase(Vi6PhasePreparation.class, 200);
			assertTrue(preparationAt - startedAt >= SHORT_LOBBY_READY_DELAY_TICKS,
					"the lobby ended " + (preparationAt - startedAt) + " ticks after the start, before the "
							+ SHORT_LOBBY_READY_DELAY_TICKS + "-tick ready delay");
			awaitGameEnded(capture, 1);
			assertCleanLog(capture);
		}
	}

	@Test
	void aResetMidGameAbortsTheRunSilently() throws Exception {
		Vi6TestHooks.reset();
		shortTimersWithoutKoths();
		try (var capture = new LogCapture()) {
			run("bot run 4 42");
			PaperServer.awaitUntil(() -> game().getPhaseMachine().getPhase(Vi6PhaseInfiltration.class) != null,
					GAME_TIMEOUT_TICKS);
			Vi6TestHooks.reset();
			// Longer than the shortened lost timer and end-spectator time
			PaperServer.awaitTicks(120);
			assertTrue(capture.messages().stream().noneMatch(m -> m.startsWith("Game ended:")),
					"aborted game logged: " + capture.messages());
			PaperServer.onMain(() -> {
				assertFalse(Ioc.resolve(ModuleManager.class).get(Vi6Run.class).isActive(), "run still active");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void botStopMidGameEndsTheRunInAnEmptyLobby() throws Exception {
		Vi6TestHooks.reset();
		shortTimersWithoutKoths();
		try (var capture = new LogCapture()) {
			run("bot run 4 42");
			PaperServer.awaitUntil(() -> game().getPhaseMachine().getPhase(Vi6PhaseInfiltration.class) != null,
					GAME_TIMEOUT_TICKS);
			assertEquals(List.of("Run arrêté: 4 bot(s) retiré(s), retour au lobby"), run("bot stop"));
			assertTrue(capture.messages().contains("Run stopped: removed=4"), "no stop line in " + capture.messages());
			PaperServer.onMain(() -> {
				assertFalse(Ioc.resolve(ModuleManager.class).get(Vi6Run.class).isActive(), "run still active");
				assertEquals(List.of(), Ioc.resolve(BotRoster.class).list(), "bots left in the roster");
				assertTrue(Bukkit.getOnlinePlayers().stream().noneMatch(p -> p.getName().startsWith("Bot_")),
						"a bot is still online");
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhaseLobby.class), "not in the lobby");
				return null;
			});
			// Longer than the shortened lost timer and end-spectator time: the stopped
			// game's round end must not log a line
			PaperServer.awaitTicks(120);
			assertTrue(capture.messages().stream().noneMatch(m -> m.startsWith("Game ended:")),
					"stopped game logged: " + capture.messages());
			PaperServer.onMain(() -> {
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhaseLobby.class), "left the lobby");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void botStopWithoutARunIsRefused() throws Exception {
		Vi6TestHooks.reset();
		var hooks = Vi6TestHooks.spawnBots(2);
		try (var capture = new LogCapture()) {
			assertEquals(List.of("Stop refusé: aucun run en cours"), run("bot stop"));
			PaperServer.onMain(() -> {
				assertEquals(hooks, Ioc.resolve(BotRoster.class).list(), "the roster changed");
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhaseLobby.class), "left the lobby");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void wrongCountsAreRefused() throws Exception {
		Vi6TestHooks.reset();
		try (var capture = new LogCapture()) {
			for (var count : List.of(5, 2)) {
				var out = run("bot run " + count);
				assertEquals(List.of("Run refusé: " + count + " bots demandés, 4 ou 6 seulement"), out);
			}
			assertNothingStarted(capture);
			PaperServer.onMain(() -> {
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhaseLobby.class), "left the lobby");
				assertEquals(List.of(), Ioc.resolve(BotRoster.class).list(), "the roster changed");
				return null;
			});
		}
	}

	@Test
	void aRunIsRefusedPastTheLobby() throws Exception {
		Vi6TestHooks.reset();
		var hooks = Vi6TestHooks.spawnBots(2);
		Vi6TestHooks.putOnTeams(List.of(hooks.get(0).player()), List.of(hooks.get(1).player()));
		Vi6TestHooks.forceKoths();
		Vi6TestHooks.goToPreparation();
		try (var capture = new LogCapture()) {
			assertEquals(List.of("Run refusé: la partie n'est pas dans le lobby"), run("bot run 4"));
			assertNothingStarted(capture);
			PaperServer.onMain(() -> {
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhasePreparation.class), "left preparation");
				assertEquals(hooks, Ioc.resolve(BotRoster.class).list(), "the roster changed");
				return null;
			});
		}
	}

	@Test
	void gameLobbyTwiceKeepsOneHandler() throws Exception {
		Vi6TestHooks.reset();
		PaperServer.onMain(() -> {
			assertTrue(Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "game lobby"));
			assertTrue(Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "game lobby"));
			var game = game();
			var handlers = Arrays.stream(PlayerItemHeldEvent.getHandlerList().getRegisteredListeners())
					.filter(l -> l.getListener() == game).count();
			assertEquals(1, handlers, "Vi6Game handlers for PlayerItemHeldEvent");
			return null;
		});
	}

	private static void assertNothingStarted(LogCapture capture) throws Exception {
		assertTrue(capture.messages().stream().noneMatch(m -> m.startsWith("Run started:")),
				"a run started: " + capture.messages());
		assertCleanLog(capture);
	}
}
