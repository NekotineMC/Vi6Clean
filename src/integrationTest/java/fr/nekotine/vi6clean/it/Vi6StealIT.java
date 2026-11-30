package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.stepInto;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.module.ModuleManager;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.bot.RoamingBrain;
import fr.nekotine.vi6clean.bot.Vi6Bots;
import fr.nekotine.vi6clean.configuration.ConfigManager;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.map.artefact.Artefact;
import fr.nekotine.vi6clean.wrapper.InfiltrationPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Story 5.6: a roaming thief steals the artefact it stands in, then walks out
 * through an exit once it may; a guard in the zone makes it give up.
 */
class Vi6StealIT {

	/** Delay between captures and before escaping, short. */
	private static final Duration SHORT_DELAY = Duration.ofSeconds(1);

	private static final int SHORT_DELAY_TICKS = 20;

	/** Delay before escaping, long enough to watch the thief roam meanwhile. */
	private static final Duration ESCAPE_DELAY = Duration.ofSeconds(3);

	/** Ticks a lone thief takes to capture an artefact. */
	private static final int CAPTURE_TICKS = 200;

	private static final int CAPTURE_MARGIN_TICKS = 40;

	/**
	 * Ticks the thief may take to walk to an exit, trying several: on the test map,
	 * the path finder finds no full path to most exit spots (trapdoor floors, a gap
	 * only a sneaking player fits, a start on a ladder), and it takes it about
	 * 1500.
	 */
	private static final int LEAVE_TIMEOUT_TICKS = 3600;

	/** Ticks the thief may take to leave the zone once a guard is in it. */
	private static final int GIVE_UP_TICKS = 60;

	/** Ticks the brain may take to start stealing once installed. */
	private static final int START_TICKS = 10;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	private static Vi6Bots vi6Bots() {
		return Ioc.resolve(ModuleManager.class).get(Vi6Bots.class);
	}

	/** A guard and a thief in infiltration, the thief inside and able to steal. */
	private record Round(Bot guard, Bot thief, String artefact) {
	}

	private static Round round(Duration escapeDelay) throws Exception {
		var bots = Vi6TestHooks.spawnBots(2);
		var guard = bots.get(0);
		var thief = bots.get(1);
		Vi6TestHooks.putOnTeams(List.of(guard.player()), List.of(thief.player()));
		Vi6TestHooks.forceKoths();
		var artefact = PaperServer.onMain(() -> {
			// Read by the in-map wrappers as they are built: set before the round
			var config = Ioc.resolve(ConfigManager.class).getConfig().game().infiltration();
			config.lostDuration(Duration.ofSeconds(300));
			config.delayBetweenCapture(SHORT_DELAY);
			config.delayBeforeEscape(escapeDelay);
			config.endSpectatorTime(Duration.ofMillis(500));
			var guardSpawns = Vi6TestHooks.guardSpawns();
			return Vi6TestHooks.currentMap().getArtefacts().entrySet().stream().sorted(Map.Entry.comparingByKey())
					.filter(e -> guardSpawns.stream()
							.noneMatch(g -> e.getValue().getBoundingBox().contains(g.toVector())))
					.map(Map.Entry::getKey).findFirst()
					.orElseThrow(() -> new IllegalStateException("every artefact box holds a guard spawn"));
		});
		var spawn = PaperServer.onMain(Vi6MapSpots::spawnWithEntranceAndExit);
		Vi6TestHooks.goToInfiltration(spawn);
		enterMap(thief, spawn);
		PaperServer.awaitUntil(() -> inMapWrapper(thief.player()).canCaptureArtefact(), SHORT_DELAY_TICKS + 20);
		return new Round(guard, thief, artefact);
	}

	/**
	 * Steps the thief into the artefact's box, then gives it a roaming brain, and
	 * waits until it steals.
	 */
	private static RoamingBrain stealWith(Round round, Artefact artefact) throws Exception {
		stepInto(round.thief(), artefact.getBoundingBox(), artefact.getBlockPosition());
		var brain = PaperServer.onMain(() -> {
			assertTrue(artefact.getInsideCaptureZone().contains(round.thief().player()),
					"the thief is not in the zone of " + round.artefact());
			var roaming = vi6Bots().roamingBrain();
			vi6Bots().setBrain(round.thief(), new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, roaming));
			return roaming;
		});
		PaperServer.awaitUntil(() -> round.artefact().equals(brain.stealing()), START_TICKS);
		return brain;
	}

	@Test
	void aRoamingThiefStaysUntilTheCaptureThenLeavesThroughAnExit() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(ESCAPE_DELAY);
			var artefact = PaperServer.onMain(() -> map().getArtefacts().get(round.artefact()));
			var brain = stealWith(round, artefact);
			var thief = round.thief().player();
			var left = new String[1];
			BukkitTask watcher = PaperServer
					.onMain(() -> Bukkit.getScheduler().runTaskTimer(JavaPlugin.getPlugin(Vi6Main.class), () -> {
						if (left[0] != null || artefact.isCaptured()) {
							return;
						}
						if (!artefact.getInsideCaptureZone().contains(thief)) {
							left[0] = "left the zone at tick " + Bukkit.getCurrentTick() + ", at "
									+ thief.getLocation().toVector();
						} else if (!round.artefact().equals(brain.stealing())) {
							left[0] = "stopped stealing at tick " + Bukkit.getCurrentTick();
						}
					}, 0, 1));
			try {
				PaperServer.awaitUntil(artefact::isCaptured, CAPTURE_TICKS + CAPTURE_MARGIN_TICKS);
			} finally {
				PaperServer.onMain(() -> {
					watcher.cancel();
					return null;
				});
			}
			assertNull(left[0], "the thief did not stay in the zone until the capture");
			PaperServer.onMain(() -> {
				assertEquals(List.of(round.artefact()),
						Ioc.resolve(WrappingModule.class).getWrapper(thief, InfiltrationPhasePlayerWrapper.class)
								.getStolenArtefacts().stream().map(Artefact::getName).toList(),
						"stolen artefacts");
				return null;
			});
			// Walking out: the brain heads for an exit, then the thief leaves in one
			var sawLeaving = new boolean[1];
			var lastGoal = new Location[1];
			var history = new ArrayList<String>();
			var hasLeft = new boolean[1];
			var exitAtLeave = new String[1];
			var extraSteal = new String[1];
			var stolenAtLeave = new ArrayList<List<String>>();
			int[] mayNotLeaveTicks = {0};
			var leftTooEarly = new String[1];
			BukkitTask leaveWatcher = PaperServer
					.onMain(() -> Bukkit.getScheduler().runTaskTimer(JavaPlugin.getPlugin(Vi6Main.class), () -> {
						// The round ends once its only thief has left
						if (hasLeft[0] || game().getPhaseMachine().getPhase(Vi6PhaseInMap.class) == null) {
							return;
						}
						// Read every tick: the wrapper may be gone once the round ends
						Ioc.resolve(WrappingModule.class)
								.getWrapperOptional(thief, InfiltrationPhasePlayerWrapper.class).ifPresent(w -> {
									stolenAtLeave.clear();
									stolenAtLeave.add(w.getStolenArtefacts().stream().map(Artefact::getName).toList());
								});
						if (inMapWrapper(thief).hasLeft()) {
							hasLeft[0] = true;
							return;
						}
						// Stolen, may not leave yet: it roams, with no exit goal
						if (!inMapWrapper(thief).canLeaveMap()) {
							mayNotLeaveTicks[0]++;
							if (brain.leaving() && leftTooEarly[0] == null) {
								leftTooEarly[0] = "walking to an exit at tick " + Bukkit.getCurrentTick()
										+ " while it may not leave";
							}
						}
						if (brain.stealing() != null && extraSteal[0] == null) {
							extraSteal[0] = "stole " + brain.stealing() + " at tick " + Bukkit.getCurrentTick();
						}
						if (brain.leaving()) {
							sawLeaving[0] = true;
							// Each exit tried, for the failure message
							var g = brain.goal();
							if (g != null && !g.equals(lastGoal[0])) {
								lastGoal[0] = g;
								history.add(Bukkit.getCurrentTick() + ": to " + g.toVector() + " from "
										+ thief.getLocation().toVector());
							}
						}
						// Where it stands before the move that leaves
						var at = thief.getLocation().toVector();
						exitAtLeave[0] = map().getExits().entrySet().stream()
								.filter(e -> e.getValue().clone().expand(1).contains(at)).map(Map.Entry::getKey)
								.findFirst().orElse(null);
					}, 0, 1));
			try {
				PaperServer.awaitUntil(() -> hasLeft[0], LEAVE_TIMEOUT_TICKS);
			} catch (AssertionError e) {
				var state = PaperServer.onMain(() -> "thief at " + thief.getLocation().toVector() + ", leaving "
						+ brain.leaving() + ", goal " + brain.goal() + ", " + brain.goalsPicked()
						+ " goals picked, may leave " + inMapWrapper(thief).canLeaveMap() + ", exits "
						+ map().getExits() + ", history " + history);
				throw new AssertionError("the thief did not leave: " + state, e);
			} finally {
				PaperServer.onMain(() -> {
					leaveWatcher.cancel();
					return null;
				});
			}
			assertNull(leftTooEarly[0], "the thief headed out before it could leave");
			assertTrue(mayNotLeaveTicks[0] > 0, "no tick seen where the thief could not leave yet");
			assertNull(extraSteal[0], "the thief stole again after its first steal");
			assertEquals(List.of(List.of(round.artefact())), stolenAtLeave, "stolen artefacts when it left");
			assertTrue(sawLeaving[0], "the brain never walked to an exit");
			assertNotNull(exitAtLeave[0], "the thief did not leave from an exit");
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardInTheZoneMakesTheThiefGiveUp() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(SHORT_DELAY);
			var artefact = PaperServer.onMain(() -> map().getArtefacts().get(round.artefact()));
			var brain = stealWith(round, artefact);
			var thief = round.thief().player();
			PaperServer.awaitTicks(40);
			stepInto(round.guard(), artefact.getBoundingBox(), artefact.getBlockPosition());
			int guardIn = PaperServer.onMain(() -> {
				assertTrue(artefact.getInsideCaptureZone().contains(round.guard().player()),
						"the guard is not in the zone");
				assertFalse(artefact.isCaptured(), "captured before the guard stepped in");
				return Bukkit.getCurrentTick();
			});
			// On the give-up, the guard walks off at once: the thief, still in the zone
			// for a while, must not steal again until it has been out of it
			var guardBot = round.guard();
			var guardSpawn = PaperServer.onMain(() -> Vi6TestHooks.guardSpawns().getFirst());
			int[] giveUpAt = {-1};
			int[] outAt = {-1};
			int[] freeTicks = {0};
			var resteal = new String[1];
			BukkitTask watcher = PaperServer
					.onMain(() -> Bukkit.getScheduler().runTaskTimer(JavaPlugin.getPlugin(Vi6Main.class), () -> {
						if (outAt[0] >= 0) {
							return;
						}
						int now = Bukkit.getCurrentTick();
						var zone = artefact.getInsideCaptureZone();
						if (giveUpAt[0] < 0) {
							if (brain.stealing() == null) {
								giveUpAt[0] = now;
								guardBot.player().teleport(guardSpawn);
								guardBot.setHeading(0f);
								guardBot.setForward(true);
							}
						} else if (now - giveUpAt[0] == Vi6MapSpots.STEP_TICKS) {
							guardBot.setForward(false);
							guardBot.setHeading(null);
						}
						if (!zone.contains(thief)) {
							outAt[0] = now;
							return;
						}
						if (giveUpAt[0] >= 0 && !zone.contains(guardBot.player())) {
							freeTicks[0]++;
							if (brain.stealing() != null && resteal[0] == null) {
								resteal[0] = "stole " + brain.stealing() + " again at tick " + now;
							}
						}
					}, 0, 1));
			try {
				PaperServer.awaitUntil(() -> outAt[0] >= 0, GIVE_UP_TICKS);
			} finally {
				PaperServer.onMain(() -> {
					watcher.cancel();
					guardBot.setForward(false);
					guardBot.setHeading(null);
					return null;
				});
			}
			PaperServer.awaitTicks(20);
			PaperServer.onMain(() -> {
				assertTrue(giveUpAt[0] >= 0, "the thief never gave up");
				assertTrue(outAt[0] - guardIn <= GIVE_UP_TICKS,
						"the thief left the zone " + (outAt[0] - guardIn) + " ticks after the guard stepped in");
				assertNull(resteal[0], "the thief stole the artefact it gave up on before leaving its zone");
				assertTrue(freeTicks[0] > 0, "the thief left the zone before the guard did: the skip was not seen");
				assertFalse(artefact.isCaptured(), "the artefact was captured with a guard in the zone");
				assertFalse(inMapWrapper(thief).hasLeft(), "the thief left the map without stealing");
				return null;
			});
			assertCleanLog(capture);
		}
	}

}
