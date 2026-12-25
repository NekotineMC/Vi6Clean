package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6Fights.placeThief;
import static fr.nekotine.vi6clean.it.Vi6Fights.spots;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.GAME_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.LONG_GAME_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.LONG_LOST_DURATION;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.awaitPhase;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.gameEndedLines;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.run;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.shortTimersWithoutKoths;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.vi6Bots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.bot.BotRoster;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.BotBrain;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInfiltration;
import fr.nekotine.vi6clean.wrapper.InfiltrationPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * In a game of {@code /bot run}, a guard bot with the run's {@link ChaseBrain}
 * catches an inside thief bot it is placed next to. The thief dies and leaves
 * the round dead, as Vi6's rules decide, and the game still logs its
 * {@code Game ended} line with a clean log.
 * <p>
 * The thief is held idle with one health point while the guard closes in, so
 * the first hit kills it, and the other bots are held idle until then, so no
 * other guard gets it: how a fleeing thief and a chasing guard play out is
 * {@link Vi6FleeIT}'s, this test checks that a run survives a catch.
 */
class Vi6RunCatchIT {

	private static final long SEED = 42;

	/**
	 * Ticks after infiltration starts before the thief's health is lowered: the
	 * phase gives each player 30 ticks of strong regeneration.
	 */
	private static final int REGENERATION_TICKS = 40;

	/**
	 * How far from the guard the thief may be placed, in blocks: within reach
	 * first.
	 */
	private static final double NEAR = 3;

	/** Ticks the guard may take to engage the thief and kill it. */
	private static final int CATCH_TICKS = 200;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	@Test
	void aGuardBotCatchesAThiefBotAndTheGameStillEnds() throws Exception {
		shortTimersWithoutKoths(LONG_LOST_DURATION);
		try (var capture = new LogCapture()) {
			var out = run("bot run 4 " + SEED);
			assertEquals(1, out.size(), "start output: " + out);
			assertTrue(out.getFirst().startsWith("Run démarré: 4 bot(s)"), out.getFirst());
			int infiltrationAt = awaitPhase(Vi6PhaseInfiltration.class, GAME_TIMEOUT_TICKS);

			// The first guard and thief by name. Every bot is held idle while they are
			// placed, and the others until the catch: only this guard may kill the thief
			var pair = PaperServer.onMain(() -> {
				var bots = Ioc.resolve(BotRoster.class).list().stream().sorted(Comparator.comparing(Bot::name))
						.toList();
				var guard = bots.stream().filter(b -> game().getGuards().contains(b.player())).findFirst()
						.orElseThrow();
				var thief = bots.stream().filter(b -> game().getThiefs().contains(b.player())).findFirst()
						.orElseThrow();
				var held = new LinkedHashMap<Bot, BotBrain>();
				for (var bot : bots) {
					var brain = vi6Bots().getBrain(bot);
					var phases = assertInstanceOf(PhaseBrain.class, brain, bot.name() + " run brain");
					assertInstanceOf(ChaseBrain.class, phases.inMap(), bot.name() + " run in-map brain");
					held.put(bot, brain);
					vi6Bots().setBrain(bot, null);
				}
				return new Pair(guard, thief, held);
			});
			var guardPlayer = pair.guard().player();
			var thiefPlayer = pair.thief().player();

			// Inside, then next to the guard, in the open around its spawn: the thief stays
			// inside once moved
			enterMap(pair.thief(), PaperServer.onMain(Vi6MapSpots::spawnWithEntranceAndExit));
			var guardAt = PaperServer.onMain(guardPlayer::getLocation);
			placeThief(pair.guard(), pair.thief(), PaperServer.onMain(() -> spots(guardAt, 1.5, NEAR)), true,
					List.<Location>of());
			PaperServer.awaitUntil(() -> Bukkit.getCurrentTick() >= infiltrationAt + REGENERATION_TICKS,
					REGENERATION_TICKS + 1);

			var deaths = new Deaths();
			var chase = PaperServer.onMain(() -> {
				assertTrue(inMapWrapper(thiefPlayer).isInside(), pair.thief().name() + " is not inside");
				assertTrue(guardPlayer.hasLineOfSight(thiefPlayer), "the guard does not see the thief");
				Bukkit.getPluginManager().registerEvents(deaths, JavaPlugin.getPlugin(Vi6Main.class));
				thiefPlayer.setHealth(1);
				// No natural regeneration below 18 food points
				thiefPlayer.setFoodLevel(17);
				thiefPlayer.setSaturation(0);
				// The guard gets its run brain back: it is the run's chase that catches
				var guardBrain = pair.held().remove(pair.guard());
				vi6Bots().setBrain(pair.guard(), guardBrain);
				return (ChaseBrain) ((PhaseBrain) guardBrain).inMap();
			});
			try {
				// The restored guard engages the thief, then kills it
				PaperServer.awaitUntil(
						() -> chase.guard().target() == thiefPlayer || inMapWrapper(thiefPlayer).hasLeft(),
						CATCH_TICKS);
				PaperServer.awaitUntil(() -> inMapWrapper(thiefPlayer).hasLeft(), CATCH_TICKS);
			} finally {
				PaperServer.onMain(() -> {
					HandlerList.unregisterAll(deaths);
					return null;
				});
			}
			PaperServer.onMain(() -> {
				assertSame(guardPlayer, deaths.killerOf(thiefPlayer),
						pair.thief().name() + " was not killed by " + pair.guard().name());
				var infiltration = Ioc.resolve(WrappingModule.class).getWrapper(thiefPlayer,
						InfiltrationPhasePlayerWrapper.class);
				assertNotNull(infiltration, "no infiltration wrapper");
				assertTrue(infiltration.isDead(), pair.thief().name() + " left the round, but not dead");
				// Every other bot back to its run brain for the rest of the game
				pair.held().forEach(vi6Bots()::setBrain);
				return null;
			});
			// The guard drops the dead thief (another thief in sight may become its target)
			PaperServer.awaitUntil(() -> chase.guard().target() != thiefPlayer, CATCH_TICKS);

			// The rest of the run plays out: the game ends as Vi6's rules decide
			PaperServer.awaitUntil(() -> !gameEndedLines(capture, 1).isEmpty(), LONG_GAME_TIMEOUT_TICKS);
			assertEquals(1, gameEndedLines(capture, 1).size(), "game 1 lines");
			assertCleanLog(capture);
		}
	}

	/** Records the killer of each player who dies. */
	private static final class Deaths implements Listener {

		private final Map<Player, Player> killers = new HashMap<>();

		@EventHandler
		public void onDeath(PlayerDeathEvent event) {
			killers.put(event.getPlayer(), event.getPlayer().getKiller());
		}

		/** @return who killed {@code player}, or {@code null}; main thread only */
		Player killerOf(Player player) {
			return killers.get(player);
		}
	}

	/**
	 * The guard and thief of the catch, and the run brains of the bots held idle.
	 */
	private record Pair(Bot guard, Bot thief, Map<Bot, BotBrain> held) {
	}
}
