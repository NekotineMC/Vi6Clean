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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import org.bukkit.Bukkit;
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
		changesTeam(true, chase -> chase.guard().target() != null, chase -> chase.thief().fleeing());
	}

	@Test
	void aThiefThatBecomesAGuardStopsFleeingAndChases() throws Exception {
		changesTeam(false, chase -> chase.thief().fleeing(), chase -> chase.guard().target() != null);
	}

	/**
	 * A bot sees another one, without a brain, of the other team; once its old side
	 * acts, the teams change and it sees the other bot again: the old side must
	 * stop, and the new one act.
	 */
	private static void changesTeam(boolean guardFirst, Predicate<ChaseBrain> oldSideActs,
			Predicate<ChaseBrain> newSideActs) throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var guard = round.guard();
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeThief(guard, thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)), true,
					List.of());
			eachTick(() -> {
				var chase = install(guardFirst ? guard : thief);
				int installedAt = Bukkit.getCurrentTick();
				int[] changedAt = {-1};
				int[] stoppedAt = {-1};
				int[] seenAt = {-1};
				return () -> {
					int now = Bukkit.getCurrentTick();
					if (changedAt[0] < 0) {
						if (oldSideActs.test(chase)) {
							nextRoundWithTeamsSwapped(round.spawn());
							assertTrue(game().getGuards().contains(thief.player()), "the teams did not change");
							assertTrue(oldSideActs.test(chase), "the old side stopped before the second round");
							changedAt[0] = now;
						} else {
							assertTrue(now - installedAt <= REACT_TICKS, "the old side does not act in its round");
						}
						return false;
					}
					if (stoppedAt[0] < 0) {
						if (oldSideActs.test(chase)) {
							assertTrue(now - changedAt[0] <= END_TICKS, "the old side goes on in the second round");
						} else {
							stoppedAt[0] = now;
						}
						return false;
					}
					assertFalse(oldSideActs.test(chase), "the old side acts again in the second round");
					if (seenAt[0] < 0) {
						if (now - stoppedAt[0] >= Vi6MapSpots.SETTLE_TICKS) {
							// The guard of the first round is the thief of the second
							putInsideInSight(guard, thief);
							seenAt[0] = now;
						}
						return false;
					}
					if (newSideActs.test(chase)) {
						return true;
					}
					assertTrue(now - seenAt[0] <= REACT_TICKS, "the new side does not act in the second round");
					return false;
				};
			});
			assertCleanLog(capture);
		}
	}

	/**
	 * Calls {@code start}, then the step it returns on each tick until that returns
	 * {@code true}, all on the server thread; what they throw fails the test. The
	 * steps hold the deadlines, in ticks: the test thread may wake up any number of
	 * ticks late.
	 */
	private static void eachTick(Callable<BooleanSupplier> start) throws Exception {
		var done = new CompletableFuture<Void>();
		var task = PaperServer.onMain(() -> {
			var step = start.call();
			return watch(() -> {
				if (done.isDone()) {
					return;
				}
				try {
					if (step.getAsBoolean()) {
						done.complete(null);
					}
				} catch (Throwable e) {
					done.completeExceptionally(e);
				}
			});
		});
		try {
			// Only against a server that no longer ticks
			done.get(1, TimeUnit.MINUTES);
		} finally {
			cancel(task);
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
			eachTick(() -> {
				var guard = install(round.guard()).guard();
				int installedAt = Bukkit.getCurrentTick();
				int[] timesHidden = {0};
				int[] lostInARow = {0};
				return () -> {
					int elapsed = Bukkit.getCurrentTick() - installedAt;
					if (timesHidden[0] == 0) {
						if (guard.target() == null) {
							assertTrue(elapsed <= REACT_TICKS, "the guard does not engage the thief");
							return false;
						}
						guardPlayer.hideEntity(plugin, thiefPlayer);
						timesHidden[0] = 1;
						return false;
					}
					if (guard.target() == null) {
						assertEquals(2, timesHidden[0],
								() -> "the guard gave the thief up in its first loss, after " + lostInARow[0]
										+ " ticks, though it was shown again after " + FIRST_LOSS_TICKS + ": sight "
										+ guardPlayer.hasLineOfSight(thiefPlayer));
						// The tick that completes the count drops the target: it is not seen lost
						assertEquals(GuardBrain.LOSE_TICKS - 1, lostInARow[0],
								"ticks lost in a row before the guard gives up");
						return true;
					}
					assertTrue(elapsed <= 4 * GuardBrain.LOSE_TICKS,
							() -> "the guard counts the thief as lost for " + lostInARow[0]
									+ " ticks and does not give it up: it was shown again after " + FIRST_LOSS_TICKS);
					if (guard.targetLost()) {
						if (++lostInARow[0] == FIRST_LOSS_TICKS && timesHidden[0] == 1) {
							guardPlayer.showEntity(plugin, thiefPlayer);
						}
					} else if (lostInARow[0] >= FIRST_LOSS_TICKS && timesHidden[0] == 1) {
						lostInARow[0] = 0;
						guardPlayer.hideEntity(plugin, thiefPlayer);
						timesHidden[0] = 2;
					}
					return false;
				};
			});
			assertCleanLog(capture);
		}
	}
}
