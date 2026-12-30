package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.exitContaining;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.roomiestYaw;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.standableSpot;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.stepInto;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.vi6Bots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.bot.RoamingBrain;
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
	static final Duration ESCAPE_DELAY = Duration.ofSeconds(3);

	/** Ticks a lone thief takes to capture an artefact. */
	private static final int CAPTURE_TICKS = 200;

	private static final int CAPTURE_MARGIN_TICKS = 40;

	/**
	 * Seed of the roaming picks: it fixes their first draws, not the walk timing
	 * that decides where the thief stands when it may leave.
	 */
	private static final long ROUTE_SEED = 1;

	/**
	 * Exits of the test map a bot can walk out through since Story 7.16 (Camion
	 * needs the vine climb, Jardin the gap over the pond and the ledge out of the
	 * trapdoor hole, Secretariat the ladder and the hop onto the window ledge). An
	 * exit not in it, Couloir, has a fallback spot on the top of the outer wall,
	 * three blocks above the ground at its foot and no way up: tried, the thief is
	 * left STUCK at the wall and cycles to the next.
	 */
	static final Set<String> REACHABLE_EXITS = Set.of("Camion", "Hangar", "Jardin", "Livraison", "Secretariat");

	/**
	 * Ticks the thief may take to leave through an exit once it may. It leaves
	 * through a reachable one, usually its first pick: on this host's 1000-TPS
	 * harness the green runs left through Hangar 206 to 221 ticks after it may. The
	 * first pick is a distance sort from where the thief stands then, which the
	 * seed does not fix, so the budget also covers one failed exit walked before
	 * it. A loaded machine stretches the async search spans, so that headroom is
	 * measured on this harness, not universal.
	 */
	static final int LEAVE_TIMEOUT_TICKS = 3600;

	/** Ticks the thief may take to leave the zone once a guard is in it. */
	private static final int GIVE_UP_TICKS = 60;

	/** Ticks the guard may take to step into the zone. */
	private static final int STEP_IN_TICKS = 20;

	/** Ticks the brain may take to start stealing once installed. */
	private static final int START_TICKS = 10;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** A guard and a thief in infiltration, the thief inside and able to steal. */
	record Steal(Bot guard, Bot thief, String artefact) {
	}

	static Steal steal(Duration escapeDelay) throws Exception {
		var round = Vi6Fights.round(1, config -> {
			config.delayBetweenCapture(SHORT_DELAY);
			config.delayBeforeEscape(escapeDelay);
		});
		var guard = round.guard();
		var thief = round.thieves().getFirst();
		var artefact = PaperServer.onMain(() -> {
			var guardSpawns = Vi6TestHooks.guardSpawns();
			return Vi6TestHooks.currentMap().getArtefacts().entrySet().stream().sorted(Map.Entry.comparingByKey())
					.filter(e -> guardSpawns.stream()
							.noneMatch(g -> e.getValue().getBoundingBox().contains(g.toVector())))
					.map(Map.Entry::getKey).findFirst()
					.orElseThrow(() -> new IllegalStateException("every artefact box holds a guard spawn"));
		});
		enterMap(thief, round.spawn());
		PaperServer.awaitUntil(() -> inMapWrapper(thief.player()).canCaptureArtefact(), SHORT_DELAY_TICKS + 20);
		return new Steal(guard, thief, artefact);
	}

	/**
	 * Steps the thief into the artefact's box, then gives it a roaming brain, and
	 * waits until it steals.
	 */
	static RoamingBrain stealWith(Steal steal, Artefact artefact) throws Exception {
		stepInto(steal.thief(), artefact.getBoundingBox(), artefact.getBlockPosition());
		var brain = PaperServer.onMain(() -> {
			assertTrue(artefact.getInsideCaptureZone().contains(steal.thief().player()),
					"the thief is not in the zone of " + steal.artefact());
			// Fixes the first draws of the roaming picks, not the walk timing that
			// decides where the thief stands when it may leave
			vi6Bots().seedRandom(ROUTE_SEED);
			var roaming = vi6Bots().roamingBrain();
			vi6Bots().setBrain(steal.thief(), new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, roaming));
			return roaming;
		});
		PaperServer.awaitUntil(() -> steal.artefact().equals(brain.stealing()), START_TICKS);
		return brain;
	}

	@Test
	void aRoamingThiefStaysUntilTheCaptureThenLeavesThroughAnExit() throws Exception {
		try (var capture = new LogCapture()) {
			var steal = steal(ESCAPE_DELAY);
			var artefact = PaperServer.onMain(() -> map().getArtefacts().get(steal.artefact()));
			var brain = stealWith(steal, artefact);
			var thief = steal.thief().player();
			var left = new String[1];
			BukkitTask watcher = PaperServer
					.onMain(() -> Bukkit.getScheduler().runTaskTimer(JavaPlugin.getPlugin(Vi6Main.class), () -> {
						if (left[0] != null || artefact.isCaptured()) {
							return;
						}
						if (!artefact.getInsideCaptureZone().contains(thief)) {
							left[0] = "left the zone at tick " + Bukkit.getCurrentTick() + ", at "
									+ thief.getLocation().toVector();
						} else if (!steal.artefact().equals(brain.stealing())) {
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
				assertEquals(List.of(steal.artefact()),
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
			int[] mayLeaveTick = {-1};
			int[] leftTick = {-1};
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
							leftTick[0] = Bukkit.getCurrentTick();
							return;
						}
						// Stolen, may not leave yet: it roams, with no exit goal
						if (!inMapWrapper(thief).canLeaveMap()) {
							mayNotLeaveTicks[0]++;
							if (brain.leaving() && leftTooEarly[0] == null) {
								leftTooEarly[0] = "walking to an exit at tick " + Bukkit.getCurrentTick()
										+ " while it may not leave";
							}
						} else if (mayLeaveTick[0] < 0) {
							mayLeaveTick[0] = Bukkit.getCurrentTick();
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
						exitAtLeave[0] = exitContaining(at);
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
			// Logged before the asserts: a failing run must leave a record too
			var leaveTicks = mayLeaveTick[0] >= 0 && leftTick[0] >= 0
					? String.valueOf(leftTick[0] - mayLeaveTick[0])
					: "unknown";
			JavaPlugin.getPlugin(Vi6Main.class).getLogger().info("steal: artefact " + steal.artefact() + ", left via "
					+ exitAtLeave[0] + " " + leaveTicks + " ticks after it may, exits tried " + history);
			assertNull(leftTooEarly[0], "the thief headed out before it could leave");
			assertTrue(mayNotLeaveTicks[0] > 0, "no tick seen where the thief could not leave yet");
			assertNull(extraSteal[0], "the thief stole again after its first steal");
			assertEquals(List.of(List.of(steal.artefact())), stolenAtLeave, "stolen artefacts when it left");
			assertTrue(sawLeaving[0], "the brain never walked to an exit");
			assertNotNull(exitAtLeave[0], "the thief did not leave from an exit");
			// Which exit comes first is a distance sort from where it stood when it may
			// leave: an unreachable one may, and then the thief cycles through it
			assertTrue(REACHABLE_EXITS.contains(exitAtLeave[0]),
					"the thief did not leave through an exit bots can reach: " + exitAtLeave[0] + ", exits tried "
							+ history);
			assertTrue(mayLeaveTick[0] >= 0,
					"no tick was sampled where the thief first may leave: the leave ticks logged above are meaningless");
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardInTheZoneMakesTheThiefGiveUp() throws Exception {
		try (var capture = new LogCapture()) {
			var steal = steal(SHORT_DELAY);
			var artefact = PaperServer.onMain(() -> map().getArtefacts().get(steal.artefact()));
			var brain = stealWith(steal, artefact);
			var thief = steal.thief().player();
			PaperServer.awaitTicks(40);
			var guardBot = steal.guard();
			var guard = guardBot.player();
			var box = artefact.getBoundingBox();
			var guardSpot = PaperServer.onMain(() -> standableSpot(box, artefact.getBlockPosition()));
			var guardSpawn = PaperServer.onMain(() -> Vi6TestHooks.guardSpawns().getFirst());
			int[] guardInAt = {-1};
			boolean[] capturedBefore = {false};
			int[] giveUpAt = {-1};
			int[] outAt = {-1};
			int[] freeTicks = {0};
			var resteal = new String[1];
			// The guard is moved from here, not from the test thread: the thief walks off
			// as soon as the guard is in, and a late test thread would find it gone
			BukkitTask watcher = PaperServer.onMain(() -> {
				guard.teleport(guardSpot);
				guardBot.setHeading(roomiestYaw(box, guardSpot));
				guardBot.setForward(true);
				return Bukkit.getScheduler().runTaskTimer(JavaPlugin.getPlugin(Vi6Main.class), () -> {
					if (outAt[0] >= 0) {
						return;
					}
					int now = Bukkit.getCurrentTick();
					var zone = artefact.getInsideCaptureZone();
					if (guardInAt[0] < 0) {
						if (!zone.contains(guard)) {
							return;
						}
						guardInAt[0] = now;
						capturedBefore[0] = artefact.isCaptured();
						guardBot.setForward(false);
					}
					// On the give-up, the guard walks off at once: the thief, still in the zone
					// for a while, must not steal again until it has been out of it
					if (giveUpAt[0] < 0) {
						if (brain.stealing() == null) {
							giveUpAt[0] = now;
							guard.teleport(guardSpawn);
							guardBot.setHeading(0f);
							guardBot.setForward(true);
						}
					} else if (!zone.contains(guard)) {
						guardBot.setForward(false);
						guardBot.setHeading(null);
					}
					if (!zone.contains(thief)) {
						outAt[0] = now;
						return;
					}
					if (giveUpAt[0] >= 0 && !zone.contains(guard)) {
						freeTicks[0]++;
						if (brain.stealing() != null && resteal[0] == null) {
							resteal[0] = "stole " + brain.stealing() + " again at tick " + now;
						}
					}
				}, 0, 1);
			});
			try {
				PaperServer.awaitUntil(() -> outAt[0] >= 0, STEP_IN_TICKS + GIVE_UP_TICKS);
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
				assertTrue(guardInAt[0] >= 0, "the guard was never in the zone");
				assertFalse(capturedBefore[0], "captured before the guard stepped in");
				assertTrue(giveUpAt[0] >= 0, "the thief never gave up");
				assertTrue(outAt[0] - guardInAt[0] <= GIVE_UP_TICKS,
						"the thief left the zone " + (outAt[0] - guardInAt[0]) + " ticks after the guard stepped in");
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
