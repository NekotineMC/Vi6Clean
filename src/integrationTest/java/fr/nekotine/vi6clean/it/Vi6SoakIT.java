package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.GAME_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.LONG_GAME_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.LONG_LOST_DURATION;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.currentMap;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.dispatch;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.everyTick;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.gameEndedLines;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.savedFiles;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.shortTimersWithoutKoths;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Score;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.bot.BotRoster;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.module.ModuleManager;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.bot.PreparationBrain;
import fr.nekotine.vi6clean.bot.Vi6Bots;
import fr.nekotine.vi6clean.configuration.ConfigManager;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInfiltration;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.game.phase.Vi6PhasePreparation;
import fr.nekotine.vi6clean.map.artefact.Artefact;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import io.papermc.paper.util.Tick;

/**
 * The unattended-run regression baseline: in one boot, each repetition runs a
 * 4-bot game then, from its lobby, a 6-bot game, both through {@code /bot run}
 * on short timers with no KoTH, but a {@link Vi6TestHooks#LONG_LOST_DURATION
 * lost timer} long enough for thieves to get in and meet guards. A thief gets
 * in in each game; whether it steals is up to the guards, so a game with idle
 * guards checks the thefts. Each game goes lobby, preparation, infiltration,
 * lobby and logs one summary line, whatever the chases and catches; the 6-bot
 * run starts with nothing of the first left; a seed gives the same entrance
 * picks every repetition; every bot chases or flees in the map with a
 * {@link ChaseBrain}. Replay a failure by hand with {@code bot run 4 42} then
 * {@code bot run 6 7}.
 */
class Vi6SoakIT {

	private static final long FIRST_SEED = 42;

	private static final long SECOND_SEED = 7;

	/**
	 * The phases a game of a run goes through until it ends, sampled each tick and
	 * collapsed.
	 */
	private static final List<String> GAME_PHASES = List.of("lobby", "preparation+in-map", "infiltration+in-map");

	/**
	 * The phases the looping run may be seen in, after infiltration, before the
	 * game's line is seen: the next game can start before the line's task runs, and
	 * its lobby can pass between two samples, so {@link #SETUPS} proves the return
	 * to the lobby.
	 */
	private static final List<List<String>> AFTER_GAME_PHASES = List.of(List.of(), List.of("lobby"),
			List.of("preparation+in-map"), List.of("lobby", "preparation+in-map"));

	/**
	 * The phases a game sets up, in order, until its line, lobby return included.
	 */
	private static final List<String> SETUPS = List.of("Vi6PhaseInMap", "Vi6PhasePreparation", "Vi6PhaseInfiltration",
			"Vi6PhaseLobby");

	// The info line NekotineCore's PhaseMachine logs as it sets a phase up
	private static final Pattern SETUP = Pattern.compile("La phase (\\w+) est setup \\(\\d+ ms\\)");

	/**
	 * Per bot count, the picks of the first repetition, compared with the next
	 * ones.
	 */
	private static final Map<Integer, Map<String, String>> FIRST_PICKS = new HashMap<>();

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	@RepeatedTest(3)
	void aFourBotThenASixBotGameReachAResult() throws Exception {
		shortTimersWithoutKoths(LONG_LOST_DURATION);
		shortCaptureDelay();
		try (var capture = new LogCapture()) {
			var first = new GameRecord();
			var firstStart = PaperServer.onMain(() -> {
				var out = dispatch("bot run 4 " + FIRST_SEED);
				first.sample();
				return out;
			});
			assertStarted(capture, firstStart, 4, FIRST_SEED);
			var firstBots = PaperServer.onMain(() -> Ioc.resolve(BotRoster.class).list());
			first.awaitEnd(capture);
			first.check(capture, 4);

			// Second run, from the lobby of the looping first one
			var firstPlayers = firstBots.stream().map(Bot::player).toList();
			var firstFiles = new ArrayList<Path>();
			var second = new GameRecord();
			var secondStart = new ArrayList<String>();
			var plugin = Ioc.resolve(JavaPlugin.class);
			everyTick(() -> {
				if (game().getPhaseMachine().getPhase(Vi6PhaseLobby.class) == null) {
					return false;
				}
				// Saved files the reset must wipe
				firstPlayers.forEach(Player::saveData);
				firstBots.forEach(b -> firstFiles.addAll(savedFiles(b.player())));
				assertTrue(firstFiles.stream().anyMatch(Files::exists), "no bot file saved before the second run");
				assertCleanLog(capture);
				capture.clear();
				var names = firstBots.stream().map(Bot::name).toList();
				names.forEach(name -> assertNotEquals(List.of(), onScoreboard(name), name + " is on no scoreboard"));
				var firstJoin = new FirstJoin(names);
				Bukkit.getPluginManager().registerEvents(firstJoin, plugin);
				try {
					secondStart.addAll(dispatch("bot run 6 " + SECOND_SEED));
				} finally {
					HandlerList.unregisterAll(firstJoin);
				}
				assertEquals(List.of(), firstJoin.left, "on the scoreboard, of the first run, as the second one joins");
				// Checked in the same tick: the new bots have saved nothing yet
				for (var file : firstFiles) {
					assertFalse(Files.exists(file), "bot file left: " + file);
				}
				second.sample();
				return true;
			}, 2 * LONG_GAME_TIMEOUT_TICKS);
			assertStarted(capture, secondStart, 6, SECOND_SEED);
			PaperServer.onMain(() -> {
				var roster = Ioc.resolve(BotRoster.class).list();
				assertEquals(6, roster.size(), "roster " + roster);
				// Same names, same offline UUIDs: only the roster tells old bots from new ones
				roster.forEach(b -> assertFalse(firstBots.contains(b), b.name() + " is a bot of the first run"));
				roster.forEach(b -> assertTrue(b.player().isOnline(), b.name() + " is not online"));
				// isOnline() of an old player is true again once a new bot has its UUID
				var rosterPlayers = roster.stream().map(Bot::player).toList();
				for (var player : Bukkit.getOnlinePlayers()) {
					assertTrue(rosterPlayers.stream().anyMatch(p -> p == player),
							player.getName() + " is online but not a bot of this run");
					assertFalse(firstPlayers.stream().anyMatch(p -> p == player),
							player.getName() + " of the first run is online");
				}
				return null;
			});
			second.awaitEnd(capture);
			second.check(capture, 6);

			assertCleanLog(capture);
		}
	}

	/**
	 * Long enough for the thieves of {@link #thievesLeftAloneSteal} to roam their
	 * way into a capture zone: their first theft came 283 to 511 ticks into the
	 * infiltration over 20 games.
	 */
	private static final Duration LEFT_ALONE_LOST_DURATION = Duration.ofSeconds(120);

	/**
	 * A 4-bot game whose guards, from infiltration on, neither move nor can be
	 * seen: the thieves get in and steal, which nothing but their own work decides.
	 */
	@Test
	void thievesLeftAloneSteal() throws Exception {
		shortTimersWithoutKoths(LEFT_ALONE_LOST_DURATION);
		shortCaptureDelay();
		try (var capture = new LogCapture()) {
			var record = new GameRecord();
			var start = PaperServer.onMain(() -> {
				var out = dispatch("bot run 4 " + FIRST_SEED);
				record.sample();
				return out;
			});
			assertStarted(capture, start, 4, FIRST_SEED);
			// A thief flees no guard in spectator mode, and an idle guard walks into no
			// capture zone
			everyTick(() -> {
				record.sample();
				if (game().getPhaseMachine().getPhase(Vi6PhaseInfiltration.class) == null) {
					return false;
				}
				var bots = Ioc.resolve(ModuleManager.class).get(Vi6Bots.class);
				for (var bot : Ioc.resolve(BotRoster.class).list()) {
					if (game().getGuards().contains(bot.player())) {
						bots.setBrain(bot, null);
						bot.player().setGameMode(GameMode.SPECTATOR);
					}
				}
				return true;
			}, LONG_GAME_TIMEOUT_TICKS);
			var stolen = new ArrayList<String>();
			everyTick(() -> {
				record.sample();
				var inMap = game().getPhaseMachine().getPhase(Vi6PhaseInMap.class);
				if (game().getPhaseMachine().getPhase(Vi6PhaseInfiltration.class) == null || inMap == null) {
					return true;
				}
				inMap.getMap().getArtefacts().values().stream().filter(Artefact::isCaptured)
						.forEach(artefact -> stolen.add(artefact.getName()));
				return !stolen.isEmpty();
			}, Tick.tick().fromDuration(LEFT_ALONE_LOST_DURATION) + GAME_TIMEOUT_TICKS);
			assertAll(() -> assertTrue(record.thiefGotIn, "no thief got in"),
					() -> assertNotEquals(List.of(), stolen, "no artefact stolen before the round ended"));
			assertCleanLog(capture);
		}
	}

	/**
	 * Lets a thief steal 1 s after it gets in: the default 30 s outlasts the
	 * {@link Vi6TestHooks#LONG_LOST_DURATION lost timer}, which would end every
	 * round before a theft.
	 */
	private static void shortCaptureDelay() throws Exception {
		PaperServer.onMain(() -> {
			Ioc.resolve(ConfigManager.class).getConfig().game().infiltration()
					.delayBetweenCapture(Duration.ofSeconds(1));
			return null;
		});
	}

	/**
	 * What the game's scoreboard holds of {@code names}, read as the first player
	 * joins: the bots of a new run take the names of the last one's.
	 */
	private static final class FirstJoin implements Listener {

		private final List<String> names;

		/** {@code null} until a player joins. */
		private @Nullable List<String> left;

		FirstJoin(List<String> names) {
			this.names = names;
		}

		@EventHandler(priority = EventPriority.LOWEST)
		public void onJoin(PlayerJoinEvent event) {
			if (left == null) {
				left = names.stream().flatMap(name -> onScoreboard(name).stream()).toList();
			}
		}
	}

	/** @return the scores and the team of {@code name}; main thread only */
	private static List<String> onScoreboard(String name) {
		var scoreboard = game().getScoreboard();
		var found = new ArrayList<String>();
		scoreboard.getScores(name).stream().filter(Score::isScoreSet)
				.forEach(score -> found.add(name + " has a score in " + score.getObjective().getName()));
		var team = scoreboard.getEntryTeam(name);
		if (team != null) {
			found.add(name + " is in team " + team.getName());
		}
		return found;
	}

	private static void assertStarted(LogCapture capture, List<String> out, int count, long seed) {
		assertEquals(1, out.size(), "start output: " + out);
		assertTrue(out.getFirst().startsWith("Run démarré: " + count + " bot(s)"), out.getFirst());
		var line = "Run started: requested=" + count + ", added=" + count + ", seed=" + seed;
		assertTrue(capture.messages().contains(line), "no start line in " + capture.messages());
	}

	/** What a run's first game went through, recorded on the main thread. */
	private static final class GameRecord {

		private final List<String> phases = new ArrayList<>();

		private @Nullable Map<String, String> picks;

		private int thiefSpawns;

		/**
		 * Whether a guard's chase brain roamed: its roaming brain picked a goal in
		 * infiltration.
		 */
		private boolean guardRoamed;

		/** Whether a thief was seen inside the map in infiltration. */
		private boolean thiefGotIn;

		/**
		 * Records the current phase, the picks once in infiltration, and whether a
		 * thief got in and a guard roamed.
		 */
		void sample() {
			var label = phaseLabel();
			if (phases.isEmpty() || !phases.getLast().equals(label)) {
				phases.add(label);
			}
			if (game().getPhaseMachine().getPhase(Vi6PhaseInfiltration.class) == null) {
				return;
			}
			if (picks == null) {
				// The picks stay set until the next preparation
				picks = readPicks();
				thiefSpawns = currentMap().getThiefSpawns().size();
			}
			if (!thiefGotIn) {
				var wrapping = Ioc.resolve(WrappingModule.class);
				thiefGotIn = game().getThiefs().stream().anyMatch(thief -> wrapping
						.getWrapperOptional(thief, InMapPhasePlayerWrapper.class).map(w -> w.isInside()).orElse(false));
			}
			if (!guardRoamed) {
				// A run's brains are built for it: goals picked are this game's
				var bots = Ioc.resolve(ModuleManager.class).get(Vi6Bots.class);
				var guards = game().getGuards();
				guardRoamed = Ioc.resolve(BotRoster.class).list().stream().filter(b -> guards.contains(b.player()))
						.map(b -> bots.getBrain(b) instanceof PhaseBrain p ? p.inMap() : null)
						.anyMatch(b -> b instanceof ChaseBrain c && c.roaming().goalsPicked() > 0);
			}
		}

		/** Samples each tick until the run's game 1 has logged its line. */
		void awaitEnd(LogCapture capture) throws Exception {
			try {
				everyTick(() -> {
					sample();
					return !gameEndedLines(capture, 1).isEmpty();
				}, LONG_GAME_TIMEOUT_TICKS);
			} catch (AssertionError | RuntimeException e) {
				throw new AssertionError("phases seen " + phases + ", log " + capture.messages(), e);
			}
		}

		void check(LogCapture capture, int count) {
			var what = count + "-bot game, phases seen " + phases + ", log " + capture.messages();
			assertEquals(1, gameEndedLines(capture, 1).size(), "one game=1 line, " + what);
			assertTrue(phases.size() >= GAME_PHASES.size(), what);
			assertEquals(GAME_PHASES, phases.subList(0, GAME_PHASES.size()), what);
			assertTrue(AFTER_GAME_PHASES.contains(phases.subList(GAME_PHASES.size(), phases.size())), what);
			var messages = capture.messages();
			var setups = messages.subList(0, messages.indexOf(gameEndedLines(capture, 1).getFirst())).stream()
					.map(SETUP::matcher).filter(Matcher::matches).map(m -> m.group(1)).toList();
			assertEquals(SETUPS, setups, "phases set up, " + what);
			assertNotNull(picks, "no pick read in infiltration");
			assertTrue(guardRoamed, "no guard picked a roaming goal, " + what);
			assertTrue(thiefGotIn, "no thief got in, " + what);
			assertTrue(thiefSpawns >= 2, "the map has " + thiefSpawns + " thief spawn(s): the replay check is moot");
			var first = FIRST_PICKS.putIfAbsent(count, picks);
			if (first != null) {
				assertEquals(first, picks, "the same seed gave other picks in the " + count + "-bot run");
			}
			assertCleanLog(capture);
		}

		private static String phaseLabel() {
			var machine = game().getPhaseMachine();
			var inMap = machine.getPhase(Vi6PhaseInMap.class) != null ? "+in-map" : "";
			if (machine.getPhase(Vi6PhaseInfiltration.class) != null) {
				return "infiltration" + inMap;
			}
			if (machine.getPhase(Vi6PhasePreparation.class) != null) {
				return "preparation" + inMap;
			}
			if (machine.getPhase(Vi6PhaseLobby.class) != null) {
				return "lobby" + inMap;
			}
			return "none" + inMap;
		}

		/** @return bot name to its entrance pick, {@code none} for guards */
		private static Map<String, String> readPicks() {
			var bots = Ioc.resolve(ModuleManager.class).get(Vi6Bots.class);
			var thieves = game().getThiefs();
			var result = new TreeMap<String, String>();
			for (var bot : Ioc.resolve(BotRoster.class).list()) {
				var brain = assertInstanceOf(PhaseBrain.class, bots.getBrain(bot), bot.name() + " brain");
				assertInstanceOf(ChaseBrain.class, brain.inMap(), bot.name() + " in-map brain");
				var picked = assertInstanceOf(PreparationBrain.class, brain.preparation(), bot.name() + " brain")
						.pickedEntrance();
				if (thieves.contains(bot.player())) {
					assertNotNull(picked, bot.name() + " (thief) picked no entrance");
					result.put(bot.name(), picked);
				} else {
					assertNull(picked, bot.name() + " (guard) picked an entrance");
					result.put(bot.name(), "none");
				}
			}
			return result;
		}
	}
}
