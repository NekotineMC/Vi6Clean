package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6Fights.NEAR;
import static fr.nekotine.vi6clean.it.Vi6Fights.blocked;
import static fr.nekotine.vi6clean.it.Vi6Fights.cancel;
import static fr.nekotine.vi6clean.it.Vi6Fights.guardAnchor;
import static fr.nekotine.vi6clean.it.Vi6Fights.install;
import static fr.nekotine.vi6clean.it.Vi6Fights.placeThief;
import static fr.nekotine.vi6clean.it.Vi6Fights.round;
import static fr.nekotine.vi6clean.it.Vi6Fights.spots;
import static fr.nekotine.vi6clean.it.Vi6Fights.watch;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.GuardBrain;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInfiltration;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.map.ThiefSpawn;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * A bot keeps one {@link ChaseBrain} while its team changes from round to
 * round: it must drop what it did on the old team, or it plays the new round
 * half as a guard, half as a thief. And a guard keeps after a thief it only
 * loses for moments: each loss is counted from zero.
 */
class Vi6ChaseBrainIT {

	/** Ticks a bot may take to chase or flee what it sees. */
	private static final int REACT_TICKS = 20;

	/** Ticks a bot may take to end its old side once the round changed. */
	private static final int END_TICKS = 3;

	/**
	 * Ticks the thief is hidden the first time: with the second loss, more than
	 * {@link GuardBrain#LOSE_TICKS}, which leaves the guard time to see it again.
	 */
	private static final int FIRST_LOSS_TICKS = 40;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	@Test
	void aGuardThatBecomesAThiefDropsItsTargetAndFlees() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var bot = round.guard();
			var other = round.thieves().getFirst();
			enterMap(other, round.spawn());
			placeThief(bot, other, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)), true,
					List.of());
			var chase = PaperServer.onMain(() -> install(bot));
			PaperServer.awaitUntil(() -> chase.guard().target() != null, REACT_TICKS);
			PaperServer.onMain(() -> {
				nextRoundWithTeamsSwapped(round.spawn());
				assertTrue(game().getThiefs().contains(bot.player()), "the bot is no thief in the second round");
				assertSame(other.player(), chase.guard().target(), "the target when the second round starts");
				return null;
			});
			PaperServer.awaitUntil(() -> chase.guard().target() == null, END_TICKS);
			PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
			PaperServer.onMain(() -> {
				putInsideInSight(bot, other);
				return null;
			});
			PaperServer.awaitUntil(chase.thief()::fleeing, REACT_TICKS);
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefThatBecomesAGuardStopsFleeingAndChases() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var bot = round.thieves().getFirst();
			var other = round.guard();
			enterMap(bot, round.spawn());
			placeThief(other, bot, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)), true,
					List.of());
			var chase = PaperServer.onMain(() -> install(bot));
			PaperServer.awaitUntil(chase.thief()::fleeing, REACT_TICKS);
			PaperServer.onMain(() -> {
				nextRoundWithTeamsSwapped(round.spawn());
				assertTrue(game().getGuards().contains(bot.player()), "the bot is no guard in the second round");
				assertTrue(chase.thief().fleeing(), "the thief stopped fleeing before the second round");
				return null;
			});
			PaperServer.awaitUntil(() -> !chase.thief().fleeing(), END_TICKS);
			PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
			PaperServer.onMain(() -> {
				putInsideInSight(other, bot);
				return null;
			});
			PaperServer.awaitUntil(() -> other.player().equals(chase.guard().target()), REACT_TICKS);
			assertCleanLog(capture);
		}
	}

	/**
	 * Ends the round and starts the next one in a single tick; the lobby swaps the
	 * teams. No brain runs in the lobby, so none is halted by the phase's end: only
	 * the team tells the bot to stop. Main thread only.
	 */
	private static void nextRoundWithTeamsSwapped(String spawn) {
		var machine = game().getPhaseMachine();
		machine.goTo(Vi6PhaseLobby.class, null);
		var at = Vi6TestHooks.thiefSpawn(spawn);
		var spawns = new HashMap<Player, ThiefSpawn>();
		game().getThiefs().forEach(thief -> spawns.put(thief, at));
		machine.goTo(Vi6PhaseInfiltration.class, spawns);
		game().getGuards().spawnInMap();
	}

	/**
	 * Puts {@code thief} inside the map, near {@code guard} and in its sight, in
	 * one tick: a thief with a brain would walk off a spot it is placed on. Main
	 * thread only.
	 */
	private static void putInsideInSight(Bot thief, Bot guard) {
		var eye = guard.player().getEyeLocation();
		for (var spot : spots(guard.player().getLocation(), NEAR - 1, NEAR + 1)) {
			if (!blocked(eye, spot) && thief.player().teleport(spot) && guard.player().hasLineOfSight(thief.player())) {
				inMapWrapper(thief.player()).thiefEnterInside(map().getEntrances().values().iterator().next());
				return;
			}
		}
		throw new IllegalStateException("no spot in the guard's sight around " + eye.toVector());
	}

	@Test
	void aGuardThatSeesItsThiefAgainCountsTheNextLossFromZero() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			// Close, on a clear line: the guard walks up to it and keeps it in sight
			placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), 1.5, 3)), true,
					List.of());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			var plugin = JavaPlugin.getPlugin(Vi6Main.class);
			var guard = PaperServer.onMain(() -> install(round.guard())).guard();
			PaperServer.awaitUntil(() -> guard.target() != null, REACT_TICKS);
			int[] lostInARow = {0};
			int[] firstLoss = {0};
			int[] droppedAfter = {-1};
			var watcher = watch(() -> {
				if (droppedAfter[0] >= 0) {
					return;
				}
				if (guard.target() == null) {
					droppedAfter[0] = lostInARow[0];
				} else if (!guard.targetLost()) {
					if (lostInARow[0] > 0) {
						firstLoss[0] = lostInARow[0];
						lostInARow[0] = 0;
					}
					guardPlayer.hideEntity(plugin, thiefPlayer);
				} else if (++lostInARow[0] == FIRST_LOSS_TICKS && firstLoss[0] == 0) {
					guardPlayer.showEntity(plugin, thiefPlayer);
				}
			});
			try {
				PaperServer.awaitUntil(() -> droppedAfter[0] >= 0, 3 * GuardBrain.LOSE_TICKS);
			} catch (AssertionError e) {
				throw new AssertionError("the guard counts the thief as lost for " + lostInARow[0]
						+ " ticks and does not give it up: it was shown again after " + FIRST_LOSS_TICKS, e);
			} finally {
				cancel(watcher);
			}
			assertTrue(firstLoss[0] >= FIRST_LOSS_TICKS,
					"the guard gave the thief up in its first loss, " + droppedAfter[0]
							+ " ticks long, though it was shown again after " + FIRST_LOSS_TICKS + ": sight "
							+ PaperServer.onMain(() -> guardPlayer.hasLineOfSight(thiefPlayer)));
			// The tick that completes the count drops the target: it is not seen lost
			assertEquals(GuardBrain.LOSE_TICKS - 1, droppedAfter[0], "ticks lost in a row before the guard gives up");
			assertCleanLog(capture);
		}
	}
}
